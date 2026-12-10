package com.oryn.terminal.root;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/** Finds Magisk from the Android process, never from inside Klyro PRoot. */
public final class MagiskRootLocator {
    private static final int MAX_COMMAND_OUTPUT = 4096;

    public interface FileSystem {
        boolean isExecutable(String path);
        boolean isDirectory(String path);
        boolean exists(String path);
        String[] list(String directory);
    }

    public static final class Runtime {
        public final String suPath;
        public final String magiskTmp;

        public Runtime(String suPath, String magiskTmp) {
            this.suPath = suPath;
            this.magiskTmp = magiskTmp;
        }
    }

    private static final String[] KNOWN_ROOTS = {
            "/debug_ramdisk", "/sbin", "/su", "/magisk", "/magisk/.core",
            "/system/sbin", "/system/bin", "/system/xbin", "/system/vendor",
            "/su/bin", "/su/xbin", "/su/sbin", "/data/adb/magisk"
    };
    private static final String[] KNOWN_SU = {
            "/system/xbin/su", "/system/bin/su", "/system/sbin/su",
            "/su/bin/su", "/su/xbin/su", "/su/sbin/su", "/sbin/su",
            "/sbin/bin/su", "/sbin/.magisk/busybox/su", "/debug_ramdisk/su",
            "/magisk/.core/bin/su", "/system/vendor/bin/su"
    };
    private static final String[] KNOWN_MAGISK = {
            "/sbin/magisk", "/sbin/resetprop", "/debug_ramdisk/magisk",
            "/system/bin/magisk", "/system/xbin/magisk", "/system/vendor/bin/magisk",
            "/data/adb/magisk/magisk", "/magisk/magisk"
    };

    private MagiskRootLocator() {}

    public static Runtime detect() {
        FileSystem files = new AndroidFileSystem();
        Map<String, String> environment = System.getenv();
        String envMagiskTmp = environment.get("MAGISKTMP");
        String path = environment.getOrDefault("PATH", "");

        Set<String> roots = new LinkedHashSet<>();
        String magiskExecutable = findMagisk(files, path, envMagiskTmp);
        String magiskPathOutput = queryMagiskPath(magiskExecutable);
        List<String> devRoots = scanDevForMagisk(files, "/dev");
        String discoveredTmp = cleanAbsolutePath(magiskPathOutput);
        if (discoveredTmp != null) roots.add(discoveredTmp);
        if (cleanAbsolutePath(envMagiskTmp) != null) roots.add(cleanAbsolutePath(envMagiskTmp));
        roots.addAll(devRoots);
        roots.addAll(scanDevDirectories(files, "/dev"));
        roots.addAll(java.util.Arrays.asList(KNOWN_ROOTS));
        // Magisk's own `magisk --path` result wins, but never requires /sbin or /debug_ramdisk.

        String su = findSu(files, roots, java.util.Arrays.asList(KNOWN_SU));
        if (su == null) return null;
        String magiskTmp = discoveredTmp;
        if (magiskTmp == null && cleanAbsolutePath(envMagiskTmp) != null)
            magiskTmp = cleanAbsolutePath(envMagiskTmp);
        if (magiskTmp == null) magiskTmp = inferMagiskTmp(su);
        if (magiskTmp == null && !devRoots.isEmpty()) magiskTmp = devRoots.get(0);
        return new Runtime(su, magiskTmp == null ? "" : magiskTmp);
    }

    /** Testable root discovery; callers provide Android-host filesystem results. */
    public static List<String> magiskRoots(
            FileSystem files, String envMagiskTmp, String magiskPathOutput,
            Collection<String> knownRoots, String devDirectory) {
        Set<String> roots = new LinkedHashSet<>();
        String discovered = cleanAbsolutePath(magiskPathOutput);
        String environment = cleanAbsolutePath(envMagiskTmp);
        if (discovered != null) roots.add(discovered);
        if (environment != null) roots.add(environment);
        roots.addAll(scanDevForMagisk(files, devDirectory));
        if (knownRoots != null) roots.addAll(knownRoots);
        return Collections.unmodifiableList(new ArrayList<>(roots));
    }

    /** Finds `su` in dynamic Magisk tmpfs roots before legacy hard-coded locations. */
    public static String findSu(FileSystem files, Collection<String> magiskRoots, Collection<String> knownSu) {
        if (files == null) return null;
        List<String> candidates = new ArrayList<>();
        if (magiskRoots != null) {
            for (String root : magiskRoots) {
                String clean = cleanAbsolutePath(root);
                if (clean == null) continue;
                candidates.add(join(clean, "su"));
                candidates.add(join(clean, "bin/su"));
                candidates.add(join(clean, ".magisk/su"));
                candidates.add(join(clean, ".magisk/bin/su"));
                // Some Magisk builds expose `su` under a discovered tmpfs child.
                candidates.add(join(clean, "su/bin/su"));
            }
        }
        if (knownSu != null) candidates.addAll(knownSu);
        Set<String> checked = new LinkedHashSet<>();
        for (String candidate : candidates) {
            String clean = cleanAbsolutePath(candidate);
            if (clean == null || !checked.add(clean)) continue;
            if (files.isExecutable(clean)) return clean;
        }
        return null;
    }

    /** Check every dynamic /dev child, not only directories whose name mentions Magisk. */
    public static List<String> scanDevDirectories(FileSystem files, String devDirectory) {
        if (files == null) return Collections.emptyList();
        String root = cleanAbsolutePath(devDirectory);
        if (root == null || !files.isDirectory(root)) return Collections.emptyList();
        String[] names;
        try { names = files.list(root); } catch (RuntimeException error) { return Collections.emptyList(); }
        if (names == null) return Collections.emptyList();
        List<String> output = new ArrayList<>();
        output.add(root);
        for (String name : names) {
            if (name == null || name.isEmpty() || name.equals(".") || name.equals("..")) continue;
            if (name.indexOf('/') >= 0 || name.indexOf('\0') >= 0) continue;
            String child = join(root, name);
            if (files.isDirectory(child)) output.add(child);
        }
        return output;
    }

    public static List<String> scanDevForMagisk(FileSystem files, String devDirectory) {
        if (files == null) return Collections.emptyList();
        String root = cleanAbsolutePath(devDirectory);
        if (root == null || !files.isDirectory(root)) return Collections.emptyList();
        String[] names;
        try { names = files.list(root); } catch (RuntimeException error) { return Collections.emptyList(); }
        if (names == null) return Collections.emptyList();
        List<String> output = new ArrayList<>();
        for (String name : names) {
            if (name == null || name.isEmpty() || name.equals(".") || name.equals("..")) continue;
            if (name.indexOf('/') >= 0 || name.indexOf('\0') >= 0) continue;
            String lower = name.toLowerCase(Locale.ROOT);
            if (!lower.contains("magisk") && !lower.equals(".magisk")) continue;
            String child = join(root, name);
            output.add(child);
            if (files.isDirectory(join(child, ".magisk"))) output.add(join(child, ".magisk"));
        }
        return output;
    }

    public static String cleanAbsolutePath(String value) {
        if (value == null) return null;
        String cleaned = value.trim();
        if (cleaned.isEmpty() || cleaned.indexOf('\0') >= 0
                || cleaned.indexOf('\n') >= 0 || cleaned.indexOf('\r') >= 0
                || !cleaned.startsWith("/") || cleaned.equals("/")) return null;
        // A shell is never involved, but reject traversal rather than normalizing untrusted output.
        for (String part : cleaned.split("/")) if (part.equals("..")) return null;
        return cleaned.endsWith("/") && cleaned.length() > 1
                ? cleaned.substring(0, cleaned.length() - 1) : cleaned;
    }

    private static String inferMagiskTmp(String su) {
        String clean = cleanAbsolutePath(su);
        if (clean == null) return null;
        int slash = clean.lastIndexOf('/');
        if (slash <= 0) return null;
        String name = clean.substring(slash + 1);
        if (!name.equals("su")) return null;
        String parent = clean.substring(0, slash);
        int parentSlash = parent.lastIndexOf('/');
        if (parentSlash > 0 && parent.substring(parentSlash + 1).equals("bin"))
            parent = parent.substring(0, parentSlash);
        return parent;
    }

    private static String findMagisk(FileSystem files, String path, String envMagiskTmp) {
        List<String> candidates = new ArrayList<>();
        String[] pathParts = (path == null ? "" : path).split(File.pathSeparator, -1);
        for (String directory : pathParts) {
            String clean = cleanAbsolutePath(directory);
            if (clean != null) candidates.add(join(clean, "magisk"));
        }
        List<String> scanned = scanDevForMagisk(files, "/dev");
        for (String root : scanned) {
            candidates.add(join(root, "magisk"));
            candidates.add(join(root, ".magisk/magisk"));
        }
        String tmp = cleanAbsolutePath(envMagiskTmp);
        if (tmp != null) candidates.add(join(tmp, "magisk"));
        candidates.addAll(java.util.Arrays.asList(KNOWN_MAGISK));
        for (String candidate : candidates) {
            String clean = cleanAbsolutePath(candidate);
            if (clean != null && files.isExecutable(clean)) return clean;
        }
        return null;
    }

    private static String queryMagiskPath(String magiskExecutable) {
        if (magiskExecutable == null) return null;
        Process process = null;
        try {
            ProcessBuilder builder = new ProcessBuilder(magiskExecutable, "--path");
            builder.redirectErrorStream(false);
            // No root request: `magisk --path` only prints Magisk's tmpfs location.
            process = builder.start();
            boolean finished = process.waitFor(1500, TimeUnit.MILLISECONDS);
            if (!finished) return null;
            if (process.exitValue() != 0) return null;
            String output = readBounded(process.getInputStream());
            return output == null ? null : output.trim();
        } catch (IOException | InterruptedException | RuntimeException error) {
            if (error instanceof InterruptedException) Thread.currentThread().interrupt();
            return null;
        } finally {
            if (process != null && process.isAlive()) process.destroyForcibly();
            if (process != null) {
                try { process.getInputStream().close(); } catch (IOException ignored) {}
                try { process.getErrorStream().close(); } catch (IOException ignored) {}
                try { process.getOutputStream().close(); } catch (IOException ignored) {}
            }
        }
    }

    private static String readBounded(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[512];
        int count;
        int total = 0;
        while ((count = input.read(buffer)) != -1) {
            int accepted = Math.min(count, MAX_COMMAND_OUTPUT - total);
            if (accepted <= 0) break;
            output.write(buffer, 0, accepted);
            total += accepted;
            if (total >= MAX_COMMAND_OUTPUT) break;
        }
        return output.toString(StandardCharsets.UTF_8.name());
    }

    private static String join(String root, String child) {
        return root.endsWith("/") ? root + child : root + "/" + child;
    }

    private static final class AndroidFileSystem implements FileSystem {
        public boolean isExecutable(String path) {
            try { File file = new File(path); return file.isFile() && file.canExecute(); }
            catch (RuntimeException error) { return false; }
        }
        public boolean isDirectory(String path) {
            try { return new File(path).isDirectory(); } catch (RuntimeException error) { return false; }
        }
        public boolean exists(String path) {
            try { return new File(path).exists(); } catch (RuntimeException error) { return false; }
        }
        public String[] list(String directory) {
            try {
                String[] result = new File(directory).list();
                return result == null ? new String[0] : result;
            } catch (RuntimeException error) { return new String[0]; }
        }
    }
}
