package com.miflix.native2.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.miflix.native2.data.LocalCastServer
import com.miflix.native2.data.SourceFactsRP307
import com.miflix.native2.data.StreamLanguagePriority
import com.miflix.native2.model.StreamChoice
import com.miflix.native2.model.SubtitleChoice
import java.io.Closeable
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/** Google's receiver only reads WebVTT, while most subtitles are SubRip. */
internal object CastTextRP312 {
    private val times=Regex("""^\s*(?:(\d{1,2}):)?(\d{1,2}):(\d{2})[.,](\d{1,3})\s*-->\s*(?:(\d{1,2}):)?(\d{1,2}):(\d{2})[.,](\d{1,3}).*$""")
    private val styling=Regex("""\{\\[^}]*\}|</?font[^>]*>""",RegexOption.IGNORE_CASE)
    private fun stamp(h:String,m:String,s:String,ms:String)="${h.ifBlank {"0"}.padStart(2,'0')}:${m.padStart(2,'0')}:$s.${ms.padEnd(3,'0')}"
    /** Null when the text has no timed lines, such as an error page or an unsupported format. */
    fun webVtt(text:String):String? {
        val clean=text.removePrefix("\uFEFF").replace("\r\n","\n").replace('\r','\n')
        if(clean.startsWith("WEBVTT")) return clean.takeIf {"-->" in it}
        var cues=0
        val body=clean.lineSequence().joinToString("\n") {line->
            val hit=if("-->" in line) times.matchEntire(line) else null
            if(hit==null) line.replace(styling,"") else {
                val v=hit.groupValues;cues++
                stamp(v[1],v[2],v[3],v[4])+" --> "+stamp(v[5],v[6],v[7],v[8])
            }
        }
        return if(cues==0) null else "WEBVTT\n\n"+body.trimStart('\n')
    }
}

/** Serves only the subtitle text the viewer picked, on the home network, behind a random address. */
internal class CastTextServerRP312(private val address:InetAddress):Closeable {
    private val token=ByteArray(18).also {SecureRandom().nextBytes(it)}.joinToString("") {"%02x".format(it)}
    private val names=ConcurrentHashMap<String,Int>()
    private val texts=ConcurrentHashMap<String,ByteArray>()
    private val server=ServerSocket().apply {reuseAddress=true;bind(InetSocketAddress(address,0),8)}
    private val workers=ThreadPoolExecutor(2,2,10,TimeUnit.SECONDS,LinkedBlockingQueue(8),{Thread(it,"brunio-cast-text").apply {isDaemon=true}},ThreadPoolExecutor.DiscardPolicy()).apply {allowCoreThreadTimeOut(true)}
    init {
        Thread({
            while(!server.isClosed) {
                val socket=try {server.accept()} catch(_:Exception) {continue}
                workers.execute {runCatching {socket.use(::serve)}}
            }
        },"brunio-cast-text-accept").apply {isDaemon=true;start()}
    }
    @Synchronized private fun path(source:String)="/$token/${names.getOrPut(source) {names.size+1}}.vtt"
    fun link(source:String)="http://${address.hostAddress}:${server.localPort}"+path(source)
    fun put(source:String,vtt:String) {texts[path(source)]=vtt.toByteArray(Charsets.UTF_8)}
    fun ready(source:String)=texts.containsKey(path(source))
    private fun serve(socket:Socket) {
        socket.soTimeout=5000
        val input=socket.getInputStream();val head=StringBuilder()
        while(head.length<8192 && !head.endsWith("\r\n\r\n")) {val c=input.read();if(c<0) return;head.append(c.toChar())}
        val first=head.lineSequence().first().split(' ')
        val method=first.getOrElse(0) {""};val body=texts[first.getOrElse(1) {""}.substringBefore('?')]
        val status=when {method=="OPTIONS"->"204 No Content";method!="GET" && method!="HEAD"->"405 Method Not Allowed";body==null->"404 Not Found";else->"200 OK"}
        val send=if(status.startsWith("200")) body!! else ByteArray(0)
        // The receiver is a web page of its own, so it needs explicit permission to read this text.
        val reply="HTTP/1.1 $status\r\nContent-Type: text/vtt; charset=utf-8\r\nContent-Length: ${send.size}\r\nAccess-Control-Allow-Origin: *\r\nAccess-Control-Allow-Methods: GET, HEAD, OPTIONS\r\n"+
            "Access-Control-Allow-Headers: *\r\nAccess-Control-Allow-Private-Network: true\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n"
        socket.getOutputStream().apply {write(reply.toByteArray(Charsets.US_ASCII));if(method=="GET") write(send);flush()}
    }
    override fun close() {runCatching {server.close()};workers.shutdownNow();texts.clear()}
    companion object {
        fun open(context:Context):CastTextServerRP312? = runCatching {
            val manager=context.getSystemService(ConnectivityManager::class.java) ?: return null
            val home=manager.allNetworks.sortedBy {it!=manager.activeNetwork}.firstNotNullOfOrNull {network->
                val caps=manager.getNetworkCapabilities(network) ?: return@firstNotNullOfOrNull null
                if(caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) || !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && !caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) null
                else manager.getLinkProperties(network)?.linkAddresses?.map {it.address}?.firstOrNull {it is Inet4Address && LocalCastServer.isPrivate(it.address)}
            } ?: return null
            CastTextServerRP312(home)
        }.getOrNull()
    }
}

internal object CastOffersRP312 {
    const val TEXT="sub:";const val LINK="link:"
    fun badges(stream:StreamChoice):List<String> {
        val facts=SourceFactsRP307.read(stream)
        return (listOf(facts.quality)+facts.range.filter {it!="SDR"}+facts.audio.map {if(it=="Atmos") "Dolby Atmos" else it}.take(1)).filter {it.isNotBlank()}
    }
    fun audioLabel(stream:StreamChoice):String {
        val facts=SourceFactsRP307.read(stream)
        return facts.languages.joinToString(", ").ifBlank {(facts.audio.take(1)+facts.channels).filter {it.isNotBlank()}.joinToString(" ")}
    }
    /** One or two links per spoken language, in the app's own order. Links that say nothing about their audio are left out. */
    fun links(rows:List<StreamChoice>,current:StreamChoice):List<Pair<StreamChoice,CastTrackRP291>> {
        val used=setOf(current.url,current.sourceUrl).filter {it.isNotBlank()}
        return rows.asSequence().filter {it.requestHeaders.isEmpty() && it.url !in used && !CastAudioPolicyRP310.risky(it)}
            .map {it to SourceFactsRP307.read(it)}.filter {it.second.languages.isNotEmpty()}
            .groupBy {it.second.languages.joinToString(", ")}.values.flatMap {it.take(2)}.take(8)
            .mapIndexed {i,(stream,facts)->stream to CastTrackRP291(LINK+i,facts.languages.joinToString(", "),
                (listOf(facts.quality)+(facts.audio+facts.channels).filter {it.isNotBlank()}.joinToString(" ")+facts.size).filter {it.isNotBlank()}.joinToString(" · "))}
    }
    fun texts(rows:List<SubtitleChoice>)=rows.filter {it.url.startsWith("https://")}.distinctBy {it.url}.take(30)
    fun language(code:String)=playbackLanguageRP264(code).replaceFirstChar {it.uppercase()}
    /** Same rule as the player on the phone: only a subtitle made for this exact file turns on by itself. */
    fun automatic(rows:List<SubtitleChoice>,language:String):Int =
        if(language.isBlank() || language=="off") -1 else rows.indexOfFirst {StreamLanguagePriority.languageMatches(it.lang,language) && (it.source.endsWith("hash match") || it.source.endsWith("file match"))}
}