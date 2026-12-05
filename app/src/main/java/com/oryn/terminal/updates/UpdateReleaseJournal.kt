package com.oryn.terminal.updates

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Device-local receipts contain only validated public versions and notes. */
internal class UpdateReleaseJournal(context: Context) {
    private val store = context.getSharedPreferences("klyro_update_history", Context.MODE_PRIVATE)
    private val access = UpdateChannelPreferences(context)

    fun observed(channel: UpdateChannel): List<UpdateReleaseInfo> =
        runCatching {
            val rows = JSONArray(store.getString("seen_${channel.storageValue}", "[]"))
            (0 until minOf(rows.length(), LIMIT)).mapNotNull { rows.optJSONObject(it)?.releaseInfo() }
        }.getOrDefault(emptyList()).filter { it.channel == channel }

    fun record(release: UpdateReleaseInfo) {
        val history = (listOf(release) + observed(release.channel))
            .distinctBy { it.key }.sortedByDescending { it.code }.take(LIMIT)
        val records = JSONArray().apply { history.forEach { put(it.toJson()) } }
        store.edit().putString("seen_${release.channel.storageValue}", records.toString()).apply()
    }

    /** Stage prior to Android handoff. The stored request alone never declares an installation successful. */
    fun expectInstall(fromCode: Long, release: UpdateReleaseInfo) {
        if (release.code == null || release.code <= fromCode) return
        // Android can replace and kill this process immediately after its installer returns.
        store.edit().putString(PENDING, release.toJson().put("previousCode", fromCode).toString()).commit()
    }

    fun takeInstalledNotes(installed: KlyroVersion): UpdateReleaseInfo? {
        val request = runCatching { JSONObject(store.getString(PENDING, null) ?: return null) }.getOrNull()
            ?: return null
        val candidate = request.releaseInfo() ?: return null
        if (!access.permits(candidate.channel)) {
            clearExpectedInstall()
            return null
        }
        val previous = request.optLong("previousCode", 0)
        if (!completedUpdate(previous, candidate, installed, store.getLong(PRESENTED, 0))) {
            if (installed.code > previous) store.edit().remove(PENDING).apply()
            return null
        }
        // Called only on the idle Home path. Persist consumption before displaying it.
        store.edit().remove(PENDING).putLong(PRESENTED, installed.code).apply()
        record(candidate)
        return candidate
    }

    fun clearExpectedInstall() {
        store.edit().remove(PENDING).apply()
    }

    private companion object {
        const val LIMIT = 12
        const val PENDING = "install_pending"
        const val PRESENTED = "installed_notes_presented"
    }
}

private fun UpdateReleaseInfo.toJson() = JSONObject().apply {
    put("channel", channel.storageValue)
    put("name", name)
    put("code", code)
    put("notes", notes)
    put("date", date)
    put("tag", tag)
    put("scope", scope)
    put("runId", runId)
}

private fun JSONObject.releaseInfo(): UpdateReleaseInfo? {
    val channel = UpdateChannel.entries.firstOrNull { it.storageValue == optString("channel") } ?: return null
    val name = optString("name").takeIf { it.isNotBlank() && it.length <= 80 } ?: return null
    return UpdateReleaseInfo(channel, name, optLong("code").takeIf { it > 0 }, optString("notes").take(8_000),
        optString("date").take(40).takeIf(String::isNotBlank),
        optString("tag").take(128).takeIf(String::isNotBlank),
        optString("scope").takeIf { it in setOf("recentHistory", "sincePrevious") },
        optString("runId").takeIf { it.matches(Regex("[0-9]{1,20}")) })
}
