package com.oryn.terminal.termux;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;

/** Optional direct access, distinct from a document picker grant. */
public final class KlyroSharedStorage {
    private static final String VIRTUAL_PRIMARY = "/mnt/klyro-shared";
    private static final String[][] LINKS = {
            {"shared", ""}, {"downloads", "Download"},
            {"android-downloads", "Android/Downloads"}, {"documents", "Documents"},
            {"dcim", "DCIM"}, {"pictures", "Pictures"}, {"music", "Music"}, {"movies", "Movies"}
    };

    private KlyroSharedStorage() {}

    public static boolean supported() {
        return Build.VERSION.SDK_INT <= 28 || Build.VERSION.SDK_INT >= 30;
    }

    public static boolean permissionGranted(Context context) {
        if (Build.VERSION.SDK_INT >= 30) return Environment.isExternalStorageManager();
        return Build.VERSION.SDK_INT <= 28
                && context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
                && context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    public static Intent manageAccessIntent(Context context) {
        return new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.fromParts("package", context.getPackageName(), null));
    }

    @SuppressWarnings("deprecation") // Direct primary mount is used only after Android's explicit grant.
    public static File primaryIfGranted(Context context) {
        if (!permissionGranted(context) || !Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState())) {
            return null;
        }
        try {
            File primary = Environment.getExternalStorageDirectory().getCanonicalFile();
            return primary.isDirectory() && primary.canRead() ? primary : null;
        } catch (IOException | SecurityException inaccessible) {
            return null;
        }
    }

    static void addInteractiveBind(List<String> args, File primary) {
        if (primary == null || !primary.isAbsolute() || primary.getPath().contains(":")) return;
        args.add("-b");
        args.add(primary.getPath() + ":" + VIRTUAL_PRIMARY);
    }

    /** Never replaces any link, directory or file already owned by the user. */
    public static boolean createHomeLinks(File home) throws IOException {
        File base = home.getCanonicalFile();
        Path directory = base.toPath().resolve("storage");
        if (Files.notExists(directory, LinkOption.NOFOLLOW_LINKS)) {
            try {
                Files.createDirectory(directory);
            } catch (java.nio.file.FileAlreadyExistsException createdByOtherSession) {
                // Check the winning directory below.
            }
        }
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)
                || !directory.toFile().getCanonicalFile().getParentFile().equals(base)) {
            return false;
        }
        boolean allOwnedLinksPresent = true;
        for (String[] link : LINKS) {
            Path name = directory.resolve(link[0]);
            Path destination = new File(VIRTUAL_PRIMARY, link[1]).toPath();
            try {
                Files.createSymbolicLink(name, destination);
            } catch (java.nio.file.FileAlreadyExistsException existing) {
                allOwnedLinksPresent &= Files.isSymbolicLink(name) && Files.readSymbolicLink(name).equals(destination);
            }
        }
        return allOwnedLinksPresent;
    }
}
