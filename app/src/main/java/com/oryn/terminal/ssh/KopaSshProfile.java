package com.oryn.terminal.ssh;

import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Validated connection metadata only. Passwords and key contents are intentionally not fields. */
public final class KopaSshProfile {
    private static final int MAX_KEY_SCAN = 1024;
    private static final int MAX_KEY_RESULTS = 64;
    public final String id;
    public final String name;
    public final String host;
    public final String user;
    public final int port;
    public final String keyName;

    private KopaSshProfile(String id, String name, String host, String user, int port, String keyName) {
        this.id = id;
        this.name = name;
        this.host = host;
        this.user = user;
        this.port = port;
        this.keyName = keyName;
    }

    public static KopaSshProfile create(String name, String host, String user, String port, String keyName) {
        return restore(UUID.randomUUID().toString(), name, host, user, port, keyName);
    }

    public static KopaSshProfile restore(String id, String name, String host, String user, String port,
                                         String keyName) {
        if (id == null || !id.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")) invalid();
        if (name == null || name.length() > 96 || name.codePoints().anyMatch(cp ->
                Character.isISOControl(cp) || Character.getType(cp) == Character.FORMAT
                        || Character.getType(cp) == Character.LINE_SEPARATOR
                        || Character.getType(cp) == Character.PARAGRAPH_SEPARATOR)) invalid();
        name = name.trim();
        if (name.isEmpty() || name.codePointCount(0, name.length()) > 48) invalid();
        host = validatedHost(host);
        if (user == null || !user.matches("[A-Za-z0-9_][A-Za-z0-9_.-]{0,63}")) invalid();
        if (port == null || !port.matches("[0-9]{1,5}")) invalid();
        int number = Integer.parseInt(port);
        if (number < 1 || number > 65535) invalid();
        if (keyName != null && !allowedKeyName(keyName)) invalid();
        return new KopaSshProfile(id, name, host, user, number, keyName);
    }

    private static String validatedHost(String host) {
        if (host == null || host.isEmpty() || host.length() > 253) invalid();
        if (host.startsWith("[") && host.endsWith("]") && host.indexOf(':') >= 0) {
            host = host.substring(1, host.length() - 1);
        }
        if (host.indexOf(':') >= 0) {
            if (!host.matches("[0-9a-fA-F:.]+")) invalid();
            // The ':' and literal-only whitelist select Java's numeric parser, never DNS.
            try {
                InetAddress.getByName(host);
            } catch (UnknownHostException malformed) {
                invalid();
            }
            return host.toLowerCase(Locale.ROOT);
        }
        if (host.indexOf('.') >= 0 && host.matches("[0-9.]+")) {
            String[] octets = host.split("\\.", -1);
            if (octets.length != 4) invalid();
            for (String octet : octets) {
                if (!octet.matches("0|[1-9][0-9]{0,2}") || Integer.parseInt(octet) > 255) invalid();
            }
            return host;
        }
        String dns = host.endsWith(".") ? host.substring(0, host.length() - 1) : host;
        for (String part : dns.split("\\.", -1)) {
            if (!part.matches("[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?")) invalid();
        }
        return host.toLowerCase(Locale.ROOT);
    }

    private static boolean allowedKeyName(String name) {
        if (name == null || !name.matches("[A-Za-z0-9_][A-Za-z0-9._-]{0,127}")) return false;
        String lower = name.toLowerCase(Locale.ROOT);
        return !lower.endsWith(".pub") && !lower.equals("config") && !lower.startsWith("known_hosts")
                && !lower.startsWith("authorized_keys") && !lower.startsWith("rc");
    }

    private static void invalid() {
        throw new IllegalArgumentException("Invalid SSH profile");
    }

    /** SSH argv only, never shell interpolation. OpenSSH's ordinary known_hosts remain in use. */
    public String[] arguments(String guestHome) {
        List<String> args = new ArrayList<>();
        String knownHosts = guestHome + "/.ssh/known_hosts " + guestHome + "/.ssh/known_hosts2";
        Collections.addAll(args, "-F", "/dev/null", "-o", "StrictHostKeyChecking=ask",
                "-o", "UserKnownHostsFile=" + knownHosts, "-p", Integer.toString(port), "-l", user);
        if (keyName != null) Collections.addAll(args, "-o", "IdentitiesOnly=yes", "-i", guestHome + "/.ssh/" + keyName);
        Collections.addAll(args, "--", host);
        return args.toArray(new String[0]);
    }

    public static boolean isPrivateKey(Path privateHome, String name) {
        if (!allowedKeyName(name) || !Files.isDirectory(privateHome, LinkOption.NOFOLLOW_LINKS)) return false;
        Path folder = privateHome.resolve(".ssh");
        if (!Files.isDirectory(folder, LinkOption.NOFOLLOW_LINKS)) return false;
        try {
            PosixFileAttributes info = Files.readAttributes(folder.resolve(name), PosixFileAttributes.class,
                    LinkOption.NOFOLLOW_LINKS);
            Set<PosixFilePermission> perms = info.permissions();
            return info.isRegularFile() && info.size() > 0 && info.size() <= 1024 * 1024
                    && perms.contains(PosixFilePermission.OWNER_READ)
                    && perms.stream().noneMatch(p -> p.name().startsWith("GROUP_") || p.name().startsWith("OTHERS_"))
                    && info.owner().equals(Files.getOwner(folder, LinkOption.NOFOLLOW_LINKS));
        } catch (IOException | UnsupportedOperationException | SecurityException inaccessible) {
            return false;
        }
    }

    /** Bounded name-only enumeration, with the same checks repeated at launch. */
    public static List<String> privateKeyNames(Path privateHome) {
        List<String> keys = new ArrayList<>();
        Path folder = privateHome.resolve(".ssh");
        if (!Files.isDirectory(folder, LinkOption.NOFOLLOW_LINKS)) return keys;
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(folder)) {
            int scanned = 0;
            for (Path entry : entries) {
                if (++scanned > MAX_KEY_SCAN || keys.size() >= MAX_KEY_RESULTS) break;
                String name = entry.getFileName().toString();
                if (isPrivateKey(privateHome, name)) keys.add(name);
            }
        } catch (IOException | java.nio.file.DirectoryIteratorException | SecurityException inaccessible) {
            return Collections.emptyList();
        }
        Collections.sort(keys);
        return keys;
    }
}
