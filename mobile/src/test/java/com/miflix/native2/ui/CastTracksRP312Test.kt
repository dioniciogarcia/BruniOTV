package com.miflix.native2.ui

import com.miflix.native2.model.StreamChoice
import com.miflix.native2.model.SubtitleChoice
import org.junit.Assert.*
import org.junit.Test
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL

class CastTracksRP312Test {
    @Test fun subRipBecomesWebVtt() {
        val vtt=CastTextRP312.webVtt("\uFEFF1\r\n00:01:02,500 --> 00:01:04,000\r\n{\\an8}<font color=\"#fff\">¿Quién es, amigo?</font>\r\n\r\n2\r\n1:00:00,5 --> 1:00:02,250\r\n<i>Corre</i>\r\n")!!
        assertTrue(vtt.startsWith("WEBVTT\n\n1\n00:01:02.500 --> 00:01:04.000\n¿Quién es, amigo?\n"))
        assertTrue("01:00:00.500 --> 01:00:02.250\n<i>Corre</i>" in vtt)
    }
    @Test fun webVttStaysAndOtherTextIsRefused() {
        val ready="WEBVTT\n\n00:01.000 --> 00:02.000 line:0\nHi\n"
        assertEquals(ready,CastTextRP312.webVtt(ready))
        assertNull(CastTextRP312.webVtt("<html>Too many requests</html>"));assertNull(CastTextRP312.webVtt("WEBVTT\n"));assertNull(CastTextRP312.webVtt(""))
    }
    @Test fun serverGivesOnlyPickedText() {
        CastTextServerRP312(InetAddress.getByName("127.0.0.1")).use {server->
            val a="https://example.org/a.srt";val b="https://example.org/b.srt"
            fun ask(url:String,method:String="GET")=(URL(url).openConnection() as HttpURLConnection).apply {requestMethod=method;connectTimeout=3000;readTimeout=3000}
            assertEquals(server.link(a),server.link(a));assertNotEquals(server.link(a),server.link(b));assertEquals(404,ask(server.link(a)).responseCode)
            server.put(a,"WEBVTT\n\nñ");assertTrue(server.ready(a));assertFalse(server.ready(b))
            val got=ask(server.link(a));assertEquals(200,got.responseCode);assertEquals("*",got.getHeaderField("Access-Control-Allow-Origin"));assertTrue(got.contentType.startsWith("text/vtt"))
            assertEquals("WEBVTT\n\nñ",got.inputStream.readBytes().toString(Charsets.UTF_8))
            assertEquals(204,ask(server.link(a),"OPTIONS").responseCode);assertEquals(405,ask(server.link(a),"DELETE").responseCode);assertEquals(404,ask(server.link(b)).responseCode)
            assertEquals(404,ask(server.link(a).replace(Regex("/[0-9a-f]{36}/"),"/0/")).responseCode)
        }
    }
    private fun link(url:String,file:String,vararg audio:String)=StreamChoice("Add-on",url,file,filename=file,audioLanguages=audio.toList())
    @Test fun linksGroupByLanguage() {
        val now=link("https://x/1","Show.S01E01.1080p.WEB-DL.DDP5.1.H.264.mkv","en")
        val rows=listOf(now,link("https://x/2","Show.S01E01.2160p.WEB-DL.DDP5.1.HEVC.mkv","en"),link("https://x/3","Show.S01E01.1080p.WEB-DL.AAC2.0.H.264.mkv","es"),
            link("https://x/4","Show.S01E01.720p.WEB-DL.AAC2.0.H.264.mkv","es"),link("https://x/5","Show.S01E01.480p.WEB-DL.AAC2.0.H.264.mkv","es"),
            link("https://x/6","Show.S01E01.1080p.TrueHD.mkv","es"),link("https://x/7","Show S01E01"),link("https://x/8","Show.S01E01.1080p.WEB-DL.AAC2.0.H.264.mkv","fr").copy(requestHeaders=mapOf("A" to "b")))
        val found=CastOffersRP312.links(rows,now)
        assertEquals(listOf("https://x/2","https://x/3","https://x/4"),found.map {it.first.url});assertEquals(listOf("link:0","link:1","link:2"),found.map {it.second.id})
        assertTrue(found.toString(),found.all {it.second.label.isNotBlank() && it.second.detail.isNotBlank()})
    }
    @Test fun onlyExactSubtitlesStartAlone() {
        val rows=listOf(SubtitleChoice("https://x/a.srt","es","Español","OpenSubtitles v3"),SubtitleChoice("https://x/b.srt","es","Español","OpenSubtitles v3 · file match"),SubtitleChoice("http://x/c.srt","en","English"))
        assertEquals(1,CastOffersRP312.automatic(rows,"es"));assertEquals(-1,CastOffersRP312.automatic(rows,"off"));assertEquals(-1,CastOffersRP312.automatic(rows,"fr"))
        assertEquals(2,CastOffersRP312.texts(rows+rows).size)
    }
    @Test fun badges() {
        assertEquals("4K",CastOffersRP312.badges(link("https://x/1","Show.S01E01.2160p.WEB-DL.DDP5.1.Atmos.HDR10.HEVC.mkv")).first())
        assertTrue("Dolby Atmos" in CastOffersRP312.badges(link("https://x/1","Show.S01E01.2160p.WEB-DL.DDP5.1.Atmos.HDR10.HEVC.mkv")))
    }
}