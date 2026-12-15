package com.oryn.terminal.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class KlyroDiagnosticsTest {
    @Test public void avoidsSensitivePathsAndStackTraces() {
        String text = KlyroDiagnostics.summarize(
                new IllegalStateException("Cannot read /data/data/com.klyro.shell/files/private.key"));
        assertTrue(text.startsWith("IllegalStateException:"));
        assertFalse(text.contains("private.key"));
        assertFalse(text.contains("/data/data"));
        assertTrue(text.contains("[private-path]"));
    }
    @Test public void limitsAndFiltersControls() {
        assertEquals("No further details", KlyroDiagnostics.sanitize(null));
        assertFalse(KlyroDiagnostics.sanitize("x\u001by").contains("\u001b"));
        assertTrue(KlyroDiagnostics.sanitize("x".repeat(1200)).length() < 800);
    }
    @Test public void diagnosticsRemoveSensitiveHttpHeadersAndOpaqueUris() {
        String text = KlyroDiagnostics.sanitize(
                "HTTP 403 https://example.test/download?signature=hidden\n"
                        + "Authorization: Bearer synthetic-secret\n"
                        + "Cookie: session=synthetic-cookie\n"
                        + "Copied content://provider/private-item");
        assertTrue(text.contains("HTTP 403"));
        assertTrue(text.contains("[private-uri]"));
        assertTrue(text.contains("Authorization: [redacted]"));
        assertFalse(text.contains("signature"));
        assertFalse(text.contains("synthetic-secret"));
        assertFalse(text.contains("synthetic-cookie"));
        assertFalse(text.contains("private-item"));
    }
}
