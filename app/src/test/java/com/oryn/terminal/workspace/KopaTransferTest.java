package com.oryn.terminal.workspace;

import static org.junit.Assert.*;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import org.junit.Test;

public final class KopaTransferTest {
    private static KopaTransfer.Snapshot file(String... names) {
        return new KopaTransfer.Snapshot(Arrays.asList(names), "mono-paper", "custom:#FF0007FF");
    }

    private static KopaTransfer.Snapshot read(byte[] bytes) throws IOException {
        return KopaTransfer.read(new ByteArrayInputStream(bytes));
    }

    @Test public void roundTripAccentsAndUnicodeNamesWithoutIdentifiers() throws Exception {
        KopaTransfer.Snapshot snapshot = file("projects/Élan", "Démos 🧪");
        byte[] bytes = KopaTransfer.encode(snapshot);
        KopaTransfer.Snapshot decoded = read(bytes);
        assertEquals(snapshot.workspaceNames, decoded.workspaceNames);
        assertEquals(snapshot.theme, decoded.theme);
        assertEquals(snapshot.accent, decoded.accent);
        assertArrayEquals(bytes, KopaTransfer.encode(decoded));
    }

    @Test public void mergeIsAddOnlyCaseInsensitiveAndIdempotent() {
        KlyroWorkspaceCatalog target = new KlyroWorkspaceCatalog();
        String id = target.create("Élan");
        target.create("À conserver");
        assertTrue(target.select(id));
        assertEquals(1, KopaTransfer.appendMissing(target, file("ÉLAN", "projects/Noma")));
        assertEquals(id, target.activeId());
        assertEquals("Élan", target.entries().get(1).name);
        assertEquals("À conserver", target.entries().get(2).name);
        assertEquals("projects/Noma", target.entries().get(3).name);
        assertEquals(0, KopaTransfer.appendMissing(target, file("Élan", "projects/Noma")));
        assertEquals(id, target.activeId());
    }

    @Test public void fullCatalogIsNeverReplaced() {
        KlyroWorkspaceCatalog target = new KlyroWorkspaceCatalog();
        for (int i = 1; i < KlyroWorkspaceCatalog.MAX_PROJECTS; i++) target.create("Existing " + i);
        String before = target.encode();
        String active = target.activeId();
        assertEquals(0, KopaTransfer.appendMissing(target, file("New")));
        assertEquals(before, target.encode());
        assertEquals(active, target.activeId());
    }

    @Test public void rejectsUnknownFieldsVersionsTruncatedAndTooLargeFiles() throws Exception {
        String valid = new String(KopaTransfer.encode(file()), StandardCharsets.UTF_8);
        for (String invalid : Arrays.asList(valid.replace("\t1\n", "\t99\n"),
                valid + "token\tnot-allowed\n", valid + "theme\tdark\n", valid.trim(),
                valid.replace("mono-paper", "arbitrary"), valid.replace("#FF0007FF", "#BAD"))) {
            assertThrows(IOException.class, () -> read(invalid.getBytes(StandardCharsets.UTF_8)));
        }
        assertThrows(IOException.class, () -> read(new byte[8193]));
    }

    @Test public void rejectsTraversalSpoofingAndRepeatedNames() {
        for (String name : Arrays.asList("projects/../out", "projects/a/../out", "projects//out",
                "projects/./out", "projects/a\\out", "projects/", "bad\u202Etxt", "General")) {
            assertThrows(IllegalArgumentException.class, () -> file(name));
        }
        assertThrows(IllegalArgumentException.class, () -> file("work", "WORK"));
    }

    @Test public void rejectsMalformedUtf8AndNoncanonicalPayload() throws Exception {
        String valid = new String(KopaTransfer.encode(file()), StandardCharsets.UTF_8);
        String invalidName = Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[]{(byte) 0xC0});
        for (String encoded : Arrays.asList(invalidName, "VGVzdA==", "")) {
            assertThrows(IOException.class,
                    () -> read((valid + "workspace\t" + encoded + "\n").getBytes(StandardCharsets.UTF_8)));
        }
    }

    @Test public void v2RoundTripsArgbLabelsAndCadenceWithoutChangingV1() throws Exception {
        KopaTransfer.Snapshot v2 = new KopaTransfer.Snapshot(Arrays.asList("Projets"), "dark", "cyan",
                Arrays.asList(new KopaTransfer.Favorite("#804488CC", "Mon bleu 🧪", false),
                        new KopaTransfer.Favorite("#AA445566", "", true)), "THREE_DAYS");
        byte[] bytes = KopaTransfer.encode(v2);
        KopaTransfer.Snapshot restored = read(bytes);
        assertEquals("THREE_DAYS", restored.cadence);
        assertEquals("#804488CC", restored.favorites.get(0).hex);
        assertEquals("Mon bleu 🧪", restored.favorites.get(0).label);
        assertFalse(restored.favorites.get(0).automatic);
        assertTrue(restored.favorites.get(1).automatic);
        assertArrayEquals(bytes, KopaTransfer.encode(restored));
        assertNull(read(KopaTransfer.encode(file("Other"))).cadence);
        assertTrue(read(KopaTransfer.encode(file("Other"))).favorites.isEmpty());
    }

    @Test public void colorRecordsAreCanonicalBoundedAndNotArbitraryPrefs() throws Exception {
        byte[] bytes = KopaTransfer.encode(new KopaTransfer.Snapshot(Arrays.asList("X"), "dark", "cyan",
                Arrays.asList(new KopaTransfer.Favorite("#FF0007FF", "Blue", false)), "OFF"));
        String valid = new String(bytes, StandardCharsets.UTF_8);
        for (String invalid : Arrays.asList(valid.replace("rotation\tOFF", "rotation\tEveryDay"),
                valid.replace("#FF0007FF", "#ff0007ff"), valid + "favorite\t#FF0007FF\tauto\t\n",
                valid.replace("\tnamed\tQmx1ZQ", "\tnamed\tQmx1ZQ=="),
                valid + "accent_rotation_next\t123456\n",
                valid.replace("PREFERENCES\t2", "PREFERENCES\t1"))) {
            assertThrows(IOException.class, () -> read(invalid.getBytes(StandardCharsets.UTF_8)));
        }
        assertThrows(IllegalArgumentException.class, () -> new KopaTransfer.Favorite("#FF0007FF", "bad|name", false));
        assertThrows(IllegalArgumentException.class,
                () -> new KopaTransfer.Favorite("#FF0007FF", "x".repeat(23), true));
    }
}
