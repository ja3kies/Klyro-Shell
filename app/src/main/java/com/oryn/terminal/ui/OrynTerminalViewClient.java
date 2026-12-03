package com.oryn.terminal.ui;

import android.content.Context;
import android.util.Log;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;

import com.termux.terminal.TerminalSession;
import com.termux.view.TerminalView;
import com.termux.view.TerminalViewClient;

/** Minimal input/gesture bridge for Termux's terminal view, with Oryn-owned modifier state. */
public final class OrynTerminalViewClient implements TerminalViewClient {
    private final Context context;
    private volatile View terminalView;
    private volatile boolean controlDown;
    private volatile boolean altDown;
    private volatile boolean shiftDown;
    private volatile boolean fnDown;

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

    public void setControlDown(boolean value) { controlDown = value; }
    public void setAltDown(boolean value) { altDown = value; }
    public void setShiftDown(boolean value) { shiftDown = value; }
    public void setFnDown(boolean value) { fnDown = value; }

    public boolean isControlDown() { return controlDown; }
    public boolean isAltDown() { return altDown; }
    public boolean isShiftDown() { return shiftDown; }
    public boolean isFnDown() { return fnDown; }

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
                int minimum = Math.round(9 * context.getResources().getDisplayMetrics().scaledDensity);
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
        InputMethodManager manager = (InputMethodManager)
                context.getSystemService(Context.INPUT_METHOD_SERVICE);
        View view = terminalView;
        if (view != null) {
            view.requestFocus();
            if (manager != null) {
                manager.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT);
            }
        }
    }

    @Override public boolean shouldBackButtonBeMappedToEscape() { return false; }
    @Override public boolean shouldEnforceCharBasedInput() { return false; }
    @Override public boolean shouldUseCtrlSpaceWorkaround() { return false; }
    @Override public boolean isTerminalViewSelected() { return true; }
    @Override public void copyModeChanged(boolean copyMode) { }
    @Override public boolean onKeyDown(int keyCode, KeyEvent event, TerminalSession session) { return false; }
    @Override public boolean onKeyUp(int keyCode, KeyEvent event) { return false; }
    @Override public boolean onLongPress(MotionEvent event) { return false; }
    @Override public boolean readControlKey() { return controlDown; }
    @Override public boolean readAltKey() { return altDown; }
    @Override public boolean readShiftKey() { return shiftDown; }
    @Override public boolean readFnKey() { return fnDown; }

    @Override
    public boolean onCodePoint(int codePoint, boolean ctrlDown, TerminalSession session) {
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
