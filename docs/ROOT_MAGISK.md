# Optional MagiskSU access inside Klyro PRoot

## Implementation

Klyro exposes **no separate root toggle and never requests Magisk permission automatically**. If MagiskSU is present when a classic Bash session starts, Klyro prepares app-owned shims and exposes `su`. Explicitly typing `su`, `su -`, or `su -c "command"` invokes MagiskSU; **Magisk alone grants or denies authorization**. The one-shot `-c` form runs one shell command. Interactive `su` opens a root Bash shell whose generated rc sources Klyro Bash customization and then sets a red `[ROOT Klyro …]#` prompt.

Discovery is performed by `MagiskRootLocator` in the **Android host process**, not inside PRoot:

1. check `MAGISKTMP` and `magisk --path`, without `su`;
2. scan every dynamic `/dev` child directory (including tmpfs roots regardless of name), so `su` is found in any MagiskSU tmpfs mount;
3. check discovered roots for `su`, `su/bin/su`, `bin/su`, `.magisk/su`, and `.magisk/bin/su`;
4. check legacy/runtime locations such as `/debug_ramdisk`, `/sbin`, `/su`, `/system/bin`, `/system/xbin`, `/system/sbin`, `/magisk`, and `/data/adb/magisk` **without requiring any of them**.
5. a discovered dynamic root is usable only when a `su` executable is found in that root; legacy locations are optional rather than required.

No root permission, secret, Android user data directory, or personal `$PREFIX/bin/su` is read or replaced. Klyro generated files are confined to its app-owned Klyro root:

- `klyro-root-bin/su`
- `klyro-root-reentry.sh`
- `klyro-root-bashrc.sh`

Klyro's normal `PATH` gains `/klyro-root-bin` only when MagiskSU was detected. The app-owned `/klyro-root-bin/su` shim removes Klyro `LD_PRELOAD`/`LD_LIBRARY_PATH` only around Android `su`, and passes no user-controlled shell fragments. The command after `su -c` remains one shell command string executed by root Bash inside Klyro; it is not evaluated by the shim itself.

The shim calls MagiskSU with `/system/bin/sh`. A fixed inner command invokes `klyro-root-reentry.sh`. Reentry reconstructs **Klyro's original PRoot invocation**, not an unrelated Android root shell:

- private Klyro `rootfs`, Klyro `$PREFIX`, Klyro `$HOME`, `$TMPDIR`, `$PATH`, `$LD_PRELOAD`;
- original Klyro binds, including `/dev`, `/proc`, `/sys`, `/system`, Android runtime mounts where available, linker config, Klyro `/klyro-root-bin`, Klyro `$PREFIX`, and Klyro `$HOME`;
- Klyro `LD_LIBRARY_PATH`, `PROOT_LOADER`, `PROOT_TMP_DIR`, Klyro `LD_PRELOAD`, `TERM`, `COLORTERM`, `LANG`, `LC_ALL`, and other original Klyro environment restored by Magisk where provided;
- current Klyro working directory (`PWD`, captured before `su`), otherwise Klyro `$HOME`;
- Bash `--login` for interactive use, Klyro `.bashrc`, or Bash `-c` for `su -c`.

Root and calling Klyro `su` inherit the session's existing environment through MagiskSU; reentry restores Klyro-specific `PREFIX`, `HOME`, `PATH`, `TMPDIR`, and Bash startup values explicitly.

## Unchanged fallback and failures

When MagiskSU or Klyro shim setup is unavailable, Klyro uses the exact original PRoot command and environment. A Magisk runtime check or shim creation error does not prevent classic Klyro. Existing files are not deleted or moved. Ordinary Klyro `su` (if supplied by the private Termux environment) is not overwritten on disk; Klyro's app-owned `/klyro-root-bin/su` merely takes `PATH` precedence when MagiskSU is available.

- **Magisk permission denied:** `su` returns the MagiskSU `EACCES`/permission error; it does not retry with another root mechanism or change Magisk policy.
- **Magisk runtime unavailable:** no root shim is injected; classic Klyro remains available. An explicitly typed `su`, if any, uses only an existing `su`; Klyro never supplies one.
- **Runtime/daemon error:** MagiskSU reports the error. Check that Magisk daemon is running, Klyro is granted Superuser permission, SELinux policy permits it, and Magisk's runtime socket is available. Klyro diagnostic `MagiskSU available…` means detection only, not successful authorization.
- **Supported shim syntax:** `su`, `su -`, `su -c "command"`. Other `su` arguments are rejected by Klyro's shim; use `su -c` for arbitrary commands. Full MagiskSU options remain available only if Klyro's shim is bypassed with an explicit Android `su` path, which then leaves Klyro PRoot re-entry to the user.
- **Root-only `PATH`:** `PATH`, `$PREFIX`, `$HOME`, `$TMPDIR`, Klyro Bash, and Klyro Termux-prefixed commands remain available inside reentry. Normal Klyro shells receive no additional Android directories merely because this shim exists.

## Local automated validation (not physical root validation)

Automated tests cover dynamic `/dev` discovery ordering, legacy roots as optional rather than required, malformed/traversal paths, safe shell-quoted reentry argv, `PREFIX`, `HOME`, `PATH`, `TMPDIR`, Klyro `LD_PRELOAD`, PRoot loader/library/tmp restoration, current-directory restoration, `su -c`, interactive reentry, prompt setup, app-owned shim creation, unchanged personal files, and disabled runtime. Local `gradle test --max-workers=1`, `gradle :app:compileDebugAndroidTestKotlin`, and Python regressions validate source behavior without contacting Magisk.

## Required physical acceptance: Pixel 9 + Android 17 + Magisk

Do **not** mark Root functional until all checks pass on a Magisk-rooted Pixel 9 running Android 17:

1. Grant Klyro Magisk Superuser permission explicitly; test Deny first and confirm clean `Permission denied`, no retry, no policy bypass.
2. `su -c 'id -u'` prints exactly `0`; `su -c 'id'` shows `uid=0(root)`.
3. `su -c 'echo "$PREFIX"; command -v bash; pwd'` preserves Klyro `$PREFIX`, finds Klyro Bash, and prints the directory active before `su`.
4. `su -c 'printf "%s\n" "$HOME" "$TMPDIR" "$PATH"; pkg list-installed >/dev/null && echo PKG_OK'` confirms Klyro home/tmp, `$PREFIX/bin`, and Termux `pkg`.
5. `su -c 'echo root'`, exit code `0`, and `su -c 'exit 7'`, exit code `7`.
6. Interactive `su`; verify red `[ROOT Klyro …]#`, `id -u` prints `0`, `echo $PREFIX`, `pwd`, `bash`, `pkg`, shell editing, output, **PTY**, job control, resize, Ctrl-C, Ctrl-D, and current directory.
7. `mkdir`/file test only in a new app-owned or user-approved temporary directory; verify no personal files moved, overwritten, or deleted.
8. `su -c` with spaces, quotes, UTF-8, `$`, backticks, semicolons, newlines where supported by Bash `-c`, and shell metacharacters inside a **single quoted command argument**; verify no shim-level injection.
9. Magisk `magisk --path`, including dynamic `/dev/…`, `/debug_ramdisk`, `/sbin`, legacy absent variants; log discovered runtime paths without secrets.
10. Remove/deny Magisk runtime, restart classic Klyro, verify terminal creation, `$PREFIX`, Bash, `pkg`, existing sessions, and root disabled operation.
11. Build installable signed Preview APK and install it **over** an existing installation on Pixel 9; verify user data remains.
