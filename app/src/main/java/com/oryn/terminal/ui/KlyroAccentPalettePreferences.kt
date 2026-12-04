package com.oryn.terminal.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** A single observable palette instance is shared by the sheet and its Custom dialog. */
internal class KlyroAccentPalettePreferences(context: Context) {
    private val prefs = context.getSharedPreferences("klyro_ui_theme", Context.MODE_PRIVATE)
    val defaults = defaultSwatches
    fun fullReset() = state.resetAll(defaults, allSwatches.filterNot { it.id in KlyroAccentPalette.DEFAULT_IDS })
    private var displayed by mutableStateOf(read(prefs))
    // Rotation runs on the main thread and only changes recency, not the shown swatches.
    val state: KlyroAccentPalette get() = displayed.copy(recent = readRecent(prefs, displayed.recent))

    init {
        // Persist the once-only migration before any usage and without changing the app accent.
        if (!prefs.contains(RECENT)) prefs.edit().writePalette(displayed).apply()
    }

    fun update(next: KlyroAccentPalette, activeId: String? = null) {
        if (next == state && activeId == null) return
        prefs.edit().writePalette(next)
            .also { editor -> activeId?.let { editor.putString("accent_id", it) } }
            .apply()
        displayed = next
    }

    companion object {
        private const val VISIBLE = "visible_accents"
        private const val ARCHIVE = "archived_accents"
        private const val RECENT = "recent_visible_accents"
        private const val FAVORITES = "custom_favorites"

        private val allSwatches = (KlyroColors.primary + KlyroColors.extended).map {
            KlyroAccentPalette.Swatch(it.id, "#FF" + it.sourceHex.removePrefix("#"), it.label)
        }
        private val defaultSwatches = KlyroAccentPalette.DEFAULT_IDS.map { id -> allSwatches.first { it.id == id } }

        private fun read(prefs: SharedPreferences) = KlyroAccentPalette.decode(
            defaultSwatches, prefs.getString(VISIBLE, null), prefs.getString(FAVORITES, null),
            prefs.getString(ARCHIVE, null), prefs.getString(RECENT, null),
            KlyroColors.normalizedAccent(prefs.getString("accent_id", null)), allSwatches
        )

        private fun readRecent(prefs: SharedPreferences, fallback: List<String>) =
            prefs.getString(RECENT, null)?.split(',')?.filter { it.isNotBlank() } ?: fallback

        private fun SharedPreferences.Editor.writePalette(palette: KlyroAccentPalette) =
            putString(VISIBLE, KlyroAccentPalette.encodeVisible(palette.visible))
                .putString(ARCHIVE, KlyroAccentPalette.encodeVisible(palette.archived))
                .putString(RECENT, palette.recent.joinToString(","))
                .putString(FAVORITES, KlyroFavoriteColors.encode(palette.favorites))

        /** Count automatic usage of a displayed swatch only; never change rail membership. */
        fun trackAutomaticUse(prefs: SharedPreferences, editor: SharedPreferences.Editor, id: String) {
            val palette = read(prefs)
            val next = palette.use(id)
            if (!prefs.contains(RECENT)) editor.writePalette(next)
            else if (next != palette) editor.putString(RECENT, next.recent.joinToString(","))
        }
    }
}
