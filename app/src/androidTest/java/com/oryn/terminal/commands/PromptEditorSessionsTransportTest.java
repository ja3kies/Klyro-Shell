package com.oryn.terminal.commands;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import android.content.Context;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class PromptEditorSessionsTransportTest {
    @Test public void fileObserverRecordsOnlyOptedInEventsAndInvalidatesOnClear() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Path prefix = Files.createTempDirectory(context.getCacheDir().toPath(), "prompt-prefix-");
        Files.createDirectory(prefix.resolve("tmp"));
        PromptEditorSessions.setEnabled(context, false);
        PromptEditorSessions.clear(context);
        try {
            assertNull(PromptEditorSessions.openIfEnabled(context, prefix.toFile(), "fixture"));
            PromptEditorSessions.setEnabled(context, true);
            try (var handle = PromptEditorSessions.openIfEnabled(context, prefix.toFile(), "fixture")) {
                assertNotNull(handle);
                Path dir = handle.directory().toPath();
                assertTrue(Files.isRegularFile(prefix.resolve("libexec/klyro-prompt/start.bash")));
                assertTrue(Files.isRegularFile(prefix.resolve("libexec/klyro-prompt/engine/ble.sh")));
                List<String> initial = Files.readAllLines(dir.resolve("snapshot"));
                String epoch = initial.get(0);
                write(dir, epoch, "git log");
                waitForRevision(dir, initial.get(1));
                String second = Files.readAllLines(dir.resolve("snapshot")).get(1);
                write(dir, epoch, "git log");
                waitForRevision(dir, second);
                assertTrue(Files.readAllLines(dir.resolve("snapshot")).contains("git log"));
                PromptEditorSessions.clear(context);
                List<String> cleared = Files.readAllLines(dir.resolve("snapshot"));
                assertNotEquals(epoch, cleared.get(0));
                assertFalse(cleared.contains("git log"));
                PromptEditorSessions.setEnabled(context, false);
                assertEquals(java.util.Collections.singletonList("-"), Files.readAllLines(dir.resolve("snapshot")));
            }
        } finally {
            PromptEditorSessions.setEnabled(context, false);
            PromptEditorSessions.clear(context);
        }
    }

    @Test public void integrationScriptsRefreshWithoutReplacingThePinnedEngine() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Path prefix = Files.createTempDirectory(context.getCacheDir().toPath(), "prompt-prefix-");
        Files.createDirectory(prefix.resolve("tmp"));
        PromptEditorSessions.setEnabled(context, false);
        PromptEditorSessions.clear(context);
        try {
            PromptEditorSessions.setEnabled(context, true);
            try (var handle = PromptEditorSessions.openIfEnabled(context, prefix.toFile(), "fixture")) {
                assertNotNull(handle);
            }
            Path root = prefix.resolve("libexec/klyro-prompt");
            Path start = root.resolve("start.bash");
            Path engine = root.resolve("engine/ble.sh");
            byte[] engineBefore = Files.readAllBytes(engine);
            Files.write(start, "# stale start.bash\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            try (var handle = PromptEditorSessions.openIfEnabled(context, prefix.toFile(), "fixture")) {
                assertNotNull(handle);
            }
            byte[] expected;
            try (var input = context.getAssets().open("prompt-editor/start.bash")) {
                expected = input.readAllBytes();
            }
            assertArrayEquals(expected, Files.readAllBytes(start));
            assertArrayEquals(engineBefore, Files.readAllBytes(engine));
        } finally {
            PromptEditorSessions.setEnabled(context, false);
            PromptEditorSessions.clear(context);
        }
    }

    private static void write(Path dir, String epoch, String line) throws Exception {
        Path staging = Files.createTempFile(dir, ".event-", ".tmp");
        Files.write(staging, (epoch + "\n1\n" + line + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        Files.move(staging, dir.resolve("event"), StandardCopyOption.ATOMIC_MOVE);
    }

    private static void waitForRevision(Path dir, String previous) throws Exception {
        long end = android.os.SystemClock.elapsedRealtime() + 5000;
        while (android.os.SystemClock.elapsedRealtime() < end) {
            if (!Files.readAllLines(dir.resolve("snapshot")).get(1).equals(previous)) return;
            Thread.sleep(25);
        }
        fail("Android FileObserver did not consume the private event");
    }
}
