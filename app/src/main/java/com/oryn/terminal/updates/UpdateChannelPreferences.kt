package com.oryn.terminal.updates

import android.content.Context

/** Existing channel selections predate consent and never enable Beta by themselves. */
internal fun selectedUpdateChannel(betaOptedIn: Boolean, storedChannel: String?): UpdateChannel =
    if (betaOptedIn) UpdateChannel.fromStorage(storedChannel) else UpdateChannel.STABLE

internal class UpdateChannelPreferences(context: Context) {
    private val store = context.getSharedPreferences("klyro_updates", Context.MODE_PRIVATE)

    val previewOptedIn: Boolean get() = store.getBoolean("preview_opt_in", false)

    val betaOptedIn: Boolean get() =
        if (store.contains("beta_opt_in")) store.getBoolean("beta_opt_in", false)
        else previewOptedIn

    val channel: UpdateChannel get() = selectedUpdateChannel(betaOptedIn, store.getString("channel", null))

    val automaticChecks: Boolean get() = store.getBoolean("automatic_checks", true)
    val automaticDownload: Boolean get() = store.getBoolean("automatic_download", false)

    val skippedVersionCode: Long get() = store.getLong("skipped_update_code", 0L)

    fun permits(channel: UpdateChannel): Boolean = channel == UpdateChannel.STABLE || betaOptedIn

    fun setAutomaticChecks(enabled: Boolean) {
        store.edit().putBoolean("automatic_checks", enabled).apply()
    }

    fun setAutomaticDownload(enabled: Boolean) {
        store.edit().putBoolean("automatic_download", enabled).apply()
    }

    fun setPreviewOptIn(enabled: Boolean) {
        val selected = if (enabled) UpdateChannel.PREVIEW else UpdateChannel.STABLE
        store.edit().putBoolean("preview_opt_in", enabled).putString("channel", selected.storageValue).apply()
    }

    fun setBetaOptIn(enabled: Boolean) {
        val selected = if (enabled) UpdateChannel.BETA else UpdateChannel.STABLE
        store.edit()
            .putBoolean("beta_opt_in", enabled)
            .putBoolean("preview_opt_in", enabled) // compat with older builds
            .putString("channel", selected.storageValue).apply()
    }

    fun skipVersion(code: Long) {
        if (code > 0) store.edit().putLong("skipped_update_code", code).apply()
    }

    fun select(channel: UpdateChannel) {
        if (permits(channel)) store.edit().putString("channel", channel.storageValue).apply()
    }
}