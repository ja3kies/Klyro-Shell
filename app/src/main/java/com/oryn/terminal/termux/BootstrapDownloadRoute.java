package com.oryn.terminal.termux;

import java.io.IOException;
import java.net.URI;

import static com.oryn.terminal.core.GitHubReleaseTransport.isAssetHost;
import static com.oryn.terminal.core.GitHubReleaseTransport.isTrustedHttps;

/** Narrow transport policy for the digest-pinned official bootstrap archive. */
final class BootstrapDownloadRoute {
    private static final int MAX_REDIRECTS = 4;
    private BootstrapDownloadRoute() {}

    static URI start(String location) throws IOException {
        if (!TermuxBootstrapInstaller.BOOTSTRAP_URL.equals(location)) {
            throw new IOException("Unexpected bootstrap source.");
        }
        return URI.create(location);
    }

    static URI redirect(String location, int followed) throws IOException {
        if (location != null && location.length() <= 8192 && followed >= 0 && followed < MAX_REDIRECTS) {
            try {
                URI next = URI.create(location);
                if (isTrustedHttps(next) && isAssetHost(next.getHost())
                        && next.getRawPath() != null && !next.getRawPath().isEmpty()) return next;
            } catch (IllegalArgumentException ignored) {
                // URI syntax and response header contents must never enter diagnostics.
            }
        }
        throw new IOException("Unexpected bootstrap redirect.");
    }
}
