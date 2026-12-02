# Architecture decisions

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:29b0d3cdd53dcd704dc260ef1822e672b9de35795775105bef33406c6d395bc3 -->

## ADR-002 — App identity and PTY

**Status:** Accepted. Supersedes ADR-001.

- Android installs Klyro as `com.klyro.shell`. The `com.oryn.terminal` source namespace remains for Java/Kotlin names; it is not the installed app ID.
- The active terminal uses Termux `terminal-view` and Klyro's vendored `terminal-emulator`. The emulator module builds the single PTY library with NDK Build and keeps the clipboard and process handling patches. The prototype Chimera bridge is no longer built or packaged.
- Klyro starts Bash through PRoot with a Klyro-owned home and package prefix. The Termux paths visible inside the shell point to that private environment. The installed Termux app and its files are outside this contract.
- The app process owns live sessions; the foreground service keeps their notification current. Android process death ends the sessions. Verify fresh setup, package behavior and lifecycle on a dedicated ARM64 device before making release claims.

See [upstream notices](UPSTREAM_NOTICES.md) and the [device acceptance runbook](ANDROID_RUNTIME_ACCEPTANCE_CI.md).

## ADR-001 — Candidate base

**Status:** Superseded by ADR-002.

<!-- /coderabbit-ai-generated:v1 -->
**Date:** 2026-10-30

### Context

Klyro Shell must be a separate Android app that coexists with the user's current Termux installation. It must have a real terminal, a maintainable session lifecycle, and a usable Termux-compatible package environment.

### Decision

Use **Chimera Terminal as the first prototype candidate**, subject to the P0 validation gates in the technical audit.

Do not adopt NewTermux as the direct base: its production app identity is `com.termux`, while its separate coexistence build intentionally disables real shell command execution.

Keep official Termux and NewTermux as upstream references for package/bootstrap integration, terminal behavior, and UI patterns.

### Consequences

- Klyro's Android application ID will be `com.oryn.terminal`.
- The real Termux installation and its private data must remain untouched.
- The Termux userland will run from Klyro-owned private storage, with proot mapping only the paths required by Termux-built binaries.
- Bootstrap freshness, integrity verification, package operations, and lifecycle behavior are release blockers.
- This decision may be reversed if the proot/bootstrap path fails on a real ARM64 device.

### Explicit non-goals

Design and engineering reference methods are working methods, not runtime dependencies or project components. They must not be added to the app as dependencies.
