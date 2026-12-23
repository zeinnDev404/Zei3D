package com.zei3d.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import com.caverock.androidsvg.SVG
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BlenderSvgRenderingTest {
    @Test
    fun everyBundledBlenderSvgParsesAndRendersVisiblePixels() {
        // Gradle's Android unit-test JVM does not reliably expose main assets
        // through Robolectric AssetManager. Read the exact synced source assets
        // from the app module instead, so this test validates the real files.
        val directory = listOf(
            File("src/main/assets/blender_icons"),
            File("src/main/assets/blender-icons")
        ).firstOrNull { it.isDirectory }
            ?: error("Blender SVG asset directory is missing from app/src/main/assets")

        val files = directory.listFiles()
            ?.filter { it.isFile && it.extension.equals("svg", ignoreCase = true) }
            .orEmpty()
            .sortedBy { it.name }

        assertTrue(
            "Expected at least 800 Blender SVG files in ${directory.path}, found ${files.size}",
            files.size >= 800
        )

        val failures = mutableListOf<String>()
        for (file in files) {
            var bitmap: Bitmap? = null
            try {
                val svg = file.inputStream().use { input -> SVG.getFromInputStream(input) }
                bitmap = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                svg.renderToCanvas(canvas, RectF(0f, 0f, 48f, 48f))

                val pixels = IntArray(48 * 48)
                bitmap.getPixels(pixels, 0, 48, 0, 0, 48, 48)
                val visiblePixels = pixels.count { (it ushr 24) != 0 }
                if (visiblePixels == 0) {
                    error("SVG rendered a fully transparent bitmap")
                }
            } catch (error: Throwable) {
                failures += "${file.name}: ${error.javaClass.simpleName}: ${error.message}"
            } finally {
                bitmap?.recycle()
            }
        }

        assertTrue(
            "Blender SVG parsing/rendering failures (${failures.size}/${files.size}):\n" +
                failures.take(50).joinToString("\n"),
            failures.isEmpty()
        )
    }
}
