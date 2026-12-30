package com.oryn.terminal.ui;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.util.Log;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;

import androidx.compose.runtime.MutableIntState;
import androidx.compose.runtime.SnapshotIntStateKt;

import com.oryn.terminal.R;
import com.termux.terminal.TerminalBuffer;
import com.termux.terminal.TerminalEmulator;
import com.termux.terminal.TerminalSession;
import com.termux.view.TerminalView;
import com.termux.view.TerminalViewClient;

import java.util.Collections;
import java.util.List;

/** Minimal input/gesture bridge for Termux's terminal view, with Oryn-owned modifier state. */
public final class OrynTerminalViewClient implements TerminalViewClient {
    private final Context context;
    private volatile View terminalView;
    private static final int CTRL = 1, ALT = 2, SHIFT = 4, FN = 8;
    // Termux reads these on the UI thread; the dock observes the same snapshot.
    private final MutableIntState modifiers = SnapshotIntStateKt.mutableIntStateOf(0);

    public OrynTerminalViewClient(Context context) {
        this.context = context.getApplicationContext();
    }

    public void attachView(View view) { terminalView = view; }

    /** A stale AndroidView must not detach a newer view of the same PTY. */
    public void detachViewIfCurrent(View oldView) {
        if (terminalView == oldView) {
            terminalView = null;
            pendingTopRow = 0;
            viewportGeneration++;
        }
    }

    public void invalidateTerminal() {
        View view = terminalView;
        if (view != null) view.postInvalidate();
    }

    private void setModifier(int key, boolean down) {
        final int current = modifiers.getIntValue();
        modifiers.setIntValue(down ? current | key : current & ~key);
    }

    private boolean hasModifier(int key) { return (modifiers.getIntValue() & key) != 0; }

    public void setControlDown(boolean value) { setModifier(CTRL, value); }
    public void setAltDown(boolean value) { setModifier(ALT, value); }
    public void setShiftDown(boolean value) { setModifier(SHIFT, value); }
    public void setFnDown(boolean value) { setModifier(FN, value); }
    public void releaseModifiers() { modifiers.setIntValue(0); }

    public boolean isControlDown() { return hasModifier(CTRL); }
    public boolean isAltDown() { return hasModifier(ALT); }
    public boolean isShiftDown() { return hasModifier(SHIFT); }
    public boolean isFnDown() { return hasModifier(FN); }

    private int textSizePx = 0;

    /** Anchor pinch zoom to the currently configured font size. */
    public void setBaseTextSizePx(int pixels) {
        if (pixels > 0) textSizePx = pixels;
    }

    @Override
    public float onScale(float scale) {
        View view = terminalView;
        if (view instanceof com.termux.view.TerminalView) {
            if (textSizePx == 0) {
                textSizePx = Math.max(12, Math.round(14 * context.getResources().getDisplayMetrics().scaledDensity));
            }
            float delta = scale;
            if (Float.isFinite(delta) && delta > 0) {
                int next = Math.round(textSizePx * delta);
                int minimum = Math.round(10 * context.getResources().getDisplayMetrics().scaledDensity);
                int maximum = Math.round(24 * context.getResources().getDisplayMetrics().scaledDensity);
                next = Math.max(minimum, Math.min(maximum, next));
                if (next != textSizePx) {
                    textSizePx = next;
                    ((com.termux.view.TerminalView) view).setTextSize(next);
                }
            }
        }
        return 1.0f;
    }

    @Override
    public void onSingleTapUp(MotionEvent event) {
        View view = terminalView;
        if (view instanceof TerminalView && openTappedWebLink((TerminalView) view, event)) return;
        InputMethodManager manager = (InputMethodManager)
                context.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (view != null) {
            view.requestFocus();
            if (manager != null) {
                manager.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT);
            }
        }
    }

    private boolean openTappedWebLink(TerminalView view, MotionEvent event) {
        String url = urlAt(view, event);
        return url != null && launchWebLink(url);
    }

    /**
     * Visible URL under a point, or null. Preserve mouse buttons and
     * alternate-screen apps; hidden cell contents are never exposed.
     */
    private String urlAt(TerminalView view, MotionEvent event) {
        if (!view.isAttachedToWindow() || !view.isShown() || view.isSelectingText()
                || event.isFromSource(InputDevice.SOURCE_MOUSE)
                || event.getX() < 0 || event.getX() >= view.getWidth()
                || event.getY() < 0 || event.getY() >= view.getHeight()) return null;
        TerminalSession session = view.getCurrentSession();
        TerminalEmulator emulator = session == null ? null : session.getEmulator();
        if (emulator == null || emulator.isMouseTrackingActive() || emulator.isAlternateBufferActive()) return null;

        int[] cell = view.getLinkCellAt(event);
        if (cell == null) return null;
        TerminalBuffer.LogicalLineHit hit = emulator.getScreen().getLogicalLineLinkHit(cell[0], cell[1]);
        return hit == null ? null : KlyroTerminalLinks.at(hit.text, hit.offset);
    }

    public List<String> visibleWebLinks(TerminalSession expected) {
        TerminalView view = normalViewport(expected);
        if (view == null) return Collections.emptyList();
        TerminalEmulator emulator = expected.getEmulator();
        return KlyroTerminalLinks.visible(emulator.getScreen(), view.getTopRow(), emulator.mRows);
    }

    public boolean openVisibleWebLink(TerminalSession expected, String url) {
        if (normalViewport(expected) == null) return false;
        String safe = KlyroTerminalLinks.safeHttpUrl(url);
        return safe != null && launchWebLink(safe);
    }

    public boolean jumpToLatestOutput(TerminalSession expected) {
        TerminalView view = normalViewport(expected);
        if (view == null || !view.jumpToLatestOutput()) return false;
        // A pending resize must not restore the scrollback position the user just left.
        pendingTopRow = 0;
        viewportGeneration++;
        return true;
    }

    private TerminalView normalViewport(TerminalSession expected) {
        if (!(terminalView instanceof TerminalView) || expected == null) return null;
        TerminalView view = (TerminalView) terminalView;
        TerminalEmulator emulator = expected.getEmulator();
        return view.isAttachedToWindow() && view.isShown() && !view.isSelectingText()
                && view.getCurrentSession() == expected && emulator != null
                && !emulator.isMouseTrackingActive() && !emulator.isAlternateBufferActive()
                ? view : null;
    }

    private boolean launchWebLink(String url) {
        Intent browse = new Intent(Intent.ACTION_VIEW, Uri.parse(url).normalizeScheme())
                .addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(browse);
        } catch (ActivityNotFoundException | SecurityException failure) {
            Toast.makeText(context, R.string.terminal_link_unavailable, Toast.LENGTH_SHORT).show();
        }
        return true;
    }

    @Override public int[] getWebLinkRanges(String logicalLine) {
        return KlyroTerminalLinks.ranges(logicalLine);
    }

    @Override public boolean shouldBackButtonBeMappedToEscape() { return false; }
    @Override public boolean shouldEnforceCharBasedInput() { return false; }
    @Override public boolean shouldUseCtrlSpaceWorkaround() { return false; }
    @Override public boolean isTerminalViewSelected() { return true; }
    @Override public void copyModeChanged(boolean copyMode) { }
    @Override public boolean onKeyDown(int keyCode, KeyEvent event, TerminalSession session) {
        // Physical-keyboard font shortcuts (Termux convention): Ctrl+Alt+-/=.
        if (event.isCtrlPressed() && event.isAltPressed()) {
            int step = 0;
            if (keyCode == KeyEvent.KEYCODE_MINUS || keyCode == KeyEvent.KEYCODE_NUMPAD_SUBTRACT) step = -1;
            if (keyCode == KeyEvent.KEYCODE_EQUALS || keyCode == KeyEvent.KEYCODE_PLUS
                    || keyCode == KeyEvent.KEYCODE_NUMPAD_ADD) step = 1;
            if (step != 0) {
                float density = context.getResources().getDisplayMetrics().scaledDensity;
                if (textSizePx == 0) {
                    textSizePx = Math.max(Math.round(10 * density), Math.round(14 * density));
                }
                int next = Math.round(textSizePx + step * density);
                next = Math.max(Math.round(10 * density), Math.min(Math.round(24 * density), next));
                if (next != textSizePx) {
                    textSizePx = next;
                    if (terminalView instanceof com.termux.view.TerminalView) {
                        ((com.termux.view.TerminalView) terminalView).setTextSize(next);
                    }
                }
                return true;
            }
        }
        return false;
    }
    @Override public boolean onKeyUp(int keyCode, KeyEvent event) { return false; }
    @Override public boolean onLongPress(MotionEvent event) {
        // Long-pressing a URL selects the whole URL (wrap-aware) instead of
        // the single word, so it can be copied or actioned from the
        // selection toolbar. Non-URL presses fall through to word selection.
        if (!(terminalView instanceof TerminalView)) return false;
        TerminalView view = (TerminalView) terminalView;
        if (urlAt(view, event) == null) return false;
        view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        view.startTextSelectionMode(event);
        return view.expandSelectionToUrl();
    }
    @Override public boolean readControlKey() { return isControlDown(); }
    @Override public boolean readAltKey() { return isAltDown(); }
    @Override public boolean readShiftKey() { return isShiftDown(); }
    @Override public boolean readFnKey() { return isFnDown(); }

    @Override
    public boolean onCodePoint(int codePoint, boolean ctrlDown, TerminalSession session) {
        // TerminalView has already captured Ctrl/Alt and resolved Shift/Fn for this
        // key. Let it send the current chord (including Ctrl+C) exactly once.
        releaseModifiers();
        return false;
    }

    private int pendingTopRow;
    private int viewportGeneration;

    @Override public void onEmulatorSet() {
        if (!(terminalView instanceof TerminalView)) return;
        TerminalView view = (TerminalView) terminalView;
        TerminalSession session = view.getCurrentSession();
        if (session == null || session.getEmulator() == null) return;
        int top = view.getTopRow() < 0 ? view.getTopRow() : pendingTopRow;
        pendingTopRow = !session.getEmulator().isAlternateBufferActive()
                ? session.getEmulator().getScreen().mapViewportAfterResize(top) : 0;
        final int generation = ++viewportGeneration;
        // Termux invokes this callback just before resetting its viewport.
        if (pendingTopRow < 0) view.post(() -> {
            if (generation != viewportGeneration) return;
            int row = pendingTopRow;
            pendingTopRow = 0;
            if (terminalView == view && view.getCurrentSession() == session
                    && view.getTopRow() == 0 && !session.getEmulator().isAlternateBufferActive()) {
                view.setTopRow(Math.max(row, -session.getEmulator().getScreen().getActiveTranscriptRows()));
                view.invalidate();
            }
        });
    }
    @Override public void logError(String tag, String message) { Log.e(tag, message); }
    @Override public void logWarn(String tag, String message) { Log.w(tag, message); }
    @Override public void logInfo(String tag, String message) { Log.i(tag, message); }
    @Override public void logDebug(String tag, String message) { Log.d(tag, message); }
    @Override public void logVerbose(String tag, String message) { Log.v(tag, message); }

    @Override
    public void logStackTraceWithMessage(String tag, String message, Exception error) {
        Log.e(tag, message, error);
    }

    @Override
    public void logStackTrace(String tag, Exception error) {
        Log.e(tag, "Terminal view error", error);
    }
}
