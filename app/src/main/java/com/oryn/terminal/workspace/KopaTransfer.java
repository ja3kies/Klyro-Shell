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
    private static final String V1 = "KOPA-PREFERENCES\t1\n";
    private static final String V2 = "KOPA-PREFERENCES\t2\n";
    private static final java.util.regex.Pattern ARGB = java.util.regex.Pattern.compile("#[0-9A-F]{8}");
    private static final int MAX_FAVORITES = 32;
    private static final List<String> CADENCES = Arrays.asList("OFF", "HOURLY", "THREE_DAYS", "REOPEN");
    private static final int MAX_BYTES = 8192;
    private static final List<String> THEMES = Arrays.asList(
            "system", "light", "dark", "mono-contrast", "mono-black", "mono-paper");
    private static final List<String> ACCENTS = Arrays.asList(
            "lime", "cyan", "coral", "orchid", "wine", "citron", "berry");
    private KopaTransfer() {}

    public static final class Favorite {
        public final String hex;
        public final String label;
        public final boolean automatic;

        public Favorite(String hex, String label, boolean automatic) {
            if (hex == null || !ARGB.matcher(hex).matches() || label == null ||
                    (!automatic && label.isEmpty()) ||
                    !label.equals(label.trim()) || label.codePointCount(0, label.length()) > 22 ||
                    label.codePoints().anyMatch(c -> c == '|' || Character.isISOControl(c) ||
                            Character.getType(c) == Character.SURROGATE ||
                            Character.getType(c) == Character.LINE_SEPARATOR ||
                            Character.getType(c) == Character.PARAGRAPH_SEPARATOR)) {
                throw new IllegalArgumentException("Invalid portable saved color");
            }
            this.hex = hex;
            this.label = label;
            this.automatic = automatic;
        }
    }

    public static final class Snapshot {
        public final List<String> workspaceNames;
        public final String theme;
        public final String accent;
        public final List<Favorite> favorites;
        public final String cadence;

        public Snapshot(List<String> workspaceNames, String theme, String accent) {
            this(workspaceNames, theme, accent, Collections.emptyList(), null);
        }

        public Snapshot(List<String> workspaceNames, String theme, String accent,
                        List<Favorite> favorites, String cadence) {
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
            if (favorites.size() > MAX_FAVORITES || (cadence != null && !CADENCES.contains(cadence))) {
                throw new IllegalArgumentException("Invalid portable color preferences");
            }
            Set<String> colors = new HashSet<>();
            for (Favorite favorite : favorites) {
                if (favorite == null || !colors.add(favorite.hex)) {
                    throw new IllegalArgumentException("Repeated portable saved color");
                }
            }
            this.favorites = Collections.unmodifiableList(new ArrayList<>(favorites));
            this.cadence = cadence;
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
        boolean appearance = snapshot.cadence != null || !snapshot.favorites.isEmpty();
        StringBuilder text = new StringBuilder(appearance ? V2 : V1)
                .append("theme\t").append(snapshot.theme).append('\n')
                .append("accent\t").append(snapshot.accent).append('\n');
        if (appearance) {
            text.append("rotation\t").append(snapshot.cadence == null ? "-" : snapshot.cadence).append('\n');
        }
        for (String name : snapshot.workspaceNames) {
            text.append("workspace\t").append(portableText(name)).append('\n');
        }
        for (Favorite favorite : snapshot.favorites) {
            text.append("favorite\t").append(favorite.hex).append('\t')
                    .append(favorite.automatic ? "auto" : "named").append('\t')
                    .append(portableText(favorite.label)).append('\n');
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
        boolean v2 = text.startsWith(V2);
        String header = v2 ? V2 : V1;
        if (!text.startsWith(header) || !text.endsWith("\n")) throw new IOException("Unsupported migration file");
        String[] lines = text.substring(header.length()).split("\n", -1);
        int start = v2 ? 3 : 2;
        if (lines.length < start + 1 || lines.length > KlyroWorkspaceCatalog.MAX_PROJECTS + start +
                (v2 ? MAX_FAVORITES : 0) || !lines[0].startsWith("theme\t") ||
                !lines[1].startsWith("accent\t") || (v2 && !lines[2].startsWith("rotation\t"))) {
            throw new IOException("Invalid migration file");
        }
        String cadence = v2 ? lines[2].substring(9) : null;
        if ("-".equals(cadence)) cadence = null;
        List<String> names = new ArrayList<>();
        List<Favorite> colors = new ArrayList<>();
        try {
            for (int i = start; i < lines.length - 1; i++) {
                String line = lines[i];
                if (line.startsWith("workspace\t") && colors.isEmpty()) {
                    names.add(readPortableText(line.substring(10), 128));
                } else if (v2 && line.startsWith("favorite\t")) {
                    String[] fields = line.split("\t", -1);
                    if (fields.length != 4 || !(fields[2].equals("auto") || fields[2].equals("named"))) {
                        throw new IOException("Invalid saved color");
                    }
                    colors.add(new Favorite(fields[1], readPortableText(fields[3], 88), fields[2].equals("auto")));
                } else throw new IOException("Unexpected migration field");
            }
            Snapshot snapshot = new Snapshot(names, lines[0].substring(6), lines[1].substring(7), colors, cadence);
            if (v2 && !text.equals(new String(encode(snapshot), StandardCharsets.UTF_8))) {
                throw new IOException("Noncanonical migration file");
            }
            return snapshot;
        } catch (IllegalArgumentException ex) {
            throw new IOException("Invalid migration file", ex);
        }
    }

    private static String portableText(String value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String readPortableText(String encoded, int limit) throws IOException {
        byte[] raw = Base64.getUrlDecoder().decode(encoded);
        if (raw.length > limit || !Base64.getUrlEncoder().withoutPadding().encodeToString(raw).equals(encoded)) {
            throw new IOException("Invalid portable text");
        }
        return utf8(raw);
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
