package com.miflix.native2.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class NativeDiscoveryRP308Test {
    @Test fun metadataRequestHasNoKeyAndOnlyExactIdentityIsAccepted()=runBlocking {
        val a="a".repeat(40);val b="b".repeat(40);val wrong="c".repeat(40)
        var requested=false
        val repo=NativeSourceRepository {url,service,headers,body,_->
            when(service) {
                "Discovery"->{
                    requested=true
                    assertTrue(url.startsWith("https://comet.feels.legal/"))
                    assertTrue(url.endsWith("/stream/series/tt1234567:1:6.json"))
                    assertFalse(url.contains("test-secret"))
                    assertTrue(headers.isEmpty())
                    assertNull(body)
                    """{"streams":[{"infoHash":"$a","behaviorHints":{"filename":"Example.Show.S01E06.720p.HDTV"}},{"infoHash":"$b","description":"📄 Example.Show.S01E06.2160p.WEB-DL"},{"infoHash":"$wrong","behaviorHints":{"filename":"Example.Show.Other.S01E06.2160p"}}]}"""
                }
                "Knaben"->"""{"hits":[{"hash":"$a","title":"Example.Show.S01E06.720p.HDTV"}]}"""
                else->{
                    assertEquals("Bearer test-secret",headers["Authorization"])
                    assertFalse(url.contains(wrong))
                    """{"success":true,"data":{"$a":{"files":[{"name":"Example.Show.S01E06.720p.HDTV.mkv","size":1500}]},"$b":{"files":[{"name":"Example.Show.S01E06.2160p.WEB-DL.mkv","size":8000}]}}}"""
                }
            }
        }
        val result=repo.searchCounted("owner","test-secret",listOf("Example Show"),"series","2020",1,6,0L,imdbId="tt1234567")
        assertTrue(requested)
        assertEquals(2,result.rows.size)
        assertEquals(2,result.counts.releases)
        assertTrue(result.rows.all {it.addonName=="BruniO Native" && it.nativeSource!=null})
        assertTrue(result.rows.first().filename.contains("2160p"))
        assertNull(NativeDiscoveryRP308.url("invalid","movie",0,0))
    }
}
