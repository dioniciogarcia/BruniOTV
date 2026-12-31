package com.miflix.native2.data

import org.junit.Assert.*
import org.junit.Test

class BluetoothRecoveryRP324Test {
    @Test fun initialPlayAndQuickToggleDoNotRestart() {
        val p = BluetoothRecoveryRP324()
        assertFalse(p.playIntent(true, 1000))
        p.started()
        assertFalse(p.playIntent(false, 2000))
        assertFalse(p.playIntent(true, 2500))
        assertFalse(p.audioStall(300))
    }
    @Test fun pauseResumeAndFocusRecovery() {
        val p = BluetoothRecoveryRP324()
        p.started()
        p.playIntent(false, 1000)
        assertTrue(p.playIntent(true, 4000))
        assertFalse(p.suppression(true))
        assertTrue(p.suppression(false))
        assertFalse(p.suppression(false))
        assertTrue(p.audioStall(1500))
    }
    @Test fun cooldownPreventsRepeatedRecovery() {
        val p = BluetoothRecoveryRP324()
        assertTrue(p.allowRestart(0))
        p.restarted(1000)
        assertFalse(p.allowRestart(5000))
        assertTrue(p.allowRestart(13000))
    }
}
