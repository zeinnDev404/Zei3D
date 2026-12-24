#!/usr/bin/env python3
"""Patch Blender's original topbar workspace tabs for Zei3D.

This runs against the verified Blender 5.3.0 Android runtime extracted from
the donor APK. It modifies Blender's own startup UI module, not the Compose
shell or a replacement editor.
"""
from __future__ import annotations

import argparse
from pathlib import Path

VISIBLE_WORKSPACES = ("Layout", "Modeling", "Sculpting", "UV Editing")
OVERFLOW_WORKSPACES = (
    "Texture Paint",
    "Shading",
    "Animation",
    "Rendering",
    "Compositing",
    "Geometry Nodes",
    "Scripting",
)

PATCH_MARKER = "# ZEI3D_NATIVE_WORKSPACE_TABS"


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--stage", required=True, type=Path)
    args = parser.parse_args()

    extract_root = args.stage / "assets" / "extract"
    candidates = [
        path for path in extract_root.rglob("space_topbar.py")
        if path.as_posix().endswith("/scripts/startup/bl_ui/space_topbar.py")
    ]
    if len(candidates) != 1:
        raise SystemExit(
            "Expected exactly one Blender native topbar source under the extracted "
            f"runtime, found {len(candidates)}."
        )
    topbar = candidates[0]

    source = topbar.read_text(encoding="utf-8")
    if PATCH_MARKER in source:
        print("Zei3D native workspace UI patch already present.")
        return

    old_tabs = '''        if not screen.show_fullscreen:
            layout.template_ID_tabs(window, "workspace", new="workspace.add", menu="TOPBAR_MT_workspace_menu")
        else:
'''
    new_tabs = '''        if not screen.show_fullscreen:
            # ZEI3D_NATIVE_WORKSPACE_TABS: retain Blender's real workspaces and
            # switch the active window workspace through a native Blender operator.
            workspace_row = layout.row(align=True)
            for workspace_name in ("Layout", "Modeling", "Sculpting", "UV Editing"):
                workspace = bpy.data.workspaces.get(workspace_name)
                if workspace is None:
                    continue
                button = workspace_row.operator(
                    "zei3d.workspace_switch",
                    text=workspace_name,
                    depress=(window.workspace == workspace),
                )
                button.workspace_name = workspace_name
            workspace_row.menu("ZEI3D_MT_workspace_overflow", text="⋮", icon='NONE')
        else:
'''
    if source.count(old_tabs) != 1:
        raise SystemExit("Expected Blender workspace-tab block was not found exactly once; refusing unsafe patch.")

    native_classes = '''
class ZEI3D_OT_workspace_switch(bpy.types.Operator):
    """Switch to an existing native Blender workspace."""
    bl_idname = "zei3d.workspace_switch"
    bl_label = "Switch Workspace"
    bl_options = {'INTERNAL'}

    workspace_name: bpy.props.StringProperty()

    def execute(self, context):
        workspace = bpy.data.workspaces.get(self.workspace_name)
        if workspace is None:
            self.report({'WARNING'}, "Workspace is not available")
            return {'CANCELLED'}
        context.window.workspace = workspace
        return {'FINISHED'}


class ZEI3D_MT_workspace_overflow(Menu):
    bl_idname = "ZEI3D_MT_workspace_overflow"
    bl_label = "More Workspaces"

    def draw(self, context):
        layout = self.layout
        for workspace_name in (
            "Texture Paint",
            "Shading",
            "Animation",
            "Rendering",
            "Compositing",
            "Geometry Nodes",
            "Scripting",
        ):
            workspace = bpy.data.workspaces.get(workspace_name)
            if workspace is None:
                continue
            button = layout.operator(
                "zei3d.workspace_switch",
                text=workspace_name,
                depress=(context.window.workspace == workspace),
            )
            button.workspace_name = workspace_name


'''
    class_anchor = "classes = (\n    TOPBAR_HT_upper_bar,"
    if source.count(class_anchor) != 1:
        raise SystemExit("Blender topbar class registration anchor was not found exactly once.")

    source = source.replace(old_tabs, new_tabs, 1)
    source = source.replace(class_anchor, native_classes + class_anchor, 1)
    source = source.replace(
        "classes = (\n    TOPBAR_HT_upper_bar,",
        "classes = (\n    ZEI3D_OT_workspace_switch,\n    ZEI3D_MT_workspace_overflow,\n    TOPBAR_HT_upper_bar,",
        1,
    )

    topbar.write_text(source, encoding="utf-8")
    check = topbar.read_text(encoding="utf-8")
    if PATCH_MARKER not in check or "ZEI3D_MT_workspace_overflow" not in check:
        raise SystemExit("Native workspace UI patch verification failed.")
    if 'layout.template_ID_tabs(window, "workspace"' in check:
        raise SystemExit("Original add-workspace tab control remains after patch.")
    print(f"Patched Blender native workspace tabs: {topbar}")


if __name__ == "__main__":
    main()
