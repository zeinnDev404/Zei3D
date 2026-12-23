package com.zei3d.app

import android.content.Context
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.caverock.androidsvg.SVG

private val blenderIconAliases = mapOf(
    // Existing Blender-style modeling tools used by the 0.3.0 editor.
    "bl-select" to "select_set",
    "bl-object_data" to "object_data",
    "bl-con_pivot" to "con_pivot",
    "bl-keyframe" to "keyframe",
    "bl-pinned" to "pinned",
    "bl-snap_on" to "snap_on",
    "bl-cursor" to "cursor",
    "bl-move" to "mouse_move",
    "bl-rotate" to "gesture_rotate",
    "bl-transform" to "con_transform",
    "bl-shear" to "con_transform",
    "bl-scale" to "transform_origins",
    "bl-annotate" to "brush_data",
    "bl-measure" to "zoom_selected",
    "bl-cube" to "mesh_cube",
    "bl-extrude" to "bordermove",
    "bl-add" to "add",
    "bl-inset" to "facesel",
    "bl-rip" to "facesel",
    "bl-bevel" to "mod_bevel",
    "bl-loopcut" to "loop_back",
    "bl-polybuild" to "gp_select_points",
    "bl-spin" to "pivot_cursor",
    "bl-smooth" to "mod_smooth",
    "bl-randomize" to "group_vertex",
    "bl-edgeslide" to "edgesel",
    "bl-vertexslide" to "vertexsel",
    "bl-shrink" to "normals_face",
    "bl-pushpull" to "bordermove",
    "bl-sphere" to "sphere",
    "bl-duplicate" to "duplicate",
    "bl-knife" to "edgesel",

    // Existing Zei3D controls now resolve to Blender's official SVG artwork.
    "plus" to "add",
    "cube" to "mesh_cube",
    "cursor" to "cursor",
    "crosshair" to "cursor",
    "camera" to "camera_data",
    "lightbulb" to "light",
    "layers" to "outliner_collection",
    "settings" to "preferences",
    "extrude" to "bordermove",
    "folder-open" to "file_folder",
    "sun" to "light",
    "moon" to "world",
    "arrow-left" to "back",
    "cube" to "mesh_cube",
    "tool-select" to "select_set",
    "tool-cursor" to "cursor",
    "tool-move" to "mouse_move",
    "tool-rotate" to "gesture_rotate",
    "tool-scale" to "transform_origins",
    "move" to "transform_origins",
    "scale" to "transform_origins",
    "rotate" to "con_transform",
    "camera" to "camera_data",
    "lightbulb" to "light",
    "layers" to "outliner_collection",
    "settings" to "preferences",
    "extrude" to "bordermove",
    "save" to "file_tick",
    "undo" to "back",
    "redo" to "forward",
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
    "knife" to "edgesel"
)

private fun blenderAssetName(name: String): String {
    val raw = name.removePrefix("bl-").removePrefix("blender:").removeSuffix(".svg")
    val normalized = raw.replace('-', '_').lowercase()
    return blenderIconAliases[name.lowercase()]
        ?: blenderIconAliases[normalized]
        ?: normalized
}

/** Shared renderer used by the UI and the Robolectric asset test. */
internal fun renderBlenderSvg(context: Context, file: String, px: Int): androidx.compose.ui.graphics.ImageBitmap {
    val assetPath = listOf("blender_icons/$file.svg", "blender-icons/$file.svg")
        .firstOrNull { path -> runCatching { context.assets.open(path).use { } }.isSuccess }
        ?: error("Blender SVG asset not found in either supported asset directory: $file.svg")
    val svg = SVG.getFromAsset(context.assets, assetPath)
    val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    svg.renderToCanvas(canvas, RectF(0f, 0f, px.toFloat(), px.toFloat()))
    val pixels = IntArray(px * px)
    bitmap.getPixels(pixels, 0, px, 0, 0, px, px)
    val visiblePixels = pixels.count { (it ushr 24) != 0 }
    if (visiblePixels == 0) {
        bitmap.recycle()
        error("SVG renderer produced a fully transparent bitmap: $assetPath")
    }
    return bitmap.asImageBitmap()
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
    val assetName = remember(name) { blenderAssetName(name) }
    val px = with(density) { size.roundToPx().coerceAtLeast(1) }

    // Every visible UI icon must come from Blender's original SVG library.
    // On a missing mapping, use Blender's own question icon rather than a
    // Zei3D-made drawable or generic Android resource.
    val bitmap = remember(assetName, px) {
        runCatching { renderBlenderSvg(context, assetName, px) }
            .recoverCatching { error ->
                Log.e("ZeiIcon", "Original Blender icon unavailable: $assetName.svg", error)
                renderBlenderSvg(context, "question", px)
            }
            .onFailure { error ->
                Log.e("ZeiIcon", "Even Blender's fallback SVG could not render", error)
            }
            .getOrNull()
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = name,
            modifier = modifier.size(size),
            colorFilter = tint?.takeUnless { it == Color.Unspecified }?.let { ColorFilter.tint(it) }
        )
    } else {
        // Do not silently substitute a custom Zei3D icon.
        Log.e("ZeiIcon", "No original Blender SVG could be displayed for: $name")
    }
}
