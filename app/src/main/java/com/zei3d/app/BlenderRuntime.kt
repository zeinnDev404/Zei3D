package com.zei3d.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build

/**
 * Single entry point for the bundled original Blender NativeActivity.
 *
 * Blender owns its GHOST/Vulkan event loop, so it must be launched as its
 * NativeActivity rather than wrapped in an AndroidView or Compose surface.
 */
object BlenderRuntime {
    fun isAvailable(): Boolean =
        BuildConfig.BLENDER_RUNTIME_AVAILABLE && Build.VERSION.SDK_INT >= 31

    fun launch(context: Context, blendFile: Uri? = null) {
        check(isAvailable()) {
            "The native Blender runtime is unavailable or requires Android 12+."
        }
        val intent = Intent(context, org.blender.blender.BlenderActivity::class.java)
        if (blendFile != null) {
            intent.action = Intent.ACTION_VIEW
            intent.setDataAndType(blendFile, "application/octet-stream")
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }
}
