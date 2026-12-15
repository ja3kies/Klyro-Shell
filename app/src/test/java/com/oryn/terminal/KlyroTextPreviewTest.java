package com.oryn.terminal;

import org.junit.Test;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.*;

public class KlyroTextPreviewTest {
    @Test public void recognizesKotlinFromRealTextAndFallbackMimeTypes() {
        assertTrue(KlyroTextPreview.accepts("Demo.kt", "text/x-kotlin"));
        assertTrue(KlyroTextPreview.accepts("BUILD.KTS", "application/octet-stream"));
        assertTrue(KlyroTextPreview.accepts("config.json", "application/json; charset=utf-8"));
        assertFalse(KlyroTextPreview.accepts("demo.kt", "image/png"));
        assertFalse(KlyroTextPreview.accepts("archive.bin", "application/octet-stream"));
        assertFalse(KlyroTextPreview.accepts(null, "application/octet-stream"));
    }

    @Test public void preservesLiterallyReadableCodeAndUnicode() throws Exception {
        String body = "fun main() {\n\tprintln(\"Éléphant 🦊\")\n}\n";
        assertEquals(body, read(("\uFEFF" + body).getBytes(StandardCharsets.UTF_8)));
        assertEquals("", read(new byte[0]));
    }

    @Test public void rejectsBinaryAnsiAndMalformedUtf8() throws Exception {
        for (byte[] bytes : new byte[][]{{'a', 0}, {0x1b, '[', 'H'}, {(byte) 0xc3, 0x28}}) {
            assertThrows(KlyroTextPreview.NotText.class, () -> read(bytes));
        }
    }

    @Test public void enforcesTheByteLimitBeforeRendering() throws Exception {
        byte[] exact = new byte[KlyroTextPreview.MAX_BYTES];
        java.util.Arrays.fill(exact, (byte) 'a');
        assertEquals(exact.length, read(exact).length());
        assertThrows(KlyroTextPreview.TooLarge.class,
                () -> read(new byte[KlyroTextPreview.MAX_BYTES + 1]));
    }

    @Test public void stripsDisplayNameControlsAndLimitsItsLength() {
        assertEquals("Project.kt", KlyroTextPreview.safeDisplayName("Pro\u202Eject\n.kt"));
        assertEquals(160, KlyroTextPreview.safeDisplayName("x".repeat(800)).length());
    }

    private static String read(byte[] bytes) throws Exception {
        return KlyroTextPreview.read(new ByteArrayInputStream(bytes), () -> {});
    }
}
