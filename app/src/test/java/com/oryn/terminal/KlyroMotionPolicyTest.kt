package com.oryn.terminal

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KlyroMotionPolicyTest {
    @Test fun motionRequiresEverySystemAnimationScaleToBeEnabled() {
        assertTrue(klyroSystemMotionEnabled(1f, 1f, 1f))
        assertTrue(klyroSystemMotionEnabled(0.5f, 1f, 2f))
        assertFalse(klyroSystemMotionEnabled(0f, 1f, 1f))
        assertFalse(klyroSystemMotionEnabled(1f, 0f, 1f))
        assertFalse(klyroSystemMotionEnabled(1f, 1f, 0f))
        assertFalse(klyroSystemMotionEnabled(Float.NaN, 1f, 1f))
    }
}
