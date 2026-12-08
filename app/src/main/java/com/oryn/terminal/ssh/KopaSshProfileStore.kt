package com.oryn.terminal.ssh

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** App-private metadata, never a copy of .ssh files, keys, or credentials. */
internal class KopaSshProfileStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("kopa_ssh_profiles", Context.MODE_PRIVATE)

    fun read(): List<KopaSshProfile>? = runCatching {
        val raw = prefs.getString("profiles", null) ?: return@runCatching emptyList()
        require(raw.length <= 24_576)
        val rows = JSONArray(raw)
        require(rows.length() <= MAX_PROFILES)
        List(rows.length()) { index ->
            val item = rows.getJSONObject(index)
            KopaSshProfile.restore(
                item.getString("id"), item.getString("name"), item.getString("host"),
                item.getString("user"), item.getInt("port").toString(),
                item.optString("key", "").takeIf(String::isNotEmpty)
            )
        }.also { profiles -> require(profiles.distinctBy { it.id }.size == profiles.size) }
    }.getOrNull()

    fun write(profiles: List<KopaSshProfile>): Boolean = runCatching {
        require(profiles.size <= MAX_PROFILES && profiles.distinctBy { it.id }.size == profiles.size)
        val rows = JSONArray()
        profiles.forEach { profile ->
            rows.put(JSONObject().apply {
                put("id", profile.id)
                put("name", profile.name)
                put("host", profile.host)
                put("user", profile.user)
                put("port", profile.port)
                if (profile.keyName != null) put("key", profile.keyName)
            })
        }
        val raw = rows.toString()
        require(raw.length <= 24_576)
        prefs.edit().putString("profiles", raw).commit()
    }.getOrDefault(false)

    companion object { const val MAX_PROFILES = 32 }
}
