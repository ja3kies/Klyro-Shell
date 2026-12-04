package com.oryn.terminal.ui

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class KlyroAccentRotationTest {
    private val saved = listOf("custom:#FFFFBCD9", "custom:#FF123456", "custom:#FF654321")
    private val hour = 3_600_000L
    private val start = 10 * hour
    private val rng = Random(42)

    @Test fun noRotationBeforeDeadlineAndEfficientCatchupKeepsPhase() {
        val configured = KlyroAccentRotation().setCadence(AccentRotationCadence.HOURLY, start)
        val before = configured.advance(saved, "lime", start + hour - 1, true, rng)
        assertNull(before.accent)
        assertEquals(start + hour, before.rotation.nextAt)
        val overdue = configured.advance(saved, "lime", start + 10_000 * hour + 19, true, rng)
        assertTrue(overdue.accent in saved)
        assertEquals(start + 10_001 * hour, overdue.rotation.nextAt)
        assertEquals(2, overdue.rotation.remaining.size)
    }

    @Test fun threeDaysDoesNotRotateOnOpenBeforeTheDeadline() {
        val configured = KlyroAccentRotation().setCadence(AccentRotationCadence.THREE_DAYS, start)
        val before = configured.advance(saved, saved.first(), start + 71 * hour, true, rng)
        assertNull(before.accent)
        val due = configured.advance(saved, saved.first(), start + 72 * hour, false, rng)
        assertTrue(due.accent in saved)
        assertNotEquals(saved.first(), due.accent)
        assertEquals(start + 144 * hour, due.rotation.nextAt)
    }

    @Test fun reopenOnlyConsumesOneColorOnAForegroundEvent() {
        val configured = KlyroAccentRotation().setCadence(AccentRotationCadence.REOPEN, start)
        val due = configured.advance(saved, "lime", start, true, rng)
        assertTrue(due.accent in saved)
        val internal = due.rotation.advance(saved, due.accent!!, start + hour, false, rng)
        assertNull(internal.accent)
        assertEquals(due.rotation, internal.rotation)
    }

    @Test fun completeCyclesDoNotRepeatAndTwoColorsAlternateAfterRecreation() {
        for (pool in listOf(saved.take(2), saved)) {
            var rotation = KlyroAccentRotation(AccentRotationCadence.REOPEN)
            var current = "lime"
            var chosen = mutableSetOf<String>()
            repeat(pool.size * 5) { step ->
                if (step % pool.size == 0) chosen = mutableSetOf()
                val event = rotation.advance(pool, current, start + step, true, rng)
                val accent = requireNotNull(event.accent)
                assertNotEquals(current, accent)
                assertTrue(chosen.add(accent))
                rotation = event.rotation.copy() // restored preference state and bag
                current = accent
            }
        }
    }

    @Test fun deletionPrunesTheBagAndTemporaryShortagePreservesSchedule() {
        val state = KlyroAccentRotation(AccentRotationCadence.REOPEN, saved)
        val reduced = state.advance(saved.drop(1), saved[1], start, true, rng)
        assertEquals(saved[2], reduced.accent)
        assertFalse(saved[0] in reduced.rotation.remaining)
        val waiting = reduced.rotation.advance(saved.takeLast(1), saved[2], start, true, rng)
        assertNull(waiting.accent)
        assertEquals(AccentRotationCadence.REOPEN, waiting.rotation.cadence)
        val recovered = waiting.rotation.advance(saved.drop(1), saved[2], start, true, rng)
        assertEquals(saved[1], recovered.accent)
    }

    @Test fun offAndBackwardClockDoNotTriggerAnUnexpectedChoice() {
        val configured = KlyroAccentRotation().setCadence(AccentRotationCadence.HOURLY, start)
        val rolledBack = configured.advance(saved, "lime", start - hour, true, rng)
        assertEquals(start, rolledBack.rotation.nextAt)
        assertNull(rolledBack.accent)
        val off = configured.setCadence(AccentRotationCadence.OFF, start)
        assertNull(off.advance(saved, "lime", start + hour, true, rng).accent)
    }
}
