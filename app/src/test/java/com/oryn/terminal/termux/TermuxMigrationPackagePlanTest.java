package com.oryn.terminal.termux;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import org.junit.Test;

public final class TermuxMigrationPackagePlanTest {
    private static TermuxMigrationPackagePlan.Plan plan(String input) throws IOException {
        return TermuxMigrationPackagePlan.read(
                new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)),
                Set.of("git"), Set.of("git", "python", "openjdk-17"));
    }

    @Test public void showsAlreadyInstalledAvailableAndUnknownWithoutDuplicates() throws Exception {
        var result = plan("python\r\ngit\r\nold-tool\r\nopenjdk-17\r\npython\r\n");
        assertEquals(List.of("git"), result.alreadyInstalled());
        assertEquals(List.of("python", "openjdk-17"), result.available());
        assertEquals(List.of("old-tool"), result.unavailable());
    }

    @Test public void rejectsAnythingOtherThanExactPackageNames() {
        for (String invalid : List.of("", "--force", "../python", "git;echo hi", "python=3.12",
                "python && git", "https://example.test/a.deb", "pýthon", "git\u0000", "python\rgit")) {
            assertThrows(IOException.class, () -> plan(invalid));
        }
    }

    @Test public void rejectsOversizeInputAndPackageCounts() {
        assertThrows(IOException.class, () -> plan("git\n".repeat(17_000)));
        var names = new StringBuilder();
        for (int i = 0; i < 2_001; i++) names.append("pkg").append(i).append('\n');
        assertThrows(IOException.class, () -> plan(names.toString()));
    }
}
