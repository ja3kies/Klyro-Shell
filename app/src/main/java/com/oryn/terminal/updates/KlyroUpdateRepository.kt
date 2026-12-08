package com.oryn.terminal.updates

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

internal data class KlyroUpdateCandidate(
    val channel: UpdateChannel,
    val version: KlyroVersion,
    val notes: String,
    val downloadUrl: String,
    val expectedDigest: String?,
    val isArchive: Boolean,
    val artifactSize: Long = 0,
    val sourceBranch: String? = null,
    val commitSha: String? = null,
    val builtAt: String? = null,
    val notesScope: String? = null,
    val notesBaseSha: String? = null,
    val changeCount: Int? = null,
    val runId: String? = null,
    val partialCheck: Boolean = false,
    val releaseTag: String? = null,
    val publishedAt: String? = null
) {
    fun releaseInfo() = UpdateReleaseInfo(channel, version.name, version.code, notes,
        publishedAt ?: builtAt, releaseTag, notesScope, runId)
}

internal sealed interface UpdateLookup {
    fun published(): KlyroUpdateCandidate? = when (this) {
        is Available -> candidate
        is Current -> latest
        is AheadOfChannel -> latest
        NonePublished -> null
    }

    data class Available(val candidate: KlyroUpdateCandidate) : UpdateLookup
    data class Current(val latest: KlyroUpdateCandidate) : UpdateLookup
    data class AheadOfChannel(val latest: KlyroUpdateCandidate) : UpdateLookup
    data object NonePublished : UpdateLookup
}

internal fun keepDownloadedUpdate(
    downloaded: KlyroUpdateCandidate?,
    latest: UpdateLookup
): Boolean {
    val candidate = (latest as? UpdateLookup.Available)?.candidate ?: return false
    return downloaded != null && downloaded.channel == candidate.channel &&
        downloaded.version == candidate.version && downloaded.downloadUrl == candidate.downloadUrl &&
        downloaded.expectedDigest == candidate.expectedDigest && downloaded.isArchive == candidate.isArchive
}

/** Branch and global publications can finish independently. Never prefer a lower version. */
internal fun newestPreview(global: UpdateLookup, branch: UpdateLookup): UpdateLookup =
    listOf(global, branch).filterIsInstance<UpdateLookup.Available>()
        .maxByOrNull { it.candidate.version.code }
        ?: listOf(global, branch).filterIsInstance<UpdateLookup.Current>()
            .maxByOrNull { it.latest.version.code }
        ?: listOf(global, branch).filterIsInstance<UpdateLookup.AheadOfChannel>()
            .maxByOrNull { it.latest.version.code } ?: UpdateLookup.NonePublished

/** Read user-facing notes without exposing the legacy technical release body. */
internal fun previewUserNotes(notes: String?, legacyBody: String): String {
    val text = notes?.trim()?.takeIf { it.isNotEmpty() } ?: legacyBody.trim()
    if (text.isBlank() || text.startsWith("Signed Android build for ")) {
        return "Detailed release notes are not available for this build."
    }
    return text.lineSequence().joinToString("\n") { line ->
        if (line.startsWith("- ")) "• " + line.drop(2) else line
    }.take(8_000)
}

/** Public GitHub API client. All methods are blocking and must run on Dispatchers.IO. */
internal class KlyroUpdateRepository(private val context: Context) {
    private val api = "https://api.github.com/repos/ja3kies/Klyro-Shell"
    private companion object {
        val manifests = VerifiedManifestCache()
    }

    fun check(channel: UpdateChannel, installed: KlyroVersion): UpdateLookup =
        when (channel) {
            UpdateChannel.STABLE -> checkStable(installed)
            UpdateChannel.PREVIEW -> if (UpdateChannelPreferences(context).permits(channel))
                checkPreview(installed) else UpdateLookup.NonePublished
        }

    /** This browsing view is not an installation source. It contains only recent public Stable releases. */
    fun stableHistory(): List<UpdateReleaseInfo> {
        val history = JSONArray(getReleaseBody("$api/releases?per_page=12"))
        return (0 until minOf(history.length(), 12)).mapNotNull { index ->
            val release = history.optJSONObject(index) ?: return@mapNotNull null
            val tag = release.optString("tag_name")
            if (release.optBoolean("draft", true) || release.optBoolean("prerelease", true) ||
                !isStableHistoryTag(tag)) return@mapNotNull null
            val assets = release.optJSONArray("assets") ?: return@mapNotNull null
            val apk = assets.findByName("klyro-shell.apk") ?: return@mapNotNull null
            val manifest = assets.findByName("klyro-update.json") ?: return@mapNotNull null
            if (!publishedAsset(apk, tag, "klyro-shell.apk") ||
                !publishedAsset(manifest, tag, "klyro-update.json")) return@mapNotNull null
            UpdateReleaseInfo(UpdateChannel.STABLE, tag.drop(1), null, release.optString("body").take(8_000),
                release.optString("published_at").take(40).takeIf(String::isNotBlank), tag)
        }
    }

    private fun publishedAsset(asset: JSONObject, tag: String, filename: String): Boolean =
        asset.optString("state") == "uploaded" && asset.optLong("size", 0) > 0 &&
            asset.optString("browser_download_url") ==
            "https://github.com/ja3kies/Klyro-Shell/releases/download/$tag/$filename"

    private fun checkStable(installed: KlyroVersion): UpdateLookup =
        checkRelease("$api/releases/latest", UpdateChannel.STABLE, installed)

    private fun checkPreview(installed: KlyroVersion): UpdateLookup {
        val safeBranch = KlyroUpdatePolicy.CONSOLIDATED_PREVIEW_BRANCH
        val branchHash = MessageDigest.getInstance("SHA-256")
            .digest(safeBranch.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        // Always follow the cumulative branch, never a newer-numbered experimental branch.
        // The branch-scoped publication also protects against old workflow revisions
        // that can still overwrite the legacy global tag.
        // A temporary publication race or failed endpoint must not hide a valid peer.
        return parallelLookup(
            { checkRelease("$api/releases/tags/preview-$branchHash",
                UpdateChannel.PREVIEW, installed, safeBranch) },
            { checkRelease("$api/releases/tags/preview-latest",
                UpdateChannel.PREVIEW, installed, safeBranch, ignoreOtherBranch = true) }
        )
    }

    /** Independent endpoints run concurrently; both results are considered before
     * declaring the installation current. No persistent executor or stale cache. */
    private fun parallelLookup(first: () -> UpdateLookup, second: () -> UpdateLookup): UpdateLookup {
        val executor = Executors.newFixedThreadPool(2)
        try {
            val a = executor.submit<Result<UpdateLookup>> { runCatching(first) }
            val b = executor.submit<Result<UpdateLookup>> { runCatching(second) }
            val local = a.get()
            val latest = b.get()
            val best = newestPreview(latest.getOrDefault(UpdateLookup.NonePublished),
                local.getOrDefault(UpdateLookup.NonePublished))
            if (best !is UpdateLookup.Available) {
                local.exceptionOrNull()?.let { throw it }
                latest.exceptionOrNull()?.let { throw it }
            }
            return if (best is UpdateLookup.Available && (local.isFailure || latest.isFailure))
                best.copy(candidate = best.candidate.copy(partialCheck = true)) else best
        } finally {
            executor.shutdownNow()
        }
    }

    private fun checkRelease(
        url: String,
        channel: UpdateChannel,
        installed: KlyroVersion,
        branch: String? = null,
        ignoreOtherBranch: Boolean = false,
        expectedPrerelease: Boolean = channel == UpdateChannel.PREVIEW
    ): UpdateLookup {
        // A release may be replaced between its API response and asset retrieval.
        // Re-read the complete snapshot once, never mix inconsistent metadata.
        return try {
            checkReleaseOnce(url, channel, installed, branch, ignoreOtherBranch, expectedPrerelease)
        } catch (failure: UpdateException) {
            if (!failure.stalePreview) throw failure
            checkReleaseOnce(url, channel, installed, branch, ignoreOtherBranch, expectedPrerelease)
        }
    }

    private fun checkReleaseOnce(
        url: String, channel: UpdateChannel, installed: KlyroVersion,
        branch: String?, ignoreOtherBranch: Boolean, expectedPrerelease: Boolean
    ): UpdateLookup {
        val release = try {
            getJson(url)
        } catch (failure: UpdateException) {
            if (failure.message == "GitHub returned HTTP 404") return UpdateLookup.NonePublished
            throw failure
        }
        if (release.optBoolean("draft", true) ||
            release.optBoolean("prerelease") != expectedPrerelease) {
            return UpdateLookup.NonePublished
        }
        val assets = release.optJSONArray("assets")
            ?: throw UpdateException("Release is missing its asset list")
        val apk = assets.findByName("klyro-shell.apk")
            ?: throw UpdateException("Release is missing the signed APK")
        val manifestAsset = assets.findByName("klyro-update.json")
            ?: throw UpdateException("Release is missing update metadata")
        val tag = release.optString("tag_name")
        if (!publishedAsset(apk, tag, "klyro-shell.apk") ||
            !publishedAsset(manifestAsset, tag, "klyro-update.json")) {
            throw UpdateException("Release files are not fully published. Check again shortly.", stalePreview = true)
        }
        val manifest = getJson(manifestAsset.optString("browser_download_url"),
            manifestAsset.optString("digest").takeIf(String::isNotBlank))
        val publishedApkDigest = apk.optString("digest").takeIf(String::isNotBlank)?.let {
            KlyroUpdatePolicy.normalizeDigest(it) ?: throw UpdateException("Invalid published APK digest")
        }
        if (publishedApkDigest != null && publishedApkDigest !=
            KlyroUpdatePolicy.normalizeDigest(manifest.optString("apkSha256"))) {
            throw UpdateException("Update publication changed. Refresh and retry.", stalePreview = true)
        }
        if (branch != null && manifest.optString("branch") != branch) {
            if (ignoreOtherBranch) return UpdateLookup.NonePublished
            throw UpdateException("Preview metadata does not match the installed branch")
        }
        if (channel == UpdateChannel.PREVIEW) {
            val publishedBranch = manifest.optString("branch")
            if (publishedBranch.isBlank() || KlyroUpdatePolicy.branchOrMain(publishedBranch) != publishedBranch)
                throw UpdateException("Preview metadata contains an invalid source branch")
        }
        val candidate = manifest.toCandidate(
            channel = channel,
            notes = if (expectedPrerelease)
                previewUserNotes(manifest.optString("releaseNotes"), release.optString("body"))
            else release.optString("body").take(8_000),
            downloadUrl = apk.optString("browser_download_url"),
            digest = apk.optString("digest").takeIf(String::isNotBlank),
            archive = false,
            size = apk.optLong("size", 0)
        ) ?: throw UpdateException("Release update metadata failed validation")
        if (channel == UpdateChannel.STABLE &&
            !KlyroUpdatePolicy.matchesStableTag(release.optString("tag_name"), candidate.version.name)
        ) {
            return UpdateLookup.NonePublished
        }
        val published = candidate.copy(
            sourceBranch = manifest.optString("branch").takeIf(String::isNotBlank),
            commitSha = manifest.optString("commitSha").takeIf { it.matches(Regex("[0-9a-f]{40}")) },
            builtAt = manifest.optString("builtAt").take(40).takeIf(String::isNotBlank),
            notesScope = manifest.optString("notesScope").takeIf { channel == UpdateChannel.PREVIEW && it in setOf("sincePrevious", "recentHistory") },
            notesBaseSha = manifest.optString("notesBaseSha").takeIf { it.matches(Regex("[0-9a-f]{40}")) },
            changeCount = manifest.optInt("changeCount", -1).takeIf { channel == UpdateChannel.PREVIEW && it >= 0 },
            runId = manifest.optString("runId").takeIf { it.matches(Regex("[0-9]{1,20}")) },
            releaseTag = tag,
            publishedAt = (if (channel == UpdateChannel.PREVIEW) apk.optString("updated_at")
                else release.optString("published_at")).take(40).takeIf(String::isNotBlank)
        )
        return when {
            KlyroUpdatePolicy.isNewer(installed, published.version) -> UpdateLookup.Available(published)
            published.version.code < installed.code -> UpdateLookup.AheadOfChannel(published)
            else -> UpdateLookup.Current(published)
        }
    }

    fun download(
        candidate: KlyroUpdateCandidate,
        onVerifying: () -> Unit = {},
        onProgress: (Long, Long) -> Unit
    ): File {
        val updatesDir = try {
            UpdateCachePolicy.prepare(context.cacheDir)
        } catch (_: java.io.IOException) {
            throw UpdateException("Update cache is unavailable")
        }
        // Keep recently handed-off APKs available to Android; remove abandoned old transfers.
        val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        updatesDir.listFiles()?.filter { it.isFile && it.lastModified() < cutoff }?.forEach { it.delete() }
        val requiredSpace = candidate.artifactSize.takeIf { it > 0 } ?: KlyroUpdatePolicy.MAX_APK_BYTES
        if (updatesDir.usableSpace < requiredSpace + 8L * 1024 * 1024)
            throw UpdateException("Not enough free storage for this update. Free some space and retry.")
        // Each transfer owns its file; an interrupted transfer cannot delete a newer one.
        val source = File.createTempFile("update-${candidate.version.code}-",
            if (candidate.isArchive) ".zip" else ".apk", updatesDir)
        try {
            val expected = candidate.expectedDigest?.let {
                KlyroUpdatePolicy.normalizeDigest(it) ?: throw UpdateException("Invalid SHA-256 digest")
            }
            if (!candidate.isArchive && expected == null) throw UpdateException("Missing APK SHA-256 digest")
            val actual = transfer(candidate.downloadUrl, source,
                UpdateRoutePolicy.limit(candidate.artifactSize, if (candidate.isArchive)
                    KlyroUpdatePolicy.MAX_PREVIEW_ZIP_BYTES else KlyroUpdatePolicy.MAX_APK_BYTES),
                candidate.channel == UpdateChannel.PREVIEW, onProgress)
            onVerifying()
            if (candidate.artifactSize > 0 && source.length() != candidate.artifactSize) {
                throw UpdateException("APK size differs from the published build. Refresh and retry.",
                    stalePreview = true)
            }
            if (expected != null && actual != expected) {
                throw UpdateException("Downloaded file failed SHA-256 verification. Check again for the current build.",
                    stalePreview = true)
            }
        } catch (failure: Throwable) {
            source.delete()
            throw failure
        }
        if (!candidate.isArchive) return source
        val apk = File.createTempFile("verified-", ".apk", updatesDir)
        val manifestFile = File.createTempFile("manifest-", ".json", updatesDir)
        var found = 0
        var manifestFound = 0
        try {
            ZipInputStream(BufferedInputStream(source.inputStream())).use { zip ->
                var entries = 0
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (++entries > 2 || entry.isDirectory) throw UpdateException("Preview archive contains unexpected entries")
                    val target = when (entry.name) {
                        "klyro-shell.apk" -> apk.also { found++ }
                        "klyro-update.json" -> manifestFile.also { manifestFound++ }
                        else -> throw UpdateException("Preview archive contains an unexpected file")
                    }
                    if (found > 1 || manifestFound > 1) throw UpdateException("Preview archive contains duplicate update files")
                    FileOutputStream(target).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var total = 0L
                        while (true) {
                            val read = zip.read(buffer)
                            if (read < 0) break
                            total += read
                            val limit = if (target == apk) KlyroUpdatePolicy.MAX_APK_BYTES else 64L * 1024L
                            if (total > limit) throw UpdateException("Update file exceeds the size limit")
                            output.write(buffer, 0, read)
                        }
                    }
                }
            }
            source.delete()
            if (found != 1 || manifestFound != 1 || !apk.isFile || apk.length() == 0L) throw UpdateException("Signed APK or metadata was not found in preview archive")
            val manifest = JSONObject(manifestFile.readText())
            if (manifest.optString("packageName") != KlyroUpdatePolicy.PACKAGE_NAME ||
                manifest.optLong("versionCode") != candidate.version.code ||
                manifest.optString("branch") != candidate.sourceBranch ||
                KlyroUpdatePolicy.normalizeDigest(manifest.optString("apkSha256")) != sha256(apk)) {
                throw UpdateException("Preview APK metadata or digest does not match")
            }
            manifestFile.delete()
        } catch (failure: Throwable) {
            source.delete(); apk.delete(); manifestFile.delete()
            throw failure
        }
        return apk
    }

    private fun JSONObject.toCandidate(
        channel: UpdateChannel, notes: String, downloadUrl: String,
        digest: String?, archive: Boolean, size: Long
    ): KlyroUpdateCandidate? {
        if (optString("packageName") != KlyroUpdatePolicy.PACKAGE_NAME) return null
        val code = optLong("versionCode", 0)
        val name = optString("versionName").take(80)
        val apkDigest = KlyroUpdatePolicy.normalizeDigest(optString("apkSha256"))
        val publishedDigest = KlyroUpdatePolicy.normalizeDigest(digest)
        if (code <= 0 || name.isBlank() || downloadUrl.isBlank() || apkDigest == null ||
            (!archive && size !in 1..KlyroUpdatePolicy.MAX_APK_BYTES) ||
            (!archive && publishedDigest != null && publishedDigest != apkDigest)) return null
        return KlyroUpdateCandidate(channel, KlyroVersion(code, name), notes,
            downloadUrl, if (archive) digest else "sha256:$apkDigest", archive, size)
    }

    private fun JSONArray.findByName(name: String): JSONObject? {
        var match: JSONObject? = null
        for (index in 0 until length()) {
            val item = optJSONObject(index) ?: continue
            if (item.optString("name") != name) continue
            if (match != null) throw UpdateException("Release contains duplicate update assets")
            match = item
        }
        return match
    }

    private fun openUpdateConnection(
        url: String, timeout: Int, json: Boolean, deadline: UpdateReadDeadline
    ): HttpURLConnection {
        var address = URI.create(url)
        var followed = 0
        while (true) {
            deadline.check()
            val connection = address.toURL().openConnection() as HttpURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = if (json) 12_000 else 15_000
                connection.readTimeout = timeout
                connection.useCaches = false
                connection.setRequestProperty("Cache-Control", "no-cache")
                connection.setRequestProperty("User-Agent", "Klyro-Shell-Updater")
                if (json) connection.setRequestProperty("Accept", "application/vnd.github+json")
                val status = connection.responseCode
                deadline.check()
                if (status !in setOf(301, 302, 303, 307, 308)) return connection
                address = UpdateRoutePolicy.redirect(address, connection.getHeaderField("Location"), followed++)
                    ?: throw UpdateException("Unexpected update redirect")
            } catch (failure: Throwable) {
                connection.disconnect()
                throw failure
            }
            connection.disconnect()
        }
    }

    private fun getJson(url: String, assetDigest: String? = null): JSONObject =
        JSONObject(getReleaseBody(url, assetDigest))

    private fun getReleaseBody(url: String, assetDigest: String? = null): String {
        if (!UpdateRoutePolicy.metadata(url)) {
            throw UpdateException("Unexpected update metadata URL")
        }
        val key = assetDigest?.let {
            KlyroUpdatePolicy.normalizeDigest(it) ?: throw UpdateException("Invalid metadata asset digest")
        }
        // Always retrieve a fresh release snapshot; reuse only content-addressed,
        // previously verified manifest bytes. No TTL-based update staleness.
        key?.let { manifests.get(it) }?.let { return it }
        val deadline = UpdateReadDeadline(TimeUnit.SECONDS.toNanos(45))
        val connection = openUpdateConnection(url, 20_000, json = true, deadline = deadline)
        try {
            if (connection.responseCode !in 200..299) throw UpdateException("GitHub returned HTTP ${connection.responseCode}")
            val bytes = connection.inputStream.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8 * 1024)
                var total = 0
                while (true) {
                    deadline.check()
                    val count = input.read(buffer)
                    deadline.check()
                    if (count < 0) break
                    if (count == 0) throw UpdateException("Update metadata response made no progress")
                    total += count
                    if (total > 512 * 1024) throw UpdateException("Update metadata exceeds size limit")
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
            val body = bytes.toString(Charsets.UTF_8)
            if (key != null) manifests.verifyAndStore(key, bytes)
            return body
        } finally { connection.disconnect() }
    }

    private fun transfer(
        url: String, destination: File, maxBytes: Long, isPreview: Boolean,
        onProgress: (Long, Long) -> Unit
    ): String {
        if (!UpdateRoutePolicy.download(url)) {
            throw UpdateException("Unexpected download URL")
        }
        val deadline = UpdateReadDeadline(TimeUnit.MINUTES.toNanos(10))
        val connection = openUpdateConnection(url, 30_000, json = false, deadline = deadline)
        try {
            if (connection.responseCode !in 200..299) {
                if (isPreview && connection.responseCode in setOf(404, 410)) {
                    throw UpdateException("This Preview build has expired. Check again to find the latest build.",
                        stalePreview = true)
                }
                if (isPreview && connection.responseCode == 401) {
                    throw UpdateException("This Preview download is unavailable without signing in. Check for another Preview.",
                        stalePreview = true)
                }
                throw UpdateException("Download failed with HTTP ${connection.responseCode}")
            }
            val declared = connection.contentLengthLong
            if (declared > maxBytes) throw UpdateException("Download exceeds the size limit")
            return connection.inputStream.use { input -> FileOutputStream(destination).use { output ->
                val result = copyAndHashUpdate(input, output, maxBytes, deadline::check) { total ->
                    onProgress(total, declared.takeIf { it > 0 } ?: -1L)
                }
                if (declared > 0 && result.size != declared)
                    throw UpdateException("Download was incomplete. Retry the update.")
                result.sha256
            } }
        } catch (failure: Throwable) {
            destination.delete()
            throw failure
        } finally { connection.disconnect() }
    }
}

internal class UpdateException(message: String, val stalePreview: Boolean = false) : Exception(message)
