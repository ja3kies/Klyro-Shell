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
}
