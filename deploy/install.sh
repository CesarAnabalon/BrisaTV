#!/usr/bin/env bash
# Publishes the BrisaTV download page. Simulates by default; use --apply to publish.
set -euo pipefail

MODE="${1:---dry-run}"
SOURCE="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
PARENT="${BRISATV_PARENT:-/var/www/homelab/apps}"
DEST="$PARENT/brisatv"
FILES=(index.html brisatv.apk)
SUDO="${BRISATV_SUDO-sudo}"

[[ "$MODE" == "--dry-run" || "$MODE" == "--apply" ]] || { echo "Usage: $0 --dry-run|--apply"; exit 1; }
[[ -d "$PARENT" ]] || { echo "ERROR: $PARENT does not exist."; exit 1; }
[[ ! -L "$DEST" ]] || { echo "ERROR: $DEST is a symbolic link."; exit 1; }
(cd "$SOURCE" && sha256sum --check SHA256SUMS)

for file in "${FILES[@]}"; do
    if cmp -s "$SOURCE/$file" "$DEST/$file"; then echo "[SAME] $file"; else echo "[CHANGED] $file"; fi
done
if [[ "$MODE" == "--dry-run" ]]; then echo "Simulation finished. Nothing was modified."; exit 0; fi

STAGE="$($SUDO mktemp -d "$PARENT/.brisatv-new.XXXXXX")"
trap '$SUDO rm -rf -- "$STAGE"' EXIT
for file in "${FILES[@]}"; do $SUDO install -m 0644 -- "$SOURCE/$file" "$STAGE/$file"; done
$SUDO chmod 0755 "$STAGE"

PREVIOUS=""
if [[ -d "$DEST" ]]; then
    BACKUPS="$HOME/homelab-backups/brisatv"
    mkdir -p "$BACKUPS"
    PREVIOUS="$BACKUPS/$(date +%Y%m%d-%H%M%S)"
    $SUDO mv -- "$DEST" "$PREVIOUS"
fi
if ! $SUDO mv -- "$STAGE" "$DEST"; then
    [[ -z "$PREVIOUS" ]] || $SUDO mv -- "$PREVIOUS" "$DEST"
    echo "ERROR: Publishing failed; the previous version was restored."
    exit 1
fi
echo "Published in $DEST${PREVIOUS:+ (previous version: $PREVIOUS)}"
