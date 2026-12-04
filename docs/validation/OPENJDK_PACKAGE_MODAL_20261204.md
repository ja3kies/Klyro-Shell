# OpenJDK 17 catalog installation and modal hierarchy

The Pixel report shows that Oryn's wrapper and SDK 35 target were detected. After an install attempt, the catalog displayed a generic Termux error. That string was emitted on any nonzero APT process exit; it discarded the diagnostic and is not evidence of a particular underlying cause.

- Verified the OpenJDK 17 aarch64 archive and the bootstrap against the recorded SHA-256 values. On the exact bootstrap package-status fixture and Termux package index, the host APT dry run resolved 42 install/upgrade operations by default versus 33 when excluding recommends. The latter omits the optional OpenJDK X11 package and keeps required dependencies. Neither plan removes a package. This tests dependency resolution, not installation on Android.
- The Gradle/terminal JDK card now excludes optional recommends, while keeping exact-version, signed-source and no-removal guards. No silent retries or repair commands.
- Catalog APT failures now show a bounded classification and an exit code, not raw process output. Disk space, lock, interrupted state, trust, outdated metadata, network, dependency and configuration failures have distinct messages. Unknown output remains unknown. Truncated install/refresh output retains a bounded tail for classification.
- The shared Material palette no longer maps every role to the accent. Secondary and tertiary have neutral roles; elevated sheets are not tinted by the accent. Project preparation splits results into Gradle, JDK and SDK and keeps its accent on the main action. Catalog dialogs make the title, version, notes and actions visually distinct.

Device acceptance: install this Preview, open Prepare project for Oryn, then open the JDK card and install. On success, run `java -version` and `javac -version` in Klyro and repeat the project check. On failure, record the displayed reason and exit code. This is separate from checking the Android SDK or building Oryn.

## Pixel follow-up: APT exit 100, package index mismatch

The retry on Preview 2091.1 showed the package-index category and exit code
100. That narrows the failure but does not identify which package URL or local
index entry caused it. The default mirror and origin listed the same ARM64
OpenJDK 17 version (17.0.21.1). On a clean bootstrap dependency plan, all 33
archive URLs returned HTTP 200 on the default mirror at the time of the check.
The device's installed package state and cached index were not available.

The error now offers **Refresh index** if an installation hits this category.
It uses the same authenticated refresh as the catalog. A failed refresh
reports its own result, and a successful one reopens the package sheet with
old data cleared. Installation still requires a separate press; refresh never
installs the original or a replacement version.
