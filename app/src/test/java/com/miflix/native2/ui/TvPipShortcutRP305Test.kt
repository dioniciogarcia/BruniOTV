package com.miflix.native2.ui
import org.junit.Assert.*
import org.junit.Test

class TvPipShortcutRP305Test {
    private fun tap(s:TvPipShortcutRP305,t:Long):Boolean {
        assertFalse(s.event(true,true,0,t))
        return s.event(true,false,0,t+60)
    }
    @Test fun threeDistinctQuickTapsToggleOnlyOnThirdRelease() {
        val s=TvPipShortcutRP305()
        assertFalse(tap(s,100));assertFalse(tap(s,300));assertTrue(tap(s,500))
        assertFalse(tap(s,700))
    }
    @Test fun normalSlowNavigationDoesNotToggle() {
        val s=TvPipShortcutRP305()
        assertFalse(tap(s,100));assertFalse(tap(s,800));assertFalse(tap(s,1500))
    }
    @Test fun holdingDownOrAnUnrelatedButtonCannotToggle() {
        val s=TvPipShortcutRP305()
        assertFalse(tap(s,100));assertFalse(tap(s,250))
        assertFalse(s.event(true,true,0,400))
        assertFalse(s.event(true,true,1,500))
        assertFalse(s.event(true,false,0,550))
        assertFalse(tap(s,650))
        assertFalse(s.event(false,true,0,700))
        assertFalse(tap(s,800));assertFalse(tap(s,1000));assertTrue(tap(s,1200))
    }
}
