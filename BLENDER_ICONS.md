# Blender icon integration

Zei3D vendors the Blender UI SVG icon library into Android app assets at
`app/src/main/assets/blender_icons/`. The sync script retrieves the official
Blender repository using a sparse Git checkout, so it does not clone Blender's
full source history.

## Sync all icons

Run from the repository root:

```bash
python3 tools/sync_blender_icons.py
```

The script copies every SVG from Blender's `release/datafiles/icons_svg`,
the upstream `UI_icons.hh` enum list, a generated `icon_catalog.json`, and
the GPL-2.0-or-later license notice. The catalog preserves Blender's icon IDs
and the section/category order used by Blender's UI icon definitions. An
`asset` entry is null when Blender has an enum without a standalone SVG file.

## Use in Compose

Use `ZeiIcon(name = "move")` for existing Zei3D controls, or
`ZeiIcon(name = "MESH_CUBE")` / `ZeiIcon(name = "mesh_cube")` to request a
Blender icon by its upstream ID or SVG filename. The SVG assets are bundled
locally in the APK and are not fetched at runtime. Icons are tinted by the
current Zei3D theme.

## Placement policy

The catalog groups IDs using the sections in Blender's `UI_icons.hh`, such as
UI, Properties, Editors, Modes, Outliner, Primitives, and other Blender-defined
groups. Zei3D should use those groups for corresponding UI surfaces: tool icons
in toolbars, editor icons in workspace/editor selectors, data/object icons in
the Outliner, and property icons in the Properties panel. This keeps the
icon-to-control mapping aligned with Blender instead of scattering icons into
unrelated menus.

## Licensing

Blender icon artwork is Copyright Blender Authors and is distributed under
GPL-2.0-or-later. The app's own source-code license does not relicense these
assets. Keep the bundled license and notice when redistributing Zei3D builds.
