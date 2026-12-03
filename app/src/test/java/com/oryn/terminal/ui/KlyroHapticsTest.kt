package com.oryn.terminal.ui

import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import org.junit.Assert.assertEquals
import org.junit.Test

class KlyroHapticsTest {
    @Test
    fun tapsAndTogglesUseTheSoftTick() {
        assertEquals(HapticFeedbackType.TextHandleMove, KlyroHaptics.typeFor(KlyroHapticCue.TAP))
        assertEquals(HapticFeedbackType.TextHandleMove, KlyroHaptics.typeFor(KlyroHapticCue.TOGGLE))
    }

    @Test
    fun longPressKeepsItsOwnDistinctCue() {
        assertEquals(HapticFeedbackType.LongPress, KlyroHaptics.typeFor(KlyroHapticCue.LONG_PRESS))
    }
}
