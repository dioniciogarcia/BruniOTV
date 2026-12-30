package com.miflix.native2.ui

/** Three separate, quick DOWN taps. Normal navigation passes through until the third release. */
internal class TvPipShortcutRP305 {
    private var heldAt:Long?=null
    private var firstAt=0L
    private var lastUp=0L
    private var taps=0
    fun reset() {heldAt=null;firstAt=0L;lastUp=0L;taps=0}
    fun event(target:Boolean,down:Boolean,repeat:Int,time:Long):Boolean {
        if(!target || repeat>0) {reset();return false}
        if(down) {
            if(heldAt!=null || (taps>0 && (time-lastUp !in 0L..500L || time-firstAt>1200L))) reset()
            if(taps==0) firstAt=time
            heldAt=time
            return false
        }
        val start=heldAt ?: return false
        heldAt=null
        if(time-start !in 0L..450L || time-firstAt>1200L) {reset();return false}
        lastUp=time
        if(++taps<3) return false
        reset()
        return true
    }
}
