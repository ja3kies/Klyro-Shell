package com.oryn.terminal.updates

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Deepened entry point for the in-app update subsystem.
 *
 * The repository, channel preferences, release journal, installer, transfer and
 * signature pieces remain as adapters behind this seam. Callers (MainActivity,
 * SettingsSheet, UpdateCenter) talk to [UpdateManager] instead of constructing
 * the adapters directly, so update rules and state live in one module.
 */
internal class UpdateManager(private val context: Context) {
    private val repository = KlyroUpdateRepository(context)
    private val preferences = UpdateChannelPreferences(context)
    private val journal = UpdateReleaseJournal(context)

    /** Channel selection and Beta opt-in. */
    fun channelPreferences(): UpdateChannelPreferences = preferences

    /** Release journal (observed history and install receipts). */
    fun releaseJournal(): UpdateReleaseJournal = journal

    /** Check whether an update is available for the given channel. */
    fun check(channel: UpdateChannel, installed: KlyroVersion): UpdateLookup =
        repository.check(channel, installed)

    /** Published stable release history for the browsing view. */
    fun stableHistory(): List<UpdateReleaseInfo> = repository.stableHistory()

    /** Download a candidate, verifying its digest. */
    fun download(
        candidate: KlyroUpdateCandidate,
        onVerifying: () -> Unit = {},
        onProgress: (Long, Long) -> Unit
    ): java.io.File = repository.download(candidate, onVerifying, onProgress)

    /** One-shot check used by MainActivity on startup. */
    suspend fun checkForUpdate(): UpdateLookup? = withContext(Dispatchers.IO) {
        runCatching {
            val channel = preferences.channel
            val installed = KlyroVersion(
                com.oryn.terminal.BuildConfig.VERSION_CODE.toLong(),
                com.oryn.terminal.BuildConfig.VERSION_NAME
            )
            repository.check(channel, installed)
        }.getOrNull()
    }
}
