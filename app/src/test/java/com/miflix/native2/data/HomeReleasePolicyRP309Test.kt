package com.miflix.native2.data

import com.miflix.native2.model.MediaSummary
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class HomeReleasePolicyRP309Test {
    private val today=LocalDate.parse("2026-12-30")
    private fun movie(id:Int,date:String)=MediaSummary(id,"movie","Movie $id","",null,null,0.0,date.take(4),releaseDate=date)
    @Test fun recentOrFutureMoviesNeedConfirmedPastDigitalRelease() {
        val recent=movie(1,"2026-12-01")
        val future=movie(2,"2027-01-01")
        val old=movie(3,"2021-01-01")
        assertFalse(HomeReleasePolicyRP309.visible(recent,emptySet(),today))
        assertTrue(HomeReleasePolicyRP309.visible(recent,setOf(recent.cloudId),today))
        assertFalse(HomeReleasePolicyRP309.visible(future,setOf(future.cloudId),today))
        assertTrue(HomeReleasePolicyRP309.visible(old,emptySet(),today))
        assertFalse(HomeReleasePolicyRP309.visible(movie(4,""),emptySet(),today))
    }
}
