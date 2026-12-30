package com.miflix.native2.ui

import android.app.DownloadManager
import androidx.compose.runtime.collectAsState
import android.content.Context
import com.miflix.native2.data.LocalStore
import com.miflix.native2.model.*
import org.json.JSONObject

internal data class MobileDownloadEntryRP134(val id:Long,val item:MediaSummary,val season:Int,val episode:Int,val status:Int,val bytes:Long,val total:Long,val uri:String?,val reason:Int,val waiting:Boolean=false)

internal object MobileDownloadsRP134 {
    val revision=kotlinx.coroutines.flow.MutableStateFlow(0L)
    private fun prefs(c:Context)=c.getSharedPreferences("brunio_mobile_downloads_rp134",Context.MODE_PRIVATE)
    // Resolved URLs and request headers must never enter Android cloud backup.
    private fun payload(c:Context,id:Long)=android.util.AtomicFile(java.io.File(c.noBackupFilesDir,"brunio-queue-$id.json"))
    private fun savePayload(c:Context,id:Long,value:JSONObject) {
        val file=payload(c,id);val out=file.startWrite()
        try {out.write(value.toString().toByteArray(Charsets.UTF_8));file.finishWrite(out)}
        catch(e:Exception) {file.failWrite(out);throw e}
    }
    fun owner(c:Context):String {val local=LocalStore(c);return "${local.loadSession()?.userId ?: "local"}:${local.profileId() ?: "primary"}"}
    @Synchronized fun enqueue(c:Context,item:MediaSummary,stream:StreamChoice,season:Int=0,episode:Int=0,scope:String=owner(c)):Long {
        val existing=entries(c,scope).firstOrNull {it.item.cloudId==item.cloudId && it.season==season && it.episode==episode && (it.status in listOf(DownloadManager.STATUS_PENDING,DownloadManager.STATUS_RUNNING,DownloadManager.STATUS_PAUSED) || it.uri!=null)}
        if(existing!=null) return existing.id
        entries(c,scope).filter {it.item.cloudId==item.cloudId && it.season==season && it.episode==episode && it.status==DownloadManager.STATUS_FAILED}.forEach {old->
            remove(c,old.id,scope)
        }
        val cover=java.io.File(c.filesDir,"download-covers-rp134/${item.type}-${item.id}.jpg")
        runCatching {
            val uri=java.net.URI(item.poster.orEmpty())
            if(!cover.isFile && uri.scheme=="https" && uri.host=="image.tmdb.org") {
                cover.parentFile?.mkdirs()
                val connection=uri.toURL().openConnection().apply {connectTimeout=5000;readTimeout=5000}
                val bytes=connection.getInputStream().use {input->
                    val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
                    while(out.size()<=2*1024*1024) {val n=input.read(buffer);if(n<0) break;out.write(buffer,0,n)}
                    out.toByteArray()
                }
                if(bytes.isNotEmpty() && bytes.size<=2*1024*1024) cover.writeBytes(bytes)
            }
        }
        require(MobileDownloadRP133.eligible(stream) && MobileDownloadRP133.direct(stream))
        val id=prefs(c).getLong("queueSequenceRP311",0L)-1L
        val data=JSONObject().put("owner",scope).put("media",item.id).put("type",item.type).put("title",item.title)
            .put("overview",item.overview).put("rating",item.rating).put("releaseDate",item.releaseDate).put("poster",item.poster.orEmpty()).put("localPoster",if(cover.isFile) cover.absolutePath else "").put("backdrop",item.backdrop.orEmpty()).put("year",item.year)
            .put("season",season).put("episode",episode)
        val headers=JSONObject()
        stream.requestHeaders.forEach {(k,v)->headers.put(k,v)}
        val size=com.miflix.native2.data.StreamOrdering.bytes(stream)
        savePayload(c,id,JSONObject().put("url",stream.url).put("name",stream.name).put("title",stream.title)
            .put("filename",stream.filename).put("size",size).put("headers",headers))
        data.put("queued",true).put("queuedSize",size)
        if(!prefs(c).edit().putLong("queueSequenceRP311",id).putString("entry:$id",data.toString()).commit()) {
            payload(c,id).delete();error("Download queue could not be saved")
        }
        revision.value++
        runCatching {pump(c)}
        return id
    }
    fun planned(c:Context,scope:String,item:MediaSummary,season:Int,total:Int) {prefs(c).edit().putInt("season:$scope:${item.cloudId}:$season",total).apply();revision.value++}
    fun planned(c:Context,scope:String,item:MediaSummary,season:Int)=prefs(c).getInt("season:$scope:${item.cloudId}:$season",0)
    private fun saved(c:Context)=prefs(c).all.entries.filter {it.key.startsWith("entry:")}.mapNotNull {(key,value)->
        runCatching {key.substringAfter(':').toLong() to JSONObject(value as String)}.getOrNull()
    }
    private fun actualId(id:Long,j:JSONObject)=if(id>0) id else j.optLong("downloadId",0L)
    private fun summary(j:JSONObject)=MediaSummary(j.getInt("media"),j.getString("type"),j.getString("title"),j.optString("overview"),
        j.optString("backdrop").ifBlank {null},(j.optString("localPoster").takeIf {it.isNotBlank() && java.io.File(it).isFile} ?: j.optString("poster")).ifBlank {null},
        j.optDouble("rating",0.0),j.optString("year"),releaseDate=j.optString("releaseDate"))
    private fun status(manager:DownloadManager,id:Long):Int?=if(id<=0) null else manager.query(DownloadManager.Query().setFilterById(id))?.use {
        if(it.moveToFirst()) it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) else null
    }
    private val activeStatuses=setOf(DownloadManager.STATUS_PENDING,DownloadManager.STATUS_RUNNING,DownloadManager.STATUS_PAUSED)
    /** Only submit one file to Android at a time. Legacy active transfers are allowed to finish. */
    @Synchronized fun pump(c:Context) {
        val manager=c.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val rows=saved(c)
        if(rows.none {it.second.has("queued")}) return
        if(rows.any {(id,j)->status(manager,actualId(id,j))?.let {it in activeStatuses}==true}) return
        for((id,j) in rows.filter {it.second.has("queued")}.sortedByDescending {it.first}) {
            // Do not start a queued job while its profile is in downloads-only mode.
            if(c.getSharedPreferences("brunio_mobile",0).getBoolean("downloads_only:"+j.optString("owner"),false)) continue
            val downloaded=runCatching {
                val q=JSONObject(payload(c,id).readFully().toString(Charsets.UTF_8))
                val h=q.optJSONObject("headers") ?: JSONObject()
                val stream=StreamChoice(q.optString("name"),q.getString("url"),q.optString("title"),
                    filename=q.optString("filename"),videoSize=q.optLong("size"),requestHeaders=h.keys().asSequence().associateWith {h.getString(it)})
                val label=j.getString("title")+(if(j.optInt("season")>0) " S"+j.optInt("season")+" E"+j.optInt("episode") else "")
                MobileDownloadRP133.enqueue(c,label,stream)
            }.getOrNull()
            j.remove("queued")
            if(downloaded!=null) j.put("downloadId",downloaded) else j.put("queueFailed",true)
            if(!prefs(c).edit().putString("entry:$id",j.toString()).commit()) {
                if(downloaded!=null) manager.remove(downloaded)
                return
            }
            payload(c,id).delete()
            revision.value++
            if(downloaded!=null) return
        }
    }
    @Synchronized fun entries(c:Context,scope:String):List<MobileDownloadEntryRP134> {
        val manager=c.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        return saved(c).filter {it.second.optString("owner")==scope}.mapNotNull {(id,j)->runCatching {
            val item=summary(j);val season=j.optInt("season");val episode=j.optInt("episode")
            if(j.optBoolean("queued")) return@runCatching MobileDownloadEntryRP134(id,item,season,episode,DownloadManager.STATUS_PENDING,0L,j.optLong("queuedSize"),null,0,true)
            val actual=actualId(id,j)
            if(actual<=0) return@runCatching MobileDownloadEntryRP134(id,item,season,episode,DownloadManager.STATUS_FAILED,0L,0L,null,0)
            manager.query(DownloadManager.Query().setFilterById(actual))?.use {cursor->
                if(!cursor.moveToFirst()) return@use MobileDownloadEntryRP134(id,item,season,episode,DownloadManager.STATUS_FAILED,0L,0L,null,0)
                fun number(name:String)=cursor.getLong(cursor.getColumnIndexOrThrow(name))
                val status=number(DownloadManager.COLUMN_STATUS).toInt()
                val uri=if(status==DownloadManager.STATUS_SUCCESSFUL) manager.getUriForDownloadedFile(actual)?.takeIf {uri->runCatching {c.contentResolver.openFileDescriptor(uri,"r")?.use {true} ?: false}.getOrDefault(false)}?.toString() else null
                MobileDownloadEntryRP134(id,item,season,episode,status,number(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR),number(DownloadManager.COLUMN_TOTAL_SIZE_BYTES),uri,number(DownloadManager.COLUMN_REASON).toInt())
            }
        }.getOrNull()}.sortedWith(compareBy<MobileDownloadEntryRP134> {it.item.title}.thenBy {it.season}.thenBy {it.episode})
    }
    @Synchronized fun remove(c:Context,id:Long,scope:String) {
        val j=saved(c).firstOrNull {it.first==id && it.second.optString("owner")==scope}?.second ?: return
        val actual=actualId(id,j)
        if(actual>0) (c.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).remove(actual)
        prefs(c).edit().remove("entry:$id").commit();payload(c,id).delete();revision.value++
        runCatching {pump(c)}
    }

}


@androidx.compose.runtime.Composable
internal fun rememberDownloadedRP289(item:MediaSummary):Boolean {
    val context=androidx.compose.ui.platform.LocalContext.current
    val scope=MobileDownloadsRP134.owner(context)
    val revision=MobileDownloadsRP134.revision.collectAsState()
    val downloaded=androidx.compose.runtime.produceState(false,item.cloudId,scope,revision.value) {
        do {
            val entries=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                MobileDownloadsRP134.entries(context,scope).filter {it.item.cloudId==item.cloudId}
            }
            value=entries.any {it.uri!=null}
            if(entries.none {it.status in listOf(DownloadManager.STATUS_PENDING,DownloadManager.STATUS_RUNNING,DownloadManager.STATUS_PAUSED)}) break
            kotlinx.coroutines.delay(2000)
        } while(true)
    }
    return downloaded.value
}
