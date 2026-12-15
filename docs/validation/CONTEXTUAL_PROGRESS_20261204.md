# Show long-running work where it started

- **Packages:** the card's action becomes a progress dialog with the package
  name. APT's C-locale status stream identifies download and installation;
  the percentage is APT's download estimate, not the percentage of the entire
  install. Klyro verifies the installed version afterward. The dialog can be
  minimized and reopened in the catalog. The current write remains single-flight
  and visible across Activity recreation while the process is alive. The app
  does not promise to resume an interrupted write after process death.
- **App Updates:** show bytes received and the size published in metadata or
  declared by the response, if known. The download size limit is not a progress
  denominator. Verifying the update and handing it to Android are separate
  states. Closing Settings still cancels the scoped download.
- **Home setup:** show the current bootstrap phase (download, extract,
  paths or verify) rather than the internal weighted progress estimate.
  The existing setup ledger reconnects the view to the running installer.
- **Terminal:** arbitrary commands still report running/idle only. Klyro
  cannot infer their total progress or time remaining.
- Phase changes are announced independently of the changing number. With
  reduced motion, indeterminate work keeps a readable, static label.

Checked the APT status stream with a download-only ARM64 package on a host
fixture (no installation). JVM tests cover malformed progress records,
separate phases, stale percentages, and reset. Compose compilation and the
source contracts are not substitutes for Pixel acceptance. On device, test a
real OpenJDK install, a Preview download including Cancel, and setup in a
test profile; also check background/return and reduced motion.
