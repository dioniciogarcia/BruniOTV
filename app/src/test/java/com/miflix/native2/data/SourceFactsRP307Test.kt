package com.miflix.native2.data

import com.miflix.native2.model.StreamChoice
import org.junit.Assert.*
import org.junit.Test

class SourceFactsRP307Test {
    private fun read(name:String,title:String="",languages:List<String> = emptyList(),addon:String="Torrentio",size:Long=0,file:String="")=
        SourceFactsRP307.read(StreamChoice(name,"https://example.invalid/a",title,filename=file,videoSize=size,addonName=addon,audioLanguages=languages))

    @Test fun addonDetailsSpreadOverNameAndTitle() {
        val f=read("[TB+] Torrentio\n4k DV | HDR10+","Dune.Part.Two.2024.2160p.WEB-DL.DDP5.1.Atmos.H.265-FLUX.mkv\n👤 120 💾 18.4 GB ⚙️ Site",listOf("es-419","en"))
        assertEquals("4K",f.quality);assertEquals(listOf("Dolby Vision","HDR10+"),f.range);assertEquals(listOf("HEVC"),f.codec)
        assertEquals(listOf("Atmos","DD+"),f.audio);assertEquals("5.1",f.channels);assertEquals("WEB-DL",f.origin)
        assertEquals(listOf("ES-LAT","EN"),f.languages);assertTrue(f.ready);assertTrue(f.size,f.size.isNotBlank())
    }
    @Test fun qualityMayOnlyBeInTheName() {
        val f=read("Comet 1080p","Some release\nTrueHD 7.1 BluRay REMUX AVC")
        assertEquals("1080p",f.quality);assertEquals(listOf("TrueHD"),f.audio);assertEquals("7.1",f.channels)
        assertEquals("Remux",f.origin);assertEquals(listOf("H.264"),f.codec);assertFalse(f.ready)
    }
    @Test fun readyNeedsAnExplicitMark() {
        assertFalse(read("[TB] Torrentio 1080p","Movie.2020.1080p").ready)
        assertFalse(read("[TB download] Torrentio 1080p","Movie.2020.1080p").ready)
        assertFalse(read("Torrentio uncached 1080p").ready)
        assertTrue(read("[RD⚡] Comet 1080p").ready)
        assertTrue(read("BruniO Native","Movie.2020.1080p.WEB",addon="BruniO Native").ready)
    }
    @Test fun proseNeverBecomesMetadata() {
        val f=read("Mi add-on","Haz clic para ver la película en la web")
        assertTrue(f.bare);assertTrue(f.languages.isEmpty());assertTrue(f.audio.isEmpty());assertEquals("",f.origin);assertEquals("",f.size);assertFalse(f.ready)
    }
    @Test fun titlesThatLookLikeTagsStayTitles() {
        val f=read("Torrentio\n1080p","Atmos.2012.1080p.WEB-DL.AAC2.0.x264")
        assertEquals(listOf("AAC"),f.audio);assertEquals("2.0",f.channels);assertTrue(f.range.isEmpty())
    }
    @Test fun specificFormatReplacesTheGeneralOne() {
        assertEquals(listOf("DTS-HD MA"),read("x","Movie.2019.1080p.BluRay.DTS-HD.MA.5.1.x264\nDTS").audio)
    }
}