package com.oryn.terminal.ui

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/**
 * One place for Klyro's touch cues so the terminal keyboard, pinned shortcuts
 * and page switches feel like the same device.
 *
 * Taps and toggles use the platform's light text-handle tick rather than a
 * heavier keyboard click. Long-press keeps the standard `LongPress` cue because
 * it marks a different gesture, not a louder version of the same one. Compose's
 * Android implementation maps only these two types today, so the helper stays
 * inside that supported set instead of silently doing nothing. The platform
 * still applies the user's system "touch feedback" setting; Klyro never forces
 * haptics on.
 */
internal enum class KlyroHapticCue {
    TAP,
    TOGGLE,
    LONG_PRESS
}

internal object KlyroHaptics {
    fun typeFor(cue: KlyroHapticCue): HapticFeedbackType = when (cue) {
        KlyroHapticCue.TAP,
        KlyroHapticCue.TOGGLE -> HapticFeedbackType.TextHandleMove
        KlyroHapticCue.LONG_PRESS -> HapticFeedbackType.LongPress
    }

    fun perform(haptic: HapticFeedback, cue: KlyroHapticCue) {
        haptic.performHapticFeedback(typeFor(cue))
    }
}
