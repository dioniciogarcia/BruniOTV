package com.miflix.native2.ui

import com.miflix.native2.model.StreamChoice
import com.miflix.native2.model.EpisodeSummary
import org.junit.Assert.*
import org.junit.Test

class CastAudioPolicyRP310Test {
    @Test fun receiverMetadata() {
        fun stream(file:String)=StreamChoice("Test","https://example.org/opaque","",filename=file)
        assertTrue(CastAudioPolicyRP310.risky(stream("Video.TrueHD.7.1.mkv")))
        assertTrue(CastAudioPolicyRP310.risky(stream("Video.DTS-HD.MA.mkv")))
        assertTrue(CastAudioPolicyRP310.preferred(stream("Video.AAC.2.0.mp4")))
        assertFalse(CastAudioPolicyRP310.preferred(stream("Video.DTS.AAC.mkv")))
        assertFalse(CastAudioPolicyRP310.risky(stream("Video.Unknown.mkv")))
        assertEquals("video/x-matroska",CastAudioPolicyRP310.mime(stream("Video.mkv")))
        assertEquals("application/x-mpegURL",CastAudioPolicyRP310.mime(stream("Video.mkv").copy(url="https://example.org/live.m3u8?t=1")))
        assertFalse(CastAudioPolicyRP310.direct(stream("Video.mp4").copy(requestHeaders=mapOf("Authorization" to "test"))))
    }
    @Test fun allReleasedEpisodesUseCanonicalCoordinates() {
        fun episode(n:Int,date:String)=EpisodeSummary(1,n,"Episode","",null,0.0,date)
        val released=EpisodeDownloadSelectionRP310.released(listOf(
            episode(1,"2020-01-01"),episode(2,"2020-01-01"),episode(2,"2020-01-01"),episode(3,"2030-01-01")
        ),"2026-12-30")
        assertEquals(listOf(1,2),released.map {it.episode})
    }
}
