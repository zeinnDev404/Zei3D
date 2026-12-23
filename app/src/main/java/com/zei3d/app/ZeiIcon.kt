package com.zei3d.app

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.RectF
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.caverock.androidsvg.SVG

private val blenderIconAliases = mapOf(
    // Existing Blender-style modeling tools used by the 0.3.0 editor.
    "bl-select" to "select_set",
    "bl-object_data" to "outliner_ob_mesh",
    "bl-con_pivot" to "pivot_cursor",
    "bl-keyframe" to "keyframe",
    "bl-pinned" to "pin",
    "bl-snap_on" to "snap_on",
    "bl-cursor" to "cursor",
    "bl-move" to "mouse_move",
    "bl-rotate" to "con_transform",
    "bl-transform" to "con_transform",
    "bl-shear" to "con_transform",
    "bl-scale" to "transform_origins",
    "bl-annotate" to "brush_data",
    "bl-measure" to "zoom_selected",
    "bl-cube" to "mesh_cube",
    "bl-extrude" to "mesh_cube",
    "bl-add" to "add",
    "bl-inset" to "face_select",
    "bl-rip" to "face_select",
    "bl-bevel" to "mod_bevel",
    "bl-loopcut" to "loop_back",
    "bl-polybuild" to "gp_select_points",
    "bl-spin" to "pivot_cursor",
    "bl-smooth" to "mod_smooth",
    "bl-randomize" to "group_vertex",
    "bl-edgeslide" to "edge_select",
    "bl-vertexslide" to "vertex_select",
    "bl-shrink" to "normals_face",
    "bl-pushpull" to "bordermove",
    "bl-sphere" to "sphere",
    "bl-duplicate" to "duplicate",
    "bl-knife" to "edge_select",

    // Existing Zei3D controls now resolve to Blender's official SVG artwork.
    "plus" to "add",
    "folder-open" to "file_folder",
    "sun" to "light",
    "moon" to "world",
    "arrow-left" to "back",
    "cube" to "mesh_cube",
    "tool-select" to "select_set",
    "tool-cursor" to "cursor",
    "tool-move" to "mouse_move",
    "tool-rotate" to "con_transform",
    "tool-scale" to "transform_origins",
    "move" to "transform_origins",
    "scale" to "transform_origins",
    "rotate" to "con_transform",
    "camera" to "camera_data",
    "lightbulb" to "light",
    "layers" to "outliner_collection",
    "settings" to "preferences",
    "extrude" to "mesh_extrude",
    "save" to "file_tick",
    "undo" to "undo",
    "redo" to "redo",
    "search" to "viewzoom",
    "grid" to "grid",
    "blueprint" to "view3d",

    "blender" to "blender",
    "bl-outliner" to "outliner",
    "bl-properties" to "properties",
    "bl-viewzoom" to "viewzoom",
    "bl-orientation_global" to "orientation_global",
    "bl-checkbox_hlt" to "checkbox_hlt",
    "bl-restrict_view_off" to "restrict_view_off",
    "bl-restrict_view_on" to "restrict_view_on",
    "bl-restrict_render_off" to "restrict_render_off",
    "bl-restrict_render_on" to "restrict_render_on",
    "bl-outliner_ob_camera" to "outliner_ob_camera",
    "bl-outliner_ob_light" to "outliner_ob_light",
    "bl-outliner_ob_mesh" to "outliner_ob_mesh",
    "bl-outliner_data_mesh" to "outliner_data_mesh",
    "bl-tool_settings" to "tool_settings",
    "bl-renderlayers" to "renderlayers",
    "bl-layer_active" to "layer_active",
    "bl-scene_data" to "scene_data",
    "bl-world_data" to "world_data",
    "bl-particle_data" to "particle_data",
    "bl-physics" to "physics",
    "bl-constraint" to "constraint",
    "bl-material_data" to "material_data",
    "bl-decorate_locked" to "decorate_locked",
    "bl-dot" to "dot",
    "bl-three_dots" to "three_dots",
    "knife" to "knife"
)

private fun blenderAssetName(name: String): String {
    val raw = name.removePrefix("bl-").removePrefix("blender:").removeSuffix(".svg")
    val normalized = raw.replace('-', '_').lowercase()
    return blenderIconAliases[name.lowercase()]
        ?: blenderIconAliases[normalized]
        ?: normalized
}

@Composable
fun ZeiIcon(
    name: String,
    modifier: Modifier = Modifier,
    tint: Color? = Color(0xFFD6D6D6),
    size: Dp = 20.dp
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    // Keep existing Zei3D controls on their proven drawable resources.
    // Only dedicated bl-* modeling icons use Blender SVG assets.
    val assetName = remember(name) { blenderAssetName(name) }
    val px = with(density) { size.roundToPx().coerceAtLeast(1) }

    // Only the requested SVG is rasterized and cached; the full Blender library
    // is bundled as assets and is not decoded during application startup.
    val bitmap = remember(assetName, px) {
        assetName?.let { file ->
            runCatching {
                // Blender's exported SVGs contain Inkscape/Sodipodi editor metadata.
                // Strip that non-visual metadata before parsing so AndroidSVG can
                // consistently render the actual icon paths on Android.
                // Accept generated and legacy asset directory names.
                val assetStream = sequenceOf("blender_icons", "blender-icons")
                    .mapNotNull { directory ->
                        runCatching { context.assets.open("$directory/$file.svg") }.getOrNull()
                    }
                    .firstOrNull()
                    ?: error("Original Blender SVG not found: $file.svg")
                val source = assetStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                // Parse the original Blender SVG first. AndroidSVG supports the
                // SVG namespaces used by Blender; avoid altering valid XML up front.
                fun rasterize(svgText: String): androidx.compose.ui.graphics.ImageBitmap {
                    val svg = SVG.getFromString(svgText)
                    val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
                    val canvas = AndroidCanvas(bitmap)
                    // Render the original Blender SVG directly to the Android canvas.
                    svg.renderToCanvas(canvas, RectF(0f, 0f, px.toFloat(), px.toFloat()))
                    val pixels = IntArray(px * px)
                    bitmap.getPixels(pixels, 0, px, 0, 0, px, px)
                    if (pixels.all { (it ushr 24) == 0 }) {
                        error("SVG renderer produced a fully transparent bitmap")
                    }
                    return bitmap.asImageBitmap()
                }

                runCatching { rasterize(source) }.recoverCatching {
                    // Retry after removing editor-only metadata for unusual exports.
                    val cleanSvg = source
                        .replace(
                            Regex("<sodipodi:namedview\\b[^>]*>.*?</sodipodi:namedview>", RegexOption.DOT_MATCHES_ALL),
                            ""
                        )
                        .replace(
                            Regex("<metadata\\b[^>]*>.*?</metadata>", RegexOption.DOT_MATCHES_ALL),
                            ""
                        )
                        .replace(Regex("""\s+(inkscape|sodipodi):[A-Za-z0-9_-]+="[^"]*""""), "")
                    rasterize(cleanSvg)
                }.getOrThrow()
            }.onFailure { error ->
                Log.e("ZeiIcon", "Failed to render original Blender SVG: $file.svg", error)
            }.getOrNull()
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = name,
            modifier = modifier.size(size),
            colorFilter = tint?.takeUnless { it == Color.Unspecified }?.let { ColorFilter.tint(it) }
        )
    } else {
        val resource = when (name) {
            "tool-select" -> R.drawable.ic_tool_select
            "tool-cursor" -> R.drawable.ic_tool_cursor
            "tool-move" -> R.drawable.ic_tool_move
            "tool-rotate" -> R.drawable.ic_tool_rotate
            "tool-scale" -> R.drawable.ic_tool_scale
            "plus" -> R.drawable.ic_plus
            "folder-open" -> R.drawable.ic_folder_open
            "sun" -> R.drawable.ic_sun
            "moon" -> R.drawable.ic_moon
            "arrow-left" -> R.drawable.ic_arrow_left
            "cube" -> R.drawable.ic_cube
            "cursor" -> R.drawable.ic_cursor
            "crosshair" -> R.drawable.ic_crosshair
            "move" -> R.drawable.ic_move
            "scale" -> R.drawable.ic_scale
            "rotate" -> R.drawable.ic_rotate
            "camera" -> R.drawable.ic_camera
            "lightbulb" -> R.drawable.ic_lightbulb
            "layers" -> R.drawable.ic_layers
            "settings" -> R.drawable.ic_settings
            "extrude" -> R.drawable.ic_extrude
            "save" -> R.drawable.ic_save
            "undo" -> R.drawable.ic_undo
            "redo" -> R.drawable.ic_redo
            "search" -> R.drawable.ic_search
            "grid" -> R.drawable.ic_grid
            "blueprint" -> R.drawable.ic_blueprint
            else -> R.drawable.ic_cube
        }
        Image(
            painter = painterResource(resource),
            contentDescription = name,
            modifier = modifier.size(size),
            colorFilter = tint?.let { ColorFilter.tint(it) }
        )
    }
}
