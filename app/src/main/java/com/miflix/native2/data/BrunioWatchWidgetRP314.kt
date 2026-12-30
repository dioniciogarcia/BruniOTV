package com.miflix.native2.data

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.widget.RemoteViews
import com.miflix.native2.MainActivity
import com.miflix.native2.R
import com.miflix.native2.model.MediaSummary
import org.json.JSONArray
import org.json.JSONObject
import androidx.work.*
import java.io.File
import java.net.URI

internal data class WidgetWatchCandidateRP314(val cloudId:String,val item:MediaSummary?,val season:Int,val episode:Int,
    val complete:Boolean,val percent:Int,val minutes:Int)
internal data class WidgetWatchInputRP314(val owner:String,val language:String,val profile:String,val ready:Boolean,val offline:Boolean,
    val candidates:List<WidgetWatchCandidateRP314>)
internal data class WidgetWatchRowRP314(val cloudId:String,val title:String,val year:String,val art:String,
    val season:Int,val episode:Int,val next:Boolean,val percent:Int,val minutes:Int,val episodeTitle:String="")
internal object WatchWidgetLinkRP314 {
    private val id=Regex("^tmdb:(movie|series):([1-9][0-9]*)$")
    fun uri(row:WidgetWatchRowRP314):String? {
        val match=id.matchEntire(row.cloudId) ?: return null
        if(match.groupValues[2].toIntOrNull()==null) return null
        if(match.groupValues[1]=="movie" && (row.season!=0 || row.episode!=0)) return null
        if(match.groupValues[1]=="series" && (row.season<=0 || row.episode<=0)) return null
        return "brunio://watch-widget/"+match.groupValues[1]+"/"+match.groupValues[2]+"/"+row.season+"/"+row.episode
    }
    fun matches(raw:String?)=raw?.startsWith("brunio://watch-widget/")==true
    fun find(raw:String?,rows:List<WidgetWatchRowRP314>)=if(raw==null) null else rows.firstOrNull {uri(it)==raw}
}
internal object BrunioWatchWidgetRP314 {
    private fun mobile(c:Context)=c.packageName.startsWith("com.brunio.mobile")
    fun owner(c:Context):String {
        val local=LocalStore(c)
        return "${local.loadSession()?.userId ?: "local"}:${local.profileId() ?: "default"}"
    }
    private fun file(c:Context)=android.util.AtomicFile(File(c.noBackupFilesDir,"brunio-watch-widget-rp314.json"))
    private fun read(c:Context):JSONObject=runCatching {JSONObject(file(c).readFully().toString(Charsets.UTF_8))}.getOrDefault(JSONObject())
    fun rows(c:Context,owner:String):List<WidgetWatchRowRP314> {
        val j=read(c)
        if(j.optString("owner")!=owner) return emptyList()
        val a=j.optJSONArray("rows") ?: return emptyList()
        return (0 until minOf(a.length(),4)).mapNotNull {i->runCatching {
            val x=a.getJSONObject(i)
            WidgetWatchRowRP314(x.getString("id"),x.getString("title"),x.optString("year"),x.optString("art"),x.optInt("season"),
                x.optInt("episode"),x.optBoolean("next"),x.optInt("progress"),x.optInt("minutes"),x.optString("episodeTitle"))
        }.getOrNull()}
    }
    private fun installed(c:Context,m:AppWidgetManager)=m.getAppWidgetIds(ComponentName(c,BrunioWatchWidgetProviderRP314::class.java))
    @Synchronized fun publish(c:Context,input:WidgetWatchInputRP314,rows:List<WidgetWatchRowRP314>) {
        if(!mobile(c) || owner(c)!=input.owner) return
        if(input.ready) {
            val a=JSONArray()
            rows.take(4).forEach {r->a.put(JSONObject().put("id",r.cloudId).put("title",r.title).put("year",r.year)
                .put("art",r.art).put("season",r.season).put("episode",r.episode).put("next",r.next)
                .put("progress",r.percent).put("minutes",r.minutes).put("episodeTitle",r.episodeTitle))}
            val json=JSONObject().put("owner",input.owner).put("language",input.language).put("profile",input.profile)
                .put("offline",input.offline).put("rows",a).toString()
            val f=file(c)
            if(read(c).toString()!=json) {
                val out=f.startWrite()
                try {out.write(json.toByteArray(Charsets.UTF_8));f.finishWrite(out)}
                catch(e:Exception) {f.failWrite(out);throw e}
            }
        }
        val manager=AppWidgetManager.getInstance(c)
        if(installed(c,manager).isNotEmpty()) {
            renderAll(c)
            if(!input.offline && input.ready) scheduleArt(c)
        }
    }
    private fun artFile(c:Context,url:String):File {
        val hash=java.security.MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString("") {"%02x".format(it)}
        return File(c.noBackupFilesDir,"watch-art-rp314/$hash.jpg")
    }
    private fun cacheArtwork(c:Context,url:String) {
        runCatching {
            val uri=URI(url)
            if(uri.scheme!="https" || uri.host!="image.tmdb.org" || uri.userInfo!=null) return
            val target=artFile(c,url)
            if(target.isFile) return
            val connection=uri.toURL().openConnection().apply {connectTimeout=3000;readTimeout=3000}
            val bytes=connection.getInputStream().use {input->
                val buffer=ByteArray(8192);val out=java.io.ByteArrayOutputStream()
                while(out.size()<=800_000) {val n=input.read(buffer);if(n<0) break;out.write(buffer,0,n)}
                out.toByteArray()
            }
            if(bytes.size !in 1..800_000) return
            val opts=BitmapFactory.Options().apply {inJustDecodeBounds=true}
            BitmapFactory.decodeByteArray(bytes,0,bytes.size,opts)
            if(opts.outWidth !in 1..2000 || opts.outHeight !in 1..3000) return
            val bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.size) ?: return
            val small=Bitmap.createScaledBitmap(bitmap,120,180,true)
            target.parentFile?.mkdirs()
            target.outputStream().use {small.compress(Bitmap.CompressFormat.JPEG,85,it)}
            if(small!==bitmap) small.recycle();bitmap.recycle()
            target.parentFile?.listFiles()?.sortedByDescending {it.lastModified()}?.drop(16)?.forEach {it.delete()}
        }
    }
    private fun artwork(c:Context,url:String):Bitmap?=runCatching {
        val cache=artFile(c,url)
        if(cache.isFile) BitmapFactory.decodeFile(cache.path) else null
    }.getOrNull()
    private fun click(c:Context,id:Int,row:WidgetWatchRowRP314?=null):PendingIntent {
        val intent=Intent(c,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val link=row?.let(WatchWidgetLinkRP314::uri)
        if(link!=null) intent.setAction(Intent.ACTION_VIEW).setData(Uri.parse(link)) else intent.setAction(Intent.ACTION_MAIN)
        return PendingIntent.getActivity(c,id,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
    fun renderAll(c:Context) {
        if(!mobile(c)) return
        val manager=AppWidgetManager.getInstance(c)
        installed(c,manager).forEach {render(c,manager,it)}
    }
    fun render(c:Context,m:AppWidgetManager,id:Int) {
        val owner=owner(c);val j=read(c);val valid=j.optString("owner")==owner
        val es=if(valid) j.optString("language").startsWith("es") else java.util.Locale.getDefault().language=="es"
        val rows=rows(c,owner)
        val views=RemoteViews(c.packageName,R.layout.brunio_watch_widget_rp314)
        views.setTextViewText(R.id.watch_widget_title,if(es) "Seguir viendo" else "Continue watching")
        views.setTextViewText(R.id.watch_widget_profile,if(valid) j.optString("profile").ifBlank {"BruniO"} else "BruniO")
        views.setOnClickPendingIntent(R.id.watch_widget_root,click(c,id))
        views.removeAllViews(R.id.watch_widget_rows)
        val height=m.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,132)
        val count=((height-56)/82).coerceIn(1,3)
        views.setViewVisibility(R.id.watch_widget_empty,if(rows.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE)
        views.setTextViewText(R.id.watch_widget_empty,if(es) "Abre BruniO para continuar viendo." else "Open BruniO to continue watching.")
        rows.take(count).forEachIndexed {index,r->
            val row=RemoteViews(c.packageName,R.layout.brunio_watch_widget_row_rp314)
            row.setTextViewText(R.id.watch_widget_media_title,r.title)
            val code=if(r.season>0) (if(es) "T" else "S")+r.season+" E"+r.episode else r.year
            row.setTextViewText(R.id.watch_widget_meta,listOf(code,r.episodeTitle).filter {it.isNotBlank()}.joinToString(" · "))
            row.setTextViewText(R.id.watch_widget_status,if(r.next) if(es) "Siguiente episodio" else "Next episode" else if(r.minutes>0) "${r.minutes} min "+(if(es) "restantes" else "left") else if(es) "Continuar" else "Continue")
            row.setProgressBar(R.id.watch_widget_progress,100,r.percent.coerceIn(0,100),false)
            row.setViewVisibility(R.id.watch_widget_progress,if(r.next) android.view.View.INVISIBLE else android.view.View.VISIBLE)
            val bitmap=artwork(c,r.art)
            if(bitmap!=null) row.setImageViewBitmap(R.id.watch_widget_poster,bitmap) else row.setImageViewResource(R.id.watch_widget_poster,R.drawable.brunio_icon)
            row.setOnClickPendingIntent(R.id.watch_widget_row,click(c,id*10+index+1,r));views.addView(R.id.watch_widget_rows,row)
        }
        m.updateAppWidget(id,views)
    }
    fun scheduleArt(c:Context) {
        val j=read(c);val owner=owner(c)
        if(j.optString("owner")!=owner || j.optBoolean("offline") || rows(c,owner).none {it.art.startsWith("https://image.tmdb.org/") && !artFile(c,it.art).isFile}) return
        val request=OneTimeWorkRequestBuilder<WatchWidgetArtWorkerRP314>().setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
        WorkManager.getInstance(c).enqueueUniqueWork("watch-widget-art-rp314",ExistingWorkPolicy.KEEP,request)
    }
    fun refreshArt(c:Context) {
        val j=read(c);val owner=owner(c)
        if(j.optString("owner")==owner && !j.optBoolean("offline")) rows(c,owner).take(3).forEach {cacheArtwork(c,it.art)}
        renderAll(c)
    }
}
class BrunioWatchWidgetProviderRP314:AppWidgetProvider() {
    override fun onUpdate(c:Context,m:AppWidgetManager,ids:IntArray) {
        BrunioWatchWidgetRP314.renderAll(c)
        BrunioWatchWidgetRP314.scheduleArt(c.applicationContext)
    }
    override fun onAppWidgetOptionsChanged(c:Context,m:AppWidgetManager,id:Int,b:Bundle) {BrunioWatchWidgetRP314.render(c,m,id)}
}

class WatchWidgetArtWorkerRP314(c:Context,p:WorkerParameters):Worker(c,p) {
    override fun doWork():Result = runCatching {BrunioWatchWidgetRP314.refreshArt(applicationContext);Result.success()}.getOrElse {Result.failure()}
}
