# Optional direct storage for Klyro

`klyro-setup-storage` (and `--shared`) requests Android shared storage access by default, matching the expected Termux setup flow. `--folder` explicitly opens the scoped folder picker; that grant is not a POSIX mount. Settings → Storage → Shared storage offers the same direct access. This shows a separate explanation before the
Android permission screen. Declining does not disable scoped import or export.

Android 11+ uses the special all-files access screen for Klyro. Android 8–9 uses
legacy read/write grants; Android 10 keeps the file picker. With access granted,
new interactive shells get one mount for primary shared storage
at `/mnt/klyro-shared`; existing sessions and APK-managed package subprocesses
do not get a new mount. `~/storage/downloads` is created only if free, and existing
user links, files and directories are never replaced. External storage is not
read or linked without permission. The system can revoke access, and private
directories of other apps are not unlocked. Commands and packages launched by
the user may read or modify shared files. The app always supports scoped imports.

Physical acceptance: deny once, run again and allow, open a fresh session and
create/read/delete one disposable file in Downloads. Verify that a pre-existing
`~/storage` directory remains untouched, then revoke access in Android Settings
and confirm that a new session no longer has the mount and scoped import still
works. Do not use any existing files as test fixtures.
