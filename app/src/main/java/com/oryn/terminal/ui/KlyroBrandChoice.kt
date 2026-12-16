package com.oryn.terminal.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/** Only an exclusive, OS-confirmed launcher state counts as a successful switch. */
object KlyroBrandChoice {
    const val DEFAULT = "b"
    const val RIBBON = "ribbon"
    const val TINT_PINK = "pink"
    const val TINT_YELLOW = "yellow"
    const val TINT_PURPLE = "purple"
    const val TINT_GREEN = "green"
    const val TINT_MONO = "mono"
    val TINTS = listOf(TINT_PINK, TINT_YELLOW, TINT_PURPLE, TINT_GREEN, TINT_MONO)
    val BASES = listOf(DEFAULT, RIBBON)

    fun tinted(base: String, tint: String) = "$base-$tint"
    fun base(choice: String): String = when {
        choice.startsWith("$DEFAULT-") -> DEFAULT
        choice.startsWith("$RIBBON-") -> RIBBON
        else -> choice
    }
    fun tint(choice: String): String? = choice.removePrefix(base(choice) + "-").takeIf { it != choice && it.isNotEmpty() }
    fun isTinted(choice: String) = tint(choice) != null

    private fun aliasName(base: String, tint: String?): String {
        val baseName = when (base) {
            RIBBON -> "LauncherRibbon"
            else -> "LauncherB"
        }
        val suffix = when (tint) {
            null -> ""
            TINT_PINK -> "Pink"
            TINT_YELLOW -> "Yellow"
            TINT_PURPLE -> "Purple"
            TINT_GREEN -> "Green"
            TINT_MONO -> "Mono"
            else -> return ""
        }
        return "com.oryn.terminal.$baseName$suffix"
    }

    private val aliasNames = buildMap {
        for (b in BASES) {
            put(b, aliasName(b, null))
            for (t in TINTS) put(tinted(b, t), aliasName(b, t))
        }
    }

    private fun components(context: Context) =
        aliasNames.mapValues { (_, name) -> ComponentName(context.packageName, name) }

    private fun isEnabled(state: Int, manifestDefault: Boolean): Boolean = when (state) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER,
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED -> false
        else -> manifestDefault
    }

    private fun verifiedChoice(context: Context): String? {
        val pm = context.packageManager
        return components(context).entries.filter { (choice, component) ->
            isEnabled(pm.getComponentEnabledSetting(component), manifestDefault = choice == DEFAULT)
        }.singleOrNull()?.key
    }

    fun selected(context: Context): String = confirmedSelection(context) ?: DEFAULT

    fun confirmedSelection(context: Context): String? =
        runCatching { verifiedChoice(context) }.getOrNull()

    fun isVerifiedSelection(context: Context, choice: String): Boolean =
        choice in aliasNames && confirmedSelection(context) == choice

    private fun setStates(
        pm: PackageManager,
        aliases: Map<String, ComponentName>,
        states: Map<String, Int>
    ) {
        val flags = PackageManager.DONT_KILL_APP
        if (Build.VERSION.SDK_INT >= 33) {
            pm.setComponentEnabledSettings(aliases.map { (id, component) ->
                PackageManager.ComponentEnabledSetting(component, states.getValue(id), flags)
            })
        } else {
            // Enable the replacement (or restore the previous entry) before disabling any entry.
            states.entries.sortedByDescending { (id, state) ->
                isEnabled(state, manifestDefault = id == DEFAULT)
            }.forEach { (id, state) ->
                pm.setComponentEnabledSetting(aliases.getValue(id), state, flags)
            }
        }
    }

    @Synchronized
    fun select(context: Context, choice: String): Boolean {
        if (choice !in aliasNames) return false
        val pm = context.packageManager
        val aliases = components(context)
        val before = runCatching {
            aliases.mapValues { (_, component) -> pm.getComponentEnabledSetting(component) }
        }.getOrNull() ?: return false
        val requested = aliases.mapValues { (id, _) ->
            if (id == choice) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        val switched = runCatching {
            setStates(pm, aliases, requested)
            verifiedChoice(context) == choice
        }.getOrDefault(false)
        if (!switched) {
            runCatching { setStates(pm, aliases, before) }
            return false
        }
        return true
    }
}
