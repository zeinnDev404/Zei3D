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

/**
 * Blender SVG icon registry.
 *
 * All official Blender UI SVGs are imported into assets/blender_icons_svg at build time.
 * Blender's larger 3D toolbar/tool glyphs are a separate geometry asset family and are
 * intentionally not confused with the UI SVG library.
 */
private val blenderAliases = mapOf(
    "plus" to "add",
    "folder-open" to "file_folder",
    "sun" to "light_sun",
    "cube" to "mesh_cube",
    "cursor" to "cursor",
    "camera" to "camera_data",
    "lightbulb" to "light",
    "layers" to "outliner_collection",
    "settings" to "preferences",
    "grid" to "grid",
    "blueprint" to "view3d"
)

private val fallbackResources = mapOf(
    "plus" to R.drawable.ic_plus,
    "folder-open" to R.drawable.ic_folder_open,
    "sun" to R.drawable.ic_sun,
    "moon" to R.drawable.ic_moon,
    "arrow-left" to R.drawable.ic_arrow_left,
    "cube" to R.drawable.ic_cube,
    "cursor" to R.drawable.ic_cursor,
    "move" to R.drawable.ic_move,
    "scale" to R.drawable.ic_scale,
    "rotate" to R.drawable.ic_rotate,
    "camera" to R.drawable.ic_camera,
    "lightbulb" to R.drawable.ic_lightbulb,
    "layers" to R.drawable.ic_layers,
    "settings" to R.drawable.ic_settings,
    "extrude" to R.drawable.ic_extrude,
    "save" to R.drawable.ic_save,
    "undo" to R.drawable.ic_undo,
    "redo" to R.drawable.ic_redo,
    "search" to R.drawable.ic_search,
    "grid" to R.drawable.ic_grid,
    "blueprint" to R.drawable.ic_blueprint,
    "knife" to R.drawable.ic_knife
)

@Composable
fun ZeiIcon(
    name: String,
    modifier: Modifier = Modifier,
    tint: Color = Color(0xFFD6D6D6),
    size: Dp = 20.dp
) {
    val context = LocalContext.current
    val density = context.resources.displayMetrics.density
    val pixelSize = (size.value * density).toInt().coerceAtLeast(1)
    val svgName = blenderAliases[name] ?: name.replace('-', '_')
    val bitmap = remember(svgName, pixelSize, context) {
        runCatching {
            val svg = SVG.getFromAsset(context.assets, "blender_icons_svg/$svgName.svg")
            val picture = svg.renderToPicture(pixelSize, pixelSize)
            Bitmap.createBitmap(pixelSize, pixelSize, Bitmap.Config.ARGB_8888).also { output ->
                Canvas(output).drawPicture(picture)
            }.asImageBitmap()
        }.getOrNull()
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = name,
            modifier = modifier.size(size),
            colorFilter = ColorFilter.tint(tint)
        )
    } else {
        val resource = fallbackResources[name] ?: R.drawable.ic_cube
        Image(
            painter = painterResource(resource),
            contentDescription = name,
            modifier = modifier.size(size),
            colorFilter = ColorFilter.tint(tint)
        )
    }
}
