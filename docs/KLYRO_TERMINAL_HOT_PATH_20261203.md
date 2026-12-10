# Terminal hot-path pass

Source and regression evidence, not a measured FPS/battery claim:

1. PTY output timestamps and revision are now read only on the Terminal route. Home, Settings on Home, and Plugins do not subscribe to those high-frequency counters. Persistent workspace, unread-output and session behavior is unchanged.
2. Transcript Find observes conflated revision changes after the initial debounce rather than waking every 170 ms even when there is no output. Scans are still paced during flooding, with the most recent revision retained.
3. The collapsed dock no longer materializes the visible screen just to decide whether hidden Select, Find and Clear keys should be enabled. An expanded dock shares a single lazy calculation per revision; explicit selection still extracts a bounded transcript.
4. Sticky-modifier cleanup runs on capability/client transitions rather than every output batch.

The Android build executes the full Python and JVM suites and publishes the signed Preview only after passing. A Python gate protects the above code paths against reintroduced polling, eager work and output-driven effects. Device follow-up: compare a paused Find screen and a continuous-output command with the dock collapsed/open, including UI frame timing and final search results. No physical-device trace was taken for this pass.

## Foreground job monitor

Resume takes a fresh sample immediately; leaving the foreground cancels the polling
loop instead of keeping a background timer alive. Repeated equivalent process samples
reuse the previous session state, and recent-output badges publish changes in membership
rather than the sampling clock. The elapsed clock updates only while details for a
running job are open. Detection still samples off the main thread at the same active
cadence. This removes unconditional state invalidation, not a measured FPS claim.
