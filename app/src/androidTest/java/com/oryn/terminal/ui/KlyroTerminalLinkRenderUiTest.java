package com.oryn.terminal.ui;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.termux.terminal.TerminalBuffer;
import com.termux.terminal.TerminalEmulator;
import com.termux.terminal.TerminalOutput;
import com.termux.terminal.TextStyle;
import com.termux.view.TerminalRenderer;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class KlyroTerminalLinkRenderUiTest {
    private static final String FAKE_URL = "https://example.test/connect?name=localhost&key="
            + "AbCd1234_-".repeat(14) + "%3D%3D";
    private static final int BACKGROUND = 0xff000000;
    private static final int LINK_BLUE_ON_BLACK = 0xff84c4ff;

    @Test public void actualCanvasAndHitGridAgreeAcrossFourFontSizesAndReflow() {
        TerminalEmulator emulator = emulator(60);
        append(emulator, "\033[?25l\033[36m" + FAKE_URL + "\033[0m\033[12D");
        OrynTerminalViewClient client = client();
        for (int textSizePx : new int[]{9, 14, 18, 24}) {
            TerminalRenderer renderer = new TerminalRenderer(textSizePx, Typeface.MONOSPACE);
            int columns = (int) (520 / renderer.getFontWidth());
            emulator.resize(columns, 16);
            RecordingCanvas canvas = render(renderer, emulator, client, 0);
            assertEquals("font " + textSizePx, FAKE_URL,
                    canvas.runs.stream().filter(run -> run.link).map(run -> run.text)
                            .reduce("", String::concat));
            assertTrue("fixture must really wrap", canvas.runs.stream().filter(run -> run.link).count() >= 2);
            for (DrawnRun run : canvas.runs) {
                if (!run.link) continue;
                for (int i = 0; i < run.text.length(); i++) {
                    int[] cell = renderer.getLinkGridCell(
                            run.x + (i + .5f) * renderer.getFontWidth(),
                            run.baseline - renderer.getFontLineSpacing() * .25f,
                            emulator.mColumns, emulator.mRows);
                    assertNotNull(cell);
                    TerminalBuffer.LogicalLineHit hit = emulator.getScreen().getLogicalLineLinkHit(cell[0], cell[1]);
                    assertNotNull(hit);
                    assertEquals(FAKE_URL, KlyroTerminalLinks.at(hit.text, hit.offset));
                }
            }
            assertNull(renderer.getLinkGridCell(0, -.5f, columns, emulator.mRows));
            assertNull(renderer.getLinkGridCell(columns * renderer.getFontWidth(), 20, columns, emulator.mRows));
            assertNull(renderer.getLinkGridCell(0, 1024, columns, emulator.mRows));
        }
    }

    @Test public void concealedTextAndTerminalModesDoNotAcquireLinkDecoration() {
        TerminalRenderer renderer = new TerminalRenderer(16, Typeface.MONOSPACE);
        OrynTerminalViewClient client = client();
        TerminalEmulator concealed = emulator(48);
        append(concealed, "\033[?25lhttps://example.test/\033[8msecret\033[0m-suffix");
        RecordingCanvas canvas = render(renderer, concealed, client, 0);
        assertTrue(canvas.runs.stream().noneMatch(run -> run.link));
        assertNull(client.getWebLinkRanges("plain label"));

        for (String mode : new String[]{"\033[?1000h", "\033[?1049h"}) {
            TerminalEmulator other = emulator(48);
            append(other, mode + "\033[?25l" + FAKE_URL);
            assertTrue(render(renderer, other, client, 0).runs.stream().noneMatch(run -> run.link));
        }
    }

    private static RecordingCanvas render(TerminalRenderer renderer, TerminalEmulator emulator,
                                          OrynTerminalViewClient client, int scrollTop) {
        Bitmap bitmap = Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888);
        RecordingCanvas canvas = new RecordingCanvas(bitmap);
        renderer.render(emulator, canvas, scrollTop, -1, -1, -1, -1, client, BACKGROUND);
        bitmap.recycle();
        return canvas;
    }

    private static OrynTerminalViewClient client() {
        return new OrynTerminalViewClient(InstrumentationRegistry.getInstrumentation().getTargetContext());
    }

    private static TerminalEmulator emulator(int columns) {
        TerminalEmulator emulator = new TerminalEmulator(new TerminalOutput() {
            @Override public void write(byte[] data, int offset, int count) {}
            @Override public void titleChanged(String oldTitle, String newTitle) {}
            @Override public void onCopyTextToClipboard(String text) {}
            @Override public void onPasteTextFromClipboard() {}
            @Override public void onBell() {}
            @Override public void onColorsChanged() {}
        }, columns, 16, 128, null);
        emulator.mColors.mCurrentColors[TextStyle.COLOR_INDEX_BACKGROUND] = BACKGROUND;
        return emulator;
    }

    private static void append(TerminalEmulator emulator, String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        emulator.append(bytes, bytes.length);
    }

    private static final class RecordingCanvas extends Canvas {
        final List<DrawnRun> runs = new ArrayList<>();
        RecordingCanvas(Bitmap bitmap) { super(bitmap); }
        @Override public void drawText(char[] text, int start, int count, float x, float y, Paint paint) {
            runs.add(new DrawnRun(new String(text, start, count), x, y,
                    paint.isUnderlineText() && paint.getColor() == LINK_BLUE_ON_BLACK));
            super.drawText(text, start, count, x, y, paint);
        }
    }

    private static final class DrawnRun {
        final String text;
        final float x, baseline;
        final boolean link;
        DrawnRun(String text, float x, float baseline, boolean link) {
            this.text = text;
            this.x = x;
            this.baseline = baseline;
            this.link = link;
        }
    }
}
