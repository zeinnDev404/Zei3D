package com.zei3d.app

import org.json.JSONArray
import org.json.JSONObject

/**
 * Editable polygon mesh data. Indices are stable until a topology operation rebuilds
 * the mesh; callers should clear or remap selections after such an operation.
 */
enum class MeshElementMode { VERTEX, EDGE, FACE }

data class MeshEdge(val a: Int, val b: Int) {
    companion object {
        fun of(first: Int, second: Int): MeshEdge =
            if (first <= second) MeshEdge(first, second) else MeshEdge(second, first)
    }
}

data class MeshVertex(val position: Vec3) {
    fun deepCopy() = MeshVertex(position.copy())
}

data class MeshFace(val vertices: List<Int>) {
    fun deepCopy() = MeshFace(vertices.toList())
}

class EditableMesh(
    vertices: List<MeshVertex>,
    faces: List<MeshFace>
) {
    val vertices: MutableList<MeshVertex> = vertices.map { it.deepCopy() }.toMutableList()
    val faces: MutableList<MeshFace> = faces.map { it.deepCopy() }.toMutableList()
    var elementMode: MeshElementMode = MeshElementMode.VERTEX
    val selectedVertices: MutableSet<Int> = linkedSetOf()
    val selectedEdges: MutableSet<MeshEdge> = linkedSetOf()
    val selectedFaces: MutableSet<Int> = linkedSetOf()

    val edges: List<MeshEdge>
        get() {
            val result = linkedSetOf<MeshEdge>()
            faces.forEach { face ->
                face.vertices.indices.forEach { index ->
                    val a = face.vertices[index]
                    val b = face.vertices[(index + 1) % face.vertices.size]
                    if (a in vertices.indices && b in vertices.indices && a != b) {
                        result.add(MeshEdge.of(a, b))
                    }
                }
            }
            return result.toList()
        }

    fun toJson(): JSONObject = JSONObject().put("vertices", JSONArray().also { a ->
        vertices.forEach { a.put(it.position.json()) }
    }).put("faces", JSONArray().also { a ->
        faces.forEach { face -> a.put(JSONArray().also { f -> face.vertices.forEach { f.put(it) } }) }
    })
    fun deepCopy(): EditableMesh = EditableMesh(vertices, faces).also {
        it.elementMode = elementMode
        it.selectedVertices.addAll(selectedVertices)
        it.selectedEdges.addAll(selectedEdges)
        it.selectedFaces.addAll(selectedFaces)
    }

    fun clearSelection() {
        selectedVertices.clear()
        selectedEdges.clear()
        selectedFaces.clear()
    }

    fun selectVertex(index: Int, additive: Boolean = false): Boolean {
        if (index !in vertices.indices) return false
        if (!additive) clearSelection()
        selectedVertices.add(index)
        elementMode = MeshElementMode.VERTEX
        return true
    }

    fun selectEdge(edge: MeshEdge, additive: Boolean = false): Boolean {
        val normalized = MeshEdge.of(edge.a, edge.b)
        if (normalized !in edges) return false
        if (!additive) clearSelection()
        selectedEdges.add(normalized)
        elementMode = MeshElementMode.EDGE
        return true
    }

    fun selectFace(index: Int, additive: Boolean = false): Boolean {
        if (index !in faces.indices) return false
        if (!additive) clearSelection()
        selectedFaces.add(index)
        elementMode = MeshElementMode.FACE
        return true
    }

    /** Welds selected vertices to their centroid and removes degenerate faces. */
    fun mergeSelectedVertices(): Boolean {
        val selected = selectedVertices.filter { it in vertices.indices }.sorted()
        if (selected.size < 2) return false
        val target = Vec3(
            selected.map { vertices[it].position.x }.average().toFloat(),
            selected.map { vertices[it].position.y }.average().toFloat(),
            selected.map { vertices[it].position.z }.average().toFloat()
        )
        val keep = selected.first()
        vertices[keep].position.x = target.x
        vertices[keep].position.y = target.y
        vertices[keep].position.z = target.z
        val remap = IntArray(vertices.size) { it }
        selected.drop(1).forEach { remap[it] = keep }
        faces.replaceAll { face ->
            val cleaned = mutableListOf<Int>()
            face.vertices.map { remap.getOrElse(it) { it } }.forEach { if (cleaned.lastOrNull() != it) cleaned.add(it) }
            if (cleaned.size > 1 && cleaned.first() == cleaned.last()) cleaned.removeAt(cleaned.lastIndex)
            MeshFace(cleaned)
        }
        faces.removeAll { it.vertices.distinct().size < 3 }
        val removed = selected.drop(1).toSet()
        val oldToNew = IntArray(vertices.size)
        var next = 0
        vertices.indices.forEach { old ->
            if (old !in removed) oldToNew[old] = next++
        }
        val compacted = vertices.filterIndexed { index, _ -> index !in removed }.map { it.deepCopy() }
        faces.replaceAll { face -> MeshFace(face.vertices.map { oldToNew[it] }) }
        vertices.clear()
        vertices.addAll(compacted)
        clearSelection()
        selectedVertices.add(oldToNew[keep])
        return true
    }

    /** Splits every selected edge at its midpoint and inserts the new vertex in adjacent faces. */
    fun subdivideSelectedEdges(): Boolean {
        val chosen = selectedEdges.filter { it in edges }
        if (chosen.isEmpty()) return false
        val midpointIndices = mutableMapOf<MeshEdge, Int>()
        chosen.forEach { edge ->
            val a = vertices[edge.a].position
            val b = vertices[edge.b].position
            val index = vertices.size
            vertices.add(MeshVertex(Vec3((a.x+b.x)*0.5f, (a.y+b.y)*0.5f, (a.z+b.z)*0.5f)))
            midpointIndices[edge] = index
        }
        faces.replaceAll { face ->
            val expanded = mutableListOf<Int>()
            face.vertices.indices.forEach { i ->
                val a = face.vertices[i]
                val b = face.vertices[(i+1)%face.vertices.size]
                expanded.add(a)
                midpointIndices[MeshEdge.of(a,b)]?.let { expanded.add(it) }
            }
            MeshFace(expanded)
        }
        clearSelection()
        selectedVertices.addAll(midpointIndices.values)
        elementMode = MeshElementMode.VERTEX
        return true
    }

    /** Extrudes selected faces along their averaged normal by the supplied distance. */
    fun extrudeSelectedFaces(distance: Float): Boolean {
        val chosen = selectedFaces.filter { it in faces.indices }
        if (chosen.isEmpty() || !distance.isFinite() || distance == 0f) return false
        val originalFaces = chosen.map { faces[it] }
        val used = originalFaces.flatMap { it.vertices }.distinct()
        if (used.size < 3) return false
        val normal = faceNormal(originalFaces.first()) ?: return false
        val offset = Vec3(normal.x*distance, normal.y*distance, normal.z*distance)
        val duplicates = mutableMapOf<Int,Int>()
        used.forEach { old ->
            val p = vertices[old].position
            duplicates[old] = vertices.size
            vertices.add(MeshVertex(Vec3(p.x+offset.x,p.y+offset.y,p.z+offset.z)))
        }
        val sideFaces = mutableListOf<MeshFace>()
        originalFaces.forEach { face ->
            val top = face.vertices.mapNotNull { duplicates[it] }
            if (top.size >= 3) faces.add(MeshFace(top))
            face.vertices.indices.forEach { i ->
                val a=face.vertices[i]
                val b=face.vertices[(i+1)%face.vertices.size]
                val da=duplicates[a] ?: return@forEach
                val db=duplicates[b] ?: return@forEach
                sideFaces.add(MeshFace(listOf(a,b,db,da)))
            }
        }
        faces.addAll(sideFaces)
        clearSelection()
        selectedFaces.addAll((faces.size-originalFaces.size-sideFaces.size until faces.size-sideFaces.size).filter { it in faces.indices })
        elementMode = MeshElementMode.FACE
        return true
    }

    /** Insets each selected face toward its centroid and creates side faces. */
    fun insetSelectedFaces(amount: Float): Boolean {
        if (!amount.isFinite() || amount <= 0f || amount >= 0.95f) return false
        val chosen = selectedFaces.filter { it in faces.indices }.sorted()
        if (chosen.isEmpty()) return false
        val replacements = mutableMapOf<Int, List<MeshFace>>()
        chosen.forEach { faceIndex ->
            val face = faces[faceIndex]
            if (face.vertices.size < 3 || face.vertices.any { it !in vertices.indices }) return@forEach
            val points = face.vertices.map { vertices[it].position }
            val center = Vec3(points.map { it.x }.average().toFloat(), points.map { it.y }.average().toFloat(), points.map { it.z }.average().toFloat())
            val inner = face.vertices.mapIndexed { index, old ->
                val p = vertices[old].position
                val next = vertices.size
                vertices.add(MeshVertex(Vec3(
                    center.x + (p.x-center.x)*(1f-amount),
                    center.y + (p.y-center.y)*(1f-amount),
                    center.z + (p.z-center.z)*(1f-amount)
                )))
                next
            }
            val ring = face.vertices.indices.map { i ->
                val j = (i+1) % face.vertices.size
                MeshFace(listOf(face.vertices[i], face.vertices[j], inner[j], inner[i]))
            }
            replacements[faceIndex] = ring + MeshFace(inner)
        }
        if (replacements.isEmpty()) return false
        val rebuilt = mutableListOf<MeshFace>()
        faces.forEachIndexed { index, face -> rebuilt.addAll(replacements[index] ?: listOf(face)) }
        faces.clear()
        faces.addAll(rebuilt)
        val insetFaces = replacements.values.map { it.last() }
        clearSelection()
        selectedFaces.addAll(insetFaces.mapNotNull { face -> faces.indexOf(face).takeIf { it >= 0 } })
        elementMode = MeshElementMode.FACE
        return true
    }

    /** Splits selected polygon faces into triangles while preserving their winding. */
    fun triangulateSelectedFaces(): Boolean {
        val chosen = selectedFaces.filter { it in faces.indices }.toSet()
        if (chosen.isEmpty()) return false
        val rebuilt = mutableListOf<MeshFace>()
        val newSelection = linkedSetOf<Int>()
        faces.forEachIndexed { index, face ->
            if (index !in chosen || face.vertices.size <= 3) {
                if (index in chosen) newSelection.add(rebuilt.size)
                rebuilt.add(face)
            } else {
                for (i in 1 until face.vertices.size - 1) {
                    newSelection.add(rebuilt.size)
                    rebuilt.add(MeshFace(listOf(face.vertices[0], face.vertices[i], face.vertices[i + 1])))
                }
            }
        }
        faces.clear(); faces.addAll(rebuilt)
        clearSelection(); selectedFaces.addAll(newSelection); elementMode = MeshElementMode.FACE
        return true
    }

    /** Reverses winding of selected faces. */
    fun flipSelectedFaces(): Boolean {
        val chosen = selectedFaces.filter { it in faces.indices }
        if (chosen.isEmpty()) return false
        chosen.forEach { index -> faces[index] = MeshFace(faces[index].vertices.reversed()) }
        return true
    }

    private fun faceNormal(face: MeshFace): Vec3? {
        if (face.vertices.size < 3) return null
        val p0=vertices.getOrNull(face.vertices[0])?.position ?: return null
        val p1=vertices.getOrNull(face.vertices[1])?.position ?: return null
        val p2=vertices.getOrNull(face.vertices[2])?.position ?: return null
        val ax=p1.x-p0.x; val ay=p1.y-p0.y; val az=p1.z-p0.z
        val bx=p2.x-p0.x; val by=p2.y-p0.y; val bz=p2.z-p0.z
        val nx=ay*bz-az*by; val ny=az*bx-ax*bz; val nz=ax*by-ay*bx
        val length=kotlin.math.sqrt(nx*nx+ny*ny+nz*nz)
        if (length < 1e-6f) return null
        return Vec3(nx/length,ny/length,nz/length)
    }

    companion object {
        fun fromJson(json: JSONObject?): EditableMesh? {
            if (json == null) return null
            return runCatching {
                val va = json.optJSONArray("vertices") ?: return null
                val fa = json.optJSONArray("faces") ?: return null
                val vertices = (0 until va.length()).map { i -> MeshVertex(Vec3.from(va.optJSONArray(i))) }
                val faces = (0 until fa.length()).mapNotNull { i ->
                    val row = fa.optJSONArray(i) ?: return@mapNotNull null
                    MeshFace((0 until row.length()).map { row.optInt(it, -1) }.filter { it in vertices.indices })
                }.filter { it.vertices.distinct().size >= 3 }
                if (vertices.isEmpty() || faces.isEmpty()) null else EditableMesh(vertices, faces)
            }.getOrNull()
        }
        fun fromPrimitive(type: PrimitiveType): EditableMesh = when (type) {
            PrimitiveType.CUBE -> cube()
            PrimitiveType.PLANE -> EditableMesh(
                listOf(Vec3(-1f,0f,-1f),Vec3(1f,0f,-1f),Vec3(1f,0f,1f),Vec3(-1f,0f,1f)).map { MeshVertex(it) },
                listOf(MeshFace(listOf(0,1,2,3)))
            )
            PrimitiveType.UV_SPHERE -> {
                val v = mutableListOf<MeshVertex>(); val f = mutableListOf<MeshFace>()
                val rings=12; val seg=20
                for(y in 0..rings){ val p=Math.PI*y/rings; for(x in 0 until seg){ val t=2*Math.PI*x/seg; v.add(MeshVertex(Vec3((kotlin.math.sin(p)*kotlin.math.cos(t)).toFloat(),kotlin.math.cos(p).toFloat(),(kotlin.math.sin(p)*kotlin.math.sin(t)).toFloat()))) } }
                for(y in 0 until rings) for(x in 0 until seg){ val a=y*seg+x; val b=y*seg+(x+1)%seg; val c=(y+1)*seg+(x+1)%seg; val d=(y+1)*seg+x; if(y>0) f.add(MeshFace(listOf(a,d,c,b))) }
                EditableMesh(v,f)
            }
            PrimitiveType.CYLINDER -> {
                val v=mutableListOf<MeshVertex>(); val f=mutableListOf<MeshFace>(); val seg=24
                for(y in 0..1) for(x in 0 until seg){ val t=2*Math.PI*x/seg; v.add(MeshVertex(Vec3(kotlin.math.cos(t).toFloat(),if(y==0)-1f else 1f,kotlin.math.sin(t).toFloat()))) }
                f.add(MeshFace((0 until seg).toList().reversed())); f.add(MeshFace((seg until seg*2).toList()))
                for(x in 0 until seg){ val n=(x+1)%seg; f.add(MeshFace(listOf(x,n,seg+n,seg+x))) }
                EditableMesh(v,f)
            }
        }
        fun cube(): EditableMesh {
            val v = listOf(
                Vec3(-1f,-1f,-1f), Vec3(1f,-1f,-1f),
                Vec3(1f,1f,-1f), Vec3(-1f,1f,-1f),
                Vec3(-1f,-1f,1f), Vec3(1f,-1f,1f),
                Vec3(1f,1f,1f), Vec3(-1f,1f,1f)
            ).map { MeshVertex(it) }
            val f = listOf(
                MeshFace(listOf(0,3,2,1)), MeshFace(listOf(4,5,6,7)),
                MeshFace(listOf(0,1,5,4)), MeshFace(listOf(1,2,6,5)),
                MeshFace(listOf(2,3,7,6)), MeshFace(listOf(3,0,4,7))
            )
            return EditableMesh(v,f)
        }
    }
}
