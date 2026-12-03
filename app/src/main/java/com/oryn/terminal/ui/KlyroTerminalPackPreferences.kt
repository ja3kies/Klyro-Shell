package com.oryn.terminal.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.oryn.terminal.plugins.KlyroTerminalPackState
import com.oryn.terminal.plugins.KlyroTerminalPacks
import com.oryn.terminal.plugins.TerminalPackKind
import java.io.IOException

internal class KlyroTerminalPackPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("klyro_terminal_packs", Context.MODE_PRIVATE)

    fun read(): KlyroTerminalPackState {
        val installed = prefs.getString("installed", "").orEmpty().split(',')
            .filter { KlyroTerminalPacks.kind(it) != null }.toSet()
        fun valid(value: String?, kind: TerminalPackKind) = value != null && value in installed &&
            KlyroTerminalPacks.kind(value) == kind
        fun history(key: String, kind: TerminalPackKind) = prefs.getString(key, "").orEmpty().split(',')
            .filter { it == KlyroTerminalPackState.DEFAULT || valid(it, kind) }.take(KlyroTerminalPackState.HISTORY_LIMIT)
        return KlyroTerminalPackState(
            installed = installed,
            theme = prefs.getString("theme", null)?.takeIf { valid(it, TerminalPackKind.THEME) },
            keys = prefs.getString("keys", null)?.takeIf { valid(it, TerminalPackKind.KEYS) },
            themeHistory = history("theme_history", TerminalPackKind.THEME),
            keysHistory = history("keys_history", TerminalPackKind.KEYS)
        )
    }

    fun update(transform: (KlyroTerminalPackState) -> KlyroTerminalPackState) = synchronized(lock) {
        val current = read()
        val next = transform(current)
        if (next == current) return@synchronized
        if (!prefs.edit().putString("installed", next.installed.joinToString(","))
                .putString("theme", next.theme).putString("keys", next.keys)
                .putString("theme_history", next.themeHistory.joinToString(","))
                .putString("keys_history", next.keysHistory.joinToString(",")).commit()) {
            throw IOException("The terminal pack preferences could not be saved.")
        }
    }

    fun observe(onChange: () -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> onChange() }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        return { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    companion object { private val lock = Any() }
}

@Composable
internal fun rememberTerminalPackState(): KlyroTerminalPackState {
    val context = LocalContext.current
    val settings = remember(context) { KlyroTerminalPackPreferences(context) }
    var state by remember(settings) { mutableStateOf(settings.read()) }
    DisposableEffect(settings) {
        val unsubscribe = settings.observe { state = settings.read() }
        state = settings.read()
        onDispose { unsubscribe() }
    }
    return state
}
