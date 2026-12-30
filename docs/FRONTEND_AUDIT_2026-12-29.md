# Frontend audit — Klyro Shell (2026-12-29)

Scope: Android Jetpack Compose UI (`app/src/main/java/com/oryn/terminal/ui`), checked against `DESIGN_RULES.md` (Kopa contract) and the project's Python UI contract tests. Web Interface Guidelines do not apply: this app has no web frontend.

## Method

- Ran the project's UI contract suite: `PYTHONPATH=. python3 -m unittest discover -s tools -p 'test_*.py'`.
- Result: 844 tests, 105 failures, 18 errors, 6 skipped.
- Manual spot checks: token ownership (colors), hardcoded dp usage, IconButton semantics.

## Summary

- Token ownership: mostly respected. One hardcoded color found in `KlyroColorPickerDialog.kt:892` (checkerboard swatch) — acceptable for a color preview.
- Hardcoded `dp` values are widespread (8.dp, 4.dp, etc.); many are not routed through `KlyroUiMetrics`. DESIGN_RULES says spacing/interaction dimensions come from `KlyroUiMetrics`. This is a known, documented exception for older code.
- IconButton count: 19 call sites across 11 files; semantics/contentDescription coverage not verified per site.
- No web frontend exists; `web-design-guidelines` audit not applicable.

## Contract test failures (123 total)

Full list in `/tmp/failures.txt` (local). Top affected areas:

- In-app updates / release gates: ~8 failures
- CI automation / versioning: ~8 failures
- Terminal frame motion / dock: 3 failures
- Terminal viewport / selection: 2 failures
- Mobile design audit: 1 error (terminal font switcher specimen)
- Workspaces / session sheets: several failures
- Plugins catalog / tab feedback: several failures
- Settings refinement / refinement tests: several failures

## Not checked

- No device/emulator run; no screenshot or accessibility runtime verification.
- Instrumentation tests not executed (CI only compiles them).
- Lint (`lintDebug`) not run.

## Recommendation

1. Re-run targeted contract tests for any changed UI file before merge.
2. Route new spacing through `KlyroUiMetrics`; do not add new raw `dp` literals.
3. Keep icon-only controls with TalkBack descriptions and 48dp minimum targets.