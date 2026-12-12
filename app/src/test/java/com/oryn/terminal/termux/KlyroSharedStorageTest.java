package com.oryn.terminal.termux;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

public class KlyroSharedStorageTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test public void setupIsIdempotentAndDoesNotReplaceAnyUserFileOrLink() throws Exception {
        File home = temp.newFolder();
        Path storage = Files.createDirectory(home.toPath().resolve("storage"));
        Path existing = Files.write(storage.resolve("music"), new byte[]{9});
        Files.createSymbolicLink(storage.resolve("pictures"), new File("/original/pictures").toPath());
        assertFalse(KlyroSharedStorage.createHomeLinks(home));
        assertEquals("/mnt/klyro-shared/Download", Files.readSymbolicLink(storage.resolve("downloads")).toString());
        assertEquals("/mnt/klyro-shared", Files.readSymbolicLink(storage.resolve("shared")).toString());
        assertEquals("/mnt/klyro-shared/Android/Downloads",
                Files.readSymbolicLink(storage.resolve("android-downloads")).toString());
        assertEquals("/original/pictures", Files.readSymbolicLink(storage.resolve("pictures")).toString());
        assertArrayEquals(new byte[]{9}, Files.readAllBytes(existing));
        assertFalse(KlyroSharedStorage.createHomeLinks(home));
    }

    @Test public void linkedStorageDirectoryIsNeverTraversed() throws Exception {
        File home = temp.newFolder();
        File elsewhere = temp.newFolder();
        Files.createSymbolicLink(home.toPath().resolve("storage"), elsewhere.toPath());
        assertFalse(KlyroSharedStorage.createHomeLinks(home));
        assertEquals(0, elsewhere.list().length);
    }

    @Test public void onePrimaryMountOnlyWhenAnAbsoluteSourceIsProvided() {
        ArrayList<String> args = new ArrayList<>();
        KlyroSharedStorage.addInteractiveBind(args, null);
        KlyroSharedStorage.addInteractiveBind(args, new File("relative"));
        assertTrue(args.isEmpty());
        KlyroSharedStorage.addInteractiveBind(args, new File("/host/primary"));
        assertEquals(List.of("-b", "/host/primary:/mnt/klyro-shared"), args);
    }
}
