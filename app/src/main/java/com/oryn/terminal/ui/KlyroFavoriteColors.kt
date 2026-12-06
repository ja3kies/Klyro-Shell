package com.oryn.terminal.ui

import com.oryn.terminal.core.KlyroTextLimit

/**
 * Bounded, user-owned custom accent favourites.
 *
 * No JSON dependency is needed: one sanitized entry per line, and only
 * literal eight-digit ARGB values are accepted when decoding preferences.
 */
internal object KlyroFavoriteColors {
    data class Favorite(
        val hex: String,
        val label: String,
        val automatic: Boolean = false,
        // Legacy records did not distinguish an explicit name from an automatic label.
        // Preserve the original value alongside the migrated presentation.
        val legacyApproximationLabel: String? = null
    )
    private val hexPattern = Regex("^#[0-9A-F]{8}$")
    private val invalidNameChars = Regex("[\\r\\n|\\p{Cntrl}]")
    const val MAX_FAVORITES = 32

    fun normalizeHex(input: String): String? =
        input.uppercase().takeIf { hexPattern.matches(it) }

    fun normalizeLabel(input: String): String =
        KlyroTextLimit.takeCodePoints(input.trim().replace(invalidNameChars, " "), 22)
            .ifBlank { "Custom" }

    fun decode(raw: String?): List<Favorite> = raw.orEmpty().lineSequence()
        .take(40)
        .mapNotNull { line ->
            val items = line.split("|", limit = 3)
            val hex = normalizeHex(items[0]) ?: return@mapNotNull null
            val stored = items.getOrElse(1) { "Custom" }
            val argb = hex.drop(1).toLong(16).toInt()
            when {
                stored == "v2:auto" && items.size == 3 -> automatic(hex).copy(
                    legacyApproximationLabel = items[2].takeIf { it.isNotBlank() }?.let(::normalizeLabel)
                )
                stored == "v2:label" && items.size == 3 -> Favorite(hex, normalizeLabel(items[2]))
                KlyroColorNames.isLegacyApproximation(argb, stored) ->
                    automatic(hex).copy(legacyApproximationLabel = normalizeLabel(stored))
                else -> Favorite(hex, normalizeLabel(stored))
            }
        }
        .distinctBy { it.hex }
        .take(MAX_FAVORITES)
        .toList()

    fun encode(favorites: List<Favorite>): String =
        favorites.take(MAX_FAVORITES).mapNotNull { favorite ->
            val hex = normalizeHex(favorite.hex) ?: return@mapNotNull null
            if (favorite.automatic) {
                "$hex|v2:auto|${favorite.legacyApproximationLabel?.let(::normalizeLabel).orEmpty()}"
            } else "$hex|v2:label|${normalizeLabel(favorite.label)}"
        }.joinToString("\n")

    /** Restore the exact saved ARGB (including opacity) through the existing theme setter. */
    fun selectableAccentId(favorite: Favorite): String? =
        normalizeHex(favorite.hex)?.let { "custom:$it" }

    /** Do not silently delete a saved color when the library is full. */
    fun canSaveWithoutEviction(favorites: List<Favorite>, hex: String): Boolean {
        val value = normalizeHex(hex) ?: return false
        return favorites.size < MAX_FAVORITES || favorites.any { it.hex == value }
    }

    fun automatic(hex: String): Favorite =
        Favorite(hex, KlyroColorNames.label(hex.drop(1).toLong(16).toInt()), automatic = true)

    fun save(favorites: List<Favorite>, hex: String, name: String): List<Favorite> {
        val value = normalizeHex(hex) ?: return favorites
        if (!canSaveWithoutEviction(favorites, value)) return favorites
        val updated = if (name.isBlank()) {
            favorites.firstOrNull { it.hex == value } ?: automatic(value)
        } else Favorite(value, normalizeLabel(name))
        return (listOf(updated) + favorites.filterNot { it.hex == value })
            .take(MAX_FAVORITES)
    }
}
