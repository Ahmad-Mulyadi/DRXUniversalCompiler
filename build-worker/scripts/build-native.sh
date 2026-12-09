#!/usr/bin/env bash
set -euo pipefail

SRC_DIR="${1:?Missing source directory}"
OUT_DIR="${2:?Missing output directory}"
mkdir -p "$OUT_DIR"

echo "[DRX-NATIVE] Starting NDK/Clang native compilation in $SRC_DIR"
cd "$SRC_DIR"

ABI="${DRX_ARCH:-arm64-v8a}"
STD="${DRX_CPP_STD:-c++20}"
OPT="${DRX_OPT_LEVEL:--O2}"

if [ -f "CMakeLists.txt" ]; then
  if ! command -v cmake >/dev/null 2>&1; then
    echo "cmake: command not found" >&2
    exit 127
  fi
  TOOLCHAIN_FILE="${ANDROID_NDK_HOME}/build/cmake/android.toolchain.cmake"
  cmake -B /tmp/drx_cmake_build -S "$SRC_DIR" \
    -G Ninja \
    -DCMAKE_TOOLCHAIN_FILE="$TOOLCHAIN_FILE" \
    -DANDROID_ABI="$ABI" \
    -DANDROID_PLATFORM=android-24
  cmake --build /tmp/drx_cmake_build --config Release
  ARTIFACT="$(find /tmp/drx_cmake_build -type f -name '*.so' | head -n 1 || true)"
else
  if ! command -v clang++ >/dev/null 2>&1; then
    echo "clang++: command not found" >&2
    exit 127
  fi
  mapfile -t SOURCES < <(find "$SRC_DIR" -type f \( -name '*.cpp' -o -name '*.c' \))
  if [ "${#SOURCES[@]}" -eq 0 ]; then
    echo "[DRX-NATIVE] No C/C++ source files found." >&2
    exit 1
  fi
  OUT_SO="/tmp/lib${DRX_PROJECT_NAME:-drx_native}.so"
  clang++ -shared -fPIC "-std=${STD}" "${OPT}" "${SOURCES[@]}" -o "$OUT_SO"
  ARTIFACT="$OUT_SO"
fi

if [ -z "$ARTIFACT" ] || [ ! -s "$ARTIFACT" ]; then
  echo "[DRX-NATIVE] Compilation produced no .so library." >&2
  exit 1
fi

file "$ARTIFACT" | grep -qi "ELF" || {
  echo "[DRX-NATIVE] Output is not a valid ELF binary." >&2
  exit 1
}

OUT_NAME="DRX_${DRX_PROJECT_NAME:-Native}_${ABI}.so"
cp "$ARTIFACT" "$OUT_DIR/$OUT_NAME"
sha256sum "$OUT_DIR/$OUT_NAME" > "$OUT_DIR/$OUT_NAME.sha256"
echo "[DRX-NATIVE] Verified ELF shared library: $OUT_DIR/$OUT_NAME"
