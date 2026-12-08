# Kivii modal inventory

Scope: Android app production Kotlin, based on Preview 2255. Counts are call sites, not distinct runtime states.

## Shared contract

- One shared alert host and one shared sheet host. The color picker is the intentional dedicated window: it keeps its adaptive, scrollable card and independent footer.
- The picker, alerts and sheets use the same neutral surface family. The picker and alerts get a low-contrast outline; the sliding sheet keeps Material's native rounded boundary, with no border on its outer modifier (which would cut across the moving panel). An alert title is a heading. Supporting text stays below the title and is not styled like an action.
- Filled accent: make forward progress or commit a change. Quiet: cancel, back out or acknowledge. Danger container: the final confirmation of irreversible loss, not an ordinary row that opens a review.
- Controls doing different things retain their own roles: permission hand-offs, links, option rows, previews and bottom sheets are not turned into identical buttons. Keep Android Back, safe insets, scrolling, focus, busy state and 48 dp targets.
- Reserve a blocking alert for a necessary decision or consent with one or two explicit actions; call out irreversible loss before the destructive action. Use a dismissible bottom sheet for contextual lists, choices, or detail that do not require a decision. A committed choice must survive sheet dismissal and dismissing must never commit a draft.
- Platform permission/document pickers are owned by Android. Anchored menus and non-modal tooltips are separate interaction families. Do not restyle them as dialogs.

## Call-site map (native window entries and shared hosts)

| File | Shared alert | Shared sheet | Material alert | Dedicated dialog | Material sheet |
|---|---:|---:|---:|---:|---:|
| MainActivity.kt | 4 | 0 | 0 | 0 | 0 |
| FreezeReportsPane.kt | 3 | 1 | 0 | 0 | 0 |
| KlyroCloseSessionDialog.kt | 1 | 0 | 0 | 0 | 0 |
| KlyroColorPickerDialog.kt | 4 | 0 | 0 | 1 | 0 |
| KlyroCommandPalette.kt | 1 | 1 | 0 | 0 | 0 |
| KlyroDevToolsSection.kt | 1 | 0 | 0 | 0 | 0 |
| KlyroDialog.kt | 0 | 0 | 1 | 0 | 0 |
| KlyroInstallablePluginsPage.kt | 3 | 2 | 0 | 0 | 0 |
| KlyroPackageInstalledDialog.kt | 1 | 0 | 0 | 0 | 0 |
| KlyroPaletteColorEditor.kt | 1 | 0 | 0 | 0 | 0 |
| KlyroPinnedCommands.kt | 3 | 1 | 0 | 0 | 0 |
| KlyroPluginsPage.kt | 4 | 0 | 0 | 0 | 0 |
| KlyroPromptPreference.kt | 1 | 0 | 0 | 0 | 0 |
| KlyroSessionSheets.kt | 1 | 1 | 0 | 0 | 0 |
| KlyroSettingsSheet.kt | 0 | 1 | 0 | 0 | 0 |
| KlyroTerminalLinksDialog.kt | 0 | 1 | 0 | 0 | 0 |
| KlyroTerminalThemeSettings.kt | 0 | 1 | 0 | 0 | 0 |
| KlyroTranscriptExport.kt | 1 | 0 | 0 | 0 | 0 |
| KlyroUiComponents.kt | 1 | 0 | 0 | 0 | 1 |
| KlyroUpdateCenter.kt | 0 | 1 | 0 | 0 | 0 |
| KlyroWorkspaceSheet.kt | 3 | 1 | 0 | 0 | 0 |
| TerminalPane.kt | 3 | 0 | 0 | 0 | 0 |

## Validation

Settings runs normal and large-text picker scenarios, including IME and Android Back. The modal hierarchy test separately checks title semantics, minimum action height, and the difference between save, keep and confirm close. Inspect normal/dark and 200% emulator evidence before Preview rollout.
Do not infer that every runtime state has been exercised just because it routes through a shared host.
