package com.zei3d.app

/**
 * JNI boundary for Zei3D's renderer-independent geometry core.
 * Mesh data is owned by native C++; Android/Filament consumes snapshots.
 */
object NativeBridge {
    init {
        System.loadLibrary("zei3d")
    }

    external fun getCubeVertices(size: Float): FloatArray
    external fun getCubeTriangleIndices(): IntArray
}
