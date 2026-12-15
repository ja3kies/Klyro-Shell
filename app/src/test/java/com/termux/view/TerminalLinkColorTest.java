package com.termux.view;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public final class TerminalLinkColorTest {
    @Test public void usesRecognizableBlueOnBlackAndWhite() {
        assertEquals(0xff84c4ff, TerminalLinkColor.forBackground(0xff000000));
        assertEquals(0xff005eae, TerminalLinkColor.forBackground(0xffffffff));
    }

    @Test public void maintainsContrastAcrossTerminalAndAnsiBackgrounds() {
        for (int r = 0; r <= 255; r += 5) {
            for (int g = 0; g <= 255; g += 5) {
                for (int b = 0; b <= 255; b += 5) {
                    int background = 0xff000000 | (r << 16) | (g << 8) | b;
                    int foreground = TerminalLinkColor.forBackground(background);
                    assertTrue(TerminalLinkColor.contrast(TerminalLinkColor.luminance(foreground),
                        TerminalLinkColor.luminance(background)) >= 4.5);
                }
            }
        }
    }
}
