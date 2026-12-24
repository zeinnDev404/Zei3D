
#include "Mesh/MeshData.h"

namespace zei3d {

MeshData createCube(float size) {
    MeshData mesh;

    const float h = size * 0.5f;

    mesh.positions = {
        -h, -h, -h,
         h, -h, -h,
         h,  h, -h,
        -h,  h, -h,

        -h, -h,  h,
         h, -h,  h,
         h,  h,  h,
        -h,  h,  h
    };

    mesh.indices = {
        0, 2, 1, 0, 3, 2,
        4, 5, 6, 4, 6, 7,
        0, 1, 5, 0, 5, 4,
        2, 3, 7, 2, 7, 6,
        0, 4, 7, 0, 7, 3,
        1, 2, 6, 1, 6, 5
    };

    return mesh;
}

} // namespace zei3d
