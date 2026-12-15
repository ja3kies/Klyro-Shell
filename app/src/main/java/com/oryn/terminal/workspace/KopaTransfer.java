package com.oryn.terminal.workspace;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Versioned, allowlisted portable data. Neither app IDs nor Android settings files are portable. */
public final class KopaTransfer {
    private static final String HEADER = "KOPA-PREFERENCES\t1\n";
    private static final int MAX_BYTES = 8192;
    private static final List<String> THEMES = Arrays.asList(
            "system", "light", "dark", "mono-contrast", "mono-black", "mono-paper");
    private static final List<String> ACCENTS = Arrays.asList(
            "lime", "cyan", "coral", "orchid", "wine", "citron", "berry");
    private KopaTransfer() {}

    public static final class Snapshot {
        public final List<String> workspaceNames;
        public final String theme;
        public final String accent;

        public Snapshot(List<String> workspaceNames, String theme, String accent) {
            if (workspaceNames.size() >= KlyroWorkspaceCatalog.MAX_PROJECTS ||
                    !THEMES.contains(theme) || !(ACCENTS.contains(accent) || accent.matches("custom:#[0-9A-F]{8}"))) {
                throw new IllegalArgumentException("Invalid migration preferences");
            }
            Set<String> unique = new HashSet<>();
            unique.add("general");
            for (String name : workspaceNames) {
                if (!isPortableWorkspaceName(name) || !unique.add(name.toLowerCase(Locale.ROOT))) {
                    throw new IllegalArgumentException("Invalid migration workspace");
                }
            }
            this.workspaceNames = Collections.unmodifiableList(new ArrayList<>(workspaceNames));
            this.theme = theme;
            this.accent = accent;
        }
    }

    /** Catalog sanitation is necessary, but imported project paths must also be safe shell-start paths. */
    public static boolean isPortableWorkspaceName(String name) {
        if (name == null || name.isEmpty() || !name.equals(KlyroWorkspaceCatalog.cleanName(name))) return false;
        if (!name.startsWith("projects/")) return true;
        for (String component : name.split("/", -1)) {
            if (component.trim().isEmpty() || component.equals(".") || component.equals("..") ||
                    component.indexOf('\\') >= 0) return false;
        }
        return true;
    }

    public static byte[] encode(Snapshot snapshot) {
        StringBuilder text = new StringBuilder(HEADER)
                .append("theme\t").append(snapshot.theme).append('\n')
                .append("accent\t").append(snapshot.accent).append('\n');
        for (String name : snapshot.workspaceNames) {
            text.append("workspace\t").append(Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(name.getBytes(StandardCharsets.UTF_8))).append('\n');
        }
        return text.toString().getBytes(StandardCharsets.UTF_8);
    }

    public static Snapshot read(InputStream input) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[1024];
        while (true) {
            int read = input.read(buffer);
            if (read < 0) break;
            if (read == 0 || bytes.size() + read > MAX_BYTES) throw new IOException("Invalid migration length");
            bytes.write(buffer, 0, read);
        }
        String text = utf8(bytes.toByteArray());
        if (!text.startsWith(HEADER) || !text.endsWith("\n")) throw new IOException("Unsupported migration file");
        String[] lines = text.substring(HEADER.length()).split("\n", -1);
        if (lines.length < 3 || lines.length > KlyroWorkspaceCatalog.MAX_PROJECTS + 2 ||
                !lines[0].startsWith("theme\t") || !lines[1].startsWith("accent\t")) {
            throw new IOException("Invalid migration file");
        }
        List<String> names = new ArrayList<>();
        try {
            for (int i = 2; i < lines.length - 1; i++) {
                if (!lines[i].startsWith("workspace\t")) throw new IOException("Unexpected migration field");
                String encoded = lines[i].substring("workspace\t".length());
                byte[] raw = Base64.getUrlDecoder().decode(encoded);
                if (raw.length > 128 ||
                        !Base64.getUrlEncoder().withoutPadding().encodeToString(raw).equals(encoded)) {
                    throw new IOException("Invalid migration workspace");
                }
                names.add(utf8(raw));
            }
            return new Snapshot(names, lines[0].substring(6), lines[1].substring(7));
        } catch (IllegalArgumentException ex) {
            throw new IOException("Invalid migration file", ex);
        }
    }

    private static String utf8(byte[] bytes) throws IOException {
        return StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString();
    }

    /** Append missing names to a destination copy; no replace, deletion, or active-workspace switch. */
    public static int appendMissing(KlyroWorkspaceCatalog destination, Snapshot snapshot) {
        String active = destination.activeId();
        int added = 0;
        for (String name : snapshot.workspaceNames) {
            if (destination.create(name) != null) added++;
        }
        destination.select(active);
        return added;
    }
}
