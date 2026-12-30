package com.miflix.native2.data

import com.miflix.native2.model.StreamChoice
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale

data class NativeSource(val hash: String,val fileName: String,val fileSize: Long)

/** Why a native search did or did not list files. Counts only, never names or addresses. */
data class NativeSearchCounts(val releases:Int=0,val cached:Int=0,val hiddenByLanguage:Int=0,val hiddenBySize:Int=0)
internal data class NativeSearchResult(val rows:List<StreamChoice>,val counts:NativeSearchCounts,val complete:Boolean=true)

/** Native search → cached-file verification → selected file resolution. No Stremio manifest needed. */
class NativeSourceRepository(private val cacheResolvedLinks:Boolean=false,private val transport: suspend (String,String,Map<String,String>,String?,String) -> String =
    { url,service,headers,body,contentType -> SourceHttp.text(url,service,headers,body,contentType) }) {
    private val base="https://api.torbox.app/v1/api"
    private val lock=Mutex()
    private val playbackLock=Mutex()
    private val resolvedLinks=MobileTorBoxLinkCache()
    private data class SearchPage(val at: Long,val hits: List<JSONObject>)
    private val pages=java.util.concurrent.ConcurrentHashMap<String,SearchPage>()
    private var lastQuery=""
    private var lastOwner=""
    private var lastAt=0L
    private var lastResults=NativeSearchResult(emptyList(),NativeSearchCounts())
    private var blockedUntil=0L
    private fun enc(value: String)=URLEncoder.encode(value,"UTF-8")
    private suspend fun api(path: String,token: String,body: String?=null,contentType: String="application/json"): JSONObject {
        check(System.currentTimeMillis()>=blockedUntil) { "TorBox · espera un minuto / wait one minute" }
        val json=try { JSONObject(transport("$base/$path","TorBox",mapOf("Authorization" to "Bearer $token"),body,contentType)) }
        catch(e: Exception) {
            if(e is CancellationException) throw e
            if(e.message?.contains("429")==true) blockedUntil=System.currentTimeMillis()+60_000
            throw e
        }
        check(json.optBoolean("success")) { "TorBox · "+json.optString("error","request failed").replace(Regex("[^a-zA-Z0-9_ -]"),"").take(80) }
        return json
    }
    suspend fun validate(token: String) { require(token.isNotBlank());api("user/me",token) }
    fun invalidate() { pages.clear();lastQuery="";lastOwner="";lastResults=NativeSearchResult(emptyList(),NativeSearchCounts());lastAt=0;resolvedLinks.clear() }
    fun forgetResolvedLink(url:String) {if(cacheResolvedLinks) resolvedLinks.forget(url)}
    private fun files(value: JSONObject): List<JSONObject> {
        val a=value.optJSONArray("files") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }
    }
    private fun fileName(file: JSONObject)=file.optString("name").ifBlank { file.optString("short_name") }
    suspend fun search(owner: String,token: String,titles: List<String>,type: String,year: String,season: Int,episode: Int,maxBytes: Long,preferredAudio: String = "",spanishOnly:Boolean=false,sizeAscending:Boolean=false): List<StreamChoice> =
        searchCounted(owner,token,titles,type,year,season,episode,maxBytes,preferredAudio,spanishOnly,sizeAscending).rows
    internal suspend fun searchCounted(owner: String,token: String,titles: List<String>,type: String,year: String,season: Int,episode: Int,maxBytes: Long,preferredAudio: String = "",spanishOnly:Boolean=false,sizeAscending:Boolean=false,imdbId:String=""): NativeSearchResult = lock.withLock {
        val names=titles.filter { it.isNotBlank() }.distinctBy { NativeSourceMatching.normalize(it) }.take(6)
        val identity=NativeSourceMatching.Identity(names,type,year,season,episode)
        val fingerprint=java.security.MessageDigest.getInstance("SHA-256").digest(token.toByteArray()).joinToString("") { "%02x".format(it) }
        val cacheKey=listOf(fingerprint,imdbId,names.joinToString("|"),type,year,season,episode,maxBytes,preferredAudio,spanishOnly,sizeAscending).joinToString(":")
        if(lastOwner==owner && lastQuery==cacheKey && System.currentTimeMillis()-lastAt<120_000) return@withLock lastResults
        // Reuse season queries across episodes; cache exact-episode queries independently.
        val indexKey=listOf(owner,fingerprint,names.joinToString("|"),type,year,season,preferredAudio).joinToString(":")
        val queries=(NativeSearchPlan.queries(names,type,year,season,preferredAudio)+
            if(type=="series") NativeSearchPlan.episodeQueries(names,season,episode) else emptyList()).distinct()
        val outcomes=supervisorScope {
            // Start discovery first, alongside the existing index requests. No account token goes to the index.
            val discovery=NativeDiscoveryRP308.url(imdbId,type,season,episode)?.let {url->async {
                val key="$indexKey|discovery:$imdbId:$episode"
                pages[key]?.takeIf {System.currentTimeMillis()-it.at<120_000}?.let {return@async Result.success(it.hits)}
                try {
                    val raw=withTimeoutOrNull(QUERY_MS) {transport(url,"Discovery",emptyMap(),null,"application/json")}
                        ?: error("Discovery · connection unavailable")
                    val hits=NativeDiscoveryRP308.parse(raw)
                    if(pages.size>=32) pages.minByOrNull {it.value.at}?.key?.let {pages.remove(it)}
                    pages[key]=SearchPage(System.currentTimeMillis(),hits)
                    Result.success(hits)
                } catch(e:CancellationException) {throw e} catch(e:Exception) {Result.failure<List<JSONObject>>(e)}
            }}
            val indexed=queries.map {query -> async {
                val key="$indexKey|$query"
                pages[key]?.takeIf {System.currentTimeMillis()-it.at<120_000}?.let {return@async Result.success(it.hits)}
                try {
                    currentCoroutineContext().ensureActive()
                    val request=JSONObject().put("search_type","100%").put("search_field","title").put("query",query)
                        .put("size",60).put("order_by","seeders").put("order_direction","desc").put("hide_unsafe",true).put("hide_xxx",true)
                    val reply=withTimeoutOrNull(QUERY_MS) {transport("https://api.knaben.org/v1","Knaben",emptyMap(),request.toString(),"application/json")}
                        ?: error("Knaben · connection unavailable")
                    val rows=JSONObject(reply).optJSONArray("hits") ?: throw org.json.JSONException("Invalid index response")
                    val hits=(0 until rows.length()).mapNotNull {rows.optJSONObject(it)}
                    if(pages.size>=32) pages.minByOrNull {it.value.at}?.key?.let {pages.remove(it)}
                    pages[key]=SearchPage(System.currentTimeMillis(),hits)
                    Result.success(hits)
                } catch(e: CancellationException) {throw e} catch(e:Exception) {Result.failure<List<JSONObject>>(e)}
            } }
            (listOfNotNull(discovery)+indexed).awaitAll()
        }
        if(outcomes.isNotEmpty() && outcomes.all {it.isFailure}) throw outcomes.first().exceptionOrNull()!!
        val hits=outcomes.flatMap {it.getOrNull().orEmpty()}
        val candidates=hits.filter { h ->
            val name=h.optString("title")
            h.optString("hash").matches(Regex("(?i)[a-f0-9]{40}")) && identity.releaseMatches(name)
        }.distinctBy { it.optString("hash").lowercase(Locale.ROOT) }
            .sortedWith(compareBy<JSONObject> {if(StreamLanguagePriority.prefersSpanish(preferredAudio)) StreamLanguagePriority.rank("",it.optString("title"))
                else if(StreamLanguagePriority.prefersKorean(preferredAudio)) {if(StreamLanguagePriority.hasAudio("",it.optString("title"),"ko")) 0 else if(StreamLanguagePriority.rank("",it.optString("title"))==2) 1 else 2} else 0}
                .thenBy {if(StreamLanguagePriority.prefersSpanish(preferredAudio)) StreamLanguagePriority.spanishVariantRank("",it.optString("title")) else 0}
                .thenBy {if(type=="series" && NativeSourceMatching.episodeMatches(it.optString("title"),season,episode)) 0 else 1})
        if(candidates.isEmpty()) return@withLock NativeSearchResult(emptyList(),NativeSearchCounts(),outcomes.all {it.isSuccess})
        // File lists of large packs are heavy. Small groups keep each answer short, and one failed group keeps the rest.
        val groups=supervisorScope {
            candidates.map { it.getString("hash").lowercase(Locale.ROOT) }.chunked(if(imdbId.isNotBlank()) 40 else CHECK_SIZE).map { hashes -> async {
                try {
                    val data=withTimeoutOrNull(5000L) {api("torrents/checkcached?hash=${hashes.joinToString(",")}&format=object&list_files=true",token).optJSONObject("data") ?: JSONObject()}
                        ?: error("TorBox · connection unavailable")
                    Result.success(data)
                }
                catch(e: CancellationException) { throw e } catch(e: Exception) { Result.failure<JSONObject>(e) }
            } }.awaitAll()
        }
        if(groups.all { it.isFailure }) throw groups.first().exceptionOrNull()!!
        val cached=groups.mapNotNull { it.getOrNull() }
        var available=0;var otherLanguage=0;var tooLarge=0
        val results=candidates.mapNotNull { hit ->
            val hash=hit.getString("hash").lowercase(Locale.ROOT)
            val data=cached.firstNotNullOfOrNull { it.optJSONObject(hash) ?: it.optJSONObject(hash.uppercase(Locale.ROOT)) } ?: return@mapNotNull null
            val matching=files(data).filter { identity.fileMatches(fileName(it)) }
            if(matching.isNotEmpty()) available++
            val options=matching.filter { it.optLong("size")>0 && (maxBytes<=0 || it.optLong("size")<=maxBytes) }.map {file ->
                val name=fileName(file);val size=file.optLong("size")
                StreamChoice("BruniO Native · TorBox","brunio-native://$hash/${enc(name)}",hit.getString("title")+"\n"+String.format(Locale.US,"%.2f GB",size/1_000_000_000.0),
                    filename=name,videoSize=size,addonName="BruniO Native",nativeSource=NativeSource(hash,name,size))
            }
            val pick=StreamOrdering.sorted(options,preferredAudio,nativeSizeAscending=sizeAscending,nativeSpanishOnly=spanishOnly).firstOrNull()
            if(pick==null && matching.isNotEmpty()) {if(options.isEmpty()) tooLarge++ else otherLanguage++}
            pick
        }
        val sorted=StreamOrdering.sorted(results, preferredAudio,nativeSizeAscending=sizeAscending,nativeSpanishOnly=spanishOnly)
        lastOwner=owner;lastQuery=cacheKey;lastAt=System.currentTimeMillis()
        lastResults=NativeSearchResult(sorted,NativeSearchCounts(candidates.size,available,otherLanguage,tooLarge),groups.all {it.isSuccess} && outcomes.all {it.isSuccess})
        // An incomplete check is shown, but never kept as the answer for the next two minutes.
        if(groups.any { it.isFailure } || outcomes.any {it.isFailure}) lastQuery=""
        lastResults
    }
    /** Inspect only the in-memory, exact-file cache; never contact the provider. */
    internal fun cachedMaterialized(stream:StreamChoice,token:String):StreamChoice? {
        val source=stream.nativeSource ?: return null
        if(!cacheResolvedLinks) return null
        return resolvedLinks.get(resolvedLinks.key(token,source))?.let {link->
            stream.copy(url=link,nativeSource=null,sourceUrl=stream.sourceUrl.ifBlank {stream.url})
        }
    }
    suspend fun materialize(stream: StreamChoice,token: String,stillValid: () -> Boolean): StreamChoice =
        materializeTracked(stream,token,stillValid,{})
    internal suspend fun materializeTracked(stream:StreamChoice,token:String,stillValid:()->Boolean,onCacheHit:()->Unit):StreamChoice =
        materializeInternal(stream,token,stillValid,onCacheHit,null)

    /** One registration per cached torrent in a download batch; every file is still checked by exact path and size. */
    internal suspend fun materializeDownloadRP310(stream:StreamChoice,token:String,stillValid:()->Boolean,torrents:MutableMap<String,Pair<Long,JSONObject>>):StreamChoice =
        materializeInternal(stream,token,stillValid,{},torrents)

    private suspend fun materializeInternal(stream:StreamChoice,token:String,stillValid:()->Boolean,onCacheHit:()->Unit,
        downloadTorrents:MutableMap<String,Pair<Long,JSONObject>>?):StreamChoice = playbackLock.withLock {
        val source=stream.nativeSource ?: return@withLock stream
        currentCoroutineContext().ensureActive();check(stillValid()) { "Playback changed" }
        val generation=resolvedLinks.generation()
        val linkKey=if(cacheResolvedLinks) resolvedLinks.key(token,source) else null
        linkKey?.let {key->resolvedLinks.get(key)?.let {link->
            check(stillValid()) { "Playback changed" }
            onCacheHit()
            return@withLock stream.copy(url=link,nativeSource=null,sourceUrl=stream.sourceUrl.ifBlank {stream.url})
        }}
        val registered=downloadTorrents?.get(source.hash)
        val (id,torrent)=registered ?: run {
        // Recheck availability immediately before registering only the selected cached torrent.
        val cached=api("torrents/checkcached?hash=${source.hash}&format=object&list_files=true",token).optJSONObject("data")
        val data=cached?.optJSONObject(source.hash) ?: cached?.optJSONObject(source.hash.uppercase(Locale.ROOT))
        check(data!=null && files(data).any { fileName(it)==source.fileName && it.optLong("size")==source.fileSize }) { "TorBox · cached file no longer available" }
        check(stillValid()) { "Playback changed" }
        val boundary="BruniO${java.util.UUID.randomUUID()}"
        val fields=mapOf("magnet" to "magnet:?xt=urn:btih:${source.hash}","seed" to "3","allow_zip" to "false") +
            if(cacheResolvedLinks) mapOf("add_only_if_cached" to "true") else emptyMap()
        val body=fields.entries.joinToString("") { (k,v) -> "--$boundary\r\nContent-Disposition: form-data; name=\"$k\"\r\n\r\n$v\r\n" }+"--$boundary--\r\n"
        val created=api("torrents/createtorrent",token,body,"multipart/form-data; boundary=$boundary").optJSONObject("data")
        val id=created?.optLong("torrent_id",-1) ?: -1
        check(id>=0) { "TorBox · cached torrent not ready" };check(stillValid()) { "Playback changed" }
        val torrent=api("torrents/mylist?id=$id&bypass_cache=true",token).optJSONObject("data")
            ?: error("TorBox · file list unavailable; retry")
        check(torrent.optBoolean("download_present")) { "TorBox · file not ready; choose another link" }
        (id to torrent).also {downloadTorrents?.put(source.hash,it)}
        }
        val file=files(torrent).firstOrNull { fileName(it)==source.fileName && it.optLong("size")==source.fileSize }
            ?: files(torrent).filter {
                NativeSourceMatching.sameFilePath(fileName(it),source.fileName) && it.optLong("size")==source.fileSize
            }.singleOrNull()
            ?: error("TorBox · selected file unavailable")
        val fileId=file.optLong("id",-1);check(fileId>=0 && stillValid()) { "Playback changed" }
        val link=api("torrents/requestdl?token=${enc(token)}&torrent_id=$id&file_id=$fileId&redirect=false",token).optString("data")
        check(link.startsWith("https://")) { "TorBox · invalid playback link" }
        check(stillValid()) { "Playback changed" }
        if(linkKey!=null) resolvedLinks.put(linkKey,link,generation)
        stream.copy(url=link,nativeSource=null,sourceUrl=stream.sourceUrl.ifBlank {stream.url})
    }
    private companion object {
        const val QUERY_MS=4_500L
        const val CHECK_SIZE=20
    }
}
