# Privacy

Klyro Shell is a local terminal. It does not include analytics, advertising, crash-reporting SDKs, or telemetry.

## Data the app stores

- Shell sessions, workspace files, and installed packages live inside the app's private storage or the user-selected SAF folder.
- Preferences, saved commands, plugin definitions, and theme choices are stored in private app preferences.
- Diagnostic reports are written only after a stability event or an explicit user request, remain in private storage, and are exported only through Android's document picker.

Android backup and device-transfer extraction are disabled for app data.

## Network access

Klyro uses the network only for:

- checking and downloading signed updates from the project's GitHub releases,
- downloading the pinned Termux bootstrap archive,
- fetching the pinned Termux package metadata during a build, not at runtime.

The app does not upload terminal content, command history, file paths, or diagnostic reports. There is no remote shell or cloud sync.

## Clipboard

Clipboard text is read only for an explicit paste action. Pastes are bounded and reject invisible control characters. Terminal-originated OSC 52 clipboard writes are disabled. Selection copy is limited to the visible/owned terminal surface.

## Screenshots and Recents

Screen protection is enabled by default: the terminal window uses `FLAG_SECURE` and suppresses Recents screenshots on supported Android versions. A user can opt out in Settings → Privacy when they need to capture terminal output. With protection enabled, screenshots and screen recordings of the app are blocked by Android.

## Permissions

- `INTERNET`: updates and bootstrap download.
- `REQUEST_INSTALL_PACKAGES`: user-approved sideload updates. Klyro never installs silently.
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE`: keep user-started terminal processes alive while backgrounded.
- `POST_NOTIFICATIONS`: show the foreground-session notification on Android 13+.

Klyro does not request broad storage access. Imports and exports use Android's Storage Access Framework.

## Contact

For privacy questions, open a non-sensitive issue. For security problems, follow `SECURITY.md`.
