package com.miflix.native2.data

import com.miflix.native2.model.StreamChoice
import org.junit.Assert.*
import org.junit.Test

class SourceLimitRP326Test {
    private fun row(id:String,quality:String,provider:String="Native",bytes:Long=10_000_000_000L)=
        StreamChoice(provider,"https://example.test/$id",quality,videoSize=bytes).copy(addonName=provider)

    @Test fun preservesSmallLists() {
        val rows=(1..8).map {row("$it","1080p")}
        assertEquals(rows,SourceLimitRP326.retain(rows,rows))
    }

    @Test fun boundsResultsAndPreservesDevicePreferredAndFallbacks() {
        val uhd=(1..65).map {row("uhd$it","2160p")}
        val deviceBest=uhd.last()
        val hd=row("hd","1080p",bytes=6_000_000_000L)
        val sd=row("sd","720p")
        val alternate=row("fallback","1080p",provider="Alternate")
        val ranked=uhd+listOf(hd,sd,alternate)
        val deviceRanked=listOf(deviceBest)+ranked.filterNot {it==deviceBest}
        val result=SourceLimitRP326.retain(ranked,deviceRanked)
        assertEquals(24,result.size)
        assertTrue(result.containsAll(listOf(deviceBest,hd,sd,alternate)))
        assertEquals(ranked.filter {it in result},result)
    }

    @Test fun retainsDiagnosticResultsIfNoCompatibleRows() {
        val rows=(1..30).map {row("$it","2160p")}
        assertEquals(24,SourceLimitRP326.retain(rows,emptyList()).size)
    }
}
