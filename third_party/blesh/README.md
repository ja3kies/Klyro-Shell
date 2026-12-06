# ble.sh prompt editor

- Upstream: https://github.com/akinomyoga/ble.sh
- Source: `152942758f567e51fd17bdc7b3783d27b3c476aa`
- Build's contrib submodule: `d2109203480a7dfe1dead5f5f8f9f15a9146c90d`
- License: BSD 3-Clause (see LICENSE.md; also inside the runtime archive).
- Runtime archive: `app/src/main/assets/prompt-editor/ble-1529427.zip`
- SHA-256: `5f11b181e006ca3c3d2102287ec86337137cf84416ef9a65c0940753420cada0`

The archive contains the compiled Bash editor and its runtime modules, not
user configuration, generated caches, contrib code, or upstream test scripts.
Reproduce the archive from the reviewed build's `out/ble.sh` with
`tools/prompt-pty/package_editor.py`. The branch remains non-publishing while
Android's installer and explicit consent are not wired.
