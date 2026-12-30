package com.oryn.terminal.updates

/** Pure update rules shared by metadata parsing and the Settings UI. */
enum class UpdateChannel(val storageValue: String, val label: String) {
    STABLE("stable", "Stable"),
    BETA("beta", "Beta");

    companion object {
        fun fromStorage(value: String?): UpdateChannel = when (value) {
            "beta", "preview" -> BETA
            "stable" -> STABLE
            else -> entries.firstOrNull { it.storageValue == value } ?: STABLE
        }
    }
}

internal data class KlyroVersion(val code: Long, val name: String)

internal data class BetaArtifact(
    val name: String,
    val expired: Boolean,
    val sizeBytes: Long,
    val branch: String,
    val workflowPath: String,
    val runConclusion: String,
    val digest: String?
)

internal object KlyroUpdatePolicy {
    const val PACKAGE_NAME = "com.klyro.shell"
    const val CONSOLIDATED_BETA_BRANCH = "integration/senior-release-20261121"
    const val SIGNED_BETA_ARTIFACT = "klyro-shell-debug"
    const val WORKFLOW_PATH = ".github/workflows/android-build.yml"
    const val MAX_APK_BYTES = 250L * 1024L * 1024L
    const val MAX_PREVIEW_ZIP_BYTES = 300L * 1024L * 1024L
    const val MAX_BETA_ZIP_BYTES = MAX_PREVIEW_ZIP_BYTES
    const val AUTOMATIC_CHECK_INTERVAL_MILLIS = 6 * 60 * 60 * 1000L

    fun branchOrMain(raw: String?): String {
        val branch = raw?.trim().orEmpty()
        return branch.takeIf {
            it.isNotEmpty() && it.length <= 180 &&
                it.matches(Regex("[A-Za-z0-9._/-]+")) &&
                !it.startsWith("-") && !it.contains("..") && !it.endsWith("/")
        } ?: "main"
    }

    private val stableTag = Regex("v(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)")

    fun matchesStableTag(tag: String, version: String): Boolean =
        stableTag.matches(tag) && tag == "v$version"

    fun isNewer(installed: KlyroVersion, candidate: KlyroVersion): Boolean =
        candidate.code > installed.code

    fun operationsIdle(checking: Boolean, downloading: Boolean, installing: Boolean): Boolean =
        !checking && !downloading && !installing

    fun isEligibleBeta(artifact: BetaArtifact, branch: String): Boolean =
        artifact.name == SIGNED_BETA_ARTIFACT && !artifact.expired &&
            artifact.sizeBytes in 1..MAX_BETA_ZIP_BYTES &&
            artifact.branch == branch && artifact.workflowPath == WORKFLOW_PATH &&
            artifact.runConclusion == "success" &&
            artifact.digest?.matches(Regex("sha256:[a-fA-F0-9]{64}")) == true

    fun normalizeDigest(value: String?): String? = value?.trim()?.lowercase()
        ?.removePrefix("sha256:")
        ?.takeIf { it.matches(Regex("[a-f0-9]{64}")) }
}
