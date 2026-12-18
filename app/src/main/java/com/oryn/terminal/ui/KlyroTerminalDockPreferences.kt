package com.oryn.terminal.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

internal class KlyroTerminalDockPreferences(private val prefs: SharedPreferences) {
    constructor(context: Context) : this(context.applicationContext
        .getSharedPreferences("klyro_terminal_appearance", Context.MODE_PRIVATE))

    val glassEnabled: Boolean
        get() = runCatching { prefs.getBoolean("glass_dock", false) }.getOrDefault(false)

    fun setGlassEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("glass_dock", enabled).apply()
    }

    val compactEnabled: Boolean
        get() = runCatching { prefs.getBoolean("compact_dock", true) }.getOrDefault(true)

    fun setCompactEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("compact_dock", enabled).apply()
    }

    fun observe(onChanged: () -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "glass_dock" || key == "compact_dock" || key == null) onChanged()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        return { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
}

@Composable
internal fun rememberTerminalDockGlass(): Boolean = rememberTerminalDockOption { glassEnabled }

@Composable
internal fun rememberTerminalDockCompact(): Boolean = rememberTerminalDockOption { compactEnabled }

@Composable
private fun rememberTerminalDockOption(read: KlyroTerminalDockPreferences.() -> Boolean): Boolean {
    val context = LocalContext.current
    val settings = remember(context) { KlyroTerminalDockPreferences(context) }
    var enabled by remember(settings) { mutableStateOf(settings.read()) }
    DisposableEffect(settings) {
        val unsubscribe = settings.observe { enabled = settings.read() }
        enabled = settings.read()
        onDispose { unsubscribe() }
    }
    return enabled
}
