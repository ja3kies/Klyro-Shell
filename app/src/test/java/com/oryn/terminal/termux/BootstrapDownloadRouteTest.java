package com.oryn.terminal.termux;

import java.io.IOException;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class BootstrapDownloadRouteTest {
    @Test public void acceptsThePinnedSourceAndGitHubHttpsAssetHost() throws Exception {
        assertEquals("github.com", BootstrapDownloadRoute.start(TermuxBootstrapInstaller.BOOTSTRAP_URL).getHost());
        assertEquals("release-assets.githubusercontent.com",
                BootstrapDownloadRoute.redirect("https://release-assets.githubusercontent.com/artifact", 0).getHost());
    }

    @Test public void unexpectedDestinationsAndExcessRedirectsAreRefused() {
        assertThrows(IOException.class, () -> BootstrapDownloadRoute.start("https://github.com/"));
        assertThrows(IOException.class, () -> BootstrapDownloadRoute.redirect("https://example.test/asset", 0));
        assertThrows(IOException.class, () -> BootstrapDownloadRoute.redirect("http://release-assets.githubusercontent.com/artifact", 0));
        assertThrows(IOException.class, () -> BootstrapDownloadRoute.redirect("https://release-assets.githubusercontent.com/artifact", 4));
    }
}
