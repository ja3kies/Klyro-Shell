package com.oryn.terminal.workspace;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Navigation policy only: choosing a tab never starts, moves, or closes a PTY. */
public final class WorkspaceSessionFocus {
    private WorkspaceSessionFocus() {}

    public static boolean owns(Map<Long, String> ownership, String workspace, long tab) {
        return workspace.equals(ownership.getOrDefault(tab, KlyroWorkspaceCatalog.GENERAL));
    }

    public static List<Long> visible(List<Long> order, Map<Long, String> ownership, String workspace) {
        final List<Long> ids = new ArrayList<>();
        for (long tab : order) if (owns(ownership, workspace, tab)) ids.add(tab);
        return ids;
    }

    public static Long choose(List<Long> visible, Long remembered) {
        if (remembered != null && visible.contains(remembered)) return remembered;
        return visible.isEmpty() ? null : visible.get(0);
    }
}
