package com.oryn.terminal.ui

import com.oryn.terminal.ui.KlyroFavoriteColors.Favorite

/** The displayed palette and personal library are two independently resettable lists. */
internal data class KlyroAccentPalette(
    val visible: List<Swatch>,
    val favorites: List<Favorite>,
    val archived: List<Swatch> = emptyList(),
    val recent: List<String> = emptyList()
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

    val hidden: List<Swatch>
        get() = (archived + favorites.map(Swatch::personal)).distinctBy(Swatch::id)
            .filterNot { item -> visible.any { it.id == item.id } }

    fun use(id: String): KlyroAccentPalette =
        if (visible.none { it.id == id } || recent.firstOrNull() == id) this
        else copy(recent = listOf(id) + recent.filterNot { it == id })

    fun show(favorite: Favorite): KlyroAccentPalette = show(Swatch.personal(favorite))

    fun show(swatch: Swatch): KlyroAccentPalette {
        val remainingArchive = archived.filterNot { it.id == swatch.id }
        if (visible.any { it.id == swatch.id }) {
            return copy(visible = visible.map { if (it.id == swatch.id) swatch else it },
                archived = remainingArchive)
        }
        if (visible.size < MAX_VISIBLE) return copy(visible = visible + swatch, archived = remainingArchive)

        // `recent` starts with the latest real application, not the most recently saved.
        // Never-used colors are oldest; ties favor the first slot in the displayed order.
        val displaced = visible.maxBy { recent.indexOf(it.id).let { index ->
            if (index < 0) Int.MAX_VALUE else index
        } }
        return copy(
            visible = visible.map { if (it.id == displaced.id) swatch else it },
            archived = archive(remainingArchive, listOf(displaced)),
            recent = recent.filterNot { it == displaced.id }
        )
    }

    fun replaceVisibleWithSaved(slotId: String, savedId: String): KlyroAccentPalette {
        val displaced = visible.firstOrNull { it.id == slotId } ?: return this
        val replacement = hidden.firstOrNull { it.id == savedId } ?: return this
        return copy(
            visible = visible.map { if (it.id == slotId) replacement else it },
            archived = archive(archived.filterNot { it.id == savedId }, listOf(displaced)),
            recent = recent.filterNot { it == slotId }
        )
    }

    private fun archive(existing: List<Swatch>, displaced: List<Swatch>): List<Swatch> =
        (existing + displaced.filterNot { item -> favorites.any { "custom:${it.hex}" == item.id } })
            .distinctBy(Swatch::id)

    fun remove(id: String): KlyroAccentPalette =
        if (visible.size == 1) this else copy(visible = visible.filterNot { it.id == id },
            recent = recent.filterNot { it == id })

    fun removeFavorite(hex: String): KlyroAccentPalette =
        remove("custom:$hex").copy(favorites = favorites.filterNot { it.hex == hex },
            archived = archived.filterNot { it.id == "custom:$hex" })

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
            favorites = updatedFavorites,
            recent = recent.map { if (it == id) after.id else it }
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
            copy(favorites = updated, visible = visible.map { if (it.id == id) after else it },
                recent = recent.map { if (it == id) after.id else it })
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

    fun resetVisible(defaults: List<Swatch>) = copy(
        visible = defaults,
        archived = archive(archived, visible.filterNot { item -> defaults.any { it.id == item.id } })
            .filterNot { item -> defaults.any { it.id == item.id } },
        recent = recent.filter { id -> defaults.any { it.id == id } }
    )
    fun resetAll(defaults: List<Swatch>, otherBuiltIns: List<Swatch> = emptyList()) =
        KlyroAccentPalette(defaults, emptyList(), archived = otherBuiltIns)

    fun resolvedAccent(activeId: String): String =
        activeId.takeIf { candidate -> visible.any { it.id == candidate } } ?: visible.first().id

    companion object {
        const val MAX_VISIBLE = 5
        val DEFAULT_IDS = listOf("lime", "cyan", "coral", "citron", "berry")

        fun decode(
            defaults: List<Swatch>,
            rawVisible: String?,
            rawFavorites: String?,
            rawArchive: String? = null,
            rawRecent: String? = null,
            activeId: String? = null,
            knownSwatches: List<Swatch> = defaults
        ): KlyroAccentPalette {
            val favorites = KlyroFavoriteColors.decode(rawFavorites)
            val known = knownSwatches.associateBy { it.id }
            val decoded = decodeSwatches(rawVisible, known)
            val candidates = if (decoded.isNotEmpty()) decoded else {
                // The rail has five positions, but original off-rail colors remain
                // accessible on a fresh install and on the first legacy migration.
                (if (rawVisible == null) knownSwatches else defaults) + favorites.map(Swatch::personal)
            }
            val oldRecent = rawRecent.orEmpty().split(',').take(64).distinct()
            val defaultPriority = listOf("citron", "berry") + defaults.map(Swatch::id)
            val idsToKeep = (oldRecent + listOfNotNull(activeId) + defaultPriority + candidates.map(Swatch::id))
                .distinct().filter { id -> candidates.any { it.id == id } }.take(MAX_VISIBLE)
            val visible = if (candidates.size <= MAX_VISIBLE) candidates
                else candidates.filter { it.id in idsToKeep }
            val recent = ((if (rawRecent == null) listOfNotNull(activeId) else oldRecent))
                .filter { id -> visible.any { it.id == id } }
            val favoriteIds = favorites.mapNotNull(KlyroFavoriteColors::selectableAccentId)
            val displaced = candidates.filterNot { it in visible || it.id in favoriteIds }
            val archive = (decodeSwatches(rawArchive, known) + displaced)
                .distinctBy(Swatch::id)
                .filterNot { row -> visible.any { it.id == row.id } || row.id in favoriteIds }
            return KlyroAccentPalette(visible, favorites, archive, recent)
        }

        private fun decodeSwatches(raw: String?, known: Map<String, Swatch>): List<Swatch> =
            raw.orEmpty().lineSequence().take(64).mapNotNull { line ->
                val pieces = line.split('|', limit = 2)
                val id = pieces[0]
                val hex = known[id]?.hex ?: id.takeIf { it.startsWith("custom:") }
                    ?.removePrefix("custom:")?.let(KlyroFavoriteColors::normalizeHex)
                    ?: return@mapNotNull null
                val storedLabel = pieces.getOrNull(1)?.takeIf { it.isNotBlank() }
                    ?.let(KlyroFavoriteColors::normalizeLabel)
                // Only the old built-in name migrates; edited names and user hex values stay intact.
                val label = if (id == "lime" && storedLabel == "Lime" && known[id] != null) {
                    known.getValue(id).label
                } else storedLabel ?: known[id]?.label ?: KlyroFavoriteColors.automatic(hex).label
                Swatch(known[id]?.id ?: "custom:$hex", hex, label)
            }.distinctBy { it.id }.toList()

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
