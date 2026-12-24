#!/usr/bin/env python3
"""Add native Zei3D .zei3d save/open actions to Blender's original File menu."""
from pathlib import Path
import argparse

MARKER = "# ZEI3D_NATIVE_PROJECT_FORMAT"

OPERATOR_SOURCE = '''
# ZEI3D_NATIVE_PROJECT_FORMAT
class ZEI3D_OT_save_project(bpy.types.Operator):
    bl_idname = "zei3d.save_project"
    bl_label = "Save Zei3D Project"
    filepath: bpy.props.StringProperty(subtype='FILE_PATH', default="//Project.zei3d")
    filter_glob: bpy.props.StringProperty(default="*.zei3d", options={'HIDDEN'})

    def invoke(self, context, event):
        context.window_manager.fileselect_add(self)
        return {'RUNNING_MODAL'}

    def execute(self, context):
        path = self.filepath if self.filepath.lower().endswith(".zei3d") else self.filepath + ".zei3d"
        bpy.ops.wm.save_as_mainfile(filepath=path, check_extension=False)
        return {'FINISHED'}


class ZEI3D_OT_open_project(bpy.types.Operator):
    bl_idname = "zei3d.open_project"
    bl_label = "Open Zei3D Project"
    filepath: bpy.props.StringProperty(subtype='FILE_PATH')
    filter_glob: bpy.props.StringProperty(default="*.zei3d", options={'HIDDEN'})

    def invoke(self, context, event):
        context.window_manager.fileselect_add(self)
        return {'RUNNING_MODAL'}

    def execute(self, context):
        if not self.filepath.lower().endswith(".zei3d"):
            self.report({'ERROR'}, "Select a .zei3d project")
            return {'CANCELLED'}
        bpy.ops.wm.open_mainfile(filepath=self.filepath)
        return {'FINISHED'}


def zei3d_draw_project_menu(self, context):
    layout = self.layout
    layout.separator()
    layout.label(text="Zei3D Project")
    layout.operator("zei3d.save_project", text="Save Project (.zei3d)")
    layout.operator("zei3d.open_project", text="Open Project (.zei3d)")


TOPBAR_MT_file.append(zei3d_draw_project_menu)

'''

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--stage", required=True, type=Path)
    args = parser.parse_args()
    root = args.stage / "assets" / "extract"
    candidates = [p for p in root.rglob("space_topbar.py")
                  if p.as_posix().endswith("/scripts/startup/bl_ui/space_topbar.py")]
    if len(candidates) != 1:
        raise SystemExit(f"Expected one Blender topbar module, found {len(candidates)}")
    path = candidates[0]
    source = path.read_text(encoding="utf-8")
    if MARKER in source:
        print("Native .zei3d project menu already patched.")
        return
    anchor = "classes = ("
    if source.count(anchor) != 1:
        raise SystemExit("Could not identify Blender topbar class registration block.")
    source = source.replace(anchor, OPERATOR_SOURCE + "\n" + anchor, 1)
    old = "classes = (\n    ZEI3D_OT_workspace_switch,\n    ZEI3D_MT_workspace_overflow,\n    TOPBAR_HT_upper_bar,"
    new = "classes = (\n    ZEI3D_OT_save_project,\n    ZEI3D_OT_open_project,\n    ZEI3D_OT_workspace_switch,\n    ZEI3D_MT_workspace_overflow,\n    TOPBAR_HT_upper_bar,"
    if old not in source:
        raise SystemExit("Could not safely add Zei3D operators to Blender's class registry.")
    source = source.replace(old, new, 1)
    # The topbar's application logo is replaced by a simple Zei3D wordmark.
    if "layout.template_header()" in source:
        source = source.replace("layout.template_header()", 'layout.label(text="Z", icon=\'NONE\')', 1)
    path.write_text(source, encoding="utf-8")
    verify = path.read_text(encoding="utf-8")
    if MARKER not in verify or "zei3d.save_project" not in verify or "zei3d.open_project" not in verify:
        raise SystemExit("Native Zei3D project menu verification failed.")
    print(f"Patched native Blender .zei3d File menu and Z header: {path}")

if __name__ == "__main__":
    main()
