package com.miflix.native2.ui
import org.junit.Assert.assertEquals
import org.junit.Test
class HeadphoneGainRP322Test {
    @Test fun gainIsExplicitAndBounded() {
        assertEquals(0,HeadphoneGainRP322.normalize(-3))
        assertEquals(0,HeadphoneGainRP322.normalize(100))
        assertEquals(3,HeadphoneGainRP322.normalize(3))
        assertEquals(6,HeadphoneGainRP322.normalize(6))
    }
}
