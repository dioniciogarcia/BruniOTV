package com.miflix.native2.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class TvDetailRP321Test {
    @Test fun moviesCannotRestoreEpisodePanel() {
        assertEquals("cast",tvDetailSectionRP321("movie","episodes"))
        assertEquals("similar",tvDetailSectionRP321("movie","episodes",true))
        assertEquals("info",tvDetailSectionRP321("movie","info"))
        assertEquals("trailer",tvDetailShortcutRP315("movie"))
    }
    @Test fun seriesRetainEpisodeNavigation() {
        assertEquals("episodes",tvDetailSectionRP321("series",""))
        assertEquals("episodes",tvDetailSectionRP321("series","episodes"))
        assertEquals("cast",tvDetailSectionRP321("series","cast"))
        assertEquals("episodes",tvDetailShortcutRP315("series"))
    }
}
