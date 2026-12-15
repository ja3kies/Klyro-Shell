package com.oryn.terminal.ui;

import android.content.Context;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.Selection;
import android.text.Spannable;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;

public class KlyroSelectionScrollRailTest {
    @Test public void dragAndTapReachBothEndsWithoutLosingSelection() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            KlyroSelectionPreview preview = fixture(true);
            View rail = preview.getChildAt(1);
            Spannable text = (Spannable) preview.textView.getText();
            Selection.setSelection(text, 0, 4);
            long start = SystemClock.uptimeMillis();
            touch(rail, start, MotionEvent.ACTION_DOWN, rail.getHeight() / 2f);
            int afterTrackTap = preview.textView.getScrollY();
            assertTrue(afterTrackTap > 0 && afterTrackTap < preview.maxOffset());
            touch(rail, start, MotionEvent.ACTION_MOVE, rail.getHeight() - 1f);
            assertEquals(preview.maxOffset(), preview.textView.getScrollY());
            touch(rail, start, MotionEvent.ACTION_MOVE, 0);
            touch(rail, start, MotionEvent.ACTION_UP, 0);
            assertEquals(0, preview.textView.getScrollY());
            assertEquals(0, Selection.getSelectionStart(text));
            assertEquals(4, Selection.getSelectionEnd(text));
        });
    }

    @Test public void accessibilitySupportsRealProgressAndShortTextDoesNotExposeRail() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            assertEquals(View.INVISIBLE, fixture(false).getChildAt(1).getVisibility());
            KlyroSelectionPreview preview = fixture(true);
            View rail = preview.getChildAt(1);
            AccessibilityNodeInfo info = rail.createAccessibilityNodeInfo();
            assertTrue(info.isScrollable());
            assertEquals((float) preview.maxOffset(), info.getRangeInfo().getMax(), 0f);
            assertTrue(rail.performAccessibilityAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, null));
            assertEquals(preview.viewport(), preview.textView.getScrollY());
            Bundle args = new Bundle();
            args.putFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, preview.maxOffset());
            assertTrue(rail.performAccessibilityAction(
                    AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId(), args));
            assertEquals(preview.maxOffset(), preview.textView.getScrollY());
        });
    }

    private static KlyroSelectionPreview fixture(boolean longText) {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        KlyroSelectionPreview preview = new KlyroSelectionPreview(context);
        StringBuilder text = new StringBuilder("line");
        if (longText) for (int i = 0; i < 400; i++) text.append("\nline ").append(i);
        preview.textView.setText(text, TextView.BufferType.SPANNABLE);
        float density = context.getResources().getDisplayMetrics().density;
        int w = Math.round(density * 280), h = Math.round(density * 244);
        preview.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        preview.layout(0, 0, w, h);
        return preview;
    }

    private static void touch(View rail, long start, int action, float y) {
        MotionEvent event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, rail.getWidth() / 2f, y, 0);
        try {
            assertTrue(rail.dispatchTouchEvent(event));
        } finally {
            event.recycle();
        }
    }
}
