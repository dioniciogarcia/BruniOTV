package com.miflix.native2.data

import org.junit.Assert.*
import org.junit.Test

class WatchWidgetLinkRP314Test {
    private val episode=WidgetWatchRowRP314("tmdb:series:42","Example","2026","",2,3,false,45,22)
    private val movie=WidgetWatchRowRP314("tmdb:movie:17","Example movie","2026","",0,0,false,10,80)
    @Test fun routesExactEpisodeAndMovie() {
        assertEquals("brunio://watch-widget/series/42/2/3",WatchWidgetLinkRP314.uri(episode))
        assertEquals(episode,WatchWidgetLinkRP314.find(WatchWidgetLinkRP314.uri(episode),listOf(movie,episode)))
        assertEquals(movie,WatchWidgetLinkRP314.find(WatchWidgetLinkRP314.uri(movie),listOf(movie,episode)))
    }
    @Test fun rejectsStaleMalformedOrMissingLinks() {
        val rows=listOf(episode,movie)
        assertNull(WatchWidgetLinkRP314.find("brunio://watch-widget/series/42/2/4",rows))
        assertNull(WatchWidgetLinkRP314.find("brunio://watch-widget/series/42/2/3?url=other",rows))
        assertNull(WatchWidgetLinkRP314.find(null,listOf(movie.copy(season=1))))
        assertNull(WatchWidgetLinkRP314.uri(episode.copy(episode=0)))
        assertNull(WatchWidgetLinkRP314.uri(movie.copy(season=1)))
        assertNull(WatchWidgetLinkRP314.uri(episode.copy(cloudId="tmdb:series:999999999999")))
    }
}
