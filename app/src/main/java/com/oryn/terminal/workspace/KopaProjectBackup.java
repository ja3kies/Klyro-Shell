package com.oryn.terminal.workspace;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.InterruptedIOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.channels.Channels;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributeView;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Local portable project data, not a HOME backup. Both supported versions have a bounded manifest and
 * uncompressed content. No archive member can encode a symlink, permission, or executable bit.
 */
public final class KopaProjectBackup {
    private static final String MAGIC = "KOPA-PROJECT";
    private static final int TEXT_VERSION = 1;
    private static final int ANDROID_SOURCE_VERSION = 2;
    private static final int MAX_FILES = 500;
    private static final int MAX_ROWS = 2_000;
    private static final int MAX_DEPTH = 12;
    private static final int MAX_PATH = 240;
    private static final long MAX_FILE_BYTES = 32L * 1024 * 1024;
    private static final long MAX_TOTAL_BYTES = 128L * 1024 * 1024;
    private static final Set<String> ALLOWED_EXTENSIONS = new HashSet<>(Arrays.asList(
            "txt", "md", "rst", "adoc", "kt", "kts", "java", "py", "js", "jsx", "ts", "tsx",
            "rs", "go", "c", "cc", "cpp", "h", "hpp", "swift", "rb", "php", "cs", "lua", "sql",
            "html", "css", "scss"));
    private static final Set<String> BUILD_DIRS = new HashSet<>(Arrays.asList(
            "build", "dist", "out", "target", "bin", "node_modules", "vendor", "__pycache__", "secrets", "credentials"));

    private KopaProjectBackup() {}

    public static final class Entry {
        public final String path;
        public final long bytes;
        private final byte[] sha256;

        private Entry(String path, long bytes, byte[] sha256) {
            this.path = path;
            this.bytes = bytes;
            this.sha256 = sha256.clone();
        }
    }

    /** Immutable confirmation token: the exact reviewed manifest, including every content digest. */
    public static final class Preview {
        public final String suggestedProjectName;
        public final List<Entry> files;
        public final long bytes;
        public final int skippedEntries;

        private final int version;

        private Preview(int version, String project, List<Entry> files, long bytes, int skippedEntries) {
            this.version = version;
            this.suggestedProjectName = project;
            this.files = Collections.unmodifiableList(new ArrayList<>(files));
            this.bytes = bytes;
            this.skippedEntries = skippedEntries;
        }

        private boolean sameManifest(Preview other) {
            if (version != other.version || !suggestedProjectName.equals(other.suggestedProjectName) || bytes != other.bytes ||
                    skippedEntries != other.skippedEntries || files.size() != other.files.size()) return false;
            for (int i = 0; i < files.size(); i++) {
                Entry left = files.get(i);
                Entry right = other.files.get(i);
                if (!left.path.equals(right.path) || left.bytes != right.bytes ||
                        !MessageDigest.isEqual(left.sha256, right.sha256)) return false;
            }
            return true;
        }
    }

    /**
     * Export one explicitly chosen directory relative to HOME/projects. The private cache is
     * an app-controlled directory, not SAF/provider storage or a location selected in the shell.
     * Caller is responsible for closing the output. Nothing is written before the snapshot is staged.
     */
    public static Preview exportProject(Path home, String selectedProject, Path privateCache, OutputStream output)
            throws IOException {
        String[] parts = pathParts(selectedProject);
        for (String part : parts) if (sensitive(part)) throw invalid("Ineligible project directory");
        Path staging = Files.createTempDirectory(trustedDirectory(privateCache), ".kopa-export-");
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(trustedDirectory(home))) {
            if (!(stream instanceof SecureDirectoryStream)) throw invalid("Safe project reads are unavailable");
            SecureDirectoryStream<Path> root = (SecureDirectoryStream<Path>) stream;
            ExportState state = new ExportState(staging);
            try (SecureDirectoryStream<Path> projects = root.newDirectoryStream(Paths.get("projects"), LinkOption.NOFOLLOW_LINKS)) {
                collectSelected(projects, parts, 0, state);
            }
            if (state.files.isEmpty()) throw invalid("No eligible project files were found");
            state.files.sort(Comparator.comparing(entry -> entry.path));
            int version = state.files.stream().anyMatch(entry -> androidBuildSource(entry.path))
                    ? ANDROID_SOURCE_VERSION : TEXT_VERSION;
            Preview preview = new Preview(version, parts[parts.length - 1], state.files, state.total, state.skipped);
            DataOutputStream archive = new DataOutputStream(output);
            writeManifest(archive, preview);
            for (Entry entry : preview.files) {
                try (InputStream input = Files.newInputStream(staging.resolve(entry.path), LinkOption.NOFOLLOW_LINKS)) {
                    transfer(input, archive, entry.bytes, true);
                }
            }
            archive.flush();
            return preview;
        } finally {
            removeOwnedTree(staging);
        }
    }

    /** Read and verify every listed byte without writing or reserving any path. */
    public static Preview preview(InputStream source) throws IOException {
        DataInputStream input = new DataInputStream(source);
        Preview manifest = readManifest(input);
        readPayload(input, manifest, null);
        return manifest;
    }

    /**
     * Both directories must be app-controlled, non-shell roots (no SAF URI or external path).
     * Restore to a new name in `privateRestores`; publish that path to the user only on success.
     * No extraction takes place in HOME or an existing workspace.
     */
    public static Path restore(InputStream source, Preview reviewed, Path privateCache, Path privateRestores,
                               String destinationName) throws IOException {
        if (reviewed == null) throw invalid("Review the backup before restoring");
        pathParts(destinationName);
        if (destinationName.indexOf('/') >= 0 || sensitive(destinationName)) throw invalid("Invalid restore name");
        Path root = trustedDirectory(privateRestores);
        Path staging = Files.createTempDirectory(trustedDirectory(privateCache), ".kopa-restore-");
        Path target = root.resolve(destinationName);
        boolean reserved = false;
        boolean complete = false;
        try {
            DataInputStream input = new DataInputStream(source);
            Preview actual = readManifest(input);
            if (!reviewed.sameManifest(actual)) throw invalid("Backup changed since review");
            readPayload(input, actual, staging);
            interrupted();
            Files.createDirectory(target); // Atomically reserves a new name; no replacement option.
            reserved = true;
            for (Entry entry : actual.files) {
                interrupted();
                Path to = target.resolve(entry.path);
                Files.createDirectories(to.getParent());
                Files.copy(staging.resolve(entry.path), to); // NO REPLACE_EXISTING.
            }
            interrupted();
            complete = true;
            return target;
        } finally {
            try {
                removeOwnedTree(staging);
            } finally {
                if (reserved && !complete) removeOwnedTree(target);
            }
        }
    }

    private static void collectSelected(SecureDirectoryStream<Path> parent, String[] parts, int index,
                                        ExportState state) throws IOException {
        if (index == parts.length) {
            collect(parent, "", 0, state);
        } else {
            try (SecureDirectoryStream<Path> child = parent.newDirectoryStream(Paths.get(parts[index]), LinkOption.NOFOLLOW_LINKS)) {
                collectSelected(child, parts, index + 1, state);
            }
        }
    }

    private static final class ExportState {
        final Path staging;
        final List<Entry> files = new ArrayList<>();
        final ManifestPaths paths = new ManifestPaths();
        long total;
        int scanned;
        int skipped;

        ExportState(Path staging) {
            this.staging = staging;
        }
    }

    private static void collect(SecureDirectoryStream<Path> directory, String prefix, int depth, ExportState state)
            throws IOException {
        if (depth >= MAX_DEPTH) throw invalid("Project exceeds maximum folder depth");
        for (Path child : directory) {
            interrupted();
            if (++state.scanned > MAX_ROWS) throw invalid("Project contains too many entries");
            Path name = child.getFileName();
            String leaf = name.toString();
            String relative = prefix + leaf;
            try {
                pathParts(relative);
            } catch (IOException unsafePath) {
                state.skipped++;
                continue;
            }
            if (sensitive(leaf)) {
                state.skipped++;
                continue;
            }
            BasicFileAttributes attributes = directory.getFileAttributeView(
                    name, BasicFileAttributeView.class, LinkOption.NOFOLLOW_LINKS).readAttributes();
            if (attributes.isDirectory()) {
                try (SecureDirectoryStream<Path> nested = directory.newDirectoryStream(name, LinkOption.NOFOLLOW_LINKS)) {
                    collect(nested, relative + "/", depth + 1, state);
                }
            } else if (attributes.isRegularFile() && allowedFile(relative, ANDROID_SOURCE_VERSION)) {
                if (state.files.size() >= MAX_FILES || attributes.size() > MAX_FILE_BYTES ||
                        state.total + attributes.size() > MAX_TOTAL_BYTES) {
                    throw invalid("Project exceeds the backup quota");
                }
                state.paths.add(relative);
                Path staged = state.staging.resolve(relative);
                Files.createDirectories(staged.getParent());
                Set<OpenOption> options = new HashSet<>();
                options.add(StandardOpenOption.READ);
                options.add(LinkOption.NOFOLLOW_LINKS);
                byte[] sha;
                try (InputStream input = Channels.newInputStream(directory.newByteChannel(name, options));
                     OutputStream out = Files.newOutputStream(staged, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
                    sha = transfer(input, out, attributes.size(), true);
                }
                state.total += attributes.size();
                state.files.add(new Entry(relative, attributes.size(), sha));
            } else {
                state.skipped++;
            }
        }
    }

    private static void writeManifest(DataOutputStream out, Preview preview) throws IOException {
        out.writeUTF(MAGIC);
        out.writeInt(preview.version);
        out.writeUTF(preview.suggestedProjectName);
        out.writeInt(preview.skippedEntries);
        out.writeInt(preview.files.size());
        for (Entry entry : preview.files) {
            out.writeUTF(entry.path);
            out.writeLong(entry.bytes);
            out.write(entry.sha256);
        }
    }

    private static Preview readManifest(DataInputStream in) throws IOException {
        if (!MAGIC.equals(in.readUTF())) throw invalid("Unsupported project backup");
        int version = in.readInt();
        if (version != TEXT_VERSION && version != ANDROID_SOURCE_VERSION) throw invalid("Unsupported project backup");
        String project = in.readUTF();
        pathParts(project);
        if (project.indexOf('/') >= 0 || sensitive(project)) throw invalid("Invalid project name");
        int skipped = in.readInt();
        int count = in.readInt();
        if (skipped < 0 || skipped > MAX_ROWS || count < 1 || count > MAX_FILES) throw invalid("Invalid backup entry count");
        List<Entry> entries = new ArrayList<>();
        ManifestPaths paths = new ManifestPaths();
        long total = 0;
        for (int i = 0; i < count; i++) {
            interrupted();
            String path = in.readUTF();
            pathParts(path);
            if (!allowedFile(path, version)) throw invalid("Backup contains an ineligible path");
            paths.add(path);
            long length = in.readLong();
            if (length < 0 || length > MAX_FILE_BYTES || total + length > MAX_TOTAL_BYTES) throw invalid("Backup exceeds quota");
            byte[] digest = new byte[32];
            in.readFully(digest);
            total += length;
            entries.add(new Entry(path, length, digest));
        }
        return new Preview(version, project, entries, total, skipped);
    }

    private static void readPayload(DataInputStream source, Preview preview, Path staging) throws IOException {
        for (Entry entry : preview.files) {
            byte[] actual;
            if (staging == null) {
                actual = transfer(source, null, entry.bytes, false);
            } else {
                Path target = staging.resolve(entry.path);
                Files.createDirectories(target.getParent());
                try (OutputStream copy = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
                    actual = transfer(source, copy, entry.bytes, false);
                }
            }
            if (!MessageDigest.isEqual(entry.sha256, actual)) throw invalid("Project file checksum mismatch");
        }
        if (source.read() != -1) throw invalid("Unexpected data after project backup");
    }

    private static byte[] transfer(InputStream source, OutputStream output, long size, boolean checkEnd)
            throws IOException {
        MessageDigest sha;
        try {
            sha = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException(unavailable);
        }
        DigestInputStream input = new DigestInputStream(source, sha);
        byte[] buffer = new byte[8192];
        ByteBuffer encoded = ByteBuffer.allocate(buffer.length + 4);
        CharBuffer characters = CharBuffer.allocate(buffer.length + 4);
        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        long remaining = size;
        while (remaining > 0) {
            interrupted();
            int read = input.read(buffer, 0, (int) Math.min(remaining, buffer.length));
            if (read <= 0) throw invalid("Incomplete project file");
            encoded.put(buffer, 0, read);
            checkText(decoder, encoded, characters, false);
            if (output != null) output.write(buffer, 0, read);
            remaining -= read;
        }
        checkText(decoder, encoded, characters, true);
        if (checkEnd && source.read() != -1) throw invalid("Project changed while being copied");
        return sha.digest();
    }

    private static void checkText(CharsetDecoder decoder, ByteBuffer encoded, CharBuffer chars, boolean end)
            throws IOException {
        encoded.flip();
        if (!decoder.decode(encoded, chars, end).isUnderflow()) throw invalid("Project file is not UTF-8 text");
        chars.flip();
        while (chars.hasRemaining()) {
            char c = chars.get();
            if (c < 32 && c != '\t' && c != '\n' && c != '\r' || c == 127) {
                throw invalid("Project file contains binary control bytes");
            }
        }
        chars.clear();
        encoded.compact();
    }

    private static final class ManifestPaths {
        private final Map<String, String> spellings = new HashMap<>();
        private final Set<String> files = new HashSet<>();

        void add(String path) throws IOException {
            String[] parts = path.split("/");
            String original = "";
            for (int i = 0; i < parts.length; i++) {
                original = original + (i == 0 ? "" : "/") + parts[i];
                // Catch NFC/case aliases and a file used later as a directory, before extraction.
                String key = Normalizer.normalize(original, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
                boolean file = i == parts.length - 1;
                String prior = spellings.putIfAbsent(key, original);
                if (prior != null && (file || !prior.equals(original) || files.contains(key))) {
                    throw invalid("Conflicting paths in project backup");
                }
                if (file) files.add(key);
            }
        }
    }

    private static String[] pathParts(String path) throws IOException {
        if (path == null || path.isEmpty() || path.length() > MAX_PATH) throw invalid("Invalid project path");
        String[] parts = path.split("/", -1);
        if (parts.length > MAX_DEPTH) throw invalid("Project path exceeds depth limit");
        for (String part : parts) {
            if (part.isEmpty() || part.length() > 80 || !part.equals(part.trim()) || part.endsWith(".") ||
                    part.codePoints().anyMatch(c -> Character.isISOControl(c) || Character.getType(c) == Character.FORMAT ||
                            Character.getType(c) == Character.SURROGATE ||
                            Character.getType(c) == Character.LINE_SEPARATOR ||
                            Character.getType(c) == Character.PARAGRAPH_SEPARATOR ||
                            "\\:*?\"<>|".indexOf(c) >= 0)) throw invalid("Invalid project path component");
        }
        return parts;
    }

    private static boolean sensitive(String leaf) {
        String name = leaf.toLowerCase(Locale.ROOT);
        if (name.startsWith(".") || BUILD_DIRS.contains(name)) return true;
        String stem = name.split("\\.", 2)[0];
        return stem.equals("con") || stem.equals("prn") || stem.equals("nul") || stem.equals("aux") ||
                stem.matches("(?:com|lpt)[1-9]") || name.contains("credential") ||
                name.contains("password") || name.contains("secret") || name.contains("token") ||
                name.startsWith("id_rsa") || name.startsWith("id_ed25519") || name.contains("private_key");
    }

    private static boolean allowedFile(String path, int version) {
        String[] parts = path.split("/");
        for (String part : parts) if (sensitive(part)) return false;
        String leaf = parts[parts.length - 1];
        int dot = leaf.lastIndexOf('.');
        return (dot >= 0 && ALLOWED_EXTENSIONS.contains(leaf.substring(dot + 1).toLowerCase(Locale.ROOT))) ||
                (version == ANDROID_SOURCE_VERSION && androidBuildSource(path));
    }

    /** Closed allowlist of Android build inputs. XML is carried as inert UTF-8 bytes, not parsed. */
    private static boolean androidBuildSource(String path) {
        if (path.equals("gradle/libs.versions.toml")) return true;
        String[] parts = path.split("/");
        for (int i = 0; i + 2 < parts.length; i++) {
            if (!parts[i].equals("src")) continue;
            if (i + 2 == parts.length - 1 && parts[i + 2].equals("AndroidManifest.xml")) return true;
            if (i + 4 == parts.length - 1 && parts[i + 2].equals("res") &&
                    parts[i + 3].matches("[a-z][A-Za-z0-9+_-]*") &&
                    parts[i + 4].matches("[a-z][a-z0-9_]*\\.xml")) return true;
        }
        return false;
    }

    private static Path trustedDirectory(Path path) throws IOException {
        Path expected = path.toAbsolutePath().normalize();
        if (!Files.isDirectory(expected, LinkOption.NOFOLLOW_LINKS) || !expected.equals(expected.toRealPath())) {
            throw invalid("Backup location must be a private, non-linked directory");
        }
        return expected;
    }

    private static void interrupted() throws IOException {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException("Backup transfer interrupted");
    }

    private static void removeOwnedTree(Path root) throws IOException {
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : (Iterable<Path>) paths.sorted(Comparator.reverseOrder())::iterator) {
                Files.deleteIfExists(path);
            }
        }
    }

    private static IOException invalid(String message) {
        return new IOException(message);
    }
}
