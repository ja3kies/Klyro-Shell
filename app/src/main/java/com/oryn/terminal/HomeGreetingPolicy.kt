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
