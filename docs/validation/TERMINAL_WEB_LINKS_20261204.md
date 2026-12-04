# Open visible web links from Klyro's terminal

In a normal shell session, print two URLs separated by spaces. Tap either URL.
Android opens the corresponding HTTP or HTTPS address. Tap normal text to
open the keyboard, long-press to select, and drag to scroll. A wrapped URL
remains tappable on both rows. The same applies to URLs in scrollback.

The terminal uses the URL it displays, not a hidden OSC 8 destination.
It leaves the selection mode, mouse button handling and alternate screen
to the existing terminal code. In particular, tapping text in a full-screen
program does not open a browser. Non-web schemes and URLs with credentials
are not opened.

Validation: local JVM tests for URL recognition and terminal-cell hit testing,
including Unicode, soft wraps and scrollback. Verify the browser handoff,
keyboard fallback, drag and long-press on Android. No device test was run
for this change.
