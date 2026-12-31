#!/usr/bin/env bash
# Builds dist/brisatv-web.tar.gz from the release APK.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
APK=app/build/outputs/apk/release/app-release.apk
OUT=dist/brisatv-web
VERSION="$(sed -n 's/.*versionName = "\(.*\)".*/\1/p' app/build.gradle.kts)"
mkdir -p "$OUT"
cp "$APK" "$OUT/brisatv.apk"
cp deploy/install.sh "$OUT/"
SHA="$(sha256sum < "$APK" | cut -d' ' -f1)"
SIZE="$(( ($(wc -c < "$APK") + 500000) / 1000000 ))"
sed -e "s/@VERSION@/$VERSION/" -e "s/@SIZE@/$SIZE/" -e "s/@SHA256@/$SHA/" deploy/index.html > "$OUT/index.html"
(cd "$OUT" && sha256sum --text index.html brisatv.apk > SHA256SUMS)
tar -C dist -czf dist/brisatv-web.tar.gz brisatv-web
