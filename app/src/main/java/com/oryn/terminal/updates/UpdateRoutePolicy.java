package com.oryn.terminal.updates;

import java.net.URI;
import java.util.regex.Pattern;

/** Only the project's known release and asset routes can supply app updates. */
final class UpdateRoutePolicy {
    private static final String REPO = "/ja3kies/Klyro-Shell";
    private static final String TAG = "[a-zA-Z0-9._-]{1,128}";
    private static final Pattern API =
            Pattern.compile("/repos" + REPO + "/releases/(latest|tags/" + TAG + ")");
    private static final Pattern ASSETS =
            Pattern.compile(REPO + "/releases/download/" + TAG + "/(klyro-shell\\.apk|klyro-update\\.json)");
    private static final int MAX_REDIRECTS = 4;

    private UpdateRoutePolicy() {}

    static boolean metadata(String address) {
        URI uri = parse(address);
        if (!trusted(uri)) return false;
        if ("api.github.com".equals(uri.getHost()) &&
                ("/repos" + REPO + "/releases").equals(uri.getRawPath())) {
            return "per_page=12".equals(uri.getRawQuery());
        }
        return uri.getRawQuery() == null &&
                (("api.github.com".equals(uri.getHost()) && API.matcher(uri.getRawPath()).matches())
                    || (asset(uri) && uri.getRawPath().endsWith("/klyro-update.json")));
    }

    static boolean download(String address) {
        URI uri = parse(address);
        return asset(uri) && uri.getRawQuery() == null && uri.getRawPath().endsWith("/klyro-shell.apk");
    }

    static URI redirect(URI current, String location, int followed) {
        URI next = parse(location);
        if (next == null || followed < 0 || followed >= MAX_REDIRECTS || !trusted(current)) return null;
        next = current.resolve(next);
        if (!trusted(next) || !cdn(next.getHost())) return null;
        if (!asset(current) && !cdn(current.getHost())) return null;
        return next;
    }

    static long limit(long publishedSize, long hardLimit) {
        return publishedSize > 0 ? Math.min(publishedSize, hardLimit) : hardLimit;
    }

    private static boolean cdn(String host) {
        return "release-assets.githubusercontent.com".equals(host)
                || "objects.githubusercontent.com".equals(host)
                || "github-releases.githubusercontent.com".equals(host);
    }

    private static boolean asset(URI uri) {
        return trusted(uri) && "github.com".equals(uri.getHost()) && ASSETS.matcher(uri.getRawPath()).matches();
    }

    private static boolean trusted(URI uri) {
        return uri != null && "https".equals(uri.getScheme()) && uri.getHost() != null
                && uri.getRawUserInfo() == null && uri.getRawFragment() == null
                && (uri.getPort() == -1 || uri.getPort() == 443);
    }

    private static URI parse(String raw) {
        if (raw == null || raw.isEmpty() || raw.length() > 8192) return null;
        try { return URI.create(raw); }
        catch (IllegalArgumentException invalid) { return null; }
    }
}
