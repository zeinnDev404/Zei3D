package com.zei3d.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.caverock.androidsvg.SVG
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BlenderSvgRenderingTest {
    @Test
    fun everyBundledBlenderSvgParsesAndRendersVisiblePixels() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val names = context.assets.list("blender_icons")
            ?.filter { it.endsWith(".svg", ignoreCase = true) }
            .orEmpty()
        assertTrue("No Blender SVG assets were packaged in the APK", names.size >= 800)

        val failures = mutableListOf<String>()
        for (name in names) {
            try {
                val svg = SVG.getFromAsset(context.assets, "blender_icons/$name")
                val bitmap = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                svg.renderToCanvas(canvas, RectF(0f, 0f, 48f, 48f))
                val pixels = IntArray(48 * 48)
                bitmap.getPixels(pixels, 0, 48, 0, 0, 48, 48)
                if (pixels.none { (it ushr 24) != 0 }) {
                    failures += "$name: fully transparent render"
                }
                bitmap.recycle()
            } catch (error: Throwable) {
                failures += "$name: \${error.javaClass.simpleName}: \${error.message}"
            }
        }
        assertTrue(
            "Blender SVG rendering failures (\${failures.size}/\${names.size}):\n" +
                failures.take(40).joinToString("\n"),
            failures.isEmpty()
        )
    }
}
