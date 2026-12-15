# Settings actions: trial

The design problem is not text itself. It is that actions with different
consequences can look the same, and labels sometimes carry state and intent
without a control that suggests what will happen next. This trial changes the
component only where it improves the interaction. The monochrome hierarchy,
theme swatches, local data and preference behavior stay in place.

## Evidence

- [Android Settings patterns](https://developer.android.com/design/ui/mobile/guides/patterns/settings):
  favor list entries for navigation, switches for booleans and radios for mutually
  exclusive choices. [Compose menus](https://developer.android.com/develop/ui/compose/components/menu)
  and [touch target guidance](https://developer.android.com/guide/topics/ui/accessibility/apps)
  inform the anchored controls and the 48 dp hit targets.
- [NN/g’s dropdown research](https://www.nngroup.com/articles/dropdown-list/)
  warns that visible options are faster for small important sets. We keep
  Stable and Preview visible and only use menus where space or frequency justify
  the extra tap. A visual alternative needs a preview, not just another label.
- Public feedback, not a Klyro usability study: [AntennaPod #5671](https://github.com/AntennaPod/AntennaPod/issues/5671)
  describes settings hidden behind an ambiguous gear; [AntennaPod #3985](https://github.com/AntennaPod/AntennaPod/issues/3985)
  illustrates the opposite risk of too much content in an option dialog.
- Klyro's owner specifically preferred compact stateful controls and fewer
  look-alike text actions. Keep explicit wording when a glyph or popup alone
  would make an important action harder to find.

## Inventory and decision

| Surface | Keep | Change in this trial |
| --- | --- | --- |
| Settings root and header | Labeled Close; icon + label rows for destinations, not cards or a menu. | Back sits next to the single screen title with an accessible destination; no parent-name surtitre. Neutral Close remains visible. |
| Appearance: app and home | Theme and illustration previews, visible swatches, add color, Edit/Done and reset during edit mode; switch for boolean settings. Font and animation reset stay text near the value because a reset icon is ambiguous. Retain recovery text for launcher icon check. | Accent cadence replaces a modal launcher with a row displaying the current state and a short anchored single-choice menu. Help appears in the menu before any choice is made. |
| Appearance: terminal | Installed theme chooser and its dialog actions, cursor/layout choices and sliders. Visually distinctive themes remain previews. | Dock pattern gets the same full-width current-value disclosure; its menu and choices are unchanged. |
| Keyboard | Keep visible active modifiers, a labeled Release action and switches for adaptive layout. A release must not hide behind an overflow when keys are stuck. | No control changes. |
| Storage | Keep direct import, export and copy routes, first-time folder-grant CTA, and visible retry when the status failed. | One folder-access card with status and a quieter Add another folder route for existing access. |
| Privacy and About | Keep explicit Android permissions, license routes, and text Dismiss for an error message. | No control changes; these already disclose destinations/context. |
| Diagnostics | Keep the main recheck button and two labeled Copy / Share actions. | One expandable report card makes it clear what opens; Copy and Share appear with the report, not in an unrelated toolbar. |
| Freeze reports | Refresh and export stay discoverable. Delete keeps confirmation. Launching the isolated diagnostic test keeps a label. | Each report is an expandable card. A named per-report overflow holds infrequent Delete. Stall duration is a choice list, followed by the same confirmation and session guard. |
| Updates | Keep Stable/Preview visible, one strong Check/Download/Install CTA and explicit Cancel during download. Recheck the available build remains a direct secondary action. | Release history is an external-link row, changelog expansion has an indicator, provenance links share one low-priority menu. |

## Compare on a phone

1. From both Home and Terminal, open Settings and use Back and Close. Compare
   header priority; the title and context must stay easy to scan.
2. Open the accent and dock pattern choices, dismiss with Back, then select and
   reopen. Check the current value and no change when dismissing.
3. In Storage compare no folder, connected folder and retry. Android's system picker
   remains the grant boundary.
4. Open and collapse diagnostics; Copy/Share should appear only with the report.
   Open one freeze report and cancel deletion from its own overflow.
5. Check Updates: channel choice, one main action, and build links separate from
   download. Repeat in dark mode, with larger text and TalkBack.

This is an isolated experiment. CI may publish its signed branch APK, but must
not advance the cumulative Preview or Stable channel. The phone comparisons are
acceptance tasks, not claims that participants have already completed them.
