#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BLENDER_DIR="$ROOT/third_party/blender"
# Match the donor's canonical layout while keeping all generated build products
# outside the Blender source checkout.
export BUILD_BASE="$ROOT/third_party/blender_build_android"
STAGE_DIR="$BUILD_BASE/android_apk_stage_full"

if [[ ! -f "$BLENDER_DIR/build_files/android/build.py" ]]; then
  echo "Initialize the Blender submodule first: git submodule update --init --recursive third_party/blender" >&2
  exit 2
fi

echo "Building Blender's FULL ARM64 dependency set."
echo "Requires JDK 17, Android SDK/NDK pinned by the donor env.sh, CMake/Ninja,"
echo "Meson, Python host tooling, GCC >= 14 or Clang >= 17, and substantial"
echo "disk/RAM (the donor guide estimates roughly 60 GB)."
cd "$BLENDER_DIR"

# The donor dependency builder takes no 'all' positional argument. Passing one
# is not part of its documented interface and can stop the build before Blender.
bash build_files/android/deps/build.sh

echo "Building Blender FULL, including its native Vulkan/GHOST Android viewport."
python3 build_files/android/build.py full

# build.py invokes the donor packager. Its stage contains the actual ARM64
# engine, every resolved shared dependency, and the complete scripts/datafiles
# payload. Gradle consumes these exact directories.
for required in \
  "$STAGE_DIR/lib/arm64-v8a/libblender.so" \
  "$STAGE_DIR/assets/blender_runtime.zip" \
  "$STAGE_DIR/assets/blender_runtime.rev"; do
  if [[ ! -s "$required" ]]; then
    echo "Missing required FULL Blender runtime output: $required" >&2
    exit 3
  fi
done

if ! find "$STAGE_DIR/lib/arm64-v8a" -maxdepth 1 -type f -name "*.so" -print -quit | grep -q .; then
  echo "No ARM64 shared libraries were staged." >&2
  exit 4
fi

echo "FULL Blender engine and runtime payload staged at: $STAGE_DIR"
echo "Next: ./gradlew :app:assembleDebug"
