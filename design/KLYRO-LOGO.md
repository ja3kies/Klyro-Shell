# Neon Obsidian

Klyro's default launcher identity follows the supplied Neon Obsidian study: a three-face electric-blue ribbon on a dark neutral ground. The two gaps are negative space, never background-colored strokes, so the fold survives tinting. All three outlines share the same construction in the editable master, launcher and one-color exports. The standard artwork uses #0007FF and tonal blue folds. The in-app accent uses #0007FF in light mode and #8690FF in dark mode for legibility; monochrome artwork and user-owned colors are unchanged.

The artwork is optically centered, roughly 49 × 57 dp on 108 dp adaptive layers. Keep the 66 dp centered safe zone. Do not stretch it, pre-round the launcher background, fill its seams, or render it with a shortcut-style stroke. The system owns the mask and Material You tint.

- `klyro-logo-master.svg`: editable color master, dark ground.
- `klyro-logo-light.svg`: light-background presentation.
- `klyro-logo-monochrome-{dark,light}.svg`: flat transparent-background variants.
- `klyro-logo-construction.svg`: center axes and safe area.

The default LauncherB alias, app-level icon, round icon and icon picker use the same Android foreground. The explicit alternative LauncherA is retained; updating must not reset that choice or rename a launcher component. The matching monochrome layer also supplies the small notification icon.

Validation: compare the rendered icon at 24/32/48/96 px, check circle and rounded-square crops, verify native resource linking and shared path geometry. On a Pixel, check the installed default and round icon, themed icons on/off, and switching to the alternate icon and back without two launcher entries. A preview board is not proof of launcher behavior on-device.

[Android adaptive icon guidance](https://developer.android.com/develop/ui/compose/system/icon_design_adaptive)
