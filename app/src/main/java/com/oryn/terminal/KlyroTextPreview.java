package com.oryn.terminal;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public final class KlyroTextPreview {
    public static final int MAX_BYTES = 64 * 1024;
    private static final Set<String> TEXT_APPLICATION_TYPES = new HashSet<>(Arrays.asList(
            "application/json", "application/xml", "application/javascript",
            "application/yaml", "application/x-yaml", "application/toml",
            "application/x-kotlin", "application/x-kotlin-script"));
    private static final Set<String> CODE_SUFFIXES = new HashSet<>(Arrays.asList(
            "txt", "md", "log", "kt", "kts", "java", "py", "js", "ts", "jsx", "tsx",
            "c", "cc", "cpp", "h", "hpp", "rs", "go", "rb", "sh", "bash", "zsh",
            "html", "css", "xml", "json", "yaml", "yml", "toml", "ini", "cfg",
            "conf", "csv", "tsv", "sql", "gradle", "properties"));
    private static final Set<String> TEXT_NAMES = new HashSet<>(Arrays.asList("readme", "license", "makefile", "dockerfile", ".gitignore"));
    private KlyroTextPreview() {}

    public static boolean accepts(String displayName, String mimeType) {
        String mime = mimeType == null ? "" : mimeType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
        if (mime.startsWith("text/") || TEXT_APPLICATION_TYPES.contains(mime)) return true;
        if (!mime.isEmpty() && !mime.equals("application/octet-stream")) return false;
        String name = displayName == null ? "" : displayName.toLowerCase(Locale.ROOT);
        int dot = name.lastIndexOf('.');
        return TEXT_NAMES.contains(name) || (dot >= 0 && CODE_SUFFIXES.contains(name.substring(dot + 1)));
    }

    public static String safeDisplayName(String input) {
        if (input == null || input.isEmpty()) return "";
        StringBuilder safe = new StringBuilder();
        input.codePoints().limit(160).forEach(cp -> {
            if (!Character.isISOControl(cp) && Character.getType(cp) != Character.FORMAT && cp != '/' && cp != '\\') {
                safe.appendCodePoint(cp);
            }
        });
        return safe.toString().trim();
    }

    public static final class TooLarge extends IOException {}
    public static final class NotText extends IOException {}

    public static String read(InputStream input, Runnable checkCancelled) throws IOException {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        while (true) {
            checkCancelled.run();
            int read = input.read(buffer, 0, Math.min(buffer.length, MAX_BYTES + 1 - data.size()));
            if (read < 0) break;
            if (read == 0) throw new IOException("Input did not progress");
            if (data.size() + read > MAX_BYTES) throw new TooLarge();
            data.write(buffer, 0, read);
        }
        checkCancelled.run();
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(data.toByteArray())).toString();
        } catch (CharacterCodingException e) {
            throw new NotText();
        }
        if (text.startsWith("\uFEFF")) text = text.substring(1);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isISOControl(c) && c != '\t' && c != '\n' && c != '\r') throw new NotText();
        }
        return text;
    }
}
