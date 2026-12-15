package com.oryn.terminal.workspace;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;

/** Resolves the initial directory for a new shell, without running a shell command. */
public final class WorkspaceStartDirectory {
    private WorkspaceStartDirectory() {}

    public static final class Unavailable extends IOException {
        public final String projectPath;

        private Unavailable(String projectPath) {
            super("Workspace folder is missing or inaccessible");
            this.projectPath = projectPath;
        }
    }

    public static String resolve(File home, String guestHome, String workspaceName) throws IOException {
        if (workspaceName == null || !workspaceName.startsWith("projects/")) return guestHome;
        String[] parts = workspaceName.split("/", -1);
        for (String part : parts) {
            if (part.trim().isEmpty() || part.equals(".") || part.equals("..") || part.indexOf('\\') >= 0
                    || part.codePoints().anyMatch(Character::isISOControl)) {
                throw new Unavailable(workspaceName);
            }
        }

        // Resolve against the private host home, but pass a path inside the guest to PRoot.
        try {
            File root = home.getCanonicalFile();
            File expected = new File(root, workspaceName);
            if (expected.equals(expected.getCanonicalFile())
                    && Files.isDirectory(expected.toPath(), LinkOption.NOFOLLOW_LINKS)) {
                return guestHome + "/" + workspaceName;
            }
        } catch (IOException | SecurityException ignored) {
            // Keep storage and path failures distinct from a broken terminal runtime.
        }
        throw new Unavailable(workspaceName);
    }
}
