package com.oryn.terminal.ui

import com.oryn.terminal.ui.KlyroFavoriteColors.Favorite

/** The displayed palette and personal library are two independently resettable lists. */
internal data class KlyroAccentPalette(
    val visible: List<Swatch>,
    val favorites: List<Favorite>
) {
    data class Swatch(val id: String, val hex: String, val label: String) {
        companion object {
            fun personal(favorite: Favorite) = Swatch("custom:${favorite.hex}", favorite.hex, favorite.label)
        }
    }

    fun save(hex: String, name: String): KlyroAccentPalette {
        val updated = KlyroFavoriteColors.save(favorites, hex, name)
        val form = KlyroFavoriteColors.normalizeHex(hex)
        val favorite = updated.firstOrNull { it.hex == form } ?: return this
        return copy(favorites = updated).show(favorite)
    }

    fun show(favorite: Favorite): KlyroAccentPalette {
        val swatch = Swatch.personal(favorite)
        return copy(visible = if (visible.any { it.id == swatch.id }) {
            visible.map { if (it.id == swatch.id) swatch else it }
        } else visible + swatch)
    }

    fun remove(id: String): KlyroAccentPalette =
        if (visible.size == 1) this else copy(visible = visible.filterNot { it.id == id })

    fun removeFavorite(hex: String): KlyroAccentPalette =
        remove("custom:$hex").copy(favorites = favorites.filterNot { it.hex == hex })

    fun canEditColor(id: String, hex: String): Boolean {
        val candidate = "custom:$hex"
        return id == candidate || (
            visible.none { it.id == candidate } && favorites.none { it.hex == hex } &&
                (favorites.size < KlyroFavoriteColors.MAX_FAVORITES ||
                    favorites.any { KlyroFavoriteColors.selectableAccentId(it) == id })
        )
    }

    fun editVisible(id: String, hex: String, name: String?): KlyroAccentPalette {
        val before = visible.firstOrNull { it.id == id } ?: return this
        val normalized = KlyroFavoriteColors.normalizeHex(hex) ?: return this
        if (before.hex != normalized && !canEditColor(id, normalized)) return this
        val favorite = favorites.firstOrNull { KlyroFavoriteColors.selectableAccentId(it) == id }
        val value = if (normalized == before.hex && name == null) return this
            else editedFavorite(normalized, name, before.label, favorite?.automatic == true)
        val after = if (before.hex == normalized && !id.startsWith("custom:"))
            before.copy(label = value.label) else Swatch.personal(value)
        val updatedFavorites = when {
            favorite != null -> replaceFavorite(favorite.hex, value)
            before.hex != normalized -> listOf(value) + favorites
            else -> favorites
        }
        return copy(
            visible = visible.map { if (it.id == id) after else it },
            favorites = updatedFavorites
        )
    }

    fun editFavorite(oldHex: String, hex: String, name: String?): KlyroAccentPalette {
        val old = favorites.firstOrNull { it.hex == oldHex } ?: return this
        val normalized = KlyroFavoriteColors.normalizeHex(hex) ?: return this
        val id = "custom:$oldHex"
        if (!canEditColor(id, normalized) || (normalized == old.hex && name == null)) return this
        val value = editedFavorite(normalized, name, old.label, old.automatic)
        val after = Swatch.personal(value)
        val updated = replaceFavorite(oldHex, value)
        return if (visible.any { it.id == id }) {
            copy(favorites = updated, visible = visible.map { if (it.id == id) after else it })
        } else copy(favorites = updated, visible = visible.map {
            if (it.id == after.id) after else it
        })
    }

    private fun replaceFavorite(oldHex: String, value: Favorite) =
        favorites.map { if (it.hex == oldHex) value else it }

    private fun editedFavorite(hex: String, name: String?, currentLabel: String, automatic: Boolean) =
        when {
            name != null && name.isBlank() -> KlyroFavoriteColors.automatic(hex)
            name != null -> Favorite(hex, KlyroFavoriteColors.normalizeLabel(name))
            automatic -> KlyroFavoriteColors.automatic(hex)
            else -> Favorite(hex, currentLabel)
        }

    fun resetVisible(defaults: List<Swatch>) = copy(visible = defaults)
    fun resetAll(defaults: List<Swatch>) = KlyroAccentPalette(defaults, emptyList())

    fun resolvedAccent(activeId: String): String =
        activeId.takeIf { candidate -> visible.any { it.id == candidate } } ?: visible.first().id

    companion object {
        // Keep the record shape bounded even if external preferences contain arbitrary data.
        fun decode(defaults: List<Swatch>, rawVisible: String?, rawFavorites: String?): KlyroAccentPalette {
            val favorites = KlyroFavoriteColors.decode(rawFavorites)
            val known = defaults.associateBy { it.id }
            val visible = rawVisible?.lineSequence()?.take(64)?.mapNotNull { line ->
                val pieces = line.split('|', limit = 2)
                val id = pieces[0]
                val hex = known[id]?.hex ?: id.takeIf { it.startsWith("custom:") }
                    ?.removePrefix("custom:")?.let(KlyroFavoriteColors::normalizeHex)
                    ?: return@mapNotNull null
                val label = pieces.getOrNull(1)?.takeIf { it.isNotBlank() }
                    ?.let(KlyroFavoriteColors::normalizeLabel)
                    ?: known[id]?.label ?: KlyroFavoriteColors.automatic(hex).label
                Swatch(known[id]?.id ?: "custom:$hex", hex, label)
            }?.distinctBy { it.id }?.toList()
            return KlyroAccentPalette(
                visible = if (rawVisible == null) defaults + favorites.map(Swatch::personal)
                    else visible.orEmpty().ifEmpty { defaults },
                favorites = favorites
            )
        }

        fun encodeVisible(swatches: List<Swatch>) =
            swatches.joinToString("\n") { "${it.id}|${KlyroFavoriteColors.normalizeLabel(it.label)}" }
    }
}

internal fun editedPaletteHex(input: String, currentArgb: String): String? {
    val digits = input.trim().removePrefix("#")
    return KlyroFavoriteColors.normalizeHex(when (digits.length) {
        6 -> currentArgb.take(3) + digits
        8 -> "#$digits"
        else -> return null
    })
}
