package com.termux.view;

/** Link foregrounds that stay readable on default and ANSI cell backgrounds. */
final class TerminalLinkColor {
    private static final int LIGHT_BLUE = 0xff84c4ff;
    private static final int DARK_BLUE = 0xff005eae;
    private static final int PALE_BLUE = 0xffe6f4ff;
    private static final int INK_BLUE = 0xff001221;
    private static final double LIGHT = luminance(LIGHT_BLUE);
    private static final double DARK = luminance(DARK_BLUE);
    private static final double PALE = luminance(PALE_BLUE);
    private static final double INK = luminance(INK_BLUE);

    private TerminalLinkColor() {}

    static int forBackground(int background) {
        double base = luminance(background);
        if (contrast(LIGHT, base) >= 4.5) return LIGHT_BLUE;
        if (contrast(DARK, base) >= 4.5) return DARK_BLUE;
        if (contrast(PALE, base) >= 4.5) return PALE_BLUE;
        if (contrast(INK, base) >= 4.5) return INK_BLUE;
        return contrast(0, base) >= 4.5 ? 0xff000000 : 0xffffffff;
    }

    static double contrast(double first, double second) {
        return (Math.max(first, second) + 0.05) / (Math.min(first, second) + 0.05);
    }

    static double luminance(int color) {
        return 0.2126 * linear((color >>> 16) & 255)
            + 0.7152 * linear((color >>> 8) & 255)
            + 0.0722 * linear(color & 255);
    }

    private static double linear(int component) {
        double srgb = component / 255.0;
        return srgb <= 0.04045 ? srgb / 12.92 : Math.pow((srgb + 0.055) / 1.055, 2.4);
    }
}
