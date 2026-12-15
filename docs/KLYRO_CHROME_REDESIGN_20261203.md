# Terminal chrome and Home refinement

Input: two owner Pixel captures. The terminal needed fewer competing controls with the IME visible. Home used too much first-screen height for art and repeated the same workspace and internal directory information.

## Design choices

- Let a single session share the workspace and action row when space permits. With many sessions, a smaller viewport, large fonts, or the optional drawer, retain a separate scrollable rail with a position indicator; creation and overflow stay fixed.
- Keep the activity signature in the tab without a permanent second text row. Rainline is a continuous five-stroke traveling wave when the existing foreground-job sampler confirms a job; output and idle states are static. A single shared draw-phase clock is stopped outside the resumed lifecycle or with motion disabled. Active state, activity, unread output and long press are still exposed through Android semantics.
- Give Home one strong resume action, a shorter animated cover and quieter healthy status without hiding degraded states or Settings.

References applied: [Open Design’s motion skill](https://github.com/nexu-io/open-design/tree/38e2182/skills/emilkowalski-motion) for restraint and reduced-motion behavior, and the [Design Auditor](https://github.com/Ashutos1997/claude-design-auditor-skill/tree/e7a1f31) for hierarchy, labels, states and touch review. These are design references, not Compose runtime dependencies or a substitute for testing the app.

Validation routes: one session, eight sessions with active last, keyboard open and closed, long workspace names, large text, light/dark, motion disabled, foreground job and idle, Home resume and safe shell setup. CI builds the signed Preview and runs static and JVM tests. Report emulator and physical-device results only when actually executed.
