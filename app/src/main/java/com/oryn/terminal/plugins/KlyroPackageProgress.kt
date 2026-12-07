package com.oryn.terminal.plugins

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal enum class PackagePhase { CHECKING, DOWNLOADING, INSTALLING, VERIFYING, REFRESHING }

internal data class PackageProgress(
    val name: String?,
    val phase: PackagePhase,
    val percent: Int? = null,
    val upgrading: Boolean = false
) {
    fun withStatusLine(line: String): PackageProgress {
        if (phase == PackagePhase.REFRESHING || phase == PackagePhase.VERIFYING) return this
        val parts = line.split(':', limit = 4)
        if (parts.size != 4) return this
        val raw = parts[2].toDoubleOrNull()?.takeIf { it.isFinite() && it in 0.0..100.0 }
            ?: return this
        return when (parts[0]) {
            "dlstatus" -> {
                if (phase == PackagePhase.INSTALLING || parts[1].toIntOrNull() == null) return this
                val reported = raw.toInt().takeIf { it > 1 }
                copy(phase = PackagePhase.DOWNLOADING, percent = when {
                    percent == null -> reported
                    reported == null -> percent
                    else -> maxOf(percent, reported)
                })
            }
            "pmstatus" -> if (parts[1].isNotBlank()) copy(phase = PackagePhase.INSTALLING, percent = null) else this
            else -> this
        }
    }
}

/** Package writes are already single-flight. Retain the active operation across composition or Activity changes. */
internal object KlyroPackageProgress {
    private val current = MutableStateFlow<PackageProgress?>(null)
    val state: StateFlow<PackageProgress?> = current.asStateFlow()
    private val lastInstall = MutableStateFlow<KlyroPackageInstallReceipt?>(null)
    val installed: StateFlow<KlyroPackageInstallReceipt?> = lastInstall.asStateFlow()

    fun recordInstall(receipt: KlyroPackageInstallReceipt) { lastInstall.value = receipt }
    fun dismissInstall(receipt: KlyroPackageInstallReceipt) { lastInstall.compareAndSet(receipt, null) }

    fun begin(name: String?, refresh: Boolean, upgrading: Boolean = false) {
        lastInstall.value = null
        current.value = PackageProgress(name, if (refresh) PackagePhase.REFRESHING else PackagePhase.CHECKING, upgrading = upgrading)
    }

    fun checking() = current.update { it?.copy(phase = PackagePhase.CHECKING, percent = null) }
    fun statusLine(line: String) = current.update { it?.withStatusLine(line) }
    fun verifying() = current.update { it?.copy(phase = PackagePhase.VERIFYING, percent = null) }
    fun finish() { current.value = null }
}
