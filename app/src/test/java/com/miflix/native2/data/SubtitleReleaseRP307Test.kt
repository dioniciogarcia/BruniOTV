package com.miflix.native2.data

import com.miflix.native2.model.StreamChoice
import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleReleaseRP307Test {
    private val pack=StreamChoice("Example","https://example.invalid/video","Example Season 1 Complete 720p HDTV x264",
        filename="Example Season 1 Complete 720p HDTV x264/Example S01E06.mkv")
    @Test fun packMetadataRanksSameReleaseTypeWithoutClaimingExactSync() {
        assertEquals("same release type",SubtitleReleaseRP307.match(pack,"Example.S01E06.HDTV.x264-GROUP","",false,false,false))
        assertEquals("different release type",SubtitleReleaseRP307.match(pack,"Example.S01E06.WEB-DL","",false,false,true))
        assertEquals("episode filename match",SubtitleReleaseRP307.match(pack,"Example S01E06","",false,true,true))
    }
    @Test fun validHashOverridesNameAndMismatchedHashIsNeverExact() {
        val hashed=pack.copy(videoHash="0123456789abcdef")
        assertEquals("hash match",SubtitleReleaseRP307.match(hashed,"Example.S01E06.BluRay","0123456789abcdef",true,false,true))
        assertEquals("different file hash",SubtitleReleaseRP307.match(hashed,"Example S01E06","fedcba9876543210",false,true,true))
    }
}
