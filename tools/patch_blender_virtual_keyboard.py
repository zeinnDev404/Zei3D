#!/usr/bin/env python3
"""Patch Blender's native virtual keyboard with a resize grip and proportional sizing."""
from pathlib import Path
import argparse

SOURCE = "source/blender/windowmanager/intern/wm_virtual_keyboard.cc"

REPLACEMENTS = [
    (
        "  Move,\n};",
        "  Move,\n  Resize,\n};",
        "keyboard kind",
    ),
    (
        "  float offset = 0.0f;\n",
        "  float offset = 0.0f;\n  float size_scale = 1.0f;\n",
        "keyboard size state",
    ),
    (
        "  bool moving = false;\n",
        "  bool moving = false;\n  bool resizing = false;\n",
        "keyboard resize state",
    ),
    (
        "static const VKKeySpec vk_spec_move = {\"↕\", VKKind::Move, 0, nullptr, nullptr, 1.0f};\n",
        "static const VKKeySpec vk_spec_move = {\"↕\", VKKind::Move, 0, nullptr, nullptr, 1.0f};\nstatic const VKKeySpec vk_spec_resize = {\"↗\", VKKind::Resize, 0, nullptr, nullptr, 1.0f};\n",
        "resize grip spec",
    ),
    (
        "  float height = float(win_h) * fraction;\n  height = min_ff(height, band_h * 0.9f);",
        "  float height = float(win_h) * fraction * vk.size_scale;\n  height = min_ff(height, band_h * 0.9f);",
        "proportional keyboard height",
    ),
    (
        "  vk.keys.append(close_key);\n\n  VKPlacedKey move_key;",
        "  vk.keys.append(close_key);\n\n  VKPlacedKey move_key;",
        "resize grip placement",
    ),
    (
        "  vk.keys.append(move_key);\n\n  const float keys_top = bar_y - gap;",
        "  vk.keys.append(move_key);\n\n  VKPlacedKey resize_key;\n  resize_key.spec = &vk_spec_resize;\n  resize_key.rect.xmax = close_key.rect.xmin - int(gap);\n  resize_key.rect.xmin = resize_key.rect.xmax - int(button_w);\n  resize_key.rect.ymin = int(bar_y);\n  resize_key.rect.ymax = int(bar_y + bar_h);\n  vk.keys.append(resize_key);\n\n  const float keys_top = bar_y - gap;",
        "resize grip placement after move handle",
    ),
    (
        "    case VKKind::Move:\n      return vk.moving ? VK_COL_CAP_PRESS : VK_COL_CAP_MOVE;\n",
        "    case VKKind::Move:\n      return vk.moving ? VK_COL_CAP_PRESS : VK_COL_CAP_MOVE;\n    case VKKind::Resize:\n      return vk.resizing ? VK_COL_CAP_PRESS : VK_COL_CAP_MOVE;\n",
        "resize grip color",
    ),
    (
        "  vk.moving = (index != -1) && (vk.keys[index].spec->kind == VKKind::Move);\n",
        "  vk.moving = (index != -1) && (vk.keys[index].spec->kind == VKKind::Move);\n  vk.resizing = (index != -1) && (vk.keys[index].spec->kind == VKKind::Resize);\n",
        "resize press state",
    ),
    (
        "  const bool was_moving = vk.moving;\n  vk.pressed = -1;\n  vk.moving = false;\n",
        "  const bool was_moving = vk.moving;\n  const bool was_resizing = vk.resizing;\n  vk.pressed = -1;\n  vk.moving = false;\n  vk.resizing = false;\n",
        "resize release state",
    ),
    (
        "  if (!was_moving && BLI_rcti_isect_pt_v(&vk.keys[index].rect, vk.cursor)) {",
        "  if (!was_moving && !was_resizing && BLI_rcti_isect_pt_v(&vk.keys[index].rect, vk.cursor)) {",
        "avoid treating resize as key",
    ),
    (
        "      case VKKind::Move:\n        break;\n",
        "      case VKKind::Move:\n      case VKKind::Resize:\n        break;\n",
        "resize release switch",
    ),
    (
        "      if (vk.moving) {\n        const int dy = xy[1] - vk.drag_prev[1];\n        copy_v2_v2_int(vk.drag_prev, xy);\n        if (dy != 0) {\n          vk.offset += float(dy);\n          vk_ensure_layout(vk, win);\n          vk_tag_redraw(win);\n        }\n        return true;\n      }",
        "      if (vk.moving || vk.resizing) {\n        const int dy = xy[1] - vk.drag_prev[1];\n        copy_v2_v2_int(vk.drag_prev, xy);\n        if (dy != 0) {\n          if (vk.moving) {\n            vk.offset += float(dy);\n          }\n          else {\n            vk.size_scale = clamp_f(vk.size_scale + (2.0f * float(dy) / float(max_ii(1, win->sizey))), 0.65f, 1.75f);\n          }\n          vk_ensure_layout(vk, win);\n          vk_tag_redraw(win);\n        }\n        return true;\n      }",
        "drag and resize handling",
    ),
    (
        "  vk.moving = false;\n  vk_tag_redraw(win);",
        "  vk.moving = false;\n  vk.resizing = false;\n  vk_tag_redraw(win);",
        "reset resize on close",
    ),
    (
        "  vk.moving = false;\n  copy_v2_v2_int(vk.pinned, win->runtime->eventstate->xy);",
        "  vk.moving = false;\n  vk.resizing = false;\n  vk.size_scale = 1.0f;\n  copy_v2_v2_int(vk.pinned, win->runtime->eventstate->xy);",
        "reset resize on open",
    ),
    (
        "       if (vk.pressed == -1 && !vk.moving) {",
        "       if (vk.pressed == -1 && !vk.moving && !vk.resizing) {",
        "release guard",
    ),
]

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--source-root", required=True)
    args = ap.parse_args()
    path = Path(args.source_root) / SOURCE
    if not path.is_file():
        raise SystemExit(f"Required Blender virtual keyboard source not found: {path}")
    source = path.read_text(encoding="utf-8")
    if "ZEI3D_VIRTUAL_KEYBOARD_RESIZE" in source:
        print("Native virtual keyboard drag/resize patch already present.")
        return
    for old, new, label in REPLACEMENTS:
        count = source.count(old)
        if count != 1:
            raise SystemExit(f"Patch precondition failed for {label}: expected 1 match, found {count}")
        source = source.replace(old, new, 1)
    source = source.replace(
        "struct VirtualKeyboard {",
        "/* ZEI3D_VIRTUAL_KEYBOARD_RESIZE: draggable move grip plus bottom-bar resize grip. */\nstruct VirtualKeyboard {",
        1,
    )
    path.write_text(source, encoding="utf-8")
    print(f"Applied native virtual keyboard drag/resize patch: {path}")

if __name__ == "__main__":
    main()
