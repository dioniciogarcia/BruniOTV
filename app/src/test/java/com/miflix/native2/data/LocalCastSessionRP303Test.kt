package com.miflix.native2.data
import org.junit.Assert.*
import org.junit.Test
class LocalCastSessionRP303Test {
    @Test fun nativeReceiverRenewsWithinIdleWindowAndIsBoundToAddress() {
        var now=0L
        val access=LocalCastAccess("123456"){now}
        val token=access.connectNative("123456","","192.168.1.10")
        assertNotNull(token)
        assertFalse(access.authenticated(token,"","192.168.1.11"))
        now=1_700_000L
        assertTrue(access.authenticated(token,"","192.168.1.10"))
        now=3_400_000L
        assertTrue(access.authenticated(token,"","192.168.1.10"))
        now=5_200_001L
        assertFalse(access.authenticated(token,"","192.168.1.10"))
    }
    @org.junit.Test fun discoverabilityDoesNotGrantAccess() {
        val now=100000L
        val access=LocalCastAccess("123456",{now},false)
        org.junit.Assert.assertNull(access.connectNative("123456","","192.168.1.8"))
        org.junit.Assert.assertFalse(access.validLink(access.linkTicket))
        access.openPairing("654321")
        val token=checkNotNull(access.connectNative("654321","","192.168.1.8"))
        access.closePairing()
        org.junit.Assert.assertNull(access.connectNative("654321","","192.168.1.8"))
        org.junit.Assert.assertTrue(access.authenticated(token,"","192.168.1.8"))
        access.openPairing("111111")
        org.junit.Assert.assertNull(access.connectNative("654321","","192.168.1.8"))
        org.junit.Assert.assertTrue(access.authenticated(token,"","192.168.1.8"))
    }
    @org.junit.Test fun udpRepliesCarryOnlyTheChallenge() {
        val nonce="0123456789abcdef0123456789abcdef"
        val reply=checkNotNull(LocalCastDiscoveryRP323.reply(LocalCastDiscoveryRP323.query(nonce)))
        org.junit.Assert.assertTrue(LocalCastDiscoveryRP323.matches(reply,nonce))
        org.junit.Assert.assertFalse(LocalCastDiscoveryRP323.matches(reply,"a".repeat(32)))
        org.junit.Assert.assertNull(LocalCastDiscoveryRP323.reply("play movie"))
    }
}
