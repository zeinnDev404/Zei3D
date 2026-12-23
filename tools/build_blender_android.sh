#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BLENDER_DIR="$ROOT/third_party/blender"
STAGE_DIR="$ROOT/third_party/blender_build_android/android_apk_stage_full"

if [[ ! -f "$BLENDER_DIR/build_files/android/build.py" ]]; then
  echo "Initialize the Blender submodule first: git submodule update --init --recursive third_party/blender" >&2
  exit 2
fi

echo "Building the FULL ARM64 Blender profile."
echo "Requires JDK 17, Android SDK/NDK 28.2.13676358, CMake >= 3.26,"
echo "Ninja, Meson, Python 3.13, GCC >= 14 or Clang >= 17, and substantial"
echo "disk/RAM (the pinned donor guide estimates roughly 60 GB)."
cd "$BLENDER_DIR"
# Build the donor's complete third-party stack before Blender itself.
python3 build_files/android/deps/build.sh all
python3 build_files/android/build.py full

for required in "$STAGE_DIR/lib/arm64-v8a/libblender.so" "$STAGE_DIR/assets/blender_runtime.zip"; do
  if [[ ! -s "$required" ]]; then
    echo "Missing required FULL runtime output: $required" >&2
    exit 3
  fi
done

find "$STAGE_DIR/lib/arm64-v8a" -maxdepth 1 -name "*.so" -print -quit | grep -q . || {
  echo "No ARM64 shared libraries were staged." >&2
  exit 4
}
echo "FULL Blender runtime staged. Build Zei3D with ./gradlew :app:assembleDebug"
