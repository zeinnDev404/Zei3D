package com.zei3d.app

import androidx.test.core.app.ApplicationProvider
import android.content.Context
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
        val context = ApplicationProvider.getApplicationContext<Context>()
        val directory = when {
            runCatching { context.assets.list("blender_icons") }.getOrNull()?.isNotEmpty() == true -> "blender_icons"
            else -> "blender-icons"
        }
        val names = context.assets.list(directory)
            ?.filter { it.endsWith(".svg", ignoreCase = true) }
            .orEmpty()
        assertTrue("Expected the complete Blender SVG library, found ${names.size} files", names.size >= 800)

        val failures = mutableListOf<String>()
        for (name in names) {
            try {
                val bitmap = renderBlenderSvg(context, name.removeSuffix(".svg"), 48)
                bitmap.recycle()
            } catch (error: Throwable) {
                failures += "$name: ${error.javaClass.simpleName}: ${error.message}"
            }
        }
        assertTrue(
            "Blender SVG rendering failures (${failures.size}/${names.size}):\n" +
                failures.take(40).joinToString("\n"),
            failures.isEmpty()
        )
    }
}
