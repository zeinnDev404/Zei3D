#!/usr/bin/env python3
"""Patch Blender's original File menu to expose only Zei3D project files."""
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

'''

FILE_MENU = '''class TOPBAR_MT_file(Menu):
    bl_label = "File"

    def draw(self, context):
        layout = self.layout
        layout.operator_context = 'INVOKE_AREA'
        layout.menu("TOPBAR_MT_file_new", text="New", text_ctxt=i18n_contexts.id_windowmanager, icon='FILE_NEW')
        layout.operator("zei3d.open_project", text="Open Project (.zei3d)", icon='FILE_FOLDER')
        layout.separator()
        layout.operator("zei3d.save_project", text="Save Project (.zei3d)", icon='FILE_TICK')
        layout.operator("zei3d.save_project", text="Save As (.zei3d)")
        layout.separator()
        layout.menu("TOPBAR_MT_file_import", icon='IMPORT')
        layout.menu("TOPBAR_MT_file_export", icon='EXPORT')
        layout.separator()
        layout.menu("TOPBAR_MT_file_external_data")
        layout.menu("TOPBAR_MT_file_cleanup")
        layout.separator()
        layout.menu("TOPBAR_MT_file_defaults")
        layout.separator()
        layout.operator("wm.quit_blender", text="Quit", icon='QUIT')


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

    file_start = source.find("class TOPBAR_MT_file(Menu):")
    file_end = source.find("class TOPBAR_MT_file_new(Menu):", file_start)
    if file_start < 0 or file_end < 0:
        raise SystemExit("Could not safely locate Blender's native File menu class.")
    source = source[:file_start] + FILE_MENU + source[file_end:]
    # Also replace the context-menu Open action so it cannot expose .blend files.
    old_open = """layout.operator("wm.open_mainfile", text="Open...", icon='FILE_FOLDER')"""
    new_open = """layout.operator("zei3d.open_project", text="Open Project (.zei3d)", icon='FILE_FOLDER')"""
    source = source.replace(old_open, new_open)

    class_anchor = "classes = ("
    if source.count(class_anchor) != 1:
        raise SystemExit("Could not identify Blender topbar class registration.")
    source = source.replace(class_anchor, OPERATOR_SOURCE + "\n" + class_anchor, 1)

    old = "classes = (\n    ZEI3D_OT_workspace_switch,\n    ZEI3D_MT_workspace_overflow,\n    TOPBAR_HT_upper_bar,"
    new = "classes = (\n    ZEI3D_OT_save_project,\n    ZEI3D_OT_open_project,\n    ZEI3D_OT_workspace_switch,\n    ZEI3D_MT_workspace_overflow,\n    TOPBAR_HT_upper_bar,"
    if old not in source:
        raise SystemExit("Could not safely register native Zei3D file operators.")
    source = source.replace(old, new, 1)

    old_logo = 'layout.menu("TOPBAR_MT_blender", text="", icon=\'BLENDER\')'
    new_logo = 'layout.menu("TOPBAR_MT_blender", text="Z", icon=\'NONE\')'
    if source.count(old_logo) != 1:
        raise SystemExit("Could not safely replace Blender's top-left logo.")
    source = source.replace(old_logo, new_logo, 1)

    path.write_text(source, encoding="utf-8")
    verify = path.read_text(encoding="utf-8")
    required = (MARKER, "zei3d.save_project", "zei3d.open_project",
                "Save Project (.zei3d)", 'text="Z", icon=\'NONE\'')
    if not all(item in verify for item in required):
        raise SystemExit("Native Zei3D project menu/header verification failed.")
    if 'layout.operator("wm.save_mainfile"' in verify or 'layout.operator("wm.open_mainfile"' in verify:
        raise SystemExit("A native .blend Save/Open action remains in the File menu.")
    print(f"Patched native Blender File menu to .zei3d and replaced top-left logo: {path}")

if __name__ == "__main__":
    main()
