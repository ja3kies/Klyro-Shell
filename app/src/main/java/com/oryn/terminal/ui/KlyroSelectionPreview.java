package com.oryn.terminal.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.TextView;
import com.oryn.terminal.R;

/** Scrollable, selectable snapshot. The dedicated rail never intercepts selection gestures. */
final class KlyroSelectionPreview extends FrameLayout {
    final TextView textView;
    private final ScrollRail rail;

    KlyroSelectionPreview(Context context) {
        super(context);
        rail = new ScrollRail(context);
        textView = new TextView(context) {
            @Override protected void onScrollChanged(int x, int y, int oldX, int oldY) {
                super.onScrollChanged(x, y, oldX, oldY);
                rail.refresh();
            }
        };
        textView.setTextIsSelectable(true);
        textView.setHorizontallyScrolling(false);
        textView.setPaddingRelative(dp(8), dp(6), dp(48), dp(6));
        addView(textView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        addView(rail, new LayoutParams(dp(48), LayoutParams.MATCH_PARENT, Gravity.END));
        textView.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> rail.refresh());
    }

    void setInk(int ink) {
        textView.setTextColor(ink);
        rail.ink = ink;
        rail.invalidate();
    }

    int viewport() {
        return Math.max(0, textView.getHeight()
                - textView.getTotalPaddingTop() - textView.getTotalPaddingBottom());
    }

    int maxOffset() {
        return textView == null || textView.getLayout() == null || viewport() == 0 ? 0
                : Math.max(0, textView.getLayout().getHeight() - viewport());
    }

    private int dp(int value) {
        return Math.max(1, Math.round(value * getResources().getDisplayMetrics().density));
    }

    private final class ScrollRail extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int ink;
        private int activePointer = MotionEvent.INVALID_POINTER_ID;
        private float grabOffset;

        ScrollRail(Context context) {
            super(context);
            setVisibility(INVISIBLE);
            setFocusable(true);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            setContentDescription(context.getString(R.string.terminal_selection_scrollbar));
        }

        void refresh() {
            setVisibility(maxOffset() > 0 ? VISIBLE : INVISIBLE);
            invalidate();
        }

        private float track() { return Math.max(0, getHeight() - 2f * dp(6)); }
        private float thumb() {
            return Math.min(track(), Math.max(dp(20), track() * viewport() / (viewport() + maxOffset())));
        }
        private float travel() { return track() - thumb(); }
        private float thumbTop() {
            return dp(6) + travel() * Math.min(1f, Math.max(0f, (float) textView.getScrollY() / maxOffset()));
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (maxOffset() == 0) return;
            float x = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? dp(9) : getWidth() - dp(9);
            float top = thumbTop();
            paint.setColor(ink);
            paint.setAlpha(42);
            float width = dp(2);
            canvas.drawRoundRect(x - width, dp(6), x + width, getHeight() - dp(6), width, width, paint);
            paint.setAlpha(activePointer != MotionEvent.INVALID_POINTER_ID || isFocused() ? 255 : 170);
            if (isFocused()) width = dp(3);
            canvas.drawRoundRect(x - width, top, x + width, top + thumb(), width, width, paint);
        }

        private boolean scrollToOffset(int y) {
            int target = Math.max(0, Math.min(maxOffset(), y));
            if (textView.getScrollY() == target) return false;
            textView.scrollTo(textView.getScrollX(), target);
            return true;
        }

        private void seek(float localY) {
            if (travel() > 0) {
                float fraction = (localY - grabOffset - dp(6)) / travel();
                scrollToOffset(Math.round(Math.min(1f, Math.max(0f, fraction)) * maxOffset()));
            }
        }

        // SeekBar-style touch control; TalkBack uses the range actions below.
        @android.annotation.SuppressLint("ClickableViewAccessibility")
        @Override public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (maxOffset() == 0 || travel() <= 0) return false;
                    activePointer = event.getPointerId(0);
                    float y = event.getY();
                    float relative = y - thumbTop();
                    grabOffset = relative >= 0 && relative <= thumb() ? relative : thumb() / 2;
                    getParent().requestDisallowInterceptTouchEvent(true);
                    seek(y);
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    int index = event.findPointerIndex(activePointer);
                    if (index >= 0) seek(event.getY(index));
                    return activePointer != MotionEvent.INVALID_POINTER_ID;
                case MotionEvent.ACTION_POINTER_UP:
                    if (event.getPointerId(event.getActionIndex()) != activePointer) return true;
                    // Do not jump to the position of another finger.
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    activePointer = MotionEvent.INVALID_POINTER_ID;
                    getParent().requestDisallowInterceptTouchEvent(false);
                    invalidate();
                    return true;
                default:
                    return activePointer != MotionEvent.INVALID_POINTER_ID;
            }
        }

        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName("android.widget.SeekBar");
            int max = maxOffset();
            if (max == 0) return;
            int y = Math.max(0, Math.min(max, textView.getScrollY()));
            info.setScrollable(true);
            info.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(
                    AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT, 0, max, y));
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS);
            if (y < max) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
            if (y > 0) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
        }

        @Override public boolean performAccessibilityAction(int action, Bundle args) {
            if (maxOffset() > 0) {
                int y = textView.getScrollY();
                if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) return scrollToOffset(y + viewport());
                if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) return scrollToOffset(y - viewport());
                if (action == AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId()
                        && args != null && args.containsKey(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE)) {
                    return scrollToOffset(Math.round(args.getFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE)));
                }
            }
            return super.performAccessibilityAction(action, args);
        }

        @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
            if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN && scrollToOffset(textView.getScrollY() + viewport())) return true;
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP && scrollToOffset(textView.getScrollY() - viewport())) return true;
            return super.onKeyDown(keyCode, event);
        }
    }
}
