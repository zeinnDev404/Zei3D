#!/usr/bin/env python3
"""Sync Blender's complete SVG UI icon set and enum catalog into Zei3D assets."""
from __future__ import annotations

import json
import re
import shutil
import subprocess
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DEST = ROOT / "app/src/main/assets/blender_icons"
REPO = "https://github.com/blender/blender.git"
SVG_DIR = "release/datafiles/icons_svg"
HEADER = "source/blender/editors/include/UI_icons.hh"
LICENSE = "doc/license/GPL-license.txt"


def run(*args: str, cwd: Path | None = None) -> None:
    subprocess.run(args, cwd=cwd, check=True)


def main() -> None:
    # Reuse the checked-out asset set on subsequent Gradle invocations.
    existing_svgs = list(DEST.glob("*.svg")) if DEST.is_dir() else []
    catalog_path = DEST / "icon_catalog.json"
    # Do not trust a stale partial directory. Blender's current official SVG
    # library contains 800+ files; incomplete caches must be rebuilt.
    if len(existing_svgs) >= 800 and catalog_path.is_file():
        try:
            catalog = json.loads(catalog_path.read_text(encoding="utf-8"))
            if int(catalog.get("icon_count", 0)) >= 800:
                print(f"Verified Blender SVG cache: {len(existing_svgs)} assets in {DEST}")
                return
        except (OSError, ValueError, TypeError):
            pass

    with tempfile.TemporaryDirectory(prefix="zei3d-blender-icons-") as tmp:
        checkout = Path(tmp) / "blender"
        run("git", "clone", "--depth", "1", "--filter=blob:none", "--sparse", REPO, str(checkout))
        run(
            "git", "sparse-checkout", "set", "--no-cone",
            f"/{SVG_DIR}/**", f"/{HEADER}", f"/{LICENSE}",
            cwd=checkout,
        )

        source = checkout / SVG_DIR
        header_path = checkout / HEADER
        license_path = checkout / LICENSE
        if not source.is_dir() or not header_path.is_file() or not license_path.is_file():
            raise SystemExit("Blender SVG icon source, enum header, or license is missing.")

        if DEST.exists():
            shutil.rmtree(DEST)
        DEST.mkdir(parents=True)
        for svg in sorted(source.glob("*.svg")):
            shutil.copy2(svg, DEST / svg.name)

        category = "General"
        entries = []
        header_text = header_path.read_text(encoding="utf-8")
        for line in header_text.splitlines():
            comment = re.search(r"/\*\s*([^*]+?)\s*\*/", line)
            if comment and not line.lstrip().startswith("/* NOTE"):
                label = comment.group(1).strip()
                if label and label.isupper() and len(label) < 48:
                    category = label.title()
            match = re.search(r"DEF_ICON(?:_[A-Z]+)?\(([^)]+)\)", line)
            if match:
                icon_id = match.group(1).strip()
                filename = icon_id.lower() + ".svg"
                entries.append({
                    "id": icon_id,
                    "category": category,
                    "asset": f"blender_icons/{filename}" if (DEST / filename).is_file() else None,
                })

        (DEST / "icon_catalog.json").write_text(
            json.dumps({
                "source": REPO,
                "source_header": HEADER,
                "icon_count": len(list(DEST.glob("*.svg"))),
                "icons": entries,
            }, indent=2) + "\n",
            encoding="utf-8",
        )
        shutil.copy2(license_path, DEST / "GPL-2.0-or-later.txt")
        (DEST / "NOTICE.txt").write_text(
            "Blender SVG UI icons are Copyright Blender Authors.\n"
            "Source: https://github.com/blender/blender/tree/main/release/datafiles/icons_svg\n"
            "The bundled Blender icon assets are licensed under GPL-2.0-or-later.\n"
            "See GPL-2.0-or-later.txt and icon_catalog.json for attribution and mapping.\n",
            encoding="utf-8",
        )
        print(f"Synced {len(list(DEST.glob('*.svg')))} Blender SVG icons into {DEST}")


if __name__ == "__main__":
    main()
