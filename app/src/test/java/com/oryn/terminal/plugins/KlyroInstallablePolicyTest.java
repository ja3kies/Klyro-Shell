package com.oryn.terminal.plugins;

import static org.junit.Assert.*;
import java.util.List;
import org.junit.Test;

public final class KlyroInstallablePolicyTest {
    @Test public void restrictsPackageArgvAndReadsExactInstalledVersion() {
        assertEquals(List.of("install", "-y", "ripgrep"), KlyroInstallablePolicy.packageInstall("ripgrep"));
        for (String invalid : List.of("-o", "ripgrep;true", "ripgrep\ntrue", "arbitrary", " ripgrep")) {
            assertThrows(IllegalArgumentException.class, () -> KlyroInstallablePolicy.packageInstall(invalid));
        }
        var versions = KlyroInstallablePolicy.installedVersions(
            "ripgrep\tinstalled\t14.1.1\njq\thalf-configured\t1.7\nfindutils:arm64\tinstalled\t1.2\n");
        assertEquals("14.1.1", versions.get("ripgrep"));
        assertFalse(versions.containsKey("jq"));
        assertEquals("1.2", versions.get("findutils"));
    }

    @Test public void activePackageWriteCannotBeStartedTwice() {
        assertFalse(KlyroInstallablePolicy.packageWriteInProgress());
        assertTrue(KlyroInstallablePolicy.tryBeginPackageWrite());
        try {
            assertTrue(KlyroInstallablePolicy.packageWriteInProgress());
            assertFalse(KlyroInstallablePolicy.tryBeginPackageWrite());
        } finally {
            KlyroInstallablePolicy.endPackageWrite();
        }
        assertFalse(KlyroInstallablePolicy.packageWriteInProgress());
    }
}
