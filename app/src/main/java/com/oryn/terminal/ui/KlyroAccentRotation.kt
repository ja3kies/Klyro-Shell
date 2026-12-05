package com.oryn.terminal.ui

import kotlin.random.Random

internal enum class AccentRotationCadence(val intervalMs: Long?) {
    OFF(null),
    HOURLY(60L * 60L * 1_000L),
    THREE_DAYS(3L * 24L * 60L * 60L * 1_000L),
    REOPEN(null);

    companion object {
        fun fromStorage(value: String?) = entries.firstOrNull { it.name == value } ?: OFF
    }
}

internal data class KlyroAccentRotation(
    val cadence: AccentRotationCadence = AccentRotationCadence.OFF,
    val remaining: List<String> = emptyList(),
    val nextAt: Long = 0L
) {
    data class Transition(val rotation: KlyroAccentRotation, val accent: String? = null)

    fun setCadence(value: AccentRotationCadence, now: Long) =
        if (value == cadence) this else KlyroAccentRotation(value, nextAt = value.intervalMs?.let { now + it } ?: 0L)

    /**
     * Catch up once after sleep, retaining the original deadline phase. A
     * session that was not visible gets no intermediate color flashes.
     */
    fun advance(
        saved: List<String>,
        active: String,
        now: Long,
        foregroundOpen: Boolean,
        random: Random = Random.Default
    ): Transition {
        if (cadence == AccentRotationCadence.OFF) return Transition(this)
        val eligible = saved.distinct()
        val validRemaining = remaining.filter { it in eligible }.distinct()
        val pruned = copy(remaining = validRemaining)
        val period = cadence.intervalMs
        if (period != null && (nextAt <= 0L || nextAt > now + period)) {
            // Recover invalid persisted deadlines and backward clock changes.
            return Transition(pruned.copy(nextAt = now + period))
        }
        if (eligible.size < 2) return Transition(pruned)
        if (period == null && !foregroundOpen || period != null && now < nextAt) return Transition(pruned)

        val bag = validRemaining.ifEmpty { eligible.shuffled(random) }
        val pick = bag.firstOrNull { it != active }
        val deadline = period?.let { now + (it - (now - nextAt) % it) } ?: 0L
        if (pick == null) {
            // A manual or recovery write can consume the last candidate.
            // Treat it as already used instead of holding the same color.
            return pruned.copy(remaining = emptyList()).advance(
                eligible, active, now, foregroundOpen, random
            )
        }
        return Transition(pruned.copy(remaining = bag - pick, nextAt = deadline), pick)
    }
}
