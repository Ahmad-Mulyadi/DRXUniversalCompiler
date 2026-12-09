#!/usr/bin/env bash
set -euo pipefail

SRC_DIR="${1:?Missing source directory}"
OUT_DIR="${2:?Missing output directory}"
mkdir -p "$OUT_DIR"

echo "[DRX-ANDROID] Starting real Android build in $SRC_DIR"
cd "$SRC_DIR"

if [ -f "./gradlew" ]; then
  chmod +x ./gradlew
  GRADLE_BIN="./gradlew"
elif command -v gradle >/dev/null 2>&1; then
  GRADLE_BIN="gradle"
else
  echo "gradle: command not found" >&2
  exit 127
fi

BUILD_KIND="${DRX_BUILD_TYPE:-DEBUG}"
FORMAT="${DRX_OUTPUT_FORMAT:-apk}"

if [ "${FORMAT,,}" = "aab" ]; then
  if [ "${BUILD_KIND,,}" = "release" ]; then
    "$GRADLE_BIN" --no-daemon bundleRelease
  else
    "$GRADLE_BIN" --no-daemon bundleDebug
  fi
  ARTIFACT="$(find "$SRC_DIR" -type f -name '*.aab' | head -n 1 || true)"
else
  if [ "${BUILD_KIND,,}" = "release" ]; then
    "$GRADLE_BIN" --no-daemon assembleRelease
  else
    "$GRADLE_BIN" --no-daemon assembleDebug
  fi
  ARTIFACT="$(find "$SRC_DIR" -type f -name '*.apk' | head -n 1 || true)"
fi

if [ -z "$ARTIFACT" ] || [ ! -s "$ARTIFACT" ]; then
  echo "[DRX-ANDROID] Build finished without producing a non-empty .${FORMAT} artifact." >&2
  exit 1
fi

OUT_NAME="DRX_${DRX_PROJECT_NAME:-App}_${BUILD_KIND^^}.${FORMAT,,}"
cp "$ARTIFACT" "$OUT_DIR/$OUT_NAME"
sha256sum "$OUT_DIR/$OUT_NAME" > "$OUT_DIR/$OUT_NAME.sha256"
echo "[DRX-ANDROID] Verified output: $OUT_DIR/$OUT_NAME ($(wc -c < "$OUT_DIR/$OUT_NAME") bytes)"
