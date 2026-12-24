#!/usr/bin/env python3
"""Validate the staged official Blender Android ARM64 runtime before packaging."""

from __future__ import annotations

import argparse
import struct
import sys
import zipfile
from pathlib import Path

EXPECTED_MACHINE_AARCH64 = 183  # ELF e_machine: EM_AARCH64


def fail(message: str) -> None:
    raise SystemExit(f"Blender runtime validation FAILED: {message}")


def validate_elf(path: Path) -> None:
    try:
        header = path.read_bytes()[:20]
    except OSError as exc:
        fail(f"cannot read {path}: {exc}")
    if len(header) < 20 or header[:4] != b"\x7fELF":
        fail(f"{path} is not a valid ELF shared library")
    if header[4] != 2:
        fail(f"{path} is not ELF64 (class={header[4]})")
    if header[5] != 1:
        fail(f"{path} is not little-endian ELF")
    machine = struct.unpack_from("<H", header, 18)[0]
    if machine != EXPECTED_MACHINE_AARCH64:
        fail(f"{path} targets ELF machine {machine}, expected AArch64 (183)")


def validate(stage: Path) -> int:
    lib_dir = stage / "lib" / "arm64-v8a"
    blender_lib = lib_dir / "libblender.so"
    sdl_lib = lib_dir / "libSDL3.so"
    runtime_dir = stage / "assets" / "extract"
    revision_file = stage / "assets" / "wide_support.rev"

    if not blender_lib.is_file() or blender_lib.stat().st_size == 0:
        fail(f"missing or empty {blender_lib}")
    if not sdl_lib.is_file() or sdl_lib.stat().st_size == 0:
        fail(f"missing or empty {sdl_lib}")
    if not runtime_dir.is_dir() or not any(path.is_file() for path in runtime_dir.rglob("*")):
        fail(f"missing or empty extracted runtime directory {runtime_dir}")
    if not revision_file.is_file() or not revision_file.read_text(encoding="utf-8").strip():
        fail(f"missing or empty {revision_file}")

    libraries = sorted(lib_dir.glob("*.so"))
    if not libraries:
        fail(f"no shared libraries found in {lib_dir}")
    for library in libraries:
        validate_elf(library)

    runtime_files = [path for path in runtime_dir.rglob("*") if path.is_file()]
    if not runtime_files:
        fail(f"{runtime_dir} contains no runtime files")

    print(
        "Blender runtime validation PASSED: "
        f"{len(libraries)} AArch64 shared libraries including SDL3, "
        f"{len(runtime_files)} extracted runtime files, "
        f"revision={revision_file.read_text(encoding='utf-8').strip()}"
    )
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--stage",
        type=Path,
        default=Path("third_party/blender_build_android/android_apk_stage_full"),
        help="directory containing the extracted Blender Android APK payload",
    )
    args = parser.parse_args()
    return validate(args.stage)


if __name__ == "__main__":
    sys.exit(main())
