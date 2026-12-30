package com.miflix.native2.ui

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.miflix.native2.model.MediaSummary
import com.miflix.native2.model.StreamChoice
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

internal fun mobileAddonRP140(stream:StreamChoice)=stream.addonName.trim().ifBlank {stream.name.substringBefore("\n").trim().ifBlank {"Other"}}

private val shareClientRP140 by lazy {OkHttpClient.Builder().callTimeout(8,TimeUnit.SECONDS).build()}
private var shareJobRP140:Job?=null
/** What the share panel is about; the root of the phone app draws it. */
internal class ShareRequestRP307(val activity:android.app.Activity,val item:MediaSummary,val knownImdb:String?,val onStreamingLink:(()->Unit)?)
internal var shareRequestRP307 by mutableStateOf<ShareRequestRP307?>(null)
    private set

internal fun shareMobileRP140(context:Context,item:MediaSummary,knownImdb:String?=null,onStreamingLink:(()->Unit)?=null) {
    val activity=context.playbackActivity() ?: return
    if(shareRequestRP307!=null || shareJobRP140?.isActive==true) return
    shareRequestRP307=ShareRequestRP307(activity,item,knownImdb,onStreamingLink)
}

@Composable
internal fun ShareSheetRP307() {
    val request=shareRequestRP307 ?: return
    val close={shareRequestRP307=null}
    DisposableEffect(request) {onDispose {if(shareRequestRP307===request) shareRequestRP307=null}}
    AskRP307(tr("Compartir","Share"),request.item.title,close) {
        AnswerRP307("BruniO","share",primary=true) {close();sendMobileShareRP140(request.activity,request.item,com.miflix.native2.data.MobileShareRP140.link(request.item))}
        AnswerRP307(tr("Enlace de IMDb","IMDb link"),"link") {close();shareImdbRP307(request)}
        request.onStreamingLink?.let {open->AnswerRP307(tr("Enlace de reproducción","Streaming link"),"play") {close();open()}}
    }
}

private fun shareImdbRP307(request:ShareRequestRP307) {
    val activity=request.activity as? androidx.activity.ComponentActivity ?: return
    Toast.makeText(activity,tr("Buscando enlace de IMDb…","Finding IMDb link…"),Toast.LENGTH_SHORT).show()
    shareJobRP140=activity.lifecycleScope.launch {
        val imdb=request.knownImdb ?: try {
            com.miflix.native2.data.TmdbRepository(com.miflix.native2.BuildConfig.MIFLIX_TMDB_TOKEN).apply {language=if(UiLanguage.code=="es") "es-MX" else "en-US"}.details(request.item).imdbId
        } catch(e:CancellationException) {throw e} catch(_:Exception) {null}
        val url=com.miflix.native2.data.MobileShareRP140.imdbLink(imdb)
        shareJobRP140=null
        if(url!=null) sendMobileShareRP140(activity,request.item,url)
        else Toast.makeText(activity,tr("No encontramos un enlace de IMDb para este título.","No IMDb link was found for this title."),Toast.LENGTH_LONG).show()
    }
}

internal fun sendMobileShareRP140(context:Context,item:MediaSummary,url:String,caption:String?=null,withCover:Boolean=true,subject:String=item.title) {
    if(shareJobRP140?.isActive==true) return
    val activity=context.playbackActivity() ?: return
    Toast.makeText(context,tr("Preparando contenido…","Preparing content…"),Toast.LENGTH_SHORT).show()
    shareJobRP140=activity.lifecycleScope.launch {
        val text=caption ?: com.miflix.native2.data.MobileShareRP140.text(item,url)
        val cover=if(!withCover) null else withContext(Dispatchers.IO) {runCatching {
            val url=item.poster ?: return@runCatching null
            if(!url.startsWith("https://")) return@runCatching null
            shareClientRP140.newCall(Request.Builder().url(url).build()).execute().use {response->
                if(!response.isSuccessful) return@use null
                val body=response.body ?: return@use null
                val mime=body.contentType()?.toString().orEmpty().substringBefore(';')
                if(mime !in listOf("image/jpeg","image/png","image/webp")) return@use null
                val bytes=body.byteStream().use {input->
                    val output=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
                    while(output.size()<=4*1024*1024) {val n=input.read(buffer);if(n<0) break;output.write(buffer,0,n)}
                    output.toByteArray()
                }
                if(bytes.size>4*1024*1024 || bytes.isEmpty()) return@use null
                val dir=File(context.cacheDir,"shares").apply {mkdirs()}
                dir.listFiles()?.filter {System.currentTimeMillis()-it.lastModified()>7*86400000L}?.forEach {it.delete()}
                val ext=when(mime) {"image/png"->"png";"image/webp"->"webp";else->"jpg"}
                val file=File.createTempFile("cover-",".$ext",dir).apply {writeBytes(bytes)}
                FileProvider.getUriForFile(context,context.packageName+".updates",file) to mime
            }
        }.getOrNull()}
        val send=Intent(Intent.ACTION_SEND).setType(cover?.second ?: "text/plain").putExtra(Intent.EXTRA_TEXT,text).putExtra(Intent.EXTRA_SUBJECT,subject)
        if(cover!=null) {send.putExtra(Intent.EXTRA_STREAM,cover.first);send.clipData=android.content.ClipData.newRawUri("Cover",cover.first);send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)}
        runCatching {activity.startActivity(Intent.createChooser(send,tr("Compartir contenido","Share content")))}
            .onFailure {Toast.makeText(context,tr("No se pudo compartir","Unable to share"),Toast.LENGTH_SHORT).show()}
    }
}

internal fun openMobileCastRP140(context:Context) {
    runCatching {context.startActivity(Intent(android.provider.Settings.ACTION_CAST_SETTINGS))}
        .onFailure {Toast.makeText(context,tr("Este dispositivo no ofrece transmisión de pantalla","Screen casting is unavailable on this device"),Toast.LENGTH_LONG).show()}
}
