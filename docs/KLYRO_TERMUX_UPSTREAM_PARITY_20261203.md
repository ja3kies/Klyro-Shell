# Termux upstream review: keyboard and transcript parity

Compared the 17 public heads of termux/termux-app against Klyro's cumulative Android build; upstream master inspected at 8629e632fcb95da272221be327db653fb24befe9. Review public branches, then port behavior at the owning layer; do not merge Termux wholesale.

| Upstream | Decision |
|---|---|
| modifiers-pageup-pagedown (c8a74dc58898ffee1d1207a125f2b4000d20b39b) and master (30ebb2d) | Backport Page Up/Down modifier handling and fix reversed kP/kN capabilities. Preserve the bytes of unmodified keys. |
| master (47c473f) | Drop stale soft-wrap state when erasing through the right edge. Preserve zero-width operations, partial clears and nonblank writes. |
| master (74ab512), accessibility-improvements (bd6347d) | Keep as follow-up for the terminal view. Klyro currently links the 0.118.0 view against its vendored emulator; porting the new view and cached cursor/scroll contracts requires paired Android regression tests, including TalkBack and BrailleBack/BRLTTY on supported hardware. |
| master (fd2ab4f, 3b27013), beta/stable release branches | Do not widen parser/clipboard limits or bring graphics/hidden APIs in wholesale. Klyro already has explicit parser safety and UTF-8 conversion differences; any future backport needs its own behavior and resource-budget evidence. |
| master (084d709), java-17, remove-deprecated-extractNativeLibs | No direct code port: Klyro uses a different JNI string conversion (not ReleaseStringUTFChars), targets Java 17 and does not declare extractNativeLibs in the source manifest. |
| android-5, android-10, updated-flavor, Dependabot and delete-release-on-ci-failure | Old platform/packaging experiments or project-specific maintenance; not applicable as branch merges. Klyro retains its Android 26+ configuration, private runtime and monotonic signed Preview workflow. |

Method: a focused test failed before each of the three behavioral changes, and tests exercise positive and negative boundaries. Keep future backports small, record the upstream SHA and behavior deliberately retained, and validate on the exact cumulative APK before release. Local JVM and host PTY tests are not physical Android validation.
