# Verify the published Kivii Preview

After the approved cumulative Android run publishes Preview, check what App Updates
actually serves. This read-only command does not build, install or publish an APK.
It checks both the global and canonical-branch release tags independently and
prints one JSON proof only if both agree.

Prerequisites: Python 3.11+, curl, and Android Build Tools (`aapt` and `apksigner`).
Use the expected commit, run, version/code and signer from trusted build evidence;
use the previously distributed version code for the monotonicity check. Do not copy
expected values from the feeds being checked.

Example (Kivii 0.5.0 beta 1):

```sh
python3 tools/verify_kivii_preview.py \
  --android-build-tools "$ANDROID_HOME/build-tools/36.0.0" \
  --commit 62faaa210428720fcbbac0a5b5bef9480892f689 \
  --run 48018652659 --code 224532 --previous-code 221332 \
  --version '0.5.0-beta.1+build.2245.1' \
  --certificate 01a7e05326237fdfa4cda54e75fb8164cbe12bbc964d36e2d9c2d1a8ef7e5c14
```

A nonzero exit means the Preview is not yet verified. Fix the mismatch or wait
for the verified candidate to finish publishing; do not lower the expectations.
This proof is about distribution and does not replace Android upgrade tests or
the physical-device Stable gate.

```sh
python3 -m unittest discover -s tools -p test_verify_kivii_preview.py
```
