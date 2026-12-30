package com.oryn.terminal.updates

import android.content.Context

/** Existing channel selections predate consent and never enable Preview by themselves. */
internal fun selectedUpdateChannel(previewOptedIn: Boolean, storedChannel: String?): UpdateChannel =
    if (previewOptedIn) UpdateChannel.fromStorage(storedChannel) else UpdateChannel.STABLE

internal class UpdateChannelPreferences(context: Context) {
    private val store = context.getSharedPreferences("klyro_updates", Context.MODE_PRIVATE)

    val previewOptedIn: Boolean get() = store.getBoolean("preview_opt_in", false)
    val channel: UpdateChannel get() = selectedUpdateChannel(previewOptedIn, store.getString("channel", null))
    val automaticChecks: Boolean get() = store.getBoolean("automatic_checks", true)
    val automaticDownload: Boolean get() = store.getBoolean("automatic_download", false)

    fun permits(channel: UpdateChannel): Boolean = channel == UpdateChannel.STABLE || previewOptedIn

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

    val skippedVersionCode: Long get() = store.getLong("skipped_update_code", 0L)

    fun skipVersion(code: Long) {
        if (code > 0) store.edit().putLong("skipped_update_code", code).apply()
    }

    fun clearSkippedVersion() {
        store.edit().remove("skipped_update_code").apply()
    }

    fun select(channel: UpdateChannel) {
        if (permits(channel)) store.edit().putString("channel", channel.storageValue).apply()
    }
}
