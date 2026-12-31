package com.miflix.native2.ui
import org.junit.Assert.*
import org.junit.Test
class CastEngineRP303Test {
    @Test fun directReceiverSources() {
        assertTrue(castDirectRP303("https://example.org/movie.mp4?key=abc",false))
        assertFalse(castDirectRP303("https://example.org/movie.mp4",true))
        assertFalse(castDirectRP303("file:///storage/movie.mp4",false))
        assertFalse(castDirectRP303("https://user:password@example.org/movie.mp4",false))
        assertFalse(castDirectRP303("http:///movie.mp4",false))
    }
    @Test fun dlnaClock() {
        assertEquals(3723000L,dlnaMillis303("01:02:03"))
        assertNull(dlnaMillis303("NOT_IMPLEMENTED"))
    }
    @Test fun nativeRemoteAttachesToTvPlaybackWithoutPhoneRequest() {
        val status=org.json.JSONObject().put("active",true).put("title","Test show")
            .put("season",2).put("episode",3).put("duration",3600000).put("position",120000)
            .put("playing",true).put("seekable",true).put("hasNext",true).put("quality",2160)
            .put("audio",org.json.JSONArray().put(org.json.JSONObject().put("id","1:0").put("label","English").put("selected",true)))
        val current=checkNotNull(nativeCastMediaRP322(status,false))
        assertEquals("Test show",current.title)
        assertEquals(3,current.episode)
        assertEquals(120000L,current.positionMs)
        assertEquals(listOf("4K"),current.quality)
        assertTrue(current.audio.first().selected)
        assertTrue(current.hasNext)
        assertFalse(current.canTransfer)
        assertEquals(4,nativeCastMediaRP322(status.put("episode",4),false)?.episode)
        assertNull(nativeCastMediaRP322(status.put("active",false),false))
    }
}
