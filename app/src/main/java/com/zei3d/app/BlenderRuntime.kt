package com.zei3d.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import java.io.File

/**
 * Single entry point for the bundled original Blender NativeActivity.
 *
 * Blender owns its GHOST/Vulkan event loop, so it must be launched as its
 * NativeActivity rather than wrapped in an AndroidView or Compose surface.
 */
object BlenderRuntime {
    private val androidGpuArguments = listOf(
        "--gpu-backend",
        "vulkan",
        "--debug-gpu-backend-no-fallback"
    )

    fun isAvailable(): Boolean =
        BuildConfig.BLENDER_RUNTIME_AVAILABLE && Build.VERSION.SDK_INT >= 31

    private fun configureAndroidGpu(context: Context) {
        // GHOST_AndroidMain reads this file before Blender initializes WM/GPU.
        // Android builds ship Vulkan only; allowing backend auto-detection to
        // fall through to GPU_BACKEND_NONE creates a DummyBackend whose SSBO
        // allocator returns null, then DebugDraw::reset dereferences it.
        val argsFile = File(context.filesDir, "blender_args.txt")
        val contents = androidGpuArguments.joinToString(separator = "\n", postfix = "\n")
        val temporary = File(context.filesDir, "blender_args.txt.tmp")
        temporary.writeText(contents, Charsets.UTF_8)
        if (!temporary.renameTo(argsFile)) {
            temporary.copyTo(argsFile, overwrite = true)
            temporary.delete()
        }
    }

    fun launch(context: Context, blendFile: Uri? = null) {
        check(isAvailable()) {
            "The native Blender runtime is unavailable or requires Android 12+."
        }
        configureAndroidGpu(context)
        val intent = Intent(context, org.blender.blender.BlenderActivity::class.java)
        if (blendFile != null) {
            intent.action = Intent.ACTION_VIEW
            intent.setDataAndType(blendFile, "application/octet-stream")
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }
}
