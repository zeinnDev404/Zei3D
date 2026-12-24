# Zei3D 0.3.0 — Blender icon library

This branch keeps the editor and application source from
`feature/0.2.11-editor-functions` and adds Blender's official SVG UI icon
library. The icon artwork is imported at build time into
`app/src/main/assets/blender_icons/`.

## Import and build

The Android Actions workflow runs `python3 tools/sync_blender_icons.py`
before Gradle builds the APK. To import locally, run the same command from
the repository root. The script uses a sparse Blender checkout and copies
the SVG files, the UI icon enum catalog, and the applicable GPL notice.

## Using icons

Existing Zei3D icon names remain supported. Their matching artwork is resolved
to Blender SVGs first, including the existing `bl-*` modeling-tool names.
The complete imported set can also be requested by Blender SVG filename or
enum ID, for example `ZeiIcon("mesh_cube")` or `ZeiIcon("MESH_CUBE")`.

Only icons actually requested by the UI are decoded and cached. The full icon
library is bundled locally in the APK; it is not downloaded while the app runs.
If an enum has no standalone SVG, the icon catalog marks its asset as null.

## Licensing

Blender icon artwork is Copyright Blender Authors and is distributed under
GPL-2.0-or-later. Preserve the bundled license and notice when redistributing
builds containing these assets.
