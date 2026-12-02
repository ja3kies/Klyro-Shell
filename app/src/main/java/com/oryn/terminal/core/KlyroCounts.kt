package com.oryn.terminal.core

/**
 * Small, shared count labels so user-facing copy does not say "1 commands" or
 * "1 files". Callers pass the noun; the helper owns the singular/plural switch.
 */
internal object KlyroCounts {
    fun of(count: Int, singular: String, plural: String = singular + "s"): String =
        "$count " + if (count == 1) singular else plural

    fun remainingCharacters(count: Int): String =
        of(count, "character") + " remaining"
}
