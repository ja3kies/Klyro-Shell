package com.oryn.terminal.plugins;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class KlyroInstallablePolicy {
    private static final List<String> PACKAGES = Arrays.asList("ripgrep", "jq", "tree", "file", "nano");

    // A confirmed process may outlive its Activity; runtime replacement must not race it.
    private static final java.util.concurrent.atomic.AtomicBoolean PACKAGE_WRITE =
            new java.util.concurrent.atomic.AtomicBoolean();

    private KlyroInstallablePolicy() {}

    public static boolean tryBeginPackageWrite() { return PACKAGE_WRITE.compareAndSet(false, true); }
    public static boolean packageWriteInProgress() { return PACKAGE_WRITE.get(); }
    public static void endPackageWrite() { PACKAGE_WRITE.set(false); }

    public static List<String> packageInstall(String id) {
        if (!PACKAGES.contains(id)) throw new IllegalArgumentException("Package is not in the Klyro catalog.");
        return Arrays.asList("install", "-y", id);
    }

    public static Map<String, String> installedVersions(String output) {
        Map<String, String> versions = new LinkedHashMap<>();
        for (String line : output.split("\\r?\\n")) {
            String[] fields = line.split("\\t", -1);
            if (fields.length == 3 && fields[1].equals("installed") && !fields[2].trim().isEmpty()) {
                versions.put(fields[0].split(":", 2)[0], fields[2]);
            }
        }
        return versions;
    }

}
