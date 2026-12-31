package com.miflix.native2.data

import org.junit.Assert.*
import org.junit.Test

class NotificationTimingRP325Test {
    private val start=10000000L
    @Test fun sportsReminderIsFifteenMinutesBeforeStart() {
        val at=NotificationTimingRP325.at(start,false)
        assertEquals(start-900000L,at)
        assertFalse(NotificationTimingRP325.due(start,at-1,true,false,false,false))
        assertTrue(NotificationTimingRP325.due(start,at,true,false,false,false))
    }
    @Test fun delayedAndroidJobsCanRecoverButNotSpamOldEvents() {
        assertTrue(NotificationTimingRP325.due(start,start+1800000L,true,false,false,false))
        assertFalse(NotificationTimingRP325.due(start,start+3600000L,true,false,false,false))
        assertFalse(NotificationTimingRP325.due(start,start,true,false,true,false))
        assertFalse(NotificationTimingRP325.due(start,start,true,true,false,false))
        assertFalse(NotificationTimingRP325.due(start,start,false,false,false,false))
    }
    @Test fun personalEventsRetainStartTime() {
        assertEquals(start,NotificationTimingRP325.at(start,true))
        assertFalse(NotificationTimingRP325.due(start,start-1,true,false,false,true))
    }
}
