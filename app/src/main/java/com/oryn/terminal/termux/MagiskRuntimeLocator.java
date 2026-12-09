package com.oryn.terminal.termux;

import java.io.File;
import java.io.IOException;

/**
 * Locates Magisk's runtime tmpfs from the Android app process.
 *
 * Magisk documents /debug_ramdisk on modern Android and /sbin on legacy
 * layouts. Some installations expose the su applet through system paths;
 * resolve those aliases back to the verified Magisk runtime when possible.
 */
public final class MagiskRuntimeLocator {
    private static final String[] FIXED_CANDIDATE_DIRECTORIES = {
            "debug_ramdisk",
            "sbin"
    };
    private static final String[] APPLET_ALIASES = {
            "system/bin/su",
            "system/xbin/su"
    };

    private MagiskRuntimeLocator() {}

    /** Returns the verified host path, or null when Magisk is unavailable. */
    public static String findMagiskTmp() {
        return findMagiskTmp(new File("/"));
    }

    /** Package-private filesystem-root overload for deterministic unit tests. */
    static String findMagiskTmp(File filesystemRoot) {
        if (filesystemRoot == null || !filesystemRoot.isDirectory()) return null;

        for (String name : FIXED_CANDIDATE_DIRECTORIES) {
            File candidate = new File(filesystemRoot, name);
            if (isMagiskRuntime(candidate)) return absolutePath(candidate);
        }

        for (String alias : APPLET_ALIASES) {
            File runtime = runtimeFromApplet(new File(filesystemRoot, alias));
            if (runtime != null) return absolutePath(runtime);
        }
        return null;
    }

    private static File runtimeFromApplet(File applet) {
        if (!applet.exists() || !applet.canExecute()) return null;
        try {
            File resolved = applet.getCanonicalFile();
            File parent = resolved.getParentFile();
            return isMagiskRuntime(parent) ? parent : null;
        } catch (IOException inaccessibleAlias) {
            return null;
        }
    }

    private static boolean isMagiskRuntime(File directory) {
        if (directory == null || !directory.isDirectory()) return false;
        File internal = new File(directory, ".magisk");
        File magisk = new File(directory, "magisk");
        File su = new File(directory, "su");
        return internal.isDirectory()
                && magisk.isFile() && magisk.canExecute()
                && su.exists() && su.canExecute();
    }

    private static String absolutePath(File directory) {
        try {
            return directory.getCanonicalPath();
        } catch (IOException inaccessiblePath) {
            return directory.getAbsolutePath();
        }
    }
}
