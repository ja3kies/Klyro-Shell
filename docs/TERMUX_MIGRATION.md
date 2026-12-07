# Termux → Klyro: safe migration contract

Goal: prepare to use Klyro on its own without uninstalling Termux, granting broad access, or replacing Klyro's working runtime.

## Flow

1. **Réglages → Stockage → Migrer depuis Termux.** Choose existing folders through Android's system picker (Termux exposes its files through its document provider when available). No root, ADB, persistent source permission, or cloud is required. If the provider is unavailable, choose an export from local storage.
2. **Preview first.** Show the project folders and sizes, candidate config files, available/already installed/missing packages, and free space. Do not copy caches, model weights, user credentials or storage aliases by default.
3. **Copy safely.** Start with projects, into an isolated folder in private Klyro HOME with original relative structure. Reject malformed paths and links, avoid overwrites, bound bytes and file count, keep the old environment intact on error or cancellation. Never run imported scripts or activate profiles automatically. Sensitive files should use a separate explicit private transfer, not a shared-storage export.
4. **Reinstall packages.** Use only Klyro's own verified package index, retain its existing sources and settings; no copied `$PREFIX`, executable, package database, arbitrary URLs or repository signing keys. Preview the list first, then require an explicit install action. npm/pip and other package managers are separate follow-ups, not covered by the first APT plan.
5. **Validate in Klyro.** Open a project workspace and verify its current directory and Git status, a real APT install, Gradle and a manual model/CLI run. Run in an Android profile without Termux installed. Nothing deletes Termux or assumes this is a complete clone.

The initial package planner consumes a user-selected plain-text `apt-mark showmanual` snapshot. It operates in memory, rejects malformed or oversized inputs, deduplicates entries and separates installed, available and unavailable packages. It does not expose a settings screen or perform transfer or installation by itself.

Sources: [Termux app file-system layout and document provider](https://github.com/termux/termux-packages/wiki/Termux-file-system-layout), [how Termux packages are built for their runtime paths](https://github.com/termux/termux-packages/wiki/Termux-execution-environment).
