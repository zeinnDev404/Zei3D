#!/usr/bin/env python3
"""Hide TouchView's draggable blank controller gizmo (the floating + circle)."""
from pathlib import Path
import argparse
import sys

def patch(path: Path) -> bool:
    source = path.read_text(encoding="utf-8")
    marker = "        self.controller.draw_prepare()"
    if "ZEI3D_HIDE_FLOATING_PLUS" in source:
        return False
    if marker not in source:
        return False
    replacement = (
        marker + "\n"
        + "        # ZEI3D_HIDE_FLOATING_PLUS: this blank controller renders as the unwanted floating +.\n"
        + "        self.controller.primary.hide = True"
    )
    path.write_text(source.replace(marker, replacement, 1), encoding="utf-8")
    return True

def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--stage", required=True)
    args = parser.parse_args()
    root = Path(args.stage) / "assets" / "extract"
    candidates = list(root.rglob("gizmo_group_2d.py")) if root.exists() else []
    changed = 0
    for path in candidates:
        try:
            source = path.read_text(encoding="utf-8")
        except (OSError, UnicodeError):
            continue
        if "class GIZMO_GT_viewport_gizmo_group" in source and "self.controller.draw_prepare()" in source:
            changed += int(patch(path))
            print(f"TouchView controller inspected: {path}")
    if changed:
        print(f"Removed {changed} TouchView floating plus controller(s).")
    else:
        print("No bundled TouchView controller source found; no native plus-gizmo change was applied.")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
