# Klyro / Kopa — Design System (source of truth: code)

This document describes the **actual** design system implemented in the app.
When code and this document diverge, update this document to match the code (or change code deliberately).

**Token ownership (code):**
- `app/src/main/java/com/oryn/terminal/ui/KlyroDesign.kt` — `KlyroColors`, `KlyroUiMetrics`, `LocalKlyroColors`, `klyroColorScheme()`, `KlyroModalTheme`
- `app/src/main/java/com/oryn/terminal/ui/KlyroUiComponents.kt` — shared components
- `app/src/main/java/com/oryn/terminal/ui/KlyroDesign.kt` is the only source for color/metric tokens. Do not use literal colors/dimensions in new composables except documented exceptions.

## Identity

- Product: private Android terminal (Klyro/Kopa). The active terminal is the product, not a decorative preview.
- Visual direction: Soft Mint / Dark, calm terminal chrome, accent used for focus/selection/primary actions (not every surface).
- Terminal canvas may differ from app chrome (notably in monochrome contrast mode).

## Theme modes (`KlyroColors.themeModes`)

Persisted/normalized via `KlyroColors.normalizedThemeMode()` (default: `system`).

| Mode | Behavior |
|---|---|
| `system` | Follows system dark/light, uses selected accent palette |
| `light` | Light Klyro palette |
| `dark` | Dark Klyro palette |
| `mono-contrast` | Monochrome high-contrast (white chrome, black terminal, black accent) |
| `mono-black` | Monochrome dark (black surfaces, white accent/text) |
| `mono-paper` | Monochrome light (white surfaces, dark ink accent/text) |

Monochrome schemes are returned by `KlyroColors.monochrome()` and share the same semantic surface roles.

## Accent system (`KlyroColors`)

Selection is normalized by `KlyroColors.normalizedAccent()` (default: `lime`).
Legacy aliases: `mint -> lime`, `teal -> coral`, `violet -> orchid`.

### Primary accents
| ID | Label | Dark | Light | Seed |
|---|---|---:|---:|---:|
| `lime` | Lime | `#BDCC64` | `#56620C` | `#919B25` |
| `cyan` | Cyan | `#00F0FF` | `#006779` | `#007C98` |
| `coral` | Coral | `#F57C41` | `#A33C11` | `#B75A30` |
| `orchid` | Orchid | `#CA5DEC` | `#77349B` | `#8745AD` |

### Extended accents
| ID | Label | Dark | Light | Seed | Source |
|---|---|---:|---:|---:|---:|
| `wine` | Wine | `#FF7894` | `#8D0826` | `#8D0826` | `#8D0826` |
| `citron` | Citron | `#EBEF7E` | `#626900` | `#939B31` | dark |
| `berry` | Berry | `#FF73B1` | `#A40052` | `#B50B65` | `#DB0A71` |

### Custom accent
- Format: `custom:#AARRGGBB` (8-hex ARGB, normalized to lowercase `custom:` prefix).
- Alpha is flattened against the current theme canvas before use (`lerp(canvas, opaque, alpha)`), so terminal/native text never becomes invisible.
- Contrast is adjusted (`accessibleAccent`) to keep >= ~4.5:1 against on-accent ink.

## Color tokens (semantic roles)

`KlyroColors` fields (use these; no literals):

| Token | Role |
|---|---|
| `background` | App background/canvas |
| `chrome` | Top/bottom chrome, bars |
| `terminal` | Terminal canvas background |
| `key` | Key/shortcut key surface |
| `sheet` | Sheet/dialog surface |
| `tile` | Tile/card/contained surface |
| `foreground` | Primary text/icon |
| `muted` | Secondary text/icon |
| `accent` | Focus/selection/primary action |
| `onAccent` | Text/icon on accent |
| `danger` | Destructive/error text/icon |
| `terminalInk` | Terminal text color (white in `mono-contrast`, else foreground) |
| `terminalPrompt` | Prompt/accent in terminal (white in `mono-contrast`, else accent) |
| `readyInk` | Positive/ready status (dark `#ACF3BE`, light `#12603E`) |
| `warningInk` | Warning status (dark `#F2CD8F`, light `#885017`) |
| `warningContainer` | Warning container (`lerp(sheet, warningInk, .12f)`) |
| `dangerContainer` | Danger container (`lerp(sheet, danger, .12f)`) |

### Base palette construction (non-monochrome)
- Dark base surfaces are seeded from accent (`lerp` over dark neutrals): background `#11191D`, chrome `#192327`, terminal `#121A1E`, key `#29383C`, sheet `#202A2F`, tile `#2B393D`; foreground `#E9F1F2`, muted `#B4C4C7`, danger `#FFB5BA`, onAccent `#101719`.
- Light base surfaces are seeded from accent: background `#F2F7F5`, chrome `#FDFEFC`, terminal `#F1F7F4`, key `#E6EFEB`, sheet `#FDFEFC`, tile `#ECF3EF`; foreground `#1B2B31`, muted `#455962`, danger `#90343B`, onAccent `#FFFFFF`.

## Metrics (`KlyroUiMetrics`)

Spacing rhythm: 4 / 8 / 12 / 16 / 24 dp.

| Token | Value | Token | Value |
|---|---:|---|---:|
| `modalCorner` | 28dp | `sheetCorner` | 28dp |
| `cardCorner` | 22dp | `controlCorner` | 14dp |
| `selectedCorner` | 16dp | `selectedBorder` | 1.5dp |
| `minTouch` | 48dp | `compactRow` | 52dp |
| `optionRow` | 48dp | `workspaceRow` | 56dp |
| `sheetGutter` | 16dp | `cardPadding` | 12dp |
| `spaceXs/Sm/Md/Lg/Xl` | 4/8/12/16/24dp | `sectionGap` | 12dp |
| `glyphSmall` | 20dp | `glyphMedium` | 24dp |
| `accentSwatch` | 36dp | `iconWell` | 40dp |
| `shortcutCaption` | 10sp | `bentoMinHeight` | 86dp |
| `bentoInnerPadding` | 12dp | `bentoGridGap` | 8dp |
| `iosSliderTrack` | 4dp | `iosSliderThumb` | 24dp |
| `iosSliderBorder` | 1dp | `sheetContentMax` | 620dp |
| `paletteListMax` | 420dp | `findDialogContentMax` | 440dp |
| `findDialogCompactMax` | 310dp | `menuWidth` | 246dp |
| `sheetContentWidth` | 540dp |  |  |

## Components / UX rules (summary)

- Minimum touch target: 48dp (even if glyph is 20/24dp).
- Sheets: max width 540dp, content max height 620dp, scroll internally; keyboard-open sheets use `imePadding`; edge-to-edge handled at root/M3.
- Secondary actions: shared tonal button, no decorative gray ring. Borders only for selection/focus/meaningful input boundary/color preview.
- No fake terminal preview in Settings; real terminal is the reference.
- Icon-only controls need clear TalkBack labels; decorative icons use `null` description.
- State (selected/disabled/error/loading/empty/success/failure) must not rely on color alone.
- Dialogs only for destructive confirmation, short rename input, or explicit safety gate.
- Back dismisses sheets safely; never execute text or close a PTY on dismiss.

## Icons

- Functional app icons: reviewed MIT Hugeicons vectors, vendored as Android vectors with attribution and provenance test updates.
- Exceptions (not icon-library assets): brand marks, illustrations, platform-owned indicators, literal terminal key labels.
- Animate verified vectors; do not replace with custom glyphs.

## Typography

- Chrome/UI: Material 3 typographic hierarchy (headline / group label / control label / secondary).
- Terminal: JetBrains Mono / System Mono (user selection).

## Verification

Automated: Python UI architecture/design tests, JVM tests, lintDebug, Gradle ARM64 assemble, native 16K alignment, signature audit.
CI compiles instrumentation tests but does not execute them on device. Do not claim full upstream ui-android compliance without independent on-device audit.
