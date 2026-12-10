package com.oryn.terminal

internal enum class HomeGreeting { WELCOME, RETURN }

internal object HomeGreetingPolicy {
    const val ABSENCE_MS = 6 * 60 * 60 * 1000L
    const val DISPLAY_MS = 7000L

    fun onForeground(lastUse: Long, now: Long, welcomed: Boolean): HomeGreeting? = when {
        !welcomed -> HomeGreeting.WELCOME
        lastUse > 0 && now >= lastUse && now - lastUse >= ABSENCE_MS -> HomeGreeting.RETURN
        else -> null
    }
}

/** One burst, measured on the monotonic event clock; isolated from normal greeting timing. */
internal class HomeMascotTapBurst {
    companion object {
        const val TAPS_REQUIRED = 4
        const val WINDOW_MS = 1_000L
    }

    private val taps = ArrayDeque<Long>()

    fun record(timeMillis: Long): Boolean {
        while (taps.isNotEmpty() && timeMillis - taps.first() > WINDOW_MS) taps.removeFirst()
        taps.addLast(timeMillis)
        if (taps.size < TAPS_REQUIRED) return false
        taps.clear()
        return true
    }
}
