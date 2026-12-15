package com.oryn.terminal.plugins

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InterruptedIOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** Read-only public catalog. Never loads or executes plugin code. */
internal object KlyroGradlePortal {
    private const val HOST = "https://plugins.gradle.org"
    private const val MAX_RESPONSE = 384 * 1024
    private const val MAX_RESULTS = 10
    private val pluginId = Regex("""[A-Za-z0-9][A-Za-z0-9_.-]{0,159}""")
    private val tableStart = Regex("""<table\b[^>]*\bid\s*=\s*["']search-results["'][^>]*>""", RegexOption.IGNORE_CASE)
    private val pluginLink = Regex("""<h3\b[^>]*\bclass\s*=\s*["']plugin-id["'][^>]*>\s*<a\b[^>]*\bhref\s*=\s*["']/plugin/([A-Za-z0-9][A-Za-z0-9_.-]{0,159})["']""", RegexOption.IGNORE_CASE)

    fun query(raw: String): String? =
        raw.trim().takeIf { it.length in 2..80 && it.none(Char::isISOControl) }

    fun searchUrl(raw: String): String? = query(raw)?.let {
        "$HOST/search?term=" + URLEncoder.encode(it, StandardCharsets.UTF_8.name())
    }

    fun pluginUrl(id: String): String? = id.takeIf { pluginId.matches(it) }?.let { "$HOST/plugin/$it" }

    /** Parse only IDs from the portal's results table. Drop all remote markup and links. */
    fun resultIds(html: String): List<String> {
        val start = tableStart.find(html)?.range?.last?.plus(1)
            ?: throw IOException("Gradle portal returned an unexpected page")
        val end = html.indexOf("</table>", start, ignoreCase = true)
        if (end < 0) throw IOException("Gradle portal returned an incomplete page")
        val table = html.substring(start, end)
        val results = pluginLink.findAll(table).map { it.groupValues[1] }
            .distinct().take(MAX_RESULTS).toList()
        if (results.isEmpty() && !table.contains("No plugins found.", ignoreCase = true)) {
            throw IOException("Gradle portal returned an unrecognized result layout")
        }
        return results
    }

    fun search(raw: String): List<String> {
        val source = searchUrl(raw) ?: throw IllegalArgumentException("Invalid portal query")
        val connection = URI.create(source).toURL().openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            connection.useCaches = false
            connection.setRequestProperty("Accept", "text/html")
            if (connection.responseCode != HttpURLConnection.HTTP_OK ||
                connection.contentType?.substringBefore(';')?.trim() != "text/html" ||
                connection.contentLength > MAX_RESPONSE) {
                throw IOException("Gradle portal is unavailable")
            }
            return connection.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8_192)
                val started = System.nanoTime()
                while (true) {
                    if (Thread.currentThread().isInterrupted || System.nanoTime() - started > 8_000_000_000L) {
                        throw InterruptedIOException("Gradle portal request interrupted or timed out")
                    }
                    val read = input.read(buffer)
                    if (read < 0) break
                    if (read == 0 || out.size() + read > MAX_RESPONSE) throw IOException("Invalid portal response")
                    out.write(buffer, 0, read)
                }
                resultIds(out.toString(StandardCharsets.UTF_8.name()))
            }
        } finally {
            connection.disconnect()
        }
    }

    enum class Featured(val label: String, val id: String, val version: String) {
        VIEWLINT("ViewLint", "io.github.dev-vikas-soni.viewlint", "2.0.0"),
        DETEKT("Detekt", "io.gitlab.arturbosch.detekt", "1.23.8"),
        SPOTLESS("Spotless", "com.diffplug.spotless", "8.12.0");

        /** A complete plugins-DSL declaration, safe to copy, never inserted or run. */
        fun declaration(groovy: Boolean): String = if (groovy) {
            "id '$id' version '$version'"
        } else {
            """id("$id") version "$version""""
        }
    }
}
