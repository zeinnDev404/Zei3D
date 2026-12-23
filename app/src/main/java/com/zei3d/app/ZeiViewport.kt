package com.zei3d.app

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.MotionEvent
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

class ZeiViewport(context: Context) : GLSurfaceView(context) {
    private val sceneRenderer = SceneRenderer()
    private var lastX=0f
    private var lastY=0f
    private var downX=Float.NaN
    private var downY=Float.NaN
    private var lastDistance=0f
    private var lastFocusX=0f
    private var lastFocusY=0f
    private var panMode=false
    private var gestureMoved=false
    private var usedMultiTouch=false
    private var onSelect: ((String?) -> Unit)? = null
    private var onTransform: ((String, String, Float, Float) -> Unit)? = null
    fun setInteractionCallbacks(select: (String?) -> Unit, transform: (String, String, Float, Float) -> Unit, meshSelection: ((EditableMesh) -> Unit)? = null) { onSelect=select; onTransform=transform; sceneRenderer.setInteractionCallbacks(select,transform,meshSelection) }
    init {
        setEGLContextClientVersion(2)
        setRenderer(sceneRenderer)
        renderMode=RENDERMODE_CONTINUOUSLY
        setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastX = e.x
                    lastY = e.y
                    downX = e.x
                    downY = e.y
                    gestureMoved = false
                    usedMultiTouch = false
                    lastDistance = 0f
                    sceneRenderer.beginGizmoDrag(e.x, e.y, width.toFloat(), height.toFloat())
                    true
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    usedMultiTouch = true
                    downX = Float.NaN
                    downY = Float.NaN
                    lastDistance = spacing(e)
                    val center = focus(e)
                    lastFocusX = center.first
                    lastFocusY = center.second
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (e.pointerCount >= 2) {
                        // Two-finger navigation works with every tool: pinch zooms
                        // while centroid movement pans the viewport.
                        val currentDistance = spacing(e)
                        val center = focus(e)
                        if (lastDistance > 0f && currentDistance > 0f) {
                            sceneRenderer.zoomByFactor(currentDistance / lastDistance)
                        }
                        sceneRenderer.panBy(center.first - lastFocusX, center.second - lastFocusY, height.toFloat())
                        lastDistance = currentDistance
                        lastFocusX = center.first
                        lastFocusY = center.second
                    } else if (e.pointerCount == 1) {
                        val dx = e.x - lastX
                        val dy = e.y - lastY
                        if (hypot(e.x - downX, e.y - downY) > 8f || usedMultiTouch) {
                            gestureMoved = true
                        }
                        if (panMode) {
                            sceneRenderer.panBy(dx, dy, height.toFloat())
                        } else if (!sceneRenderer.isTransformTool() || !sceneRenderer.dragTransform(dx, dy)) {
                            // Transform gizmos capture their own drag; empty viewport space
                            // always remains available for camera orbit.
                            sceneRenderer.orbitBy(dx * 0.45f, dy * 0.45f)
                        }
                    }
                    lastX = e.x
                    lastY = e.y
                    true
                }
                MotionEvent.ACTION_POINTER_UP -> {
                    lastDistance = 0f
                    lastFocusX = 0f
                    lastFocusY = 0f
                    // Re-anchor the remaining finger to avoid a sudden camera jump.
                    val remainingIndex = if (e.actionIndex == 0) 1 else 0
                    if (remainingIndex < e.pointerCount) {
                        lastX = e.getX(remainingIndex)
                        lastY = e.getY(remainingIndex)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!usedMultiTouch && !gestureMoved && downX.isFinite() &&
                        hypot(e.x - downX, e.y - downY) < 10f
                    ) {
                        sceneRenderer.pick(e.x, e.y, width.toFloat(), height.toFloat())
                    }
                    lastDistance = 0f
                    downX = Float.NaN
                    downY = Float.NaN
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    lastDistance = 0f
                    downX = Float.NaN
                    downY = Float.NaN
                    true
                }
                else -> true
            }
        }
    }
    private fun spacing(e:MotionEvent):Float { if(e.pointerCount<2)return 0f; return hypot(e.getX(0)-e.getX(1),e.getY(0)-e.getY(1)) }
    private fun focus(e:MotionEvent):Pair<Float,Float> { if(e.pointerCount<2)return Pair(e.x,e.y); return Pair((e.getX(0)+e.getX(1))*0.5f,(e.getY(0)+e.getY(1))*0.5f) }
    fun setScene(objects:List<SceneObject>, activeId:String?) { val copy=objects.map{it.deepCopy()}; queueEvent{sceneRenderer.setScene(copy,activeId)} }
    fun setTool(tool:String) { queueEvent{sceneRenderer.setTool(tool)} }
    fun setLightTheme(enabled:Boolean){queueEvent{sceneRenderer.setLightTheme(enabled)}}
    fun setEditableMesh(mesh:EditableMesh?, mode:MeshElementMode) { val copy=mesh?.deepCopy(); queueEvent{sceneRenderer.setEditableMesh(copy,mode)} }
    fun resetView(){queueEvent{sceneRenderer.resetView()}}
    fun setPanMode(enabled:Boolean){panMode=enabled}
    fun zoomStep(direction:Int){queueEvent{sceneRenderer.zoomBy(if(direction<0)1.2f else -1.2f)}}
    fun toggleGrid(){queueEvent{sceneRenderer.toggleGrid()}}
    fun frameSelected(){queueEvent{sceneRenderer.frameSelected()}}
    fun orientToAxis(axis:String){queueEvent{sceneRenderer.orientToAxis(axis)}}
}

private data class MeshData(val vertices:FloatArray,val indices:ShortArray)
private class SceneRenderer:GLSurfaceView.Renderer {
    private var program=0; private var pos=0; private var color=0; private var mvpLoc=0
    @Volatile private var lightTheme=false
    fun setLightTheme(enabled:Boolean){lightTheme=enabled}
    private val projection=FloatArray(16); private val view=FloatArray(16); private val vp=FloatArray(16); private val model=FloatArray(16); private val mvp=FloatArray(16)
    @Volatile private var yaw=35f; @Volatile private var pitch=24f; @Volatile private var distance=7f
    @Volatile private var targetX=0f; @Volatile private var targetY=0f; @Volatile private var targetZ=0f
    @Volatile private var showGrid=true
    @Volatile private var objects:List<SceneObject> = emptyList()
    @Volatile private var activeId:String?=null
    @Volatile private var activeTool="Select"
    @Volatile private var editableMesh:EditableMesh?=null
    @Volatile private var meshElementMode=MeshElementMode.VERTEX
    private var grid=FloatArray(0)
    private var majorGrid=FloatArray(0)
    @Volatile private var selectCallback: ((String?) -> Unit)? = null
    @Volatile private var transformCallback: ((String, String, Float, Float) -> Unit)? = null
    @Volatile private var gizmoAxis: String? = null
    @Volatile private var axisScreenX = 1f
    @Volatile private var axisScreenY = 0f
    @Volatile private var meshSelectionCallback: ((EditableMesh) -> Unit)? = null
    fun setInteractionCallbacks(select:(String?)->Unit, transform:(String,String,Float,Float)->Unit, meshSelection:((EditableMesh)->Unit)?=null){selectCallback=select;transformCallback=transform;meshSelectionCallback=meshSelection}
    fun isTransformTool()=activeTool in listOf("Move","Rotate","Scale")
    fun beginGizmoDrag(x:Float,y:Float,w:Float,h:Float){
        gizmoAxis=null
        val obj=objects.firstOrNull{it.id==activeId}?:return
        if(!isTransformTool())return
        val origin=project(obj.location.x,obj.location.y,obj.location.z,w,h)?:return
        var bestDistance=Float.MAX_VALUE
        if(activeTool=="Rotate"){
            val rings=listOf(
                "X" to {a:Float->floatArrayOf(0f,cos(a)*.82f,sin(a)*.82f)},
                "Y" to {a:Float->floatArrayOf(cos(a)*.82f,0f,sin(a)*.82f)},
                "Z" to {a:Float->floatArrayOf(cos(a)*.82f,sin(a)*.82f,0f)}
            )
            for((axis,point) in rings){
                var previous:Pair<Float,Float>?=null
                for(i in 0..64){
                    val a=(i/64f*2f*PI).toFloat()
                    val p3=point(a)
                    val p=project(obj.location.x+p3[0],obj.location.y+p3[1],obj.location.z+p3[2],w,h)?:continue
                    if(previous!=null){
                        val vx=p.first-previous.first;val vy=p.second-previous.second;val len2=vx*vx+vy*vy
                        if(len2>0.5f){
                            val t=(((x-previous.first)*vx+(y-previous.second)*vy)/len2).coerceIn(0f,1f)
                            val dist=hypot(x-(previous.first+t*vx),y-(previous.second+t*vy))
                            if(dist<bestDistance){bestDistance=dist;gizmoAxis=axis;val len=sqrt(len2);axisScreenX=vx/len;axisScreenY=vy/len}
                        }
                    }
                    previous=p
                }
            }
        }else{
            val axes=listOf("X" to floatArrayOf(1f,0f,0f),"Y" to floatArrayOf(0f,1f,0f),"Z" to floatArrayOf(0f,0f,1f))
            for((axis,d) in axes){
                val end=project(obj.location.x+d[0]*1.65f,obj.location.y+d[1]*1.65f,obj.location.z+d[2]*1.65f,w,h)?:continue
                val vx=end.first-origin.first;val vy=end.second-origin.second;val len2=vx*vx+vy*vy
                if(len2<1f)continue
                val t=(((x-origin.first)*vx+(y-origin.second)*vy)/len2).coerceIn(0f,1f)
                val dist=hypot(x-(origin.first+t*vx),y-(origin.second+t*vy))
                if(dist<bestDistance){bestDistance=dist;gizmoAxis=axis;val len=sqrt(len2);axisScreenX=vx/len;axisScreenY=vy/len}
            }
        }
        if(bestDistance>if(activeTool=="Rotate")18f else 22f)gizmoAxis=null
    }
    private fun project(x:Float,y:Float,z:Float,w:Float,h:Float):Pair<Float,Float>?{
        val clip=FloatArray(4);Matrix.multiplyMV(clip,0,vp,0,floatArrayOf(x,y,z,1f),0)
        if(clip[3]<=0f||w<=0f||h<=0f)return null
        return Pair((clip[0]/clip[3]*.5f+.5f)*w,(.5f-clip[1]/clip[3]*.5f)*h)
    }
    fun dragTransform(dx:Float,dy:Float):Boolean{
        val id=activeId?:return false
        val axis=gizmoAxis?:return false
        val projectedDelta=dx*axisScreenX+dy*axisScreenY
        transformCallback?.invoke(id,axis,projectedDelta*0.012f,0f)
        return true
    }
    private fun projectMeshPoint(o:SceneObject,p:Vec3,w:Float,h:Float):Pair<Float,Float>?{
        Matrix.setIdentityM(model,0)
        Matrix.translateM(model,0,o.location.x,o.location.y,o.location.z)
        Matrix.rotateM(model,0,o.rotation.x,1f,0f,0f)
        Matrix.rotateM(model,0,o.rotation.y,0f,1f,0f)
        Matrix.rotateM(model,0,o.rotation.z,0f,0f,1f)
        Matrix.scaleM(model,0,o.scale.x,o.scale.y,o.scale.z)
        val combined=FloatArray(16);Matrix.multiplyMM(combined,0,vp,0,model,0)
        val clip=FloatArray(4);Matrix.multiplyMV(clip,0,combined,0,floatArrayOf(p.x,p.y,p.z,1f),0)
        if(clip[3]<=0f)return null
        return Pair((clip[0]/clip[3]*.5f+.5f)*w,(.5f-clip[1]/clip[3]*.5f)*h)
    }
    private fun segmentDistance(x:Float,y:Float,a:Pair<Float,Float>,b:Pair<Float,Float>):Float{
        val dx=b.first-a.first;val dy=b.second-a.second;val len=dx*dx+dy*dy
        val t=if(len<.001f)0f else (((x-a.first)*dx+(y-a.second)*dy)/len).coerceIn(0f,1f)
        return hypot(x-(a.first+t*dx),y-(a.second+t*dy))
    }
    fun pick(x:Float,y:Float,w:Float,h:Float){
        if(w<=0f||h<=0f)return
        val mesh=editableMesh
        val obj=objects.firstOrNull{it.id==activeId && it.visible}
        if(mesh!=null && obj!=null){
            var bestIndex=-1;var bestDistance=Float.MAX_VALUE
            when(meshElementMode){
                MeshElementMode.VERTEX -> mesh.vertices.forEachIndexed{index,v->
                    val p=projectMeshPoint(obj,v.position,w,h)?:return@forEachIndexed
                    val d=hypot(p.first-x,p.second-y);if(d<bestDistance){bestDistance=d;bestIndex=index}
                }
                MeshElementMode.EDGE -> mesh.edges.forEachIndexed{index,e->
                    val a=projectMeshPoint(obj,mesh.vertices[e.a].position,w,h)?:return@forEachIndexed
                    val b=projectMeshPoint(obj,mesh.vertices[e.b].position,w,h)?:return@forEachIndexed
                    val d=segmentDistance(x,y,a,b);if(d<bestDistance){bestDistance=d;bestIndex=index}
                }
                MeshElementMode.FACE -> mesh.faces.forEachIndexed{index,f->
                    val points=f.vertices.mapNotNull{mesh.vertices.getOrNull(it)?.position?.let{p->projectMeshPoint(obj,p,w,h)}}
                    if(points.size<3)return@forEachIndexed
                    val cx=points.map{it.first}.average().toFloat();val cy=points.map{it.second}.average().toFloat()
                    val d=hypot(cx-x,cy-y);if(d<bestDistance){bestDistance=d;bestIndex=index}
                }
            }
            if(bestIndex>=0 && bestDistance<if(meshElementMode==MeshElementMode.VERTEX)28f else 36f){
                val copy=mesh.deepCopy()
                when(meshElementMode){MeshElementMode.VERTEX->copy.selectVertex(bestIndex);MeshElementMode.EDGE->copy.selectEdge(copy.edges[bestIndex]);MeshElementMode.FACE->copy.selectFace(bestIndex)}
                meshSelectionCallback?.invoke(copy)
            }
            return
        }
        var best:String?=null;var bestD=Float.MAX_VALUE
        for(o in objects){if(!o.visible)continue
            val projected=project(o.location.x,o.location.y,o.location.z,w,h)?:continue
            val d=hypot(projected.first-x,projected.second-y);if(d<bestD){bestD=d;best=o.id}
        }
        if(bestD<max(48f,min(w,h)*.18f))selectCallback?.invoke(best) else selectCallback?.invoke(null)
    }
    override fun onSurfaceCreated(gl:javax.microedition.khronos.opengles.GL10?,config:javax.microedition.khronos.egl.EGLConfig?) {
        GLES20.glClearColor(if(lightTheme).82f else .247f,if(lightTheme).82f else .247f,if(lightTheme).82f else .247f,1f); GLES20.glEnable(GLES20.GL_DEPTH_TEST); GLES20.glEnable(GLES20.GL_CULL_FACE)
        val vs=compile(GLES20.GL_VERTEX_SHADER,"attribute vec3 aPosition; uniform mat4 uMvp; void main(){gl_Position=uMvp*vec4(aPosition,1.0); gl_PointSize=8.0;}")
        val fs=compile(GLES20.GL_FRAGMENT_SHADER,"precision mediump float; uniform vec4 uColor; void main(){gl_FragColor=uColor;}")
        program=GLES20.glCreateProgram(); GLES20.glAttachShader(program,vs); GLES20.glAttachShader(program,fs); GLES20.glLinkProgram(program)
        pos=GLES20.glGetAttribLocation(program,"aPosition"); color=GLES20.glGetUniformLocation(program,"uColor"); mvpLoc=GLES20.glGetUniformLocation(program,"uMvp")
        val minor=ArrayList<Float>()
        val major=ArrayList<Float>()
        for(i in -20..20){
            val target=if(i%5==0) major else minor
            target.addAll(listOf(-20f,0f,i.toFloat(),20f,0f,i.toFloat()))
            target.addAll(listOf(i.toFloat(),0f,-20f,i.toFloat(),0f,20f))
        }
        grid=minor.toFloatArray()
        majorGrid=major.toFloatArray()
    }
    private fun compile(type:Int,src:String):Int { val s=GLES20.glCreateShader(type);GLES20.glShaderSource(s,src);GLES20.glCompileShader(s);return s }
    override fun onSurfaceChanged(gl:javax.microedition.khronos.opengles.GL10?,w:Int,h:Int){GLES20.glViewport(0,0,max(1,w),max(1,h));Matrix.perspectiveM(projection,0,45f,max(1,w).toFloat()/max(1,h),.1f,300f)}
    override fun onDrawFrame(gl:javax.microedition.khronos.opengles.GL10?) {
        // Blender-like neutral viewport background; panel chrome is drawn by Compose.
        GLES20.glClearColor(if(lightTheme).82f else .157f,if(lightTheme).82f else .157f,if(lightTheme).82f else .157f,1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        Matrix.setLookAtM(view,0,targetX+(distance*cos(Math.toRadians(yaw.toDouble()))*cos(Math.toRadians(pitch.toDouble()))).toFloat(),targetY+(distance*sin(Math.toRadians(pitch.toDouble()))).toFloat(),targetZ+(distance*sin(Math.toRadians(yaw.toDouble()))*cos(Math.toRadians(pitch.toDouble()))).toFloat(),targetX,targetY,targetZ,0f,1f,0f)
        Matrix.multiplyMM(vp,0,projection,0,view,0); GLES20.glUseProgram(program); GLES20.glEnableVertexAttribArray(pos)
        Matrix.setIdentityM(model,0); GLES20.glUniformMatrix4fv(mvpLoc,1,false,vp,0)
        if(showGrid){
            drawLines(grid,if(lightTheme).48f else .235f,if(lightTheme).48f else .235f,if(lightTheme).48f else .235f,1f)
            drawLines(majorGrid,if(lightTheme).58f else .29f,if(lightTheme).58f else .29f,if(lightTheme).58f else .29f,1f)
            // Blender world axes: X red, Y green, Z blue.
            drawLines(floatArrayOf(-20f,0f,0f,20f,0f,0f),.78f,.22f,.22f,1f)
            drawLines(floatArrayOf(0f,0f,-20f,0f,0f,20f),.30f,.58f,.22f,1f)
            drawLines(floatArrayOf(0f,-20f,0f,0f,20f,0f),.20f,.42f,.95f,1f)
        }
        for(o in objects) if(o.visible) { drawObject(o,o.id==activeId); if(o.id==activeId) editableMesh?.let { drawEditableMesh(o,it) } }
        draw3DCursor()
        objects.firstOrNull{it.id==activeId && it.visible}?.let { if(activeTool in listOf("Move","Rotate","Scale")) drawGizmo(it) }
        GLES20.glDisableVertexAttribArray(pos)
    }
    private fun draw3DCursor() {
        // Compact red/white 3D cursor at the world origin.
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        Matrix.setIdentityM(model,0)
        GLES20.glUniformMatrix4fv(mvpLoc,1,false,vp,0)
        val radius=.19f
        for(i in 0 until 32) {
            val a=i/32f*2f*PI
            val b=(i+1)/32f*2f*PI
            val segment=floatArrayOf(
                (cos(a)*radius).toFloat(),.012f,(sin(a)*radius).toFloat(),
                (cos(b)*radius).toFloat(),.012f,(sin(b)*radius).toFloat()
            )
            if(i%2==0) drawLines(segment,1f,.20f,.16f,1f)
            else drawLines(segment,.94f,.94f,.94f,1f)
        }
        drawLines(floatArrayOf(-.30f,.012f,0f,-.08f,.012f,0f,.08f,.012f,0f,.30f,.012f,0f),.94f,.94f,.94f,1f)
        drawLines(floatArrayOf(0f,.012f,-.30f,0f,.012f,-.08f,0f,.012f,.08f,0f,.012f,.30f),.94f,.94f,.94f,1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    }
    private fun buffer(a:FloatArray)=ByteBuffer.allocateDirect(a.size*4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply{put(a);position(0)}
    private fun drawLines(a:FloatArray,r:Float,g:Float,b:Float,alpha:Float){GLES20.glUniform4f(color,r,g,b,alpha);GLES20.glVertexAttribPointer(pos,3,GLES20.GL_FLOAT,false,0,buffer(a));GLES20.glDrawArrays(GLES20.GL_LINES,0,a.size/3)}
    private fun drawEditableMesh(o:SceneObject, mesh:EditableMesh) {
        Matrix.setIdentityM(model,0)
        Matrix.translateM(model,0,o.location.x,o.location.y,o.location.z)
        Matrix.rotateM(model,0,o.rotation.x,1f,0f,0f)
        Matrix.rotateM(model,0,o.rotation.y,0f,1f,0f)
        Matrix.rotateM(model,0,o.rotation.z,0f,0f,1f)
        Matrix.scaleM(model,0,o.scale.x,o.scale.y,o.scale.z)
        Matrix.multiplyMM(mvp,0,vp,0,model,0)
        GLES20.glUniformMatrix4fv(mvpLoc,1,false,mvp,0)
        val normalLines=ArrayList<Float>()
        val selectedLines=ArrayList<Float>()
        mesh.edges.forEach { edge ->
            val a=mesh.vertices.getOrNull(edge.a)?.position ?: return@forEach
            val b=mesh.vertices.getOrNull(edge.b)?.position ?: return@forEach
            val target=when(meshElementMode){
                MeshElementMode.EDGE -> if(edge in mesh.selectedEdges) selectedLines else normalLines
                MeshElementMode.FACE -> if(mesh.selectedFaces.any { index -> mesh.faces.getOrNull(index)?.vertices?.let { face -> edge.a in face && edge.b in face } == true }) selectedLines else normalLines
                else -> normalLines
            }
            target.addAll(listOf(a.x,a.y,a.z,b.x,b.y,b.z))
        }
        GLES20.glLineWidth(2f)
        if(normalLines.isNotEmpty()) drawLines(normalLines.toFloatArray(),.12f,.14f,.16f,1f)
        if(selectedLines.isNotEmpty()) drawLines(selectedLines.toFloatArray(),1f,.38f,.04f,1f)
        GLES20.glLineWidth(1f)
        if(meshElementMode==MeshElementMode.VERTEX){
            val points=ArrayList<Float>();val selected=ArrayList<Float>()
            mesh.vertices.forEachIndexed { index, vertex ->
                val target=if(index in mesh.selectedVertices) selected else points
                target.addAll(listOf(vertex.position.x,vertex.position.y,vertex.position.z))
            }
            if(points.isNotEmpty()){
                GLES20.glUniform4f(color,.88f,.9f,.94f,1f)
                GLES20.glVertexAttribPointer(pos,3,GLES20.GL_FLOAT,false,0,buffer(points.toFloatArray()))
                GLES20.glDrawArrays(GLES20.GL_POINTS,0,points.size/3)
            }
            if(selected.isNotEmpty()){
                GLES20.glUniform4f(color,1f,.35f,.03f,1f)
                GLES20.glVertexAttribPointer(pos,3,GLES20.GL_FLOAT,false,0,buffer(selected.toFloatArray()))
                GLES20.glDrawArrays(GLES20.GL_POINTS,0,selected.size/3)
            }
            
        }
    }
    private fun drawObject(o:SceneObject,selected:Boolean){
        Matrix.setIdentityM(model,0); Matrix.translateM(model,0,o.location.x,o.location.y,o.location.z)
        Matrix.rotateM(model,0,o.rotation.x,1f,0f,0f);Matrix.rotateM(model,0,o.rotation.y,0f,1f,0f);Matrix.rotateM(model,0,o.rotation.z,0f,0f,1f)
        Matrix.scaleM(model,0,o.scale.x,o.scale.y,o.scale.z);Matrix.multiplyMM(mvp,0,vp,0,model,0);GLES20.glUniformMatrix4fv(mvpLoc,1,false,mvp,0)
        val mesh=mesh(o.type, o.editableMesh ?: if(o.id==activeId) editableMesh else null)
        GLES20.glUniform4f(color,.72f,.74f,.78f,1f)
        GLES20.glVertexAttribPointer(pos,3,GLES20.GL_FLOAT,false,0,buffer(mesh.vertices))
        val ib=ByteBuffer.allocateDirect(mesh.indices.size*2).order(ByteOrder.nativeOrder()).asShortBuffer().apply{put(mesh.indices);position(0)}
        GLES20.glDrawElements(GLES20.GL_TRIANGLES,mesh.indices.size,GLES20.GL_UNSIGNED_SHORT,ib)
        if(selected){
            val edge=floatArrayOf(-1f,-1f,-1f,1f,-1f,-1f,1f,-1f,-1f,1f,1f,-1f,1f,1f,-1f,-1f,1f,-1f,-1f,1f,-1f,-1f,-1f,-1f,-1f,-1f,1f,1f,-1f,1f,1f,-1f,1f,1f,1f,1f,1f,1f,1f,-1f,1f,1f,-1f,-1f,1f,-1f,-1f,1f,-1f,-1f,-1f,-1f,-1f,-1f,1f,1f,-1f,-1f,1f,-1f,1f,1f,1f,-1f,1f,1f,1f,1f,1f,-1f,1f,-1f,1f,1f,-1f,-1f,1f,-1f,-1f,1f)
            GLES20.glLineWidth(2f);drawLines(edge,1f,.32f,.035f,1f);GLES20.glLineWidth(1f)
        }
    }
    private fun mesh(type:PrimitiveType, edited:EditableMesh? = null):MeshData {
        if (edited != null && edited.vertices.isNotEmpty() && edited.faces.isNotEmpty()) {
            val vertices = edited.vertices.flatMap { listOf(it.position.x,it.position.y,it.position.z) }.toFloatArray()
            val indices = ArrayList<Short>()
            edited.faces.forEach { face ->
                val ids = face.vertices.filter { it in edited.vertices.indices && it <= 65535 }
                for(i in 1 until ids.size-1) {
                    indices.add(ids[0].toShort()); indices.add(ids[i].toShort()); indices.add(ids[i+1].toShort())
                }
            }
            if(indices.isNotEmpty()) return MeshData(vertices,indices.toShortArray())
        }
        if(type==PrimitiveType.CUBE) {
            val v=floatArrayOf(-1f,-1f,-1f,1f,-1f,-1f,1f,1f,-1f,-1f,1f,-1f,-1f,-1f,1f,1f,-1f,1f,1f,1f,1f,-1f,1f,1f)
            val i=shortArrayOf(0,2,1,0,3,2,4,5,6,4,6,7,0,1,5,0,5,4,2,3,7,2,7,6,0,4,7,0,7,3,1,2,6,1,6,5)
            return MeshData(v,i)
        }
        val v=ArrayList<Float>();val ix=ArrayList<Short>()
        if(type==PrimitiveType.PLANE){v.addAll(listOf(-1f,0f,-1f,1f,0f,-1f,1f,0f,1f,-1f,0f,1f));ix.addAll(listOf(0,1,2,0,2,3).map{it.toShort()})}
        else if(type==PrimitiveType.UV_SPHERE){
            val rings=12;val seg=20
            for(y in 0..rings){val phi=PI*y/rings;for(x in 0..seg){val th=2*PI*x/seg;v.add((sin(phi)*cos(th)).toFloat());v.add(cos(phi).toFloat());v.add((sin(phi)*sin(th)).toFloat())}}
            for(y in 0 until rings)for(x in 0 until seg){val a=y*(seg+1)+x;val b=a+seg+1;ix.addAll(listOf(a,b,a+1,a+1,b,b+1).map{it.toShort()})}
        } else {
            val seg=24
            for(y in 0..1)for(x in 0..seg){val th=2*PI*x/seg;v.add(cos(th).toFloat());v.add(if(y==0)-1f else 1f);v.add(sin(th).toFloat())}
            for(x in 0 until seg){val a=x;val b=x+seg+1;ix.addAll(listOf(a,a+1,b,a+1,b+1,b).map{it.toShort()})}
            val bottom=v.size/3;v.addAll(listOf(0f,-1f,0f));val top=v.size/3;v.addAll(listOf(0f,1f,0f))
            for(x in 0 until seg){ix.addAll(listOf(bottom,x+1,x).map{it.toShort()});ix.addAll(listOf(top,seg+1+x,seg+2+x).map{it.toShort()})}
        }
        return MeshData(v.toFloatArray(),ix.toShortArray())
    }
    fun setScene(s:List<SceneObject>,id:String?){objects=s;activeId=id}
    fun setTool(tool:String){activeTool=tool}
    fun setEditableMesh(mesh:EditableMesh?,mode:MeshElementMode){editableMesh=mesh?.deepCopy();meshElementMode=mode}
    private fun drawGizmo(o:SceneObject) {
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        Matrix.setIdentityM(model,0); Matrix.translateM(model,0,o.location.x,o.location.y,o.location.z)
        Matrix.multiplyMM(mvp,0,vp,0,model,0); GLES20.glUniformMatrix4fv(mvpLoc,1,false,mvp,0)
        GLES20.glLineWidth(3f)
        val length=1.65f
        if(activeTool=="Move" || activeTool=="Scale") {
            drawLines(floatArrayOf(0f,0f,0f,length,0f,0f),1f,.18f,.16f,1f)
            drawLines(floatArrayOf(0f,0f,0f,0f,length,0f),.28f,.9f,.28f,1f)
            drawLines(floatArrayOf(0f,0f,0f,0f,0f,length),.2f,.48f,1f,1f)
            if(activeTool=="Move") {
                drawLines(floatArrayOf(length,0f,0f,length-.18f,.1f,0f,length,0f,0f,length-.18f,-.1f,0f),1f,.18f,.16f,1f)
                drawLines(floatArrayOf(0f,length,0f,.1f,length-.18f,0f,0f,length,0f,-.1f,length-.18f,0f),.28f,.9f,.28f,1f)
                drawLines(floatArrayOf(0f,0f,length,.1f,0f,length-.18f,0f,0f,length,-.1f,0f,length-.18f),.2f,.48f,1f,1f)
            } else {
                fun boxAt(x:Float,y:Float,z:Float,r:Float):FloatArray {
                    val a=floatArrayOf(x-r,y-r,z-r,x+r,y-r,z-r,x+r,y+r,z-r,x-r,y+r,z-r,x-r,y-r,z+r,x+r,y-r,z+r,x+r,y+r,z+r,x-r,y+r,z+r)
                    val edges=intArrayOf(0,1,1,2,2,3,3,0,4,5,5,6,6,7,7,4,0,4,1,5,2,6,3,7)
                    val out=FloatArray(edges.size*3);for(i in edges.indices){out[i*3]=a[edges[i]*3];out[i*3+1]=a[edges[i]*3+1];out[i*3+2]=a[edges[i]*3+2]};return out
                }
                drawLines(boxAt(length,0f,0f,.11f),1f,.18f,.16f,1f)
                drawLines(boxAt(0f,length,0f,.11f),.28f,.9f,.28f,1f)
                drawLines(boxAt(0f,0f,length,.11f),.2f,.48f,1f,1f)
            }
        } else {
            val ring=ArrayList<Float>()
            for(i in 0..64){val a=(i/64f*2f*PI).toFloat();ring.add(cos(a)*.82f);ring.add(sin(a)*.82f);ring.add(0f)}
            drawLines(ring.toFloatArray(),1f,.22f,.18f,1f)
            val ringY=ArrayList<Float>(); for(i in 0..64){val a=(i/64f*2f*PI).toFloat();ringY.add(cos(a)*.82f);ringY.add(0f);ringY.add(sin(a)*.82f)}
            drawLines(ringY.toFloatArray(),.25f,.9f,.28f,1f)
            val ringZ=ArrayList<Float>(); for(i in 0..64){val a=(i/64f*2f*PI).toFloat();ringZ.add(0f);ringZ.add(cos(a)*.82f);ringZ.add(sin(a)*.82f)}
            drawLines(ringZ.toFloatArray(),.2f,.48f,1f,1f)
        }
        GLES20.glLineWidth(1f); GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    }
    fun resetView(){yaw=35f;pitch=24f;distance=7f;targetX=0f;targetY=0f;targetZ=0f}
    fun orientToAxis(axis:String){when(axis){"X"->{yaw=0f;pitch=0f};"Y"->{yaw=90f;pitch=0f};"Z"->{yaw=0f;pitch=89f}}}
    fun frameSelected(){val o=objects.firstOrNull{it.id==activeId}?:return;targetX=o.location.x;targetY=o.location.y;targetZ=o.location.z;distance=4f+max(o.scale.x,max(o.scale.y,o.scale.z))*3f}
    fun orbitBy(dx:Float,dy:Float){yaw=(yaw+dx)%360f;pitch=(pitch+dy).coerceIn(-85f,85f)}
    fun panBy(dx:Float,dy:Float,height:Float){val scale=distance/max(1f,height)*1.7f;val yr=Math.toRadians(yaw.toDouble());targetX+=((-cos(yr)*dx+sin(yr)*dy)*scale).toFloat();targetZ+=((-sin(yr)*dx-cos(yr)*dy)*scale).toFloat();targetY+=(dy*scale*.55f)}
    fun toggleGrid(){showGrid=!showGrid}
    fun zoomByFactor(factor: Float) {
        if (!factor.isFinite() || factor <= 0f) return
        distance = (distance / factor.coerceIn(0.5f, 2f)).coerceIn(2f, 120f)
    }
    fun zoomBy(v:Float){distance=(distance+v).coerceIn(2f,120f)}
}
