package com.oryn.terminal.core;

import java.net.URI;

/** Common transport checks; each caller still authenticates its own release route and bytes. */
public final class GitHubReleaseTransport {
    private GitHubReleaseTransport() {}

    public static boolean isTrustedHttps(URI uri) {
        return uri != null && "https".equals(uri.getScheme()) && uri.getHost() != null
                && uri.getRawUserInfo() == null && uri.getRawFragment() == null
                && (uri.getPort() == -1 || uri.getPort() == 443);
    }

    public static boolean isAssetHost(String host) {
        return "release-assets.githubusercontent.com".equals(host)
                || "objects.githubusercontent.com".equals(host)
                || "github-releases.githubusercontent.com".equals(host);
    }
}
