package com.oryn.terminal.updates;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

public class UpdateCachePolicyTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test public void acceptsOnlyRegularApksDirectlyInsideAppUpdateCache() throws Exception {
        File root = temp.getRoot();
        File cache = UpdateCachePolicy.prepare(root);
        File valid = new File(cache, "update-12.apk");
        Files.write(valid.toPath(), new byte[]{1, 2, 3});
        assertTrue(UpdateCachePolicy.isPrivateApk(root, valid));
        File outside = temp.newFile("outside.apk");
        assertFalse(UpdateCachePolicy.isPrivateApk(root, outside));
        assertFalse(UpdateCachePolicy.isPrivateApk(root, new File(cache, "missing.apk")));
        File text = new File(cache, "update.txt");
        Files.write(text.toPath(), new byte[]{1});
        assertFalse(UpdateCachePolicy.isPrivateApk(root, text));
    }

    @Test public void refusesSymbolicLinkFilesAndDirectories() throws Exception {
        File root = temp.newFolder("app-cache");
        File outside = temp.newFolder("other");
        var alias = new File(root, "updates").toPath();
        Files.createSymbolicLink(alias, outside.toPath());
        assertThrows(IOException.class, () -> UpdateCachePolicy.prepare(root));
        assertFalse(UpdateCachePolicy.isPrivateApk(root, new File(alias.toFile(), "linked.apk")));
        Files.delete(alias);
        var directory = UpdateCachePolicy.prepare(root);
        File real = temp.newFile("other.apk");
        var linkedApk = new File(directory, "redirect.apk").toPath();
        Files.createSymbolicLink(linkedApk, real.toPath());
        assertFalse(UpdateCachePolicy.isPrivateApk(root, linkedApk.toFile()));
    }

    @Test public void detectsCacheNameOccupiedByAFile() throws Exception {
        File root = temp.newFolder("cache");
        Files.write(new File(root, "updates").toPath(), new byte[]{1});
        assertThrows(IOException.class, () -> UpdateCachePolicy.prepare(root));
    }
}
