package com.oryn.terminal

import org.junit.Assert.*
import org.junit.Test

class HomeGreetingPolicyTest {
    @Test fun firstVisitAndReturnThreshold() {
        val last = 1000L
        val threshold = last + 6 * 60 * 60 * 1000L
        assertEquals(HomeGreeting.WELCOME, HomeGreetingPolicy.onForeground(0, last, false))
        assertNull(HomeGreetingPolicy.onForeground(last, threshold - 1, true))
        assertEquals(HomeGreeting.RETURN, HomeGreetingPolicy.onForeground(last, threshold, true))
        assertNull(HomeGreetingPolicy.onForeground(last, last - 1, true))
        assertEquals(7000L, HomeGreetingPolicy.DISPLAY_MS)
    }

    @Test fun ordinaryTapsNeverAccumulateAcrossTheBurstWindow() {
        val burst = HomeMascotTapBurst()
        for (tap in 0L..12L) assertFalse(burst.record(tap * 1_001L))
    }

    @Test fun rollingWindowUsesOnlyRecentTapsAndResetsAfterTheEscape() {
        val burst = HomeMascotTapBurst()
        for (time in listOf(0L, 300L, 500L)) assertFalse(burst.record(time))
        assertTrue(burst.record(1_000L))
        for (time in listOf(1_100L, 1_500L, 1_700L)) assertFalse(burst.record(time))
        assertTrue(burst.record(1_900L))
        assertFalse(burst.record(2_000L))
    }

    @Test fun oneMillisecondPastTheWindowDoesNotTrigger() {
        val burst = HomeMascotTapBurst()
        for (time in listOf(0L, 400L, 650L, 1_001L)) assertFalse(burst.record(time))
        assertTrue(burst.record(1_100L))
    }
}
