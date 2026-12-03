package com.oryn.terminal.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** A single observable palette instance is shared by the sheet and its Custom dialog. */
internal class KlyroAccentPalettePreferences(context: Context) {
    private val prefs = context.getSharedPreferences("klyro_ui_theme", Context.MODE_PRIVATE)
    val defaults = (KlyroColors.primary + KlyroColors.extended).map {
        KlyroAccentPalette.Swatch(it.id, "#FF" + it.sourceHex.removePrefix("#"), it.label)
    }
    var state by mutableStateOf(KlyroAccentPalette.decode(
        defaults, prefs.getString("visible_accents", null), prefs.getString("custom_favorites", null)
    ))
        private set

    fun update(next: KlyroAccentPalette, activeId: String? = null) {
        if (next == state && activeId == null) return
        prefs.edit()
            .putString("visible_accents", KlyroAccentPalette.encodeVisible(next.visible))
            .putString("custom_favorites", KlyroFavoriteColors.encode(next.favorites))
            .also { editor -> activeId?.let { editor.putString("accent_id", it) } }
            .apply()
        state = next
    }
}
