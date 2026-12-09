package com.oryn.terminal.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal class KlyroAccentRotationPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("klyro_ui_theme", Context.MODE_PRIVATE)

    val cadence: AccentRotationCadence get() = read().cadence
    fun availableIds() = KlyroFavoriteColors.decode(prefs.getString(FAVORITES, null))
        .mapNotNull(KlyroFavoriteColors::selectableAccentId)

    fun read() = KlyroAccentRotation(
        AccentRotationCadence.fromStorage(prefs.getString(MODE, null)),
        prefs.getString("accent_rotation_remaining", "").orEmpty().split(',').filter { it.isNotBlank() },
        prefs.getLong("accent_rotation_next", 0L)
    )

    fun setCadence(value: AccentRotationCadence) {
        if (value != AccentRotationCadence.OFF && availableIds().size < 2) return
        val current = read()
        val next = current.setCadence(value, System.currentTimeMillis())
        if (current != next) store(next)
    }

    fun activeAccent() = KlyroColors.normalizedAccent(prefs.getString("accent_id", null))

    fun store(next: KlyroAccentRotation, accent: String? = null) {
        prefs.edit()
            .putString(MODE, next.cadence.name)
            .putString("accent_rotation_remaining", next.remaining.joinToString(","))
            .putLong("accent_rotation_next", next.nextAt)
            .also { editor -> accent?.let {
                editor.putString("accent_id", it)
                KlyroAccentPalettePreferences.trackAutomaticUse(prefs, editor, it)
            } }
            .apply()
    }

    fun observe(onChange: () -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == MODE || key == FAVORITES) onChange()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        return { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    private companion object {
        const val MODE = "accent_rotation_mode"
        const val FAVORITES = "custom_favorites"
    }
}

/** Process lifecycle coalesces configuration changes; no alarm, service, or wake lock. */
internal object KlyroAccentRotationController : DefaultLifecycleObserver {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var preferences: KlyroAccentRotationPreferences? = null
    private var removeListener: (() -> Unit)? = null
    private var timer: Job? = null
    private var preferenceRefresh: Job? = null
    private var foreground = false

    fun start(context: Context) {
        if (preferences != null) return
        val store = KlyroAccentRotationPreferences(context.applicationContext)
        preferences = store
        // Holding the cleanup closure keeps the listener referenced for the process lifetime.
        removeListener = store.observe {
            // Run after a complete preference edit (including a possible rollback), not
            // inside a synchronous SharedPreferences listener callback.
            if (foreground && preferenceRefresh?.isActive != true) {
                preferenceRefresh = scope.launch(Dispatchers.Main) {
                    if (foreground) refresh(false)
                }
            }
        }
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    override fun onStart(owner: LifecycleOwner) {
        foreground = true
        refresh(true)
    }

    override fun onStop(owner: LifecycleOwner) {
        foreground = false
        preferenceRefresh?.cancel()
        preferenceRefresh = null
        timer?.cancel()
        timer = null
    }

    private fun refresh(foregroundOpen: Boolean) {
        timer?.cancel()
        timer = null
        val store = preferences ?: return
        val now = System.currentTimeMillis()
        val current = store.read()
        val available = store.availableIds()
        val transition = current.advance(available, store.activeAccent(), now, foregroundOpen)
        if (transition.rotation != current || transition.accent != null) {
            store.store(transition.rotation, transition.accent)
        }
        if (foreground && available.size >= 2 && transition.rotation.cadence.intervalMs != null) {
            val waitMs = (transition.rotation.nextAt - now).coerceAtLeast(1L)
            timer = scope.launch {
                delay(waitMs)
                refresh(false)
            }
        }
    }
}
