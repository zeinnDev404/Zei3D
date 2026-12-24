package com.zei3d.app

import kotlin.math.*

private data class ExportMesh(val vertices:List<FloatArray>,val faces:List<IntArray>)
private fun primitiveMesh(o:SceneObject):ExportMesh {
    val v=mutableListOf<FloatArray>();val f=mutableListOf<IntArray>()
    when(o.type){
        PrimitiveType.CUBE->{
            v.addAll(listOf(floatArrayOf(-1f,-1f,-1f),floatArrayOf(1f,-1f,-1f),floatArrayOf(1f,1f,-1f),floatArrayOf(-1f,1f,-1f),floatArrayOf(-1f,-1f,1f),floatArrayOf(1f,-1f,1f),floatArrayOf(1f,1f,1f),floatArrayOf(-1f,1f,1f)))
            f.addAll(listOf(intArrayOf(0,2,1),intArrayOf(0,3,2),intArrayOf(4,5,6),intArrayOf(4,6,7),intArrayOf(0,1,5),intArrayOf(0,5,4),intArrayOf(2,3,7),intArrayOf(2,7,6),intArrayOf(0,4,7),intArrayOf(0,7,3),intArrayOf(1,2,6),intArrayOf(1,6,5)))
        }
        PrimitiveType.PLANE->{
            v.addAll(listOf(floatArrayOf(-1f,0f,-1f),floatArrayOf(1f,0f,-1f),floatArrayOf(1f,0f,1f),floatArrayOf(-1f,0f,1f)))
            f.addAll(listOf(intArrayOf(0,1,2),intArrayOf(0,2,3)))
        }
        PrimitiveType.UV_SPHERE->{
            val rings=16;val seg=24
            for(y in 0..rings){val p=PI*y/rings;for(x in 0..seg){val t=2*PI*x/seg;v.add(floatArrayOf((sin(p)*cos(t)).toFloat(),cos(p).toFloat(),(sin(p)*sin(t)).toFloat()))}}
            for(y in 0 until rings)for(x in 0 until seg){val a=y*(seg+1)+x;val b=a+seg+1;f.add(intArrayOf(a,b,a+1));f.add(intArrayOf(a+1,b,b+1))}
        }
        PrimitiveType.CYLINDER->{
            val seg=32
            for(y in 0..1)for(x in 0 until seg){val t=2*PI*x/seg;v.add(floatArrayOf(cos(t).toFloat(),if(y==0)-1f else 1f,sin(t).toFloat()))}
            for(x in 0 until seg){val n=(x+1)%seg;f.add(intArrayOf(x,n,seg+n));f.add(intArrayOf(x,seg+n,seg+x))}
            val bottom=v.size;v.add(floatArrayOf(0f,-1f,0f));val top=v.size;v.add(floatArrayOf(0f,1f,0f))
            for(x in 0 until seg){val n=(x+1)%seg;f.add(intArrayOf(bottom,n,x));f.add(intArrayOf(top,seg+x,seg+n))}
        }
    }
    o.editableMesh?.let { edited ->
        v.clear(); f.clear()
        edited.vertices.forEach { p -> v.add(floatArrayOf(p.position.x,p.position.y,p.position.z)) }
        edited.faces.forEach { face ->
            val ids=face.vertices.filter { it in v.indices }
            for(i in 1 until ids.size-1) f.add(intArrayOf(ids[0],ids[i],ids[i+1]))
        }
    }
    val rx=Math.toRadians(o.rotation.x.toDouble());val ry=Math.toRadians(o.rotation.y.toDouble());val rz=Math.toRadians(o.rotation.z.toDouble())
    val transformed=v.map { p ->
        val x=p[0]*o.scale.x;val y=p[1]*o.scale.y;val z=p[2]*o.scale.z
        val y1=y*cos(rx)-z*sin(rx);val z1=y*sin(rx)+z*cos(rx)
        val x2=x*cos(ry)+z1*sin(ry);val z2=-x*sin(ry)+z1*cos(ry)
        val x3=x2*cos(rz)-y1*sin(rz);val y3=x2*sin(rz)+y1*cos(rz)
        floatArrayOf((x3+o.location.x).toFloat(),(y3+o.location.y).toFloat(),(z2+o.location.z).toFloat())
    }
    return ExportMesh(transformed,f)
}
fun exportObj(objects:List<SceneObject>):String {
    val out=StringBuilder("# Zei3D Wavefront OBJ\n");var offset=1
    objects.filter{it.visible}.forEach{o->val m=primitiveMesh(o);out.append("o ").append(o.name.replace(Regex("[^A-Za-z0-9_ -]"),"_")).append('\n');m.vertices.forEach{out.append("v ").append(it[0]).append(' ').append(it[1]).append(' ').append(it[2]).append('\n')};m.faces.forEach{f->out.append("f ").append(f.joinToString(" "){(it+offset).toString()}).append('\n')};offset+=m.vertices.size}
    return out.toString()
}
fun exportStl(objects:List<SceneObject>):String {
    val out=StringBuilder("solid Zei3D\n")
    objects.filter{it.visible}.forEach{o->val m=primitiveMesh(o);m.faces.forEach{f->val a=m.vertices[f[0]];val b=m.vertices[f[1]];val c=m.vertices[f[2]];val ux=b[0]-a[0];val uy=b[1]-a[1];val uz=b[2]-a[2];val vx=c[0]-a[0];val vy=c[1]-a[1];val vz=c[2]-a[2];var nx=uy*vz-uz*vy;var ny=uz*vx-ux*vz;var nz=ux*vy-uy*vx;val len=sqrt(nx*nx+ny*ny+nz*nz).coerceAtLeast(1e-8f);nx/=len;ny/=len;nz/=len;out.append(" facet normal $nx $ny $nz\n  outer loop\n");listOf(a,b,c).forEach{out.append("   vertex ${it[0]} ${it[1]} ${it[2]}\n")};out.append("  endloop\n endfacet\n")}}
    return out.append("endsolid Zei3D\n").toString()
}
fun exportPly(objects:List<SceneObject>):String {
    val meshes=objects.filter{it.visible}.map{primitiveMesh(it)};val count=meshes.sumOf{it.vertices.size};val faces=meshes.sumOf{it.faces.size}
    val out=StringBuilder("ply\nformat ascii 1.0\nelement vertex $count\nproperty float x\nproperty float y\nproperty float z\nelement face $faces\nproperty list uchar int vertex_indices\nend_header\n")
    meshes.forEach{m->m.vertices.forEach{out.append("${it[0]} ${it[1]} ${it[2]}\n")}}
    var offset=0;meshes.forEach{m->m.faces.forEach{f->out.append(f.size).append(' ').append(f.joinToString(" "){(it+offset).toString()}).append('\n')};offset+=m.vertices.size}
    return out.toString()
}
private fun xmlEscape(s:String)=s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&apos;")
fun exportRobloxModel(objects:List<SceneObject>):String {
    val out=StringBuilder("""<?xml version="1.0" encoding="utf-8"?>
<roblox version="4">
<Item class="Model" referent="RBX0"><Properties><string name="Name">Zei3D Model</string></Properties>
""")
    objects.filter{it.visible}.forEachIndexed{i,o->
        val sx=(o.scale.x*2f).coerceAtLeast(.05f);val sy=(o.scale.y*2f).coerceAtLeast(.05f);val sz=(o.scale.z*2f).coerceAtLeast(.05f)
        val rx=Math.toRadians(o.rotation.x.toDouble());val ry=Math.toRadians(o.rotation.y.toDouble());val rz=Math.toRadians(o.rotation.z.toDouble())
        val c1=cos(ry)*cos(rz);val c2=cos(ry)*sin(rz);val c3=-sin(ry)
        val c4=sin(rx)*sin(ry)*cos(rz)-cos(rx)*sin(rz);val c5=sin(rx)*sin(ry)*sin(rz)+cos(rx)*cos(rz);val c6=sin(rx)*cos(ry)
        val c7=cos(rx)*sin(ry)*cos(rz)+sin(rx)*sin(rz);val c8=cos(rx)*sin(ry)*sin(rz)-sin(rx)*cos(rz);val c9=cos(rx)*cos(ry)
        val shape=when(o.type){PrimitiveType.UV_SPHERE->0;PrimitiveType.CYLINDER->2;else->1}
        val ySize=if(o.type==PrimitiveType.PLANE)0.05f else sy
        out.append("""<Item class="Part" referent="RBX_PART_$i"><Properties>
<string name="Name">${xmlEscape(o.name)}</string><bool name="Anchored">true</bool><bool name="CanCollide">true</bool><token name="Shape">$shape</token>
<Vector3 name="Size"><X>$sx</X><Y>$ySize</Y><Z>$sz</Z></Vector3>
<CoordinateFrame name="CFrame"><X>${o.location.x}</X><Y>${o.location.y}</Y><Z>${o.location.z}</Z><R00>$c1</R00><R01>$c2</R01><R02>$c3</R02><R10>$c4</R10><R11>$c5</R11><R12>$c6</R12><R20>$c7</R20><R21>$c8</R21><R22>$c9</R22></CoordinateFrame>
<Color3 name="Color3"><R>0.72</R><G>0.74</G><B>0.78</B></Color3><float name="Transparency">0</float>
</Properties></Item>
""")
    }
    return out.append("</Item></roblox>\n").toString()
}


/** Simple interchange exporters. All exporters include every visible scene object and its applied transform. */
fun exportOff(objects:List<SceneObject>):String {
    val meshes=objects.filter{it.visible}.map{primitiveMesh(it)}
    val out=StringBuilder("OFF\n${meshes.sumOf{it.vertices.size}} ${meshes.sumOf{it.faces.size}} 0\n")
    meshes.forEach{m->m.vertices.forEach{out.append("${it[0]} ${it[1]} ${it[2]}\n")}}
    var offset=0
    meshes.forEach{m->m.faces.forEach{f->out.append(f.size).append(' ').append(f.joinToString(" "){(it+offset).toString()}).append('\n')};offset+=m.vertices.size}
    return out.toString()
}
fun exportXyz(objects:List<SceneObject>):String {
    val vertices=objects.filter{it.visible}.flatMap{primitiveMesh(it).vertices}
    return buildString { append(vertices.size).append('\n').append("Zei3D point cloud\n");vertices.forEach{append("${it[0]} ${it[1]} ${it[2]}\n")} }
}
private fun daeEsc(s:String)=xmlEscape(s)
fun exportDae(objects:List<SceneObject>):String {
    val out=StringBuilder("""<?xml version="1.0" encoding="utf-8"?>
<COLLADA xmlns="http://www.collada.org/2005/11/COLLADASchema" version="1.4.1"><asset><contributor><authoring_tool>Zei3D</authoring_tool></contributor><created>2026-12-20T00:00:00Z</created><modified>2026-12-20T00:00:00Z</modified><unit name="meter" meter="1"/><up_axis>Y_UP</up_axis></asset><library_geometries>
""")
    objects.filter{it.visible}.forEachIndexed{i,o->
        val m=primitiveMesh(o);val id="geo$i"
        out.append("""<geometry id="$id" name="${daeEsc(o.name)}"><mesh><source id="$id-pos"><float_array id="$id-pos-array" count="${m.vertices.size*3}">""")
        out.append(m.vertices.joinToString(" "){ "${it[0]} ${it[1]} ${it[2]}" })
        out.append("""</float_array><technique_common><accessor source="#$id-pos-array" count="${m.vertices.size}" stride="3"><param name="X" type="float"/><param name="Y" type="float"/><param name="Z" type="float"/></accessor></technique_common></source><vertices id="$id-verts"><input semantic="POSITION" source="#$id-pos"/></vertices><triangles count="${m.faces.size}"><input semantic="VERTEX" source="#$id-verts" offset="0"/><p>""")
        out.append(m.faces.joinToString(" "){it.joinToString(" ")})
        out.append("</p></triangles></mesh></geometry>")
    }
    out.append("""</library_geometries><library_visual_scenes><visual_scene id="Scene" name="Scene">""")
    objects.filter{it.visible}.forEachIndexed{i,o->out.append("""<node id="node$i" name="${daeEsc(o.name)}"><instance_geometry url="#geo$i"/></node>""")}
    return out.append("""</visual_scene></library_visual_scenes><scene><instance_visual_scene url="#Scene"/></scene></COLLADA>""").toString()
}
fun exportX3d(objects:List<SceneObject>):String {
    val out=StringBuilder("""<?xml version="1.0" encoding="UTF-8"?><X3D profile="Interchange" version="3.3"><Scene>""")
    objects.filter{it.visible}.forEach{o->
        val m=primitiveMesh(o);val points=m.vertices.joinToString(" "){ "${it[0]} ${it[1]} ${it[2]}" }
        val indices=m.faces.joinToString(" "){it.joinToString(" ")+" -1"}
        out.append("""<Shape><IndexedFaceSet coordIndex="$indices"><Coordinate point="$points"/></IndexedFaceSet></Shape>""")
    }
    return out.append("</Scene></X3D>").toString()
}
fun exportFbxAscii(objects:List<SceneObject>):String {
    val out=StringBuilder("""; FBX 7.4.0 project file - generated by Zei3D
FBXHeaderExtension: { FBXHeaderVersion: 1003 FBXVersion: 7400 }
GlobalSettings: { Version: 1000 }
Definitions: { Version: 100 Count: ${objects.count{it.visible}+1} }
Objects: {
""")
    objects.filter{it.visible}.forEachIndexed{i,o->
        val m=primitiveMesh(o);val verts=m.vertices.flatMap{listOf(it[0].toDouble(),it[1].toDouble(),it[2].toDouble())}
        val indices=m.faces.flatMap{f->f.mapIndexed{j,v->if(j==f.lastIndex) -v-1 else v}}
        out.append(""" Geometry: $i, "Geometry::${o.name.replace("\\\"","'")}", "Mesh" {
  GeometryVersion: 124
  Vertices: *${verts.size} { a: ${verts.joinToString(",")} }
  PolygonVertexIndex: *${indices.size} { a: ${indices.joinToString(",")} }
 }
""")
    }
    return out.append("} Connections: { }").toString()
}
fun exportGltf(objects:List<SceneObject>):String {
    val meshes=objects.filter{it.visible}.map{it to primitiveMesh(it)}
    val nodes=StringBuilder();val meshJson=StringBuilder();var vertexOffset=0;var byteOffset=0
    val binary=java.io.ByteArrayOutputStream()
    meshes.forEachIndexed{i,pair->
        val (o,m)=pair
        
        m.vertices.forEach{v->v.forEach{value->val b=java.nio.ByteBuffer.allocate(4).order(java.nio.ByteOrder.LITTLE_ENDIAN).putFloat(value).array();binary.write(b);byteOffset+=4}}
        
        m.faces.forEach{f->f.forEach{v->val b=java.nio.ByteBuffer.allocate(4).order(java.nio.ByteOrder.LITTLE_ENDIAN).putInt(v).array();binary.write(b);byteOffset+=4}}
        val minX=m.vertices.minOfOrNull{it[0]}?:0f;val minY=m.vertices.minOfOrNull{it[1]}?:0f;val minZ=m.vertices.minOfOrNull{it[2]}?:0f
        val maxX=m.vertices.maxOfOrNull{it[0]}?:0f;val maxY=m.vertices.maxOfOrNull{it[1]}?:0f;val maxZ=m.vertices.maxOfOrNull{it[2]}?:0f
        if(i>0)meshJson.append(',')
        meshJson.append("""{"name":"${o.name.replace("\\\"","'")}","primitives":[{"attributes":{"POSITION":${i*2}},"indices":${i*2+1}}]}""")
        if(i>0)nodes.append(',')
        nodes.append("""{"mesh":$i,"name":"${o.name.replace("\\\"","'")}"}""")
        vertexOffset+=m.vertices.size
    }
    val bytes=binary.toByteArray()
    val views=StringBuilder();val accessors=StringBuilder();var offset=0
    meshes.forEachIndexed{i,pair->
        val m=pair.second
        if(i>0){views.append(',');accessors.append(',')}
        val vertexBytes=m.vertices.size*12;val indexBytes=m.faces.sumOf{it.size}*4
        views.append("""{"buffer":0,"byteOffset":$offset,"byteLength":$vertexBytes,"target":34962},{"buffer":0,"byteOffset":${offset+vertexBytes},"byteLength":$indexBytes,"target":34963}""")
        val min=listOf(0,1,2).map{axis->m.vertices.minOfOrNull{it[axis]}?:0f};val max=listOf(0,1,2).map{axis->m.vertices.maxOfOrNull{it[axis]}?:0f}
        accessors.append("""{"bufferView":${i*2},"componentType":5126,"count":${m.vertices.size},"type":"VEC3","min":${min.joinToString(prefix="[",postfix="]")},"max":${max.joinToString(prefix="[",postfix="]")}},{"bufferView":${i*2+1},"componentType":5125,"count":${m.faces.sumOf{it.size}},"type":"SCALAR"}""")
        offset+=vertexBytes+indexBytes
    }
    val encoded=android.util.Base64.encodeToString(bytes,android.util.Base64.NO_WRAP)
    return """{"asset":{"version":"2.0","generator":"Zei3D"},"scene":0,"scenes":[{"nodes":[${meshes.indices.joinToString(",") { it.toString() }}]}],"nodes":[$nodes],"meshes":[$meshJson],"buffers":[{"byteLength":${bytes.size},"uri":"data:application/octet-stream;base64,$encoded"}],"bufferViews":[$views],"accessors":[$accessors]}"""
}
