<p align="center">
  <img src="assets/readme/oryn-terminal-hero.svg" alt="Klyro Shell — Neon Obsidian preview" width="100%">
</p>

<h1 align="center">Klyro Shell</h1>

<p align="center">
  <strong>Your Android terminal. Your environment. Your rules.</strong><br>
  An independent, developer-focused Android terminal built to coexist with Termux — never replace it.
</p>

<p align="center">
  <a href="https://github.com/ja3kies/Klyro-Shell/actions"><img src="https://img.shields.io/github/actions/workflow/status/ja3kies/Klyro-Shell/android-build.yml?branch=main&style=for-the-badge&logo=githubactions" alt="Build status"></a>
  <img src="https://img.shields.io/badge/platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android">
  <img src="https://img.shields.io/badge/language-Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin">
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose">
  <img src="https://img.shields.io/badge/status-early%20development-00F0FF?style=for-the-badge" alt="Early development">
</p>

<p align="center">
  <a href="#-the-idea">The idea</a> ·
  <a href="#-at-a-glance">At a glance</a> ·
  <a href="#-features">Features</a> ·
  <a href="#-screenshots">Screenshots</a> ·
  <a href="#-architecture">Architecture</a> ·
  <a href="#-build">Build</a> ·
  <a href="#-roadmap">Roadmap</a>
</p>

---

## ✦ The idea

Klyro Shell is a standalone Android terminal for people who want a capable command-line environment without sacrificing the Termux installation they already rely on.

It is designed around one non-negotiable rule:

> **Klyro and Termux are two completely separate apps, with two completely separate environments.**

Klyro gets its own Android application identity, private storage, home directory, package prefix, shell configuration, installed packages and terminal sessions. It must never overwrite, migrate, uninstall, or write into the user's existing Termux data.

The project is currently in its foundation phase. The interface and architecture are being built before the terminal runtime is considered production-ready.

Kivii is local-first, not offline-only: the app connects for updates and package setup,
and commands or tools you run can make their own network requests. Android controls
optional shared-file access. See **Settings → Privacy** for the storage boundary and
local diagnostics, and the [upstream notices](docs/UPSTREAM_NOTICES.md) for third-party code.

## ✦ At a glance

| Design | Runtime | Isolation | Developer workflow |
|:--|:--|:--|:--|
| Neon Obsidian visual system | Native Android PTY target | Independent app sandbox | Bash by default |
| Jetpack Compose + Material 3 | Real interactive shell | Separate `$HOME` and prefix | Optional Zsh |
| Restrained cyan / purple accents | ANSI terminal rendering | No dependency on installed Termux | Git, SSH, Python, Node.js, Java |
| Touch-first, keyboard-friendly UI | Multiple concurrent sessions | Package state owned by Klyro | Gradle and local servers |

<sub>Planned capabilities are targets, not claims that they are already implemented.</sub>

## ✦ Features

### ◈ A real terminal, not a terminal-shaped demo

- **PTY-backed shell sessions** — interactive commands, job control, signals and terminal resizing.
- **Bash first** — a familiar default shell, with Zsh available as an optional install.
- **ANSI support** — colors, cursor movement and terminal escape sequences.
- **Session management** — multiple independent sessions with separate process state.

### ◈ Built for multitasking

- **Horizontal session tabs** — switch sessions from the top of the screen; no permanent vertical sidebar.
- **Session controls** — create, close and rename sessions.
- **Background continuity** — preserve running sessions when navigating around the app, subject to Android process lifecycle limits.
- **Per-session state** — independent working directories and session metadata.

### ◈ A self-contained developer environment

- **Termux-compatible package workflow** — a dedicated package environment owned by Klyro.
- **Developer tools** — Git, SSH, Python, Node.js, Java/Kotlin, Gradle, Nano and Vim.
- **Local development** — run scripts and local servers directly on the device.
- **Storage access** — explicit Android storage permissions and user-controlled access.

### ◈ Your terminal, your setup

- Light and dark appearance options.
- Monospace font, text size and line spacing controls.
- Cursor and terminal color customization.
- Configurable shell and tab behavior.
- Copy, paste, text selection, command history and extra keys.

## ✦ Screenshots

These are temporary placeholders. They will be replaced with real device screenshots as the UI is implemented.

<table>
  <tr>
    <td align="center" width="50%">
      <img src="assets/readme/screenshot-terminal.svg" alt="Terminal screen placeholder" width="100%">
      <sub><strong>Terminal</strong> · Main shell interface</sub>
    </td>
    <td align="center" width="50%">
      <img src="assets/readme/screenshot-sessions.svg" alt="Sessions screen placeholder" width="100%">
      <sub><strong>Sessions</strong> · Horizontal tab management</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="assets/readme/screenshot-settings.svg" alt="Settings screen placeholder" width="100%">
      <sub><strong>Appearance</strong> · Personalization controls</sub>
    </td>
    <td align="center" width="50%">
      <img src="assets/readme/screenshot-environment.svg" alt="Environment screen placeholder" width="100%">
      <sub><strong>Environment</strong> · Independent packages and tools</sub>
    </td>
  </tr>
</table>

## ✦ Neon Obsidian

A dark, focused interface with a small number of expressive accents. Neon is used for state and interaction — never at the expense of terminal readability.

| Token | Color | Purpose |
|:--|:--:|:--|
| Background | `#0B0F19` | Main canvas |
| Surface | `#111827` | Primary surfaces |
| Elevated surface | `#1E293B` | Cards and controls |
| Primary text | `#E2E8F0` | Main content |
| Secondary text | `#94A3B8` | Supporting content |
| Cyan | `#00F0FF` | Active state and focus |
| Purple | `#8338EC` | Secondary accent |
| Error | `#FF0055` | Errors |
| Success | `#00FF66` | Successful actions |

## ✦ Architecture

The runtime is split into clear boundaries so the UI never owns shell-process logic. Klyro uses the Termux `terminal-view` UI with a locally vendored `terminal-emulator` module patched to reject terminal-originated OSC 52 clipboard writes.

```mermaid
flowchart TD
    UI["Jetpack Compose UI"] --> VM["ViewModel / Session State"]
    VM --> SM["Session Manager"]
    SM --> PTY["Termux PTY engine"]
    PTY --> SHELL["Bash / Zsh"]
    SHELL --> ENV["Klyro-owned userland"]
    ENV --> PKG["Package manager"]
    ENV --> HOME["Private HOME and config"]
```

### Isolation contract

- Application ID: `com.oryn.terminal (legacy application ID retained for installation continuity)`
- Private files, cache, preferences and session metadata belong to Klyro.
- The existing Termux package and its data are out of bounds.
- Any compatibility path mapping must happen inside Klyro's own proot environment.
- Package bootstrap archives must be pinned and checksum-verified before extraction.

### Technology direction

| Layer | Technology |
|:--|:--|
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Android minimum | API 26 target, subject to device testing |
| Terminal process | Termux terminal-view + Klyro-patched terminal-emulator |
| Userland compatibility | Termux packages via isolated proot mapping (under validation) |
| Build | Gradle / Android Gradle Plugin |
| Target ABI | ARM64 first |

## ✦ Build

The Android project scaffold is in place. Use Gradle 8.11.1, JDK 17, Android SDK 36 and NDK 27.0.12077973.

GitHub Actions prepares the ARM64 runtime assets before building. It verifies the official Termux stable APT metadata, then downloads these pinned packages:

| Package | Version |
|:--|:--|
| `proot` | `5.1.107.101` |
| `libtalloc` | `2.5.0` |
| `libandroid-shmem` | `0.7` |

The runtime files are extracted into APK assets with a SHA-256 manifest. Klyro verifies that manifest again before copying the files into its own private storage. The CI workflow performs this preparation automatically; a plain local Gradle build needs the generated files under `app/src/main/assets/proot/`.

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions builds and uploads it on pushes and pull requests to `main`.

A successful APK build proves compilation and packaging only. It does not prove that proot or Bash starts correctly on a physical device.

## ✦ Roadmap

- [x] Product requirements and isolation contract
- [x] Compare terminal foundations and document technical risks
- [x] Establish repository README and visual direction
- [x] Create Android application scaffold with Klyro identity
- [x] Integrate native PTY bridge into the Android project
- [x] Add a PTY-backed Bash session manager with isolated host environment and process-group cleanup
- [x] Add Klyro-private path layout and virtual Termux bind mapping
- [x] Add pinned, SHA-256-verified ARM64 bootstrap installer
- [x] Add the private ARM64 proot runtime installer and verified CI packaging
- [x] Pin the official Termux proot runtime package versions
- [ ] Validate bootstrap extraction, symlinks, proot and Bash execution on-device
- [ ] Verify independent app storage and Termux coexistence
- [x] Connect onboarding to the private bootstrap and proot installers
- [x] Connect the session manager to the Termux ANSI terminal renderer
- [ ] Validate Bash and real package-manager operations on ARM64
- [ ] Build horizontal session tabs and session lifecycle
- [ ] Add Zsh and developer tool presets
- [ ] Add settings, accessibility and terminal customization
- [x] Add OSC 52 clipboard-write regression coverage\n- [ ] Run automated tests and maintain reproducible CI builds
- [ ] Produce a tested release APK

## ✦ Project status

Klyro Shell is an early-stage personal project. Features listed above describe the intended product; they should not be interpreted as already available.

The current engineering priority is correctness: a truly independent environment, a reliable PTY lifecycle, safe bootstrap installation and real package operations. Visual polish comes after those foundations are verified.

---

<p align="center">
  <strong>KLYRO SHELL</strong><br>
  <sub>Independent by design. Built for the command line.</sub>
</p>

### Live Compose editing with HotSwan

Use Gradle 9.4.1 and JDK 17. Install Compose HotSwan 2.3.0 in Android Studio and set
`klyroHotSwan=true` in your user Gradle properties. Sync, run the local debug
app, select the device in the HotSwan window, then save a composable. Remove
the property and rebuild to return to the ordinary debug app.
