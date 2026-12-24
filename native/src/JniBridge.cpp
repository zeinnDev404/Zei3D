
#include <jni.h>
#include <vector>

#include "Mesh/MeshData.h"

namespace zei3d {
    MeshData createCube(float size);
}

extern "C" {

JNIEXPORT jfloatArray JNICALL
Java_com_zei3d_app_NativeBridge_getCubeVertices(
    JNIEnv* env,
    jobject,
    jfloat size
) {
    const zei3d::MeshData mesh = zei3d::createCube(size);

    jfloatArray result = env->NewFloatArray(
        static_cast<jsize>(mesh.positions.size())
    );

    if (result == nullptr) {
        return nullptr;
    }

    env->SetFloatArrayRegion(
        result,
        0,
        static_cast<jsize>(mesh.positions.size()),
        mesh.positions.data()
    );

    return result;
}

JNIEXPORT jintArray JNICALL
Java_com_zei3d_app_NativeBridge_getCubeTriangleIndices(
    JNIEnv* env,
    jobject
) {
    const zei3d::MeshData mesh = zei3d::createCube(2.0f);

    std::vector<jint> indices(
        mesh.indices.begin(),
        mesh.indices.end()
    );

    jintArray result = env->NewIntArray(
        static_cast<jsize>(indices.size())
    );

    if (result == nullptr) {
        return nullptr;
    }

    env->SetIntArrayRegion(
        result,
        0,
        static_cast<jsize>(indices.size()),
        indices.data()
    );

    return result;
}

}
