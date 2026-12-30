package com.miflix.native2.ui

import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player

/** The name people know for the sound the player reports. Nothing is guessed from the file name. */
internal fun soundNameRP307(format:Format):String=soundNameRP307(format.sampleMimeType,format.codecs)
internal fun soundNameRP307(mime:String?,codecs:String?):String=when {
    mime==null->""
    mime==MimeTypes.AUDIO_E_AC3_JOC->"Dolby Atmos"
    mime==MimeTypes.AUDIO_E_AC3->"Dolby Digital+"
    mime==MimeTypes.AUDIO_AC3->"Dolby Digital"
    mime==MimeTypes.AUDIO_AC4->"Dolby AC-4"
    mime==MimeTypes.AUDIO_TRUEHD->"Dolby TrueHD"
    mime==MimeTypes.AUDIO_DTS_HD->"DTS-HD"
    mime==MimeTypes.AUDIO_DTS_X->"DTS:X"
    mime==MimeTypes.AUDIO_DTS || mime==MimeTypes.AUDIO_DTS_EXPRESS->"DTS"
    mime==MimeTypes.AUDIO_AAC->"AAC"
    mime==MimeTypes.AUDIO_FLAC->"FLAC"
    mime==MimeTypes.AUDIO_OPUS->"Opus"
    mime==MimeTypes.AUDIO_VORBIS->"Vorbis"
    mime==MimeTypes.AUDIO_MPEG->"MP3"
    mime==MimeTypes.AUDIO_RAW->"PCM"
    mime.startsWith("audio/")->codecs.orEmpty().ifBlank {mime.removePrefix("audio/")}
    else->""
}

/** Subtitles the app added to the video, as opposed to those inside the file. */
internal class AttachedSubtitlesRP307(player:Player) {
    private val rows=player.currentMediaItem?.localConfiguration?.subtitleConfigurations.orEmpty()
    fun has(label:String?)=label!=null && rows.any {it.label==label}
    fun uses(url:String)=rows.any {it.uri.toString()==url}
}