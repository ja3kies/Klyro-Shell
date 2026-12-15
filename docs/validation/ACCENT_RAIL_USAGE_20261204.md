# Accent rail usage and edit motion

- Appearance restores five launch colors: Lime, Cyan, Coral, Citron, and Berry.
- Using a shown swatch records it as most recent. Saving without applying does not.
  The next save fills a vacant slot, or replaces the least recently applied swatch.
  Never-used swatches are older than applied ones; tied slots use display order.
- Displaced colors keep their labels and exact ARGB in Custom. Tap one to apply it
  and bring it back. Rotation can apply a saved color without bringing it back;
  it only contributes to recency if that color is currently in the rail.
- Migration keeps the current accent visible when it was previously visible, and
  archives legacy swatches that no longer fit without erasing the saved library.
  Restoring defaults resets the visible rail; the separate, confirmed full reset
  also clears saved colors. Changing the visible rail does not disable rotation
  unless the user applies a color manually, as before.
- Edit mode uses a single animation clock, matching the ordering pattern of
  Workspace editing: adjacent swatches tilt in opposite directions, only in edit
  mode and only when motion is enabled. The hit targets remain still. The
  480 ms, ±3° motion is a Klyro approximation, not an Apple timing measurement.
  Apple reference: [Organize apps on iPhone](https://support.apple.com/guide/iphone/iphd2fc8ce30/ios)
  and [Reduce onscreen motion](https://support.apple.com/guide/iphone/customize-onscreen-motion-iph0b691d3ed/ios).
