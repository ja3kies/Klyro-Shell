# Catalog Packs Implementation Plan
> Use targeted TDD and executing-plans.
**Goal:** Deliver a cohesive discover/install/apply catalog for terminal-only native packs and real Termux index search.
**Spec:** docs/superpowers/specs/2026-12-03-catalog-packs-design.md
1. Add policy tests for literal search and normalized package ID/version; capped results, unavailable/stale index, matching indexed candidate. Use private PRoot argv for timed APT reads, explicit guarded refresh, confirmed install and a post-install dpkg read.
2. Add pack state tests for install versus apply, per-kind history and restore; use separate small preference records. Feed the theme into existing native palette synchronization without updating app chrome. Reorder existing touch actions, preserving all keys and their behavior.
3. Replace redundant cards with compact themed rows. Use search debouncing and cancellation, generation-keyed states, real scoped detail copy, and a Command Palette subpage for old command packs.
4. Run backend/host tests and Android CI. Do not claim physical-device tests, Android UX visual validation, availability or signature verification until proven.

## Local evidence and verified limits
- A clean host APT state authenticated the live ARM64 Termux InRelease and package lists using the GPG keys from Klyro's SHA-256-pinned bootstrap asset. The catalog query command produced a real Python result; exact policy/Madison lookups agreed for Python, Gradle, Git and Node.js. This checks command/record assumptions, not ARM64 Android execution.
- UI instrumentation exercises the real installation, application and restoration preference path with the Blue Hour pack without changing application theme state, and the report with supplied workspace session counts. Android APK compilation alone does not run these tests.
- Package installation uses a reviewed exact version, refuses unauthenticated sources and package removals, and checks dpkg after APT returns. APT source trust overrides are not supported in this catalog. Package configuration is deferred to the actual Termux JDK/SDK tooling.
