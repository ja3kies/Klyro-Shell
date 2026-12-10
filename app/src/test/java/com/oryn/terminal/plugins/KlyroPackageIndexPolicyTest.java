package com.oryn.terminal.plugins;

import static org.junit.Assert.*;
import java.util.Arrays;
import org.junit.Test;

public final class KlyroPackageIndexPolicyTest {
    @Test public void searchIsLiteralAndArgumentsRejectFlagsAndShellText() {
        assertEquals("libc\\+\\+", KlyroPackageIndexPolicy.searchPattern(" LIBC++ "));
        assertNull(KlyroPackageIndexPolicy.searchPattern("x"));
        assertNull(KlyroPackageIndexPolicy.searchPattern("--version"));
        assertNull(KlyroPackageIndexPolicy.searchPattern("foo; printf x"));
        assertNull(KlyroPackageIndexPolicy.searchPattern("a".repeat(65)));
        assertThrows(IllegalArgumentException.class, () -> KlyroPackageIndexPolicy.packageId("-y"));
        assertThrows(IllegalArgumentException.class, () -> KlyroPackageIndexPolicy.packageId("rg=1"));
    }

    @Test public void candidatesRequireAnExactCurrentIndexedVersion() {
        String policy = "nodejs:\n  Installed: (none)\n  Candidate: 24.0-1\n";
        String listed = " nodejs | 24.0-1 | https://packages.termux.dev/apt/termux-main stable/main aarch64 Packages\n";
        assertEquals("24.0-1", KlyroPackageIndexPolicy.indexedCandidate("nodejs", policy, listed).version);
        assertNull(KlyroPackageIndexPolicy.indexedCandidate("nodejs", policy, listed.replace("24.0-1", "25.0")));
        assertNull(KlyroPackageIndexPolicy.indexedCandidate("nodejs", policy, listed.replace("nodejs", "nodejs-lts")));
        assertNull(KlyroPackageIndexPolicy.indexedCandidate("nodejs", policy, " nodejs | 24.0-1 | /usr/var/lib/dpkg/status\n"));
        assertThrows(IllegalArgumentException.class, () -> KlyroPackageIndexPolicy.installArguments("nodejs", "24.0 -y"));
        assertEquals(Arrays.asList("install", "-y", "nodejs=24.0-1"),
            KlyroPackageIndexPolicy.installArguments("nodejs", "24.0-1"));
    }

    @Test public void gradleJdkKeepsExactVersionWithoutOptionalGuiPackages() {
        assertEquals(Arrays.asList("install", "-y", "--no-install-recommends", "openjdk-17=17.0.21.1"),
            KlyroPackageIndexPolicy.installArguments("openjdk-17", "17.0.21.1"));
        assertEquals(Arrays.asList("install", "-y", "openjdk-17-x=17.0.21.1"),
            KlyroPackageIndexPolicy.installArguments("openjdk-17-x", "17.0.21.1"));
    }

    @Test public void upgradesNeverRemoveDowngradeOrOverrideHeldPackages() {
        assertEquals(Arrays.asList("upgrade", "-y", "--no-remove", "--with-new-pkgs",
            "-o", "APT::Get::Allow-Downgrades=false",
            "-o", "APT::Get::Allow-Change-Held-Packages=false",
            "-o", "Dpkg::Options::=--force-confold"),
            KlyroPackageIndexPolicy.upgradeArguments());
    }

    @Test public void searchResultsAreDeduplicatedAndBounded() {
        var result = KlyroPackageIndexPolicy.searchResults(
            "W: warning\nfoo - First\nfoo - Duplicate\ninvalid;id - Untrusted\nfoobar - Second\nfooextra - Third\n", 2);
        assertEquals(2, result.size());
        assertEquals("foo", result.get(0).id);
        assertEquals("First", result.get(0).description);
        assertEquals("foobar", result.get(1).id);
    }

    @Test public void indexTrustIsNotInferredFromAnEmptyOrUntrustedList() {
        String prefix = "/data/data/com.termux/files/usr/var/lib/apt/lists/";
        assertEquals(1, KlyroPackageIndexPolicy.indexTargets("W: APT notice\nyes\t" + prefix + "main_Packages.lz4\n").size());
        assertTrue(KlyroPackageIndexPolicy.indexTargets("").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> KlyroPackageIndexPolicy.indexTargets("no\t" + prefix + "bad_Packages\n"));
        assertThrows(IllegalArgumentException.class, () -> KlyroPackageIndexPolicy.indexTargets("yes\t" + prefix + "../injected\n"));
    }
}
