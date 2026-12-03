package com.oryn.terminal.plugins;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class KlyroInstallablePolicy {
    private static final List<String> PACKAGES = Arrays.asList("ripgrep", "jq", "tree", "file", "nano");

    private KlyroInstallablePolicy() {}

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
