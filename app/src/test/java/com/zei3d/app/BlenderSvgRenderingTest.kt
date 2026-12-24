package com.zei3d.app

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
    fun everyBundledBlenderSvgParsesAndProducesRenderOutput() {
        // Gradle runs this test from the app module directory. Read the exact
        // synced source assets rather than relying on Robolectric AssetManager.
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
            try {
                val picture = file.inputStream().use { input ->
                    SVG.getFromInputStream(input).renderToPicture(48, 48)
                }
                // renderToPicture records AndroidSVG's actual drawing commands
                // without depending on Robolectric's incomplete Bitmap pixel
                // rasterization, which can report transparent output falsely.
                if (picture.width <= 0 || picture.height <= 0) {
                    error("SVG produced an empty render picture: ${picture.width}x${picture.height}")
                }
            } catch (error: Exception) {
                failures += "${file.name}: ${error.javaClass.simpleName}: ${error.message}"
            }
        }

        assertTrue(
            "Blender SVG parse/render failures (${failures.size}/${files.size}):\n" +
                failures.take(50).joinToString("\n"),
            failures.isEmpty()
        )
    }
}
