package com.oryn.terminal.root

import android.content.Context

/**
 * Which root manager (if any) is installed on this device.
 *
 * Detection uses PackageManager visibility declared in the manifest
 * `<queries>` block. The value is published process-wide at bridge init so
 * session creation (guest env) and Settings guidance share one variable.
 */
object RootEnvironment {

    enum class Kind { MAGISK, KERNELSU, APATCH, NONE, UNKNOWN }

    private val MAGISK_PACKAGES = listOf(
        "com.topjohnwu.magisk",
        "io.github.vvb2060.magisk"
    )
    private val KERNELSU_PACKAGES = listOf("me.weishu.kernelsu")
    private val APATCH_PACKAGES = listOf("me.bmax.apatch")

    @Volatile
    var managerKind: Kind = Kind.UNKNOWN

    fun detect(context: Context): Kind {
        val pm = context.packageManager
        fun present(pkg: String): Boolean =
            runCatching { pm.getPackageInfo(pkg, 0); true }.getOrDefault(false)
        val kind = when {
            MAGISK_PACKAGES.any(::present) -> Kind.MAGISK
            KERNELSU_PACKAGES.any(::present) -> Kind.KERNELSU
            APATCH_PACKAGES.any(::present) -> Kind.APATCH
            else -> Kind.NONE
        }
        managerKind = kind
        return kind
    }
}
