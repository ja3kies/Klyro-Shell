package com.oryn.terminal.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KlyroHomeLayoutPolicyTest {
    @Test fun coverUsesExtraHeightWithoutTakingOverShortOrVeryTallWindows() {
        assertEquals(112f, KlyroHomeLayoutPolicy.coverHeightDp(400), .01f)
        assertEquals(166f, KlyroHomeLayoutPolicy.coverHeightDp(640), .01f)
        assertTrue(KlyroHomeLayoutPolicy.coverHeightDp(820) > 280f)
        assertEquals(296f, KlyroHomeLayoutPolicy.coverHeightDp(840), .01f)
        assertEquals(454.4f, KlyroHomeLayoutPolicy.coverHeightDp(1200), .01f)
    }

    @Test fun destinationsUseAvailableHeightButNeverSqueezeLargeLabels() {
        assertFalse(KlyroHomeLayoutPolicy.stackDestinations(350f, 680, 1f))
        assertTrue(KlyroHomeLayoutPolicy.stackDestinations(350f, 800, 1f))
        assertTrue(KlyroHomeLayoutPolicy.stackDestinations(280f, 680, 1f))
        assertTrue(KlyroHomeLayoutPolicy.stackDestinations(350f, 680, 1.4f))
    }
}
