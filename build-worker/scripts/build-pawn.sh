#!/usr/bin/env bash
set -euo pipefail

SRC_DIR="${1:?Missing source directory}"
OUT_DIR="${2:?Missing output directory}"
mkdir -p "$OUT_DIR"

if ! command -v pawncc >/dev/null 2>&1; then
  echo "pawncc: command not found" >&2
  exit 127
fi

cd "$SRC_DIR"
MAIN_PWN="$(find "$SRC_DIR" -type f -name '*.pwn' | head -n 1 || true)"
if [ -z "$MAIN_PWN" ]; then
  echo "[DRX-PAWN] No .pwn source file found in project archive." >&2
  exit 1
fi

OUT_AMX="$OUT_DIR/DRX_${DRX_PROJECT_NAME:-Script}.amx"
FLAGS=("-o${OUT_AMX}")
if [ "${DRX_SAMP_PRESET:-false}" = "true" ]; then
  FLAGS+=("-;+" "-(+" "-d3")
fi
if [ -d "$SRC_DIR/include" ]; then
  FLAGS+=("-i$SRC_DIR/include")
fi

echo "[DRX-PAWN] Compiling $MAIN_PWN -> $OUT_AMX"
pawncc "$MAIN_PWN" "${FLAGS[@]}"

if [ ! -s "$OUT_AMX" ]; then
  echo "[DRX-PAWN] pawncc did not generate a non-empty .amx file." >&2
  exit 1
fi

sha256sum "$OUT_AMX" > "$OUT_AMX.sha256"
echo "[DRX-PAWN] Verified .amx bytecode output: $OUT_AMX"
