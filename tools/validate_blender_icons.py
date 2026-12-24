#!/usr/bin/env python3
"""Fail the Android build if Blender SVG assets or UI icon mappings are incomplete."""
from __future__ import annotations

import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app/src/main/assets/blender_icons"
KOTLIN = ROOT / "app/src/main/java"
ICON_SOURCE = KOTLIN / "com/zei3d/app/ZeiIcon.kt"

def fail(message: str) -> None:
    print(f"BLENDER ICON VALIDATION ERROR: {message}", file=sys.stderr)
    raise SystemExit(1)

if not ASSETS.is_dir():
    fail(f"missing asset directory: {ASSETS}")
svg_files = {p.stem for p in ASSETS.glob("*.svg")}
if len(svg_files) < 800:
    fail(f"expected >=800 original Blender SVGs, found {len(svg_files)}")

catalog = ASSETS / "icon_catalog.json"
if not catalog.is_file():
    fail("icon_catalog.json is missing")

source = ICON_SOURCE.read_text(encoding="utf-8")
aliases = dict(re.findall(r'"([^"]+)"\s+to\s+"([^"]+)"', source))
bad_aliases = [(name, target) for name, target in aliases.items() if target not in svg_files]
if bad_aliases:
    fail("aliases reference missing SVG files: " + ", ".join(f"{n}->{t}" for n, t in bad_aliases))

kotlin_files = list(KOTLIN.rglob("*.kt"))
explicit_names: set[str] = set()
for path in kotlin_files:
    text = path.read_text(encoding="utf-8")
    explicit_names.update(re.findall(r'ZeiIcon\s*\(\s*"([^"]+)"', text))

missing_calls = []
for name in sorted(explicit_names):
    target = aliases.get(name.lower())
    if target is None:
        raw = name.removeprefix("bl-").removeprefix("blender:").removesuffix(".svg")
        target = aliases.get(raw.replace("-", "_").lower(), raw.replace("-", "_").lower())
    if target not in svg_files:
        missing_calls.append(f"{name}->{target}")
if missing_calls:
    fail("UI icon calls have no original Blender SVG: " + ", ".join(missing_calls))

bad_xml = []
for stem in sorted(svg_files):
    path = ASSETS / f"{stem}.svg"
    try:
        root = ET.parse(path).getroot()
        if not root.tag.endswith("svg"):
            bad_xml.append(f"{stem}: root is not svg")
    except (ET.ParseError, OSError) as exc:
        bad_xml.append(f"{stem}: {exc}")
if bad_xml:
    fail("invalid SVG XML: " + "; ".join(bad_xml[:30]))

print(f"Blender icon validation passed: {len(svg_files)} SVG files, {len(aliases)} aliases, {len(explicit_names)} explicit UI icon names.")
