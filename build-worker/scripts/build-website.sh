#!/usr/bin/env bash
set -euo pipefail

SRC_DIR="${1:?Missing source directory}"
OUT_DIR="${2:?Missing output directory}"
mkdir -p "$OUT_DIR"

echo "[DRX-WEB] Validating and packaging website bundle from $SRC_DIR"
cd "$SRC_DIR"

if [ ! -f "index.html" ] && [ -z "$(find "$SRC_DIR" -maxdepth 2 -name 'index.html' | head -n 1)" ]; then
  echo "[DRX-WEB] index.html missing from website archive." >&2
  exit 1
fi

OUT_ZIP="$OUT_DIR/DRX_${DRX_PROJECT_NAME:-Website}_dist.zip"
zip -qr "$OUT_ZIP" . -x "project.json"
sha256sum "$OUT_ZIP" > "$OUT_ZIP.sha256"
echo "[DRX-WEB] Packaged verified website distribution: $OUT_ZIP"
