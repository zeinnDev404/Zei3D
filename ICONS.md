# Zei3D Blender Icon Library

Zei3D imports Blender's official SVG UI icon collection into the Android APK at build time.

## Source and placement

- Source directory: https://github.com/blender/blender/tree/main/release/datafiles/icons_svg
- Android asset destination: `app/src/main/assets/blender_icons_svg/`
- Registry and renderer: `app/src/main/java/com/zei3d/app/ZeiIcon.kt`
- Import task: `./gradlew :app:importBlenderIcons`
- The normal Android build runs the import task automatically before `preBuild`.
- The first build needs an internet connection. Once imported, the local SVG assets are reused.

The icon library is available by SVG filename through `ZeiIcon("mesh_cube")`, `ZeiIcon("outliner_collection")`, `ZeiIcon("modifier")`, and other names from Blender's SVG source directory. Existing Zei3D names are retained as aliases where a semantically matching Blender UI icon exists.

## UI placement rules

| Zei3D location | Blender icon family |
|---|---|
| Add/create controls | `add`, `collection_new` |
| Object/primitive rows | `mesh_cube`, `outliner_ob_mesh` |
| Outliner collection | `outliner_collection` |
| Properties tabs | `tool_settings`, `output`, `world`, `object_data`, `modifier`, `mesh_data` |
| Viewport controls | `view3d`, `view_pan`, `view_zoom`, `view_camera` |
| Preferences | `preferences` |
| Workspace switcher | `workspace` |

Blender's larger 3D toolbar tool icons are a separate geometry-based asset family, not part of the SVG UI collection. They need their own compatible importer and are not represented by placeholder SVGs here.

## Licensing

Blender is distributed under GNU GPL-2.0-or-later. The imported icon assets retain their upstream licensing. Zei3D must preserve the applicable license and attribution notices when redistributing the APK. See the Blender repository's `COPYING` file: https://github.com/blender/blender/blob/main/COPYING.
