#!/usr/bin/env bash
set -euo pipefail

SRC_DIR="${1:?Missing source directory}"
OUT_DIR="${2:?Missing output directory}"
mkdir -p "$OUT_DIR"

if ! command -v arduino-cli >/dev/null 2>&1; then
  echo "arduino-cli: command not found" >&2
  exit 127
fi

FQBN="${DRX_FQBN:-arduino:avr:uno}"
SKETCH_FILE="$(find "$SRC_DIR" -type f -name '*.ino' | head -n 1 || true)"
if [ -z "$SKETCH_FILE" ]; then
  echo "[DRX-ARDUINO] No .ino sketch found in workspace." >&2
  exit 1
fi

SKETCH_DIR="$(dirname "$SKETCH_FILE")"
BUILD_OUT="/tmp/drx_arduino_out"
mkdir -p "$BUILD_OUT"

echo "[DRX-ARDUINO] Compiling sketch $SKETCH_FILE for FQBN=$FQBN (Cloud compile only; physical USB upload requires local host)"
arduino-cli compile --fqbn "$FQBN" --output-dir "$BUILD_OUT" "$SKETCH_DIR"

ARTIFACT="$(find "$BUILD_OUT" -type f \( -name '*.hex' -o -name '*.bin' \) | head -n 1 || true)"
if [ -z "$ARTIFACT" ] || [ ! -s "$ARTIFACT" ]; then
  echo "[DRX-ARDUINO] Compilation failed to produce firmware binary." >&2
  exit 1
fi

EXT="${ARTIFACT##*.}"
OUT_NAME="DRX_${DRX_PROJECT_NAME:-Sketch}.${EXT}"
cp "$ARTIFACT" "$OUT_DIR/$OUT_NAME"
sha256sum "$OUT_DIR/$OUT_NAME" > "$OUT_DIR/$OUT_NAME.sha256"
echo "[DRX-ARDUINO] Cloud firmware artifact verified: $OUT_DIR/$OUT_NAME"
