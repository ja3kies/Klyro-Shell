# Action hierarchy in Klyro

Use the lowest emphasis that communicates the next step. Do not change component
styles merely to make adjacent controls look different. Klyro follows Android's
[button guidance](https://developer.android.com/develop/ui/compose/components/button)
and keeps its own Hugeicons and Soft Bento tokens.

| Intent | Control | Examples |
| --- | --- | --- |
| Commit the current task | Filled accent button | Save a name or order, grant initial folder access, download or install an update, install a package, acknowledge the install receipt. |
| Useful, but not the main commitment | Compact neutral tonal button | Create a workspace from the list, move the current session, review selected closures, recheck diagnostics, recover the package catalog. |
| Leave or defer | Quiet text button | Cancel, keep sessions, check again while an update is already available. Cancellation never reuses a positive accent button. |
| Go to a screen or reveal details | Labeled row with directional affordance | Update history, release notes, show additional changes. Expansion state is announced. |
| Hand off to another app | Labeled link plus outbound arrow | Public release, CI report, provider documentation, terminal links. A recognized terminal link still requires an explicit press or Enter while focused. |
| Select | Native selected/toggle controls | Stable/Preview segmented choice, package filters, opt-in switch, workspace bulk selection. Select all is off, mixed, or on and has one accessibility target. |
| Irreversible final confirmation | Semantic danger surface | Stop a shell, close reviewed sessions, delete a workspace. Earlier selection/review remains neutral. |

Use an icon-only action only when the glyph is familiar and the destination has an
accessible label. Existing guarded Edit/Delete actions remain direct, and terminal
keys keep their keyboard roles; a terminal key must not gain the semantics of a
navigation control. Buttons and rows retain a 48 dp minimum touch height. The
existing reduced-motion policy still applies. No command, setting, package, update
channel, permission, or confirmation was removed by this change.

Verification: host source contracts, isolated Android build and UI tests for the
actual Workspace, Updates, Package receipt, Settings and terminal link entry
points. Do not call a build validated on the owner's phone from emulator results.
The isolated experiment cannot publish or promote itself to the cumulative
Preview.

## Component contract in Kopa
`KlyroPrimaryButton` is the filled action for a page or card; use the
`KlyroModalPrimaryButton`, `KlyroModalQuietButton`, and `KlyroModalDangerButton`
roles within decisions. Keep the dialog's pill and the page's 14 dp radius
intentional. Use the same quiet modal action when closing an unavailable state
or ending a sheet without saving; leave navigation, tabs, key-dock controls and
the reference color picker distinct. The source gate blocks new raw filled
buttons in feature screens.
