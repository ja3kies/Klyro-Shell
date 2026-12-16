# Klyro Shell notices

This file records the provenance of the code and assets distributed with Klyro
Shell. It supplements, and does not replace, the licence text that accompanies
each component.

## Klyro-owned source

Klyro-owned source code, documentation, and application assets are licensed
under the Apache License, Version 2.0. Copyright 2026 Klyro Shell contributors.

The full licence text is in `LICENSE` and is packaged with the application as
`assets/licenses/KLYRO-APACHE-2.0.txt`.

## Termux terminal emulator and terminal view

The vendored `terminal-emulator` module and the `terminal-view` dependency come
from the Termux project and Android Terminal Emulator. The Termux repository is
GPLv3-only with an Apache-2.0 exception for code originating in Android Terminal
Emulator; that exception is described in [`terminal-emulator/LICENSE.md`](terminal-emulator/LICENSE.md).
Provenance and local modifications are recorded in
[`terminal-emulator/UPSTREAM.md`](terminal-emulator/UPSTREAM.md) and
[`docs/UPSTREAM_NOTICES.md`](docs/UPSTREAM_NOTICES.md).

Klyro's Apache-2.0 licence does not relicense upstream Termux code outside that
exception.

## Chimera Terminal PTY provenance

The Klyro PTY adapter and JNI bridge (`PtyProcess.java` and `pty_bridge.cpp`)
were derived from the Chimera Terminal project. The exact upstream terms remain
under review; this notice does not resolve redistribution rights. See the
Chimera section of [`docs/UPSTREAM_NOTICES.md`](docs/UPSTREAM_NOTICES.md).

## Termux ARM64 PRoot runtime packages

Klyro ships unmodified ARM64 files extracted from pinned official Termux APT
packages:

| Package | Version | Upstream | Licence information |
|---|---:|---|---|
| `proot` | `5.1.107.104` | https://github.com/termux/proot | GPL-2.0, as declared by the [Termux package recipe](https://github.com/termux/termux-packages/blob/master/packages/proot/build.sh). |
| `libtalloc` | `2.5.0` | https://www.samba.org/ftp/talloc/ | GPL-3.0, as declared by the [Termux package recipe](https://github.com/termux/termux-packages/blob/master/packages/libtalloc/build.sh). |
| `libandroid-shmem` | `0.7` | https://github.com/termux/libandroid-shmem | BSD 3-Clause, as declared by the [Termux package recipe](https://github.com/termux/termux-packages/blob/master/packages/libandroid-shmem/build.sh). |

The corresponding Termux package copyright and licence files are copied into
`assets/proot/licenses` when supplied by each package. Those files and the
upstream package recipes remain authoritative for the applicable terms.

## Other bundled assets

- HugeIcons vectors — MIT. See `app/src/main/assets/licenses/hugeicons-MIT.txt`
  and https://github.com/hugeicons/hugeicons.
- Home illustrations — MIT. See
  `app/src/main/assets/licenses/home-illustrations-MIT.txt`.
- JetBrains Mono — SIL Open Font License 1.1. See `app/src/main/assets/fonts/OFL.txt`
  and https://www.jetbrains.com/lp/mono/.

## Dependency notices

Release packaging retains dependency licence metadata under `META-INF`,
including `AL2.0` and `LGPL2.1` files. Redistribution still requires compliance
with every bundled component's own licence and preservation of its notices.
