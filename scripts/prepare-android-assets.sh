#!/usr/bin/env bash
# Prepare the verified runtime and bundled terminal font for local builds and CI.
set -euo pipefail
cd "$(dirname "$0")/.."

for tool in python3 gpgv dpkg-deb readelf curl git; do
    command -v "$tool" >/dev/null || { echo "Missing build tool: $tool" >&2; exit 1; }
done

staging="$(mktemp -d)"
trap 'rm -rf -- "$staging"' EXIT
python3 tools/prepare_proot_runtime.py "$staging/runtime"

runtime_libs="$staging/runtime/jniLibs/arm64-v8a"
for lib in "$runtime_libs"/*.so; do
    header="$(LC_ALL=C readelf -h "$lib")"
    if ! grep -Eq '^[[:space:]]*Machine:[[:space:]]+AArch64$' <<< "$header"; then
        echo "Expected an ARM64 library: $lib" >&2
        exit 1
    fi
done
talloc_dynamic="$(LC_ALL=C readelf -d "$runtime_libs/libtalloc.so")"
if ! grep -Eq 'SONAME.*\[libtalloc\.so\.2\]' <<< "$talloc_dynamic"; then
    echo "libtalloc does not declare the required libtalloc.so.2 SONAME." >&2
    exit 1
fi

# The font and its license are pinned independently of the runtime index.
font_commit="20447ce63b9ce38ab1757d14137467f7d268224a"
font_file="JetBrainsMono-Regular.ttf"
font_dir="app/src/main/assets/fonts"
curl --proto '=https' --proto-redir '=https' --fail --silent --show-error --location --retry 3 \
    "https://raw.githubusercontent.com/ccch1mneyyy/dsh-Go/$font_commit/app/assets/fonts/$font_file" \
    --output "$staging/$font_file"
if [[ "$(git hash-object "$staging/$font_file")" != dff66cc50702c75abd025dcf49f62a4dcc2d72de ||
      "$(wc -c < "$staging/$font_file")" -ne 273900 ||
      "$(git hash-object "$font_dir/OFL.txt")" != 8bee4148c1d54dbf5dae6d6c117fc80414266abb ]]; then
    echo "JetBrains Mono font or license verification failed." >&2
    exit 1
fi

# Run all checks before replacing any generated files in the checkout.
mkdir -p app/src/main/jniLibs app/src/main/assets
cp -R "$staging/runtime/jniLibs/." app/src/main/jniLibs/
cp -R "$staging/runtime/assets/." app/src/main/assets/
cp "$staging/$font_file" "$font_dir/"
cat app/src/main/assets/proot/runtime-manifest.txt
echo "Prepared verified ARM64 runtime and JetBrains Mono font."
