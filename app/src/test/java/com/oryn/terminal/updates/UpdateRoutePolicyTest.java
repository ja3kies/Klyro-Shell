package com.oryn.terminal.updates;

import java.net.URI;
import org.junit.Test;
import static org.junit.Assert.*;

public class UpdateRoutePolicyTest {
    private static final String APK = "https://github.com/ja3kies/Klyro-Shell/releases/download/preview-latest/klyro-shell.apk";
    private static final String MANIFEST = APK.replace("klyro-shell.apk", "klyro-update.json");

    @Test public void restrictsApiAndAssetsToKlyro() {
        assertTrue(UpdateRoutePolicy.metadata("https://api.github.com/repos/ja3kies/Klyro-Shell/releases/latest"));
        assertTrue(UpdateRoutePolicy.metadata(MANIFEST));
        assertTrue(UpdateRoutePolicy.metadata("https://api.github.com/repos/ja3kies/Klyro-Shell/releases?per_page=12"));
        assertFalse(UpdateRoutePolicy.metadata("https://api.github.com/repos/ja3kies/Klyro-Shell/releases?per_page=100"));
        assertFalse(UpdateRoutePolicy.metadata("https://api.github.com/repos/ja3kies/Klyro-Shell/releases?per_page=12&page=2"));
        assertTrue(UpdateRoutePolicy.download(APK));
        assertFalse(UpdateRoutePolicy.metadata("https://api.github.com/repos/another/project/releases/latest"));
        assertFalse(UpdateRoutePolicy.download(APK.replace("ja3kies", "another")));
        assertFalse(UpdateRoutePolicy.download(MANIFEST));
        assertFalse(UpdateRoutePolicy.metadata(APK));
    }

    @Test public void rejectsCredentialsPortsAndNonTlsRoutes() {
        assertFalse(UpdateRoutePolicy.download(APK.replace("https:", "http:")));
        assertFalse(UpdateRoutePolicy.download(APK.replace("github.com", "user@github.com")));
        assertFalse(UpdateRoutePolicy.download(APK.replace("github.com", "github.com:8443")));
        assertFalse(UpdateRoutePolicy.download(APK.replace("github.com", "github.com.example.com")));
    }

    @Test public void redirectMustRemainOnAssetCdnAndCannotBeFollowedIndefinitely() {
        URI start = URI.create(APK);
        assertNotNull(UpdateRoutePolicy.redirect(start, "https://release-assets.githubusercontent.com/github-production-release-asset/a?sig=example", 0));
        assertNull(UpdateRoutePolicy.redirect(start, "http://release-assets.githubusercontent.com/file", 0));
        assertNull(UpdateRoutePolicy.redirect(start, "https://another.example/file", 0));
        assertNull(UpdateRoutePolicy.redirect(start, "https://release-assets.githubusercontent.com/file", 4));
        assertNull(UpdateRoutePolicy.redirect(start, "/other/repo/releases/download/latest/klyro-shell.apk", 0));
    }

    @Test public void transferLimitCannotBeExpandedByPublicationMetadata() {
        assertEquals(768, UpdateRoutePolicy.limit(768, 1024));
        assertEquals(1024, UpdateRoutePolicy.limit(3072, 1024));
        assertEquals(1024, UpdateRoutePolicy.limit(0, 1024));
    }
}
