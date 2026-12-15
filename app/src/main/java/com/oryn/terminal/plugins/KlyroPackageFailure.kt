package com.oryn.terminal.plugins

import java.io.IOException
import java.util.Locale

/** Classifies C-locale APT failures; never forwards the shell output, URLs or local paths to the UI. */
internal class KlyroPackageFailure(
    val operation: KlyroPackageIndexPolicy.Operation,
    val reason: Reason,
    val exitCode: Int? = null
) : IOException() {
    val canRefreshIndex: Boolean
        get() = operation == KlyroPackageIndexPolicy.Operation.INSTALL && reason == Reason.INDEX

    enum class Reason { STORAGE, LOCKED, INTERRUPTED, TRUST, INDEX, NETWORK, DEPENDENCIES, CONFIGURATION, TIMEOUT, UNKNOWN }

    companion object {
        private val INDEX_RESPONSES = Regex("""(?m)(?:\b404[ \t]+not found\b|^e: version [^\r\n]+ for [^\r\n]+ was not found$)""")

        fun classify(output: String): Reason {
            val text = output.lowercase(Locale.ROOT)
            fun has(vararg messages: String) = messages.any { it in text }
            return when {
                has("no space left on device", "not enough free space", "don't have enough free space", "disk quota exceeded") -> Reason.STORAGE
                has("is held by process", "unable to acquire the dpkg frontend lock",
                    "could not get lock", "unable to lock the administration directory") -> Reason.LOCKED
                has("dpkg was interrupted", "dpkg --configure -a") -> Reason.INTERRUPTED
                has("hash sum mismatch", "no_pubkey", "expkeysig", "not signed", "cannot be authenticated",
                    "unauthenticated packages", "certificate verification failed") -> Reason.TRUST
                has("file has unexpected size", "does not have a release file", "unable to locate package") ||
                    INDEX_RESPONSES.containsMatchIn(text) -> Reason.INDEX
                has("temporary failure resolving", "could not resolve", "could not connect",
                    "connection timed out", "connection failed", "network is unreachable") -> Reason.NETWORK
                has("unmet dependencies", "held broken packages", "packages were to be removed",
                    "but it is not going to be installed", "unable to correct problems") -> Reason.DEPENDENCIES
                has("post-installation script", "pre-installation script", "sub-process", "error processing package",
                    "cannot link executable") -> Reason.CONFIGURATION
                else -> Reason.UNKNOWN
            }
        }
    }
}
