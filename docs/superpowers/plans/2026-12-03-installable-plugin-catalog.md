# Klyro Extensions Catalog Implementation Plan

Add a catalog regression test before changing the install path.

**Goal:** Replace command-only Plugins landing with native offline extensions first and true packages second.
**Architecture:** Add one curated catalog with separately scoped built-in extensions and the private Termux package installer. Reuse the legacy command-pack screen.
**Spec:** docs/superpowers/specs/2026-12-03-installable-plugin-catalog-design.md

1. Test exact allowed package identifiers and parsed installed versions. Connect fixed, no-shell-argument package operations to a bounded PRoot process and verify actual installed versions before reporting success.
2. Build Explore/Installed, default Klyro extensions, secondary Packages, scoped details and explicit confirmation. Rename old screen Shortcuts and retain data.
3. Add offline workspace report activation and view, with real workspace counters.
4. Verify JVM/Android compilation and existing plugin tests. Validate real package install on an ARM64 Android target when available.

## Release checks
- On an ARM64 Android target with private Termux installed: install one curated package, compare Installed to Termux's dpkg database, and run the tool manually in a fresh session. Repeat with networking disabled or with a package-manager lock, and verify an unsuccessful operation does not show Installed. Package updates/removal remain in the package manager.
- Enable the workspace report with zero, running, and finished sessions. Open Shortcuts and confirm existing packs still appear.

## Host evidence
The configured upstream archive `bootstrap-2026.10.25-r1+apt.android-7` matched the app’s SHA-256 pin. Its `pkg install` path checks APT metadata and refreshes it before installation on a fresh bootstrap, so Klyro does not perform a redundant refresh. A host probe using the archive’s cache-check/dispatch statements and stub APT verified both refresh-before-install and refresh-failure-aborts-install. No Android execution is implied. A focused JVM test verifies exact package arguments and installed-version parsing.
