package com.miflix.native2.data

import com.miflix.native2.model.SubtitleChoice
import org.junit.Assert.*
import org.junit.Test

class SubtitleSdhRP317Test {
    @Test fun recognizesCaptionLabelsWithoutSubstringMatches() {
        for(label in listOf("English SDH","en [CC]","Show.S01E06.HI.srt","Hearing impaired","Closed captions"))
            assertTrue(label,SubtitleSdhRP317.matches(label))
        for(label in listOf("English","Spanish","Chicago","HIStory","English forced"))
            assertFalse(label,SubtitleSdhRP317.matches(label))
    }
    @Test fun selectsSdhWithinLanguageAndMatchQuality() {
        val regular=SubtitleChoice("https://example.invalid/regular","en","English",source="OpenSubtitles · file match")
        val sdh=regular.copy(url="https://example.invalid/sdh",label="English SDH")
        val different=sdh.copy(url="https://example.invalid/other",source="OpenSubtitles · different release type")
        val spanish=sdh.copy(url="https://example.invalid/es",lang="es")
        assertEquals(sdh,InstantPlayRP287.initialSubtitles(listOf(regular,different,spanish,sdh),"en").single())
        assertEquals(regular,InstantPlayRP287.initialSubtitles(listOf(regular,different),"en").single())
        assertTrue(InstantPlayRP287.initialSubtitles(listOf(sdh),"off").isEmpty())
    }
}
