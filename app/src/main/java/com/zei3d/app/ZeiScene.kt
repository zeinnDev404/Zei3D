package com.zei3d.app

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class PrimitiveType { CUBE, PLANE, UV_SPHERE, CYLINDER }

data class Vec3(var x: Float = 0f, var y: Float = 0f, var z: Float = 0f) {
    fun json() = JSONArray().put(x.toDouble()).put(y.toDouble()).put(z.toDouble())
    companion object { fun from(a: JSONArray?) = Vec3(a?.optDouble(0,0.0)?.toFloat() ?: 0f, a?.optDouble(1,0.0)?.toFloat() ?: 0f, a?.optDouble(2,0.0)?.toFloat() ?: 0f) }
}

data class SceneObject(
    val id: String = UUID.randomUUID().toString(),
    var name: String,
    var type: PrimitiveType = PrimitiveType.CUBE,
    var location: Vec3 = Vec3(),
    var rotation: Vec3 = Vec3(),
    var scale: Vec3 = Vec3(1f,1f,1f),
    var visible: Boolean = true,
    var editableMesh: EditableMesh? = null
) {
    fun deepCopy(newId: Boolean = false) = copy(
        id = if (newId) UUID.randomUUID().toString() else id,
        location = location.copy(), rotation = rotation.copy(), scale = scale.copy(),
        editableMesh = editableMesh?.deepCopy()
    )
    fun toJson() = JSONObject().put("id",id).put("name",name).put("type",type.name)
        .put("location",location.json()).put("rotation",rotation.json()).put("scale",scale.json()).put("visible",visible)
        .put("editableMesh", editableMesh?.toJson())
    companion object {
        fun fromJson(j: JSONObject) = SceneObject(
            id=j.optString("id",UUID.randomUUID().toString()),
            name=j.optString("name","Object"),
            type=runCatching { PrimitiveType.valueOf(j.optString("type","CUBE")) }.getOrDefault(PrimitiveType.CUBE),
            location=Vec3.from(j.optJSONArray("location")),
            rotation=Vec3.from(j.optJSONArray("rotation")),
            scale=Vec3.from(j.optJSONArray("scale")).let { if(it == Vec3()) Vec3(1f,1f,1f) else it },
            visible=j.optBoolean("visible",true),
            editableMesh=EditableMesh.fromJson(j.optJSONObject("editableMesh"))
        )
    }
}

/** Thread-safe scene data model. Rendering and UI can observe immutable snapshots. */
class ZeiScene {
    private val objects = mutableListOf<SceneObject>()
    private val undoStack = ArrayDeque<String>()
    private val redoStack = ArrayDeque<String>()
    var activeId: String? = null
        private set

    init { add(PrimitiveType.CUBE, "Cube", record = false) }

    @Synchronized fun snapshot() = objects.map { it.deepCopy() }
    @Synchronized fun active() = objects.firstOrNull { it.id == activeId }?.deepCopy()
    @Synchronized fun select(id: String?) { activeId = if(objects.any { it.id == id }) id else null }
    @Synchronized fun find(id: String): SceneObject? = objects.firstOrNull { it.id == id }?.deepCopy()
    @Synchronized fun meshFor(id: String?): EditableMesh? {
        val target = objects.firstOrNull { it.id == id } ?: return null
        return target.editableMesh?.deepCopy() ?: EditableMesh.fromPrimitive(target.type)
    }
    @Synchronized fun setMesh(id: String, mesh: EditableMesh): Boolean {
        val target = objects.firstOrNull { it.id == id } ?: return false
        checkpoint()
        target.editableMesh = mesh.deepCopy()
        return true
    }
    @Synchronized fun renameActive(newName: String): Boolean {
        val name = newName.trim()
        if (name.isEmpty()) return false
        val target = objects.firstOrNull { it.id == activeId } ?: return false
        checkpoint(); target.name = name; return true
    }
    @Synchronized fun setVisibility(id: String, visible: Boolean): Boolean {
        val target = objects.firstOrNull { it.id == id } ?: return false
        if (target.visible == visible) return true
        checkpoint(); target.visible = visible; return true
    }
    @Synchronized fun clear() {
        if (objects.isEmpty()) return
        checkpoint(); objects.clear(); activeId = null
    }

    @Synchronized fun add(type: PrimitiveType, name: String = type.name.lowercase().replaceFirstChar { it.uppercase() }, record: Boolean = true): SceneObject {
        if(record) checkpoint()
        val o=SceneObject(name=name,type=type)
        objects.add(o); activeId=o.id
        return o.deepCopy()
    }

    @Synchronized fun deleteActive(): Boolean {
        val index=objects.indexOfFirst { it.id==activeId }
        if(index<0) return false
        checkpoint(); objects.removeAt(index); activeId=objects.getOrNull((index-1).coerceAtLeast(0))?.id
        return true
    }

    @Synchronized fun duplicateActive(): SceneObject? {
        val source=objects.firstOrNull { it.id==activeId } ?: return null
        checkpoint()
        val copy=source.deepCopy(newId=true).also { it.name=source.name+" Copy"; it.location.x+=1.5f }
        objects.add(copy); activeId=copy.id
        return copy.deepCopy()
    }

    @Synchronized fun updateActive(transform: (SceneObject)->Unit): Boolean {
        val target=objects.firstOrNull { it.id==activeId } ?: return false
        checkpoint(); transform(target); return true
    }

    @Synchronized fun updateObject(id: String, transform: (SceneObject)->Unit): Boolean {
        val target = objects.firstOrNull { it.id == id } ?: return false
        checkpoint(); transform(target); return true
    }

    @Synchronized fun undo(): Boolean {
        if(undoStack.isEmpty()) return false
        redoStack.addLast(serialize())
        restore(undoStack.removeLast()); return true
    }
    @Synchronized fun redo(): Boolean {
        if(redoStack.isEmpty()) return false
        undoStack.addLast(serialize())
        restore(redoStack.removeLast()); return true
    }
    @Synchronized fun serialize(): String = JSONObject().put("format","zei3d-scene").put("version",1)
        .put("activeId",activeId).put("objects",JSONArray().also { a -> objects.forEach { a.put(it.toJson()) } }).toString()

    @Synchronized fun load(json: String) { restore(json); undoStack.clear(); redoStack.clear() }

    private fun checkpoint() {
        undoStack.addLast(serialize())
        if(undoStack.size>60) undoStack.removeFirst()
        redoStack.clear()
    }
    private fun restore(json: String) {
        val root=JSONObject(json)
        require(root.optString("format")=="zei3d-scene") { "Not a Zei3D scene file" }
        val arr=root.optJSONArray("objects") ?: JSONArray()
        objects.clear()
        for(i in 0 until arr.length()) objects.add(SceneObject.fromJson(arr.getJSONObject(i)))
        activeId=root.optString("activeId").takeIf { id -> objects.any { it.id==id } }
    }
}
