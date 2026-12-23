package com.zei3d.app

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.caverock.androidsvg.SVG

private val blenderAliases = mapOf(
    "plus" to "add", "folder-open" to "file_folder", "sun" to "light",
    "moon" to "world", "arrow-left" to "back", "cube" to "mesh_cube",
    "cursor" to "cursor", "move" to "transform_origins", "scale" to "transform_origins",
    "rotate" to "gesture_rotate", "camera" to "camera_data", "lightbulb" to "light",
    "layers" to "outliner_collection", "settings" to "preferences",
    "extrude" to "mesh_extrude", "save" to "file_tick", "undo" to "undo",
    "redo" to "redo", "search" to "viewzoom", "grid" to "grid",
    "blueprint" to "view3d", "knife" to "knife"
)

private fun blenderAssetName(name: String): String {
    val normalized = name.removeSuffix(".svg").replace('-', '_').lowercase()
    return blenderAliases[normalized] ?: normalized
}

@Composable
fun ZeiIcon(
    name: String,
    modifier: Modifier = Modifier,
    tint: Color = Color(0xFFD6D6D6),
    size: Dp = 20.dp
) {
    val context = LocalContext.current
    val assetName = remember(name) { blenderAssetName(name) }
    val bitmap = remember(assetName) {
        runCatching {
            val svg = SVG.getFromAsset(context.assets, "blender_icons/$assetName.svg")
            val width = (svg.documentWidth.takeIf { it.isFinite() && it > 0f } ?: 64f).toInt().coerceIn(1, 512)
            val height = (svg.documentHeight.takeIf { it.isFinite() && it > 0f } ?: 64f).toInt().coerceIn(1, 512)
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
                svg.renderToCanvas(Canvas(bitmap))
            }.asImageBitmap()
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(bitmap, contentDescription = name, modifier = modifier.size(size),
            colorFilter = ColorFilter.tint(tint))
    } else {
        val resource = when (name) {
            "plus" -> R.drawable.ic_plus
            "folder-open" -> R.drawable.ic_folder_open
            "sun" -> R.drawable.ic_sun
            "moon" -> R.drawable.ic_moon
            "arrow-left" -> R.drawable.ic_arrow_left
            "cube" -> R.drawable.ic_cube
            "cursor" -> R.drawable.ic_cursor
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
            "knife" -> R.drawable.ic_knife
            else -> R.drawable.ic_cube
        }
        Image(painter = painterResource(resource), contentDescription = name,
            modifier = modifier.size(size), colorFilter = ColorFilter.tint(tint))
    }
}
