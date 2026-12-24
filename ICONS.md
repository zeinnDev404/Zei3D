# Zei3D Icon Pack

Zei3D uses local Android VectorDrawable resources. They are bundled in the APK and scale cleanly across Android display densities.

## Blender-inspired viewport toolbar icons

The current sidebar tools use a purpose-drawn multicolor vector set. Their silhouettes communicate the same actions as common 3D-editor tools while using Zei3D's own cyan, violet, orange, green, and light-neutral palette. These are not copied Blender asset files.

| Resource | Registry name | Purpose |
|---|---|---|
| `ic_tool_select.xml` | `tool-select` | Box/arrow selection |
| `ic_tool_cursor.xml` | `tool-cursor` | 3D cursor |
| `ic_tool_move.xml` | `tool-move` | Axis translation |
| `ic_tool_rotate.xml` | `tool-rotate` | Rotation |
| `ic_tool_scale.xml` | `tool-scale` | Axis scaling |

## Existing interface icons

The remaining resources are monochrome VectorDrawables for file actions, panels, objects, and editor controls. They can still be tinted at runtime through `ZeiIcon`.

## Compose usage

Multicolor toolbar icons opt out of tinting:

```kotlin
ZeiIcon(name = "tool-move", tint = null, size = 23.dp)
```

Monochrome icons continue to use the default or supplied tint:

```kotlin
ZeiIcon(name = "folder-open", tint = Color(0xFFD6D6D6), size = 20.dp)
```

## Scope

This update replaces the five existing left-sidebar tool glyphs. Other modeling tools should be added to the sidebar only when their corresponding editor behavior is implemented, so Zei3D does not show nonfunctional tool buttons.
