package com.miflix.native2.ui

import com.miflix.native2.model.StreamChoice

/** Metadata is advisory: unknown codecs are not assumed incompatible. */
internal object CastAudioPolicyRP310 {
    private val risk=Regex("(?i)(?<![a-z0-9])(?:dts(?:[ ._-]?(?:hd|x|ma))?|true[ ._-]?hd|mlp)(?![a-z0-9])")
    private val safe=Regex("(?i)(?<![a-z0-9])(?:aac(?:2|5|7)?|he[ ._-]?aac|mp3)(?![a-z0-9])")
    private fun label(s:StreamChoice)=listOf(s.filename,s.nativeSource?.fileName.orEmpty(),s.title,s.name).joinToString(" ")
    fun risky(s:StreamChoice)=risk.containsMatchIn(label(s))
    fun preferred(s:StreamChoice)=!risky(s) && safe.containsMatchIn(label(s))
    fun direct(s:StreamChoice)=s.requestHeaders.isEmpty() && runCatching {
        val uri=java.net.URI(s.url)
        uri.scheme in listOf("https","http") && uri.host!=null && uri.userInfo==null
    }.getOrDefault(false)
    fun mime(s:StreamChoice,liveMime:String=""):String {
        val path=s.url.substringBefore('?').substringBefore('#').lowercase()
        val file=s.filename.ifBlank {s.nativeSource?.fileName.orEmpty()}.lowercase()
        return when {
            path.endsWith(".m3u8") || liveMime.contains("mpegurl",true)->"application/x-mpegURL"
            path.endsWith(".mpd")->"application/dash+xml"
            path.endsWith(".mkv") || file.endsWith(".mkv")->"video/x-matroska"
            path.endsWith(".webm") || file.endsWith(".webm")->"video/webm"
            path.endsWith(".ts") || file.endsWith(".ts")->"video/mp2t"
            else->"video/mp4"
        }
    }
}
