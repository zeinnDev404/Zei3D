
#pragma once

#include <cstddef>
#include <cstdint>
#include <vector>

namespace zei3d {

struct MeshData {
    // Vertex positions: x, y, z
    std::vector<float> positions;

    // Triangle indices
    std::vector<std::uint32_t> indices;

    // Number of vertices
    std::size_t vertexCount() const {
        return positions.size() / 3;
    }

    // Number of triangles
    std::size_t triangleCount() const {
        return indices.size() / 3;
    }

    bool isValid() const {
        if (positions.empty() || indices.empty()) {
            return false;
        }

        if (positions.size() % 3 != 0 ||
            indices.size() % 3 != 0) {
            return false;
        }

        const std::size_t count = vertexCount();

        for (std::uint32_t index : indices) {
            if (index >= count) {
                return false;
            }
        }

        return true;
    }
};

} // namespace zei3d
