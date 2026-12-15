package com.oryn.terminal.updates;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

/** The Package Installer receives only regular files in Klyro's dedicated private update cache. */
final class UpdateCachePolicy {
    private UpdateCachePolicy() {}

    static File prepare(File appCache) throws IOException {
        Path directory = root(appCache);
        if (!Files.exists(directory, LinkOption.NOFOLLOW_LINKS)) Files.createDirectories(directory);
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Update cache is not a private directory");
        }
        return directory.toFile();
    }

    static boolean isPrivateApk(File appCache, File file) {
        try {
            Path directory = root(appCache);
            Path candidate = file.toPath().toAbsolutePath();
            return directory.equals(candidate.getParent())
                    && Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)
                    && file.getName().endsWith(".apk")
                    && Files.isRegularFile(candidate, LinkOption.NOFOLLOW_LINKS);
        } catch (IOException | SecurityException unavailable) {
            return false;
        }
    }

    private static Path root(File appCache) throws IOException {
        return appCache.getCanonicalFile().toPath().resolve("updates");
    }
}
