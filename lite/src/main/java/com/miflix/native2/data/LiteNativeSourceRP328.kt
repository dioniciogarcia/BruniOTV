package com.miflix.native2.data

import com.miflix.native2.model.StreamChoice
import org.json.JSONObject

data class NativeSource(val hash: String,val fileName: String,val fileSize: Long)

/** Why a native search did or did not list files. Counts only, never names or addresses. */
data class NativeSearchCounts(val releases:Int=0,val cached:Int=0,val hiddenByLanguage:Int=0,val hiddenBySize:Int=0)
internal data class NativeSearchResult(val rows:List<StreamChoice>,val counts:NativeSearchCounts,val complete:Boolean=true)


/** Compile-time boundary: Lite supports only its existing direct media provider. No native transport. */
@Suppress("UNUSED_PARAMETER")
class NativeSourceRepository(cacheResolvedLinks:Boolean=false) {
    suspend fun validate(token: String) { error("Native sources are not available in Lite") }
    fun invalidate() {}
    fun forgetResolvedLink(url:String) {}
    suspend fun search(owner: String,token: String,titles: List<String>,type: String,year: String,season: Int,episode: Int,maxBytes: Long,preferredAudio: String = "",spanishOnly:Boolean=false,sizeAscending:Boolean=false): List<StreamChoice> = emptyList()
    internal suspend fun searchCounted(owner: String,token: String,titles: List<String>,type: String,year: String,season: Int,episode: Int,maxBytes: Long,preferredAudio: String = "",spanishOnly:Boolean=false,sizeAscending:Boolean=false,imdbId:String=""): NativeSearchResult = NativeSearchResult(emptyList(),NativeSearchCounts())
    internal fun cachedMaterialized(stream:StreamChoice,token:String):StreamChoice? = null
    suspend fun materialize(stream: StreamChoice,token: String,stillValid: () -> Boolean): StreamChoice = directOnly(stream)
    internal suspend fun materializeTracked(stream:StreamChoice,token:String,stillValid:()->Boolean,onCacheHit:()->Unit):StreamChoice = directOnly(stream)
    internal suspend fun materializeDownloadRP310(stream:StreamChoice,token:String,stillValid:()->Boolean,torrents:MutableMap<String,Pair<Long,JSONObject>>):StreamChoice = directOnly(stream)
    private fun directOnly(stream:StreamChoice):StreamChoice {
        check(stream.nativeSource==null) {"Native sources are not available in Lite"}
        return stream
    }
}
