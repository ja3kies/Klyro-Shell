package com.oryn.terminal.updates

internal data class UpdateReleaseInfo(
    val channel: UpdateChannel,
    val name: String,
    val code: Long?,
    val notes: String,
    val date: String? = null,
    val tag: String? = null,
    val scope: String? = null,
    val runId: String? = null
) {
    val key get() = "${channel.storageValue}:$name"
}

internal enum class UpdateNoteKind { FEATURE, FIX, SECURITY, PERFORMANCE, OTHER }

internal data class UpdateNote(val title: String, val description: String?, val kind: UpdateNoteKind)

private val prefix = Regex("^(feat|fix|perf|security|docs|test|ci|chore|build|refactor|style)(?:\\([^)]{1,40}\\))?!?:\\s*", RegexOption.IGNORE_CASE)
private val technical = setOf("docs", "test", "ci", "chore", "build", "refactor", "style")
private val markup = Regex("\\[([^\\]]{1,120})\\]\\([^)]{1,240}\\)")
private val staticTag = Regex("v(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)")

/** Plain-text highlights; no links, HTML, unsupported claims, or duplicated context. */
internal fun updateHighlights(raw: String): List<UpdateNote> {
    val notes = mutableListOf<UpdateNote>()
    var title: String? = null
    var description: String? = null
    var kind = UpdateNoteKind.OTHER
    var skipParagraph = false
    fun finish() {
        title?.let { notes += UpdateNote(it, description, kind) }
        title = null
        description = null
        kind = UpdateNoteKind.OTHER
    }
    raw.lineSequence().take(80).forEach { line ->
        val text = line.trim()
        if (text.isEmpty() || text.startsWith("Showing ") || text.startsWith("Detailed release notes are not") ||
            text.startsWith("No commit descriptions") || text.startsWith("Signed Android build for ") ||
            text.startsWith("<!--") || text.startsWith("<") || text.startsWith("https://")) return@forEach
        val bullet = text.startsWith("- ") || text.startsWith("• ") || text.startsWith("* ")
        val heading = text.startsWith('#')
        val normalized = cleanUpdateText(text.trimStart('#', ' ').let { if (bullet) it.drop(2) else it })
        if (normalized.isEmpty()) return@forEach
        val match = prefix.find(normalized)
        val type = match?.groupValues?.get(1)?.lowercase()
        if (bullet || heading || match != null) {
            skipParagraph = type in technical || heading && normalized.lowercase() in releaseHeadings
            finish()
        }
        if (skipParagraph) return@forEach
        if (title == null) {
            val change = normalized.drop(match?.value?.length ?: 0).trim()
            if (change.isEmpty()) return@forEach
            val parts = change.split(" — ", limit = 2)
            title = parts[0].take(180).replaceFirstChar { it.titlecase(java.util.Locale.ROOT) }
            description = parts.getOrNull(1)?.take(220)?.trim()?.takeIf(String::isNotBlank)
            kind = when (type) {
                "feat" -> UpdateNoteKind.FEATURE
                "fix" -> UpdateNoteKind.FIX
                "perf" -> UpdateNoteKind.PERFORMANCE
                "security" -> UpdateNoteKind.SECURITY
                else -> UpdateNoteKind.OTHER
            }
        } else if (description == null) {
            description = normalized.take(220)
        }
    }
    finish()
    return notes.distinctBy { it.title }.take(24)
}

private val releaseHeadings = setOf("what's new", "what’s new", "changes", "changelog", "highlights",
    "features", "fixes", "nouveautés", "correctifs")

private fun cleanUpdateText(value: String): String = markup.replace(value) { it.groupValues[1] }
    .replace("**", "").replace("`", "").trim()

internal fun isStableHistoryTag(tag: String) = staticTag.matches(tag)

internal fun completedUpdate(
    previousCode: Long,
    candidate: UpdateReleaseInfo,
    installed: KlyroVersion,
    alreadyPresentedCode: Long
): Boolean = previousCode > 0 && installed.code > previousCode &&
    candidate.code == installed.code && candidate.name == installed.name &&
    installed.code != alreadyPresentedCode

internal fun mergeReleaseHistory(
    observed: List<UpdateReleaseInfo>,
    published: List<UpdateReleaseInfo>
): List<UpdateReleaseInfo> {
    val matched = observed.associateBy { it.key }
    val publications = published.map { matched[it.key] ?: it }
    val remaining = observed.filterNot { observedRelease -> publications.any { it.key == observedRelease.key } }
    return (publications + remaining).distinctBy { it.key }
        .sortedWith(compareByDescending<UpdateReleaseInfo> { it.date.orEmpty() }
            .thenByDescending { it.code ?: 0 })
}
