# Update experience

Settings → App updates keeps the verified update flow inside one sheet. Open **Past updates** to browse the selected channel; Back returns to the previous scroll position and does not close Settings. Each new release presents at most three highlights before its primary action. Further contents remain optional. Only public notes are presented: the app strips source-control labels and does not generate benefit claims. Each highlight retains its supplied short description when present, rather than inventing one from a commit title.

| State | Behavior |
| --- | --- |
| Checking | Read fresh official release snapshots. A content-addressed, already verified metadata asset can be reused; the release snapshot itself is never served from the app cache. |
| Stable / Preview | Stable follows the published Stable release. Preview compares the two cumulative endpoints, excludes experimental branches, and refuses installation when only one source was checked successfully. |
| Available | Show the edition, notes, APK size, and a single download action. Previously retrieved information is explicitly stale when refresh fails. |
| Download / verify | Use actual byte counts. If the total is unknown use an indeterminate activity state; verification is its own phase. Cancel is available while transferring. Dismissal is temporarily disabled while a transfer, verification, or installer handoff owns state. |
| Installer | Recheck package, version code and name, same installed signing certificate and digest before handing off to Android. The handoff does not mark the app updated. If the old app resumes, it still describes the installation as unconfirmed. |
| After installation | A device-local receipt is staged immediately before Android handoff. A strictly newer, exact version code and name must actually be running. The sheet opens once on an idle foreground Home, not on first install, over a terminal, or based solely on a successful download. Versions installed manually from a browser do not create an in-app receipt. The first update *into* this redesign from an older app build cannot provide a pre-installation receipt. |
| History | Stable shows a bounded recent GitHub list and versions seen on device; a failed network read does not hide local records. The rolling Preview tag overwrites its previous assets, so Preview shows the last 12 editions observed on this device, not a purported complete archive. No installation action starts from history. |

The supplied sheet established the heading, icon/title/description rhythm and separate history action. The brief's Dive Chat cues translate into a 130ms same-sheet crossfade, no decorative loops, and reduced-motion behavior. The exact Recent gallery artifact was not independently verified. Klyro keeps neutral surfaces, compact key-sized glyph wells, monospace for build data, and its normal accent for the one primary action. No source artwork, code or dependency was imported.

## Validation

- JVM regressions cover release choice, receipt identity, history merge, real metadata route restrictions, notes, cache and transfer policy.
- Compose instrumentation covers pre-download notes and one primary action, inline history, partial-check recovery and cancellation for the production update pane. Run these cases on Android before presenting a test build as verified.
- Manually install over a signed older build carrying a staged receipt to verify one presentation on Home; confirm no first-install presentation and none while a terminal session is displayed. Record launch, download bytes, verification, permission denied, installer cancel, and successful replacement separately.
