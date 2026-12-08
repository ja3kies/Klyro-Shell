# Kopa — Android design contract

Version: 2026-12-08. This repository is in EXTEND mode: preserve the existing
Kopa design system and adapt its patterns instead of introducing a second UI.

## Identity and anchors

- Brand anchor: Kopa Electric Blue (#0007FF) / private Android terminal. The active terminal is
  the product, not a decorative preview. Kivii remains the mascot; Kopa is
  the app name. The Android package and legacy shell commands are stable.
- Token ownership: ui/KlyroDesign.kt (KlyroColors and KlyroUiMetrics).
  Do not place literal color values inside new composables.
- Type: Material 3 typographic hierarchy for chrome; terminal uses the existing
  JetBrains Mono / System Mono selection. Distinguish headline, group label,
  control label and secondary information. Prefer one screen title without a
  redundant eyebrow or parent label. Use a labeled accessibility action for
  Back and keep real section headings that help users scan the screen.
- Icon family: all application-owned navigation and action icons must use
  reviewed MIT Hugeicons vectors (https://github.com/hugeicons/hugeicons).
  Vendor the original geometry as Android vectors, retain attribution and
  update the provenance test for additions. Do not hand-draw substitutes.
  Brand marks, illustrations, platform-owned indicators, and literal terminal
  key labels are not functional icon-library assets. Animate the verified
  vector rather than replacing it with a custom glyph.
- Accent: user-selected Electric blue/Cyan/Coral/Orchid/Custom. Accent highlights focus,
  selection and primary actions, not every background. Light and dark palettes
  must preserve contrast via KlyroColors.

## Layout

- Spacing and interaction dimensions come from KlyroUiMetrics: 4/8/12/16/24
  rhythm, 48dp minimum tap targets, 52dp compact rows, 64dp workspace rows.
- Sheet content max width 540dp; main sheet content max height 620dp; palette
  list max 420dp; scroll internally instead of occupying more than the viewport.
- Keyboard-open sheets use imePadding, and edge-to-edge is handled by the
  root app and Material 3 sheets. No extra hardcoded top status bar padding.
- Secondary actions use the shared tonal button, with no decorative gray ring.
  Keep borders only when they convey selection, keyboard focus, a meaningful
  input boundary, or the boundary of a color preview. Press feedback is distinct
  from persistent selection and unavailable actions remain visually muted.
- Do not force large full-width CTAs for selection operations. Use semantic
  segmented controls, accent swatches, slider, list rows and contextual menus.
- Boxed text fields use `KlyroUiMetrics.inputFieldShape`, based on the existing
  14dp control radius. This includes searches, names, paths, command parameters
  and form answers in screens and modals. The radius is independent of the sheet
  or dialog. Preserve the field's label, focus, error and disabled state styling.
- The compact HEX/RGB input inside the color picker's segmented controls keeps
  its shared capsule treatment. The terminal viewport and line input remain
  terminal-owned UI, not boxed form fields.
- Dialogs are reserved for destructive confirmations, short rename inputs or
  explicit safety gates. Avoid an editor dialog layered on a bottom sheet.
- Never render a fake terminal inside Settings; the real terminal is visible.
  A color picker may display a real, necessary color preview.

## Component ownership and navigation

- Extra keys: terminal control / FIND / CLEAR / selection / paste.
- Tabs: session selection, rename, close with confirmation.
- Workspaces sheet: organize project membership, compact list and contextual menu.
- Command Palette: discover shell commands; insert text without Enter.
- Settings sheet: appearance, keyboard, Android files, privacy, diagnostics, about.
- All platform-specific termux-* equivalents must be honest about permissions,
  native availability and whether Android imposes capability limits.

## Accessibility and states

- Minimum interactive target 48dp even if a glyph is visually 20/24dp.
- Icon-only controls use clear TalkBack action descriptions; decorative icons
  have null description under a labeled parent.
- State selected/disabled/error must be expressed by semantics and text, never
  color alone. Use sentence-case labels, concise purpose-specific microcopy.
- Async operations need empty, loading, permission-denied, cancelled, success and
  failure states. Never declare a command successful based on a file's existence.
- Back dismisses sheets safely; never execute text or close a PTY when dismissing.

## Verification and limits

Reference:
- https://github.com/rshzrh/ui-design-skills/tree/main/skills/ui-android
- https://github.com/AjnasNB/mobile-app-ux-auditor-skill

Automated checks: Python UI architecture/design tests, JVM tests, lintDebug,
Gradle ARM64 assemble, native 16K alignment and signature audit.

The upstream ui-android skill requires Material Symbols, all M3 theme roles,
detekt, dark/light screenshot verification and zero literal dimensions. Klyro
retains documented brand exceptions and older Compose code: do NOT report
full compliance until each is independently audited and verified on-device.
Instrumentation tests are compiled by CI but not executed there.
