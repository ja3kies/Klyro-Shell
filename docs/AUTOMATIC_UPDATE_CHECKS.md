# Automatic App Updates checks and downloads

Settings → App Updates adds two persisted preferences:

- **Check automatically** (`automatic_checks`, default `true`): check when App Updates opens and then every **6 hours while App Updates remains open**. Switching channels, changing session revision, disabling/re-enabling, or leaving/re-entering restarts scheduling. Leaving App Updates stops periodic checks. **Check for updates** and **Retry / refresh** remain available.
- **Download automatically** (`automatic_download`, default `false`): when a complete, non-stale update for the selected/permitted channel is found and no check/download/verification/install operation or installer return is pending, download it and run `KlyroUpdateInstaller.validate`. The update becomes **Install update** only after package name, versionCode, signature certificate, size, and release SHA-256 checks pass. Failed/invalid downloads are removed and not retried in a loop.

Both automatic checks and automatic downloads retain existing stale-response rejection, channel permission checks, `partialCheck` rejection, `keepDownloadedUpdate`, serialization, version-code checks, signed APK verification, cache management, and release diagnostics. No update is checked in normal non-App-Updates screens. Preview still requires explicit Preview opt-in; Stable remains the default. Automatic checks may contact GitHub according to the schedule; automatic downloads may use mobile data/storage.

**Automatic download is not automatic installation.** Klyro never invokes Android's package installer merely because a check or download succeeded. The user must press **Install update**, then separately confirm in Android; `KlyroUpdateInstaller` revalidates before handoff. If Android unknown-app permission is required, Klyro opens Android settings and requires the user to return and press Install. Klyro never clears app data, removes user files, disables signature verification, changes Magisk, or installs an older/unrelated version.

CI delivery remains independently automatic: eligible validated branches publish signed branch Previews; canonical promotion publishes `preview-latest`; App Updates chooses only newer compatible artifacts. App-side automatic checks discover an already-published update; they do not commit, merge `main`, publish an unsigned APK, or bypass Magisk/user/Android approval.
