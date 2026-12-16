package com.oryn.terminal.updates

import android.content.Context

/** Existing channel selections predate consent and never enable Beta by themselves. */
internal fun selectedUpdateChannel(betaOptedIn: Boolean, storedChannel: String?): UpdateChannel =
    if (betaOptedIn) UpdateChannel.fromStorage(storedChannel) else UpdateChannel.STABLE

internal class UpdateChannelPreferences(context: Context) {
    private val store = context.getSharedPreferences("klyro_updates", Context.MODE_PRIVATE)

    val betaOptedIn: Boolean get() =
        if (store.contains("beta_opt_in")) store.getBoolean("beta_opt_in", false)
        else store.getBoolean("preview_opt_in", false)
    val channel: UpdateChannel get() = selectedUpdateChannel(betaOptedIn, store.getString("channel", null))

    fun permits(channel: UpdateChannel): Boolean = channel == UpdateChannel.STABLE || betaOptedIn

    fun setBetaOptIn(enabled: Boolean) {
        val selected = if (enabled) UpdateChannel.BETA else UpdateChannel.STABLE
        store.edit()
            .putBoolean("beta_opt_in", enabled)
            .putBoolean("preview_opt_in", enabled) // compat with older builds
            .putString("channel", selected.storageValue).apply()
    }

    fun select(channel: UpdateChannel) {
        if (permits(channel)) store.edit().putString("channel", channel.storageValue).apply()
    }
}
