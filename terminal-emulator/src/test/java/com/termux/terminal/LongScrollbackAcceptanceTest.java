package com.termux.terminal;


public final class LongScrollbackAcceptanceTest extends TerminalTestCase {
    private static String history(TerminalEmulator emulator) {
        return emulator.getScreen().getTranscriptTail(2_000_000).text;
    }

    public void testFullPhoneStressRunSurvivesFontReflow() {
        withTerminalSized(45, 28);
        mTerminal = new TerminalEmulator(mOutput, 45, 28, TerminalEmulator.KLYRO_TRANSCRIPT_ROWS, null);
        StringBuilder stress = new StringBuilder(500_000);
        for (int i = 1; i <= 1500; i++)
            stress.append("WARMUP_").append(i).append(" | abc é 界 ✓ |  A  B  C\r\n");
        for (int i = 1; i <= 10000; i++)
            stress.append("KLYRO_").append(Integer.toString(100000 + i).substring(1))
                    .append(" | abc é 界 ✓ |  A  B  C\r\n");
        enterString(stress.toString());
        for (int columns : new int[]{45, 24, 45}) {
            mTerminal.resize(columns, 28);
            final String extracted = history(mTerminal);
            assertTrue(extracted.startsWith("WARMUP_1 |"));
            assertTrue(extracted.contains("KLYRO_00001 |"));
            assertTrue(extracted.contains("KLYRO_10000 |"));
            assertFalse(mTerminal.getScreen().getTranscriptTail(2_000_000).truncated);
        }
    }

    public void testGrowingTheRingDoesNotAllocateUnusedRowsOnFontChange() {
        TerminalBuffer buffer = new TerminalBuffer(45, TerminalEmulator.KLYRO_TRANSCRIPT_ROWS, 28);
        buffer.resize(32, 29, TerminalEmulator.KLYRO_TRANSCRIPT_ROWS, new int[]{0, 0}, TextStyle.NORMAL, false);
        int allocated = 0;
        for (TerminalRow row : buffer.mLines) if (row != null) allocated++;
        assertEquals(29, allocated);
    }

    public void testUniformRowsRetainAllStylesUntilTheyBecomeMixedAndCanReset() {
        TerminalRow row = new TerminalRow(40, TextStyle.NORMAL);
        long colored = TextStyle.encode(2, 0, TextStyle.CHARACTER_ATTRIBUTE_BOLD);
        row.setChar(4, 'X', colored);
        row.setStyle(8, colored);
        assertEquals(TextStyle.NORMAL, row.getStyle(3));
        assertEquals(colored, row.getStyle(4));
        assertEquals(colored, row.getStyle(8));
        row.mLineWrap = true;
        row.clear(colored);
        assertFalse(row.mLineWrap);
        assertEquals(colored, row.getStyle(0));
        assertEquals(colored, row.getStyle(39));
    }
}
