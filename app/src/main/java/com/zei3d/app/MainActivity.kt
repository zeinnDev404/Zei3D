package com.zei3d.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalContext
import java.io.BufferedReader
import java.io.File

private val BlenderOrange=Color(0xFFFF8617)
private val DarkBg=Color(0xFF333333)
private val DarkPanel=Color(0xFF292929)
private val DarkPanelAlt=Color(0xFF3A3A3A)
private val LightBg=Color(0xFFD6D6D6)
private val LightPanel=Color(0xFFFFFFFF)
private val LightPanelAlt=Color(0xFFE5E5E5)
private fun Modifier.zeiPanel():Modifier=this.drawBehind{
    drawRect(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF454545),Color(0xFF303030),Color(0xFF252525),Color(0xFF353535)),Offset.Zero,Offset(size.width,size.height)))
    var x=-size.height;while(x<size.width){drawLine(Color.White.copy(alpha=.035f),Offset(x,0f),Offset(x+size.height,size.height),1f);x+=12f}
}.border(1.dp,Color(0xFF414141))


private data class HomeProject(val name:String,val file:File)
private fun projectFolder(context:android.content.Context)=File(context.filesDir,"projects").apply{mkdirs()}
private fun listHomeProjects(context:android.content.Context):List<HomeProject> =
    projectFolder(context).listFiles()?.filter{it.isFile&&it.extension=="zei3d"}?.sortedByDescending{it.lastModified()}?.map{HomeProject(it.nameWithoutExtension,it)}?: emptyList()

class MainActivity:ComponentActivity(){
    @Suppress("DEPRECATION")
    private fun hideSystemBars(){
        if(android.os.Build.VERSION.SDK_INT>=28){
            window.attributes=window.attributes.apply {
                layoutInDisplayCutoutMode=android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER
            }
        }
        window.decorView.systemUiVisibility=(android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
            or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
    }
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);hideSystemBars();setContent{Zei3DApp()}}
    override fun onWindowFocusChanged(hasFocus:Boolean){super.onWindowFocusChanged(hasFocus);if(hasFocus)hideSystemBars()}
}

@Composable private fun Zei3DApp(){
    var dark by remember{mutableStateOf(true)};var workspace by remember{mutableStateOf(false)};var homeRefresh by remember{mutableIntStateOf(0)};var projectToLoad by remember{mutableStateOf<String?>(null)}
    MaterialTheme(colorScheme=if(dark)darkColorScheme(primary=BlenderOrange,background=DarkBg,surface=DarkPanel)else lightColorScheme(primary=BlenderOrange,background=LightBg,surface=LightPanel)){
        Surface(Modifier.fillMaxSize(),color=if(dark)DarkBg else LightBg){
            if(workspace)EditorScreen(dark,projectToLoad,{workspace=false;projectToLoad=null;homeRefresh++}) else HomeScreen(dark,homeRefresh,{dark=!dark},{workspace=true;projectToLoad=null},{payload->projectToLoad=payload;workspace=true})
        }
    }
}

@Composable private fun HomeScreen(dark:Boolean,refresh:Int,toggle:()->Unit,openNew:()->Unit,openSaved:(String)->Unit){
    val context=LocalContext.current
    val projects=remember(refresh){listHomeProjects(context)}
    var openError by remember { mutableStateOf<String?>(null) }
    val fg=if(dark)Color.White else Color(0xFF20313A);val muted=fg.copy(alpha=.6f)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){Image(painterResource(R.mipmap.ic_launcher),contentDescription="Zei3D icon",modifier=Modifier.size(54.dp));Spacer(Modifier.width(10.dp));Column(Modifier.weight(1f)){Text("Zei3D",color=BlenderOrange,fontSize=30.sp,fontWeight=FontWeight.Bold);Text("3D MODELING WORKSPACE · 0.2.9",color=muted,fontSize=10.sp)};ZeiIcon(if(dark)"sun" else "moon",tint=fg,size=20.dp,modifier=Modifier.clickable{toggle()}.padding(8.dp))}
        Spacer(Modifier.height(12.dp));Text("Create something.",color=fg,fontSize=26.sp,fontWeight=FontWeight.SemiBold);Text("A touch-first 3D modeling workspace.",color=muted,fontSize=12.sp)
        Surface(color=if(dark)DarkPanel else LightPanel,shape=RoundedCornerShape(8.dp),modifier=Modifier.fillMaxWidth().clickable{openNew()}){Row(Modifier.padding(18.dp),verticalAlignment=Alignment.CenterVertically){ZeiIcon("plus",tint=BlenderOrange,size=25.dp);Spacer(Modifier.width(14.dp));Column{Text("New Project",color=fg,fontSize=16.sp,fontWeight=FontWeight.SemiBold);Text("Start a new scene",color=muted,fontSize=12.sp)}}}
        openError?.let { message -> Surface(color=Color(0xFF512D28),shape=RoundedCornerShape(6.dp),modifier=Modifier.fillMaxWidth()){Text(message,color=Color(0xFFFFC1B5),fontSize=11.sp,modifier=Modifier.padding(10.dp))} }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment=Alignment.CenterVertically){Text("Your Projects",color=fg,fontSize=19.sp,fontWeight=FontWeight.SemiBold);Spacer(Modifier.weight(1f));Text("${projects.size} projects",color=muted,fontSize=10.sp)}
        if(projects.isEmpty()){Surface(color=if(dark)DarkPanel else LightPanel,shape=RoundedCornerShape(8.dp),modifier=Modifier.fillMaxWidth()){Column(Modifier.padding(18.dp)){Text("No saved projects yet",color=fg,fontSize=13.sp,fontWeight=FontWeight.Medium);Text("Use File → Save and Close Project in the editor. Your projects will appear here.",color=muted,fontSize=11.sp)}}}
        else projects.forEach{project->Surface(color=if(dark)DarkPanel else LightPanel,shape=RoundedCornerShape(8.dp),modifier=Modifier.fillMaxWidth().clickable{
    runCatching {
        val data=project.file.readText()
        require(data.isNotBlank()) { "Project file is empty" }
        ZeiScene().load(data)
        openError=null
        openSaved(data)
    }.onFailure { openError="Could not open ${project.name}: ${it.message}" }
}){Row(Modifier.padding(15.dp),verticalAlignment=Alignment.CenterVertically){ZeiIcon("cube",tint=BlenderOrange,size=22.dp);Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text(project.name,color=fg,fontSize=14.sp,fontWeight=FontWeight.Medium);Text("Zei3D Project · ${project.file.length()/1024} KB",color=muted,fontSize=10.sp)};Text("Open  ›",color=BlenderOrange,fontSize=11.sp)}}}
    }
}

@Composable private fun EditorScreen(dark:Boolean,initialProject:String?,onBack:()->Unit){
    val context=LocalContext.current
    val scene= remember(initialProject) { ZeiScene().also { loaded -> if(initialProject!=null) runCatching { loaded.load(initialProject) } } }
    var revision by remember { mutableIntStateOf(0) }
    var selectedId by remember { mutableStateOf(scene.activeId) }
    var activeTool by remember { mutableStateOf("Select") }
    var editMode by remember { mutableStateOf(false) }
    var workspace by remember { mutableStateOf("Layout") }
    var propertyTab by remember { mutableStateOf("Object") }
    var viewport by remember { mutableStateOf<ZeiViewport?>(null) }
    var panMode by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Ready") }
    var showAdd by remember { mutableStateOf(false) }
    var showFile by remember { mutableStateOf(false) }
    var showEdit by remember { mutableStateOf(false) }
    var showObject by remember { mutableStateOf(false) }
    var savedPayload by remember { mutableStateOf("") }
    var exportPayload by remember { mutableStateOf("") }
    var exportFileName by remember { mutableStateOf("Scene.obj") }
    var projectName by remember(initialProject) { mutableStateOf("Untitled") }
    var showSaveCloseDialog by remember { mutableStateOf(false) }
    var showDiscardCloseDialog by remember { mutableStateOf(false) }
    var showKnifeDialog by remember { mutableStateOf(false) }
    val objects=remember(revision){scene.snapshot()}
    val active=objects.firstOrNull{it.id==selectedId}
    val fg=if(dark)Color(0xFFEAF3F4) else Color(0xFF20313A)
    val muted=if(dark)Color(0xFFA4B6BC) else Color(0xFF71838A)
    val panel=if(dark)DarkPanel else LightPanel
    val alt=if(dark)DarkPanelAlt else LightPanelAlt
    fun sync(message:String="Ready"){selectedId=scene.activeId;revision++;status=message}
    fun add(type:PrimitiveType){val name=when(type){PrimitiveType.CUBE->"Cube";PrimitiveType.PLANE->"Plane";PrimitiveType.UV_SPHERE->"Sphere";PrimitiveType.CYLINDER->"Cylinder"};scene.add(type,name);sync("$name added")}
    fun transform(group:Int,axis:Int,value:Float){scene.updateActive{o->when(group){0->when(axis){0->o.location.x=value;1->o.location.y=value;else->o.location.z=value};1->when(axis){0->o.rotation.x=value;1->o.rotation.y=value;else->o.rotation.z=value};else->when(axis){0->o.scale.x=value.coerceAtLeast(.01f);1->o.scale.y=value.coerceAtLeast(.01f);else->o.scale.z=value.coerceAtLeast(.01f)}}};sync("Transform updated")}
    val saveLauncher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri:Uri?->if(uri!=null)runCatching{
        val output=context.contentResolver.openOutputStream(uri) ?: error("Cannot open destination")
        output.bufferedWriter().use{it.write(savedPayload)}
        status="Project exported"
    }.onFailure{status="Export failed: ${it.message}"} else status="Export cancelled"}
    val openLauncher=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri:Uri?->if(uri!=null)runCatching{val data=context.contentResolver.openInputStream(uri)!!.bufferedReader().use{it.readText()};scene.load(data);sync("Project opened")} .onFailure{status="Open failed: ${it.message}"}}
    val exportLauncher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri:Uri?->if(uri!=null)runCatching{context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use{it.write(exportPayload)};status="Exported $exportFileName"}.onFailure{status="Export failed: ${it.message}"}}
    fun exportAs(name:String,payload:String){exportFileName=name;exportPayload=payload;exportLauncher.launch(name)}
    LaunchedEffect(revision,selectedId,viewport){viewport?.setScene(objects,selectedId)}
    LaunchedEffect(activeTool,viewport){viewport?.setTool(activeTool)}
    Column(Modifier.fillMaxSize().background(if(dark) DarkBg else LightBg).padding(2.dp)){
        Row(Modifier.fillMaxWidth().height(34.dp).zeiPanel().padding(horizontal=6.dp),verticalAlignment=Alignment.CenterVertically){
            Text("Zei3D",color=BlenderOrange,fontWeight=FontWeight.Bold,fontSize=11.sp)
            Box {
                Text("File ▾", color=fg, fontSize=10.sp, modifier=Modifier.clickable { showFile=true }.padding(8.dp))
                DropdownMenu(expanded=showFile, onDismissRequest={showFile=false}, modifier=Modifier.background(Brush.verticalGradient(listOf(Color(0xFF414141),Color(0xFF292929),Color(0xFF242424))),RoundedCornerShape(6.dp)).border(1.dp,Color(0xFF555555),RoundedCornerShape(6.dp))) {
                    DropdownMenuItem(text={Text("New",color=fg)}, onClick={
                        scene.clear()
                        scene.add(PrimitiveType.CUBE,"Cube",false)
                        sync("New scene")
                        showFile=false
                    })
                    DropdownMenuItem(text={Text("Import Project…",color=fg)}, onClick={
                        showFile=false
                        openLauncher.launch(arrayOf("application/json"))
                    })
                    DropdownMenuItem(text={Text("Export Project…",color=fg)}, onClick={
                        savedPayload=scene.serialize()
                        showFile=false
                        saveLauncher.launch("Untitled.zei3d")
                    })
                    DropdownMenuItem(text={Text("Save and Close Project",color=fg)}, onClick={
                        showSaveCloseDialog=true
                        showFile=false
                    })
                    DropdownMenuItem(text={Text("Close Without Saving",color=Color(0xFFFF8A65))}, onClick={
                        showDiscardCloseDialog=true
                        showFile=false
                    })
                    Divider()
                    DropdownMenuItem(text={Text("Export Wavefront OBJ…",color=fg)},onClick={showFile=false;exportAs("Scene.obj",exportObj(scene.snapshot()))})
                    DropdownMenuItem(text={Text("Export STL…",color=fg)},onClick={showFile=false;exportAs("Scene.stl",exportStl(scene.snapshot()))})
                    DropdownMenuItem(text={Text("Export PLY…",color=fg)},onClick={showFile=false;exportAs("Scene.ply",exportPly(scene.snapshot()))})
                    DropdownMenuItem(text={Text("Export to Roblox Model (.rbxmx)…",color=fg)},onClick={showFile=false;exportAs("Zei3D_Model.rbxmx",exportRobloxModel(scene.snapshot()))})

                }
            }
            Box {
                Text("Edit ▾", color=fg, fontSize=10.sp, modifier=Modifier.clickable { showEdit=true }.padding(8.dp))
                DropdownMenu(expanded=showEdit, onDismissRequest={showEdit=false}, modifier=Modifier.background(Brush.verticalGradient(listOf(Color(0xFF414141),Color(0xFF292929),Color(0xFF242424))),RoundedCornerShape(6.dp)).border(1.dp,Color(0xFF555555),RoundedCornerShape(6.dp))) {
                    DropdownMenuItem(text={Text("Undo",color=fg)}, onClick={
                        if (scene.undo()) sync("Undo") else status="Nothing to undo"
                        showEdit=false
                    })
                    DropdownMenuItem(text={Text("Redo",color=fg)}, onClick={
                        if (scene.redo()) sync("Redo") else status="Nothing to redo"
                        showEdit=false
                    })
                }
            }
            Text("Render",color=muted,fontSize=10.sp,modifier=Modifier.padding(6.dp));Text("Window",color=muted,fontSize=10.sp,modifier=Modifier.padding(6.dp));Text("Help",color=muted,fontSize=10.sp,modifier=Modifier.padding(6.dp));Spacer(Modifier.weight(1f))
            listOf("Layout","Modeling","Sculpting","UV Editing").forEach{w->Text(w,color=if(workspace==w)fg else muted,fontSize=8.sp,modifier=Modifier.clickable{workspace=w}.background(if(workspace==w)alt else Color.Transparent).padding(horizontal=6.dp,vertical=7.dp))}
        }
        Row(Modifier.weight(1f).fillMaxWidth().padding(top=2.dp)){
            Column(Modifier.weight(1f).fillMaxHeight()){
                Row(Modifier.fillMaxWidth().height(34.dp).zeiPanel().padding(horizontal=5.dp),verticalAlignment=Alignment.CenterVertically){
                    Box{Text(if(editMode)"Edit Mode ▾" else "Object Mode ▾",color=fg,fontSize=9.sp,modifier=Modifier.clickable{editMode=!editMode;status=if(editMode)"Edit mode enabled (mesh editing tools limited)" else "Object mode"}.padding(6.dp))}
                    Box{Text("View",color=fg,fontSize=10.sp,modifier=Modifier.clickable{viewport?.resetView()}.padding(6.dp))}
                    Box{Text("Select   Add",color=fg,fontSize=10.sp,modifier=Modifier.clickable{showAdd=true}.padding(6.dp));DropdownMenu(showAdd,{showAdd=false},modifier=Modifier.background(Brush.verticalGradient(listOf(Color(0xFF414141),Color(0xFF292929),Color(0xFF242424))),RoundedCornerShape(6.dp)).border(1.dp,Color(0xFF555555),RoundedCornerShape(6.dp))){listOf("Cube","UV Sphere","Cylinder","Plane").forEach{label->DropdownMenuItem(text={Text(label,color=fg)},onClick={add(when(label){"Cube"->PrimitiveType.CUBE;"UV Sphere"->PrimitiveType.UV_SPHERE;"Cylinder"->PrimitiveType.CYLINDER;else->PrimitiveType.PLANE});showAdd=false})}}}
                    Box{Text("Object ▾",color=fg,fontSize=9.sp,modifier=Modifier.clickable{showObject=true}.padding(6.dp));DropdownMenu(showObject,{showObject=false},modifier=Modifier.background(Brush.verticalGradient(listOf(Color(0xFF414141),Color(0xFF292929),Color(0xFF242424))),RoundedCornerShape(6.dp)).border(1.dp,Color(0xFF555555),RoundedCornerShape(6.dp))){DropdownMenuItem(text={Text("Duplicate",color=fg)},onClick={scene.duplicateActive()?.let{sync("Duplicated")}?:run{status="No active object"}});DropdownMenuItem(text={Text("Delete",color=fg)},onClick={if(scene.deleteActive())sync("Object deleted")else status="No active object"})}}
                    Spacer(Modifier.weight(1f));ZeiIcon("plus",tint=BlenderOrange,size=17.dp,modifier=Modifier.clickable{add(PrimitiveType.CUBE)}.padding(5.dp));ZeiIcon("blueprint",tint=fg,size=17.dp,modifier=Modifier.clickable{viewport?.frameSelected()}.padding(5.dp))
                }
                Row(Modifier.weight(1f).fillMaxWidth()){
                    Spacer(Modifier.width(9.dp))
                    Column(Modifier.width(50.dp).fillMaxHeight().zeiPanel().verticalScroll(rememberScrollState()).padding(3.dp),horizontalAlignment=Alignment.CenterHorizontally){
                        listOf("Select","Cursor","Move","Rotate","Scale","Knife").forEach{tool->Box(Modifier.fillMaxWidth().clickable{if(tool=="Knife"){showKnifeDialog=true}else{activeTool=tool;status="$tool tool selected"}}.background(if(activeTool==tool)BlenderOrange.copy(alpha=.16f) else Color.Transparent).padding(vertical=8.dp),contentAlignment=Alignment.Center){ZeiIcon(when(tool){"Select"->"cursor";"Cursor"->"blueprint";"Move"->"move";"Rotate"->"rotate";"Scale"->"scale";else->"knife"},tint=if(activeTool==tool||tool=="Knife"&&showKnifeDialog)BlenderOrange else fg,size=21.dp)}}
                    }
                    Box(Modifier.weight(1f).fillMaxHeight()){
                        AndroidView(
                            factory = { ctx ->
                                ZeiViewport(ctx).also { view ->
                                    viewport = view
                                    view.setScene(objects, selectedId)
                                    view.setTool(activeTool)
                                    view.setInteractionCallbacks(
                                        { id ->
                                            scene.select(id)
                                            sync(if (id == null) "Selection cleared" else "Object selected")
                                        },
                                        { id, axis, amount, _ ->
                                            scene.updateObjectTransient(id) { o ->
                                                when (activeTool) {
                                                    "Move" -> when (axis) { "X" -> o.location.x += amount; "Y" -> o.location.y += amount; "Z" -> o.location.z += amount }
                                                    "Rotate" -> when (axis) { "X" -> o.rotation.x += amount * 90f; "Y" -> o.rotation.y += amount * 90f; "Z" -> o.rotation.z += amount * 90f }
                                                    "Scale" -> { val factor = kotlin.math.exp(amount).coerceIn(.05f, 20f); when (axis) { "X" -> o.scale.x = (o.scale.x * factor).coerceIn(.001f,100f); "Y" -> o.scale.y = (o.scale.y * factor).coerceIn(.001f,100f); "Z" -> o.scale.z = (o.scale.z * factor).coerceIn(.001f,100f) } }
                                                }
                                            }
                                            sync("Transform $activeTool · $axis")
                                        },
                                        { scene.beginTransform() },
                                        { scene.endTransform() }
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                            update = { it.setScene(objects, selectedId); it.setTool(activeTool) }
                        )
                        Text("User Perspective\n(1) Collection | ${active?.name ?: "No Selection"}",color=Color.White.copy(alpha=.88f),fontSize=10.sp,lineHeight=14.sp,modifier=Modifier.align(Alignment.TopStart).padding(10.dp))
                        Column(Modifier.align(Alignment.CenterEnd).padding(end=7.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)){
                            Box(Modifier.size(34.dp).background(Color(0xFF292929).copy(alpha=.88f),CircleShape).border(1.dp,Color(0xFF555555),CircleShape),contentAlignment=Alignment.Center){
                                Text("Z",color=Color(0xFF4388E8),fontSize=11.sp,fontWeight=FontWeight.Bold,modifier=Modifier.align(Alignment.TopCenter).clickable{viewport?.orientToAxis("Z")}.padding(top=2.dp))
                                Text("X",color=Color(0xFFE05A57),fontSize=11.sp,fontWeight=FontWeight.Bold,modifier=Modifier.align(Alignment.CenterStart).clickable{viewport?.orientToAxis("X")}.padding(start=2.dp))
                                Text("Y",color=Color(0xFF8BC34A),fontSize=11.sp,fontWeight=FontWeight.Bold,modifier=Modifier.align(Alignment.CenterEnd).clickable{viewport?.orientToAxis("Y")}.padding(end=2.dp))
                                Box(Modifier.size(9.dp).background(Color(0xFFE05A57),CircleShape).border(1.dp,Color.White,CircleShape))
                            }
                            listOf("zoom-in","zoom-out","pan","camera","grid").forEach{action->
                                Box(Modifier.size(31.dp).background(Color(0xFF292929).copy(alpha=.9f),RoundedCornerShape(5.dp)).border(1.dp,Color(0xFF505050),RoundedCornerShape(5.dp)).clickable{
                                    when(action){"zoom-in"->viewport?.zoomStep(1);"zoom-out"->viewport?.zoomStep(-1);"pan"->{panMode=!panMode;viewport?.setPanMode(panMode)};"camera"->viewport?.frameSelected();"grid"->viewport?.toggleGrid()}
                                },contentAlignment=Alignment.Center){
                                    if(action=="zoom-out") Text("−",color=Color(0xFFD0D0D0),fontSize=18.sp) else ZeiIcon(when(action){"zoom-in"->"plus";"pan"->"move";"camera"->"camera";else->"grid"},tint=if(action=="pan"&&panMode)BlenderOrange else Color(0xFFD0D0D0),size=16.dp)
                                }
                            }
                            Box(Modifier.size(31.dp).background(Color(0xFF292929).copy(alpha=.9f),RoundedCornerShape(5.dp)).border(1.dp,Color(0xFF505050),RoundedCornerShape(5.dp)).clickable{viewport?.resetView()},contentAlignment=Alignment.Center){Text("1",color=fg,fontSize=10.sp)}
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().height(42.dp).zeiPanel().padding(horizontal=7.dp),verticalAlignment=Alignment.CenterVertically){
                    ZeiIcon("undo",tint=fg,size=13.dp,modifier=Modifier.clickable{if(scene.undo())sync("Undo")}.padding(3.dp));ZeiIcon("redo",tint=fg,size=13.dp,modifier=Modifier.clickable{if(scene.redo())sync("Redo")}.padding(3.dp));Spacer(Modifier.width(8.dp));Text("Playback",color=fg,fontSize=8.sp);Spacer(Modifier.width(8.dp));Text("Keying",color=muted,fontSize=8.sp);Spacer(Modifier.width(8.dp));ZeiIcon("undo",tint=fg,size=13.dp,modifier=Modifier.padding(3.dp));ZeiIcon("redo",tint=fg,size=13.dp,modifier=Modifier.padding(3.dp));Spacer(Modifier.width(8.dp));Text("◀  ◀◀  ▶  ▶▶  ▶",color=fg,fontSize=9.sp);Spacer(Modifier.width(10.dp));Text("1",color=fg,fontSize=9.sp);Spacer(Modifier.width(8.dp));Text("Start 1    End 250",color=muted,fontSize=8.sp);Spacer(Modifier.weight(1f));Text(status,color=BlenderOrange,fontSize=8.sp)
                }
            }
            Column(Modifier.fillMaxWidth(.19f).fillMaxHeight().padding(start=2.dp)){
                Column(Modifier.weight(.38f).fillMaxWidth().zeiPanel()){
                    Row(Modifier.fillMaxWidth().height(28.dp).padding(horizontal=7.dp),verticalAlignment=Alignment.CenterVertically){Text("Outliner",color=fg,fontSize=10.sp,fontWeight=FontWeight.SemiBold);Spacer(Modifier.weight(1f));ZeiIcon("plus",tint=BlenderOrange,size=13.dp,modifier=Modifier.clickable{add(PrimitiveType.CUBE)}.padding(3.dp))}
                    Divider(color=muted.copy(alpha=.25f))
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical=3.dp)){
                        Row(Modifier.padding(5.dp),verticalAlignment=Alignment.CenterVertically){ZeiIcon("outliner_collection",tint=BlenderOrange,size=13.dp);Spacer(Modifier.width(5.dp));Text("Scene Collection",color=fg,fontSize=9.sp)}
                        Row(Modifier.padding(start=7.dp,bottom=3.dp),verticalAlignment=Alignment.CenterVertically){ZeiIcon("outliner_collection",tint=muted,size=12.dp);Spacer(Modifier.width(5.dp));Text("Collection",color=fg,fontSize=9.sp)}
                        objects.forEach{o->Row(Modifier.fillMaxWidth().background(if(o.id==selectedId)Color(0xFF365B91)else Color.Transparent).clickable{scene.select(o.id);sync("Selected ${o.name}")}.padding(horizontal=7.dp,vertical=5.dp),verticalAlignment=Alignment.CenterVertically){
                            ZeiIcon("outliner_ob_mesh",tint=if(o.id==selectedId)Color.White else muted,size=13.dp);Text(o.name,color=if(o.id==selectedId)Color.White else fg,fontSize=9.sp,modifier=Modifier.weight(1f));ZeiIcon(if(o.visible)"layers" else "blueprint",tint=muted,size=13.dp,modifier=Modifier.clickable{scene.setVisibility(o.id,!o.visible);sync("Visibility changed")})
                        }}
                    }
                }
                Spacer(Modifier.height(2.dp))
                Column(Modifier.weight(.62f).fillMaxWidth().zeiPanel()){
                    Row(Modifier.fillMaxWidth().height(28.dp).padding(horizontal=7.dp),verticalAlignment=Alignment.CenterVertically){Text("Properties",color=fg,fontSize=10.sp,fontWeight=FontWeight.SemiBold)}
                    Divider(color=muted.copy(alpha=.25f))
                    Row(Modifier.weight(1f)){
                        Column(Modifier.width(29.dp).fillMaxHeight().zeiPanel(),horizontalAlignment=Alignment.CenterHorizontally){listOf("Tool","Render","Output","World","Object","Modifier","Data").forEach{tab->Box(Modifier.fillMaxWidth().clickable{propertyTab=tab}.padding(vertical=7.dp),contentAlignment=Alignment.Center){ZeiIcon(when(tab){"Tool"->"tool_settings";"Render"->"render_result";"Output"->"output";"World"->"world";"Object"->"object_data";"Modifier"->"modifier";else->"mesh_data"},tint=if(propertyTab==tab)BlenderOrange else muted,size=16.dp)}}}
                        Column(Modifier.weight(1f).fillMaxHeight().background(Brush.horizontalGradient(listOf(Color(0xFF303030),Color(0xFF292929),Color(0xFF242424)))).verticalScroll(rememberScrollState()).padding(start=11.dp,end=7.dp,top=7.dp,bottom=7.dp)){
                            Text(active?.name?:"No object selected",color=fg,fontSize=10.sp,fontWeight=FontWeight.SemiBold)
                            if(active!=null&&propertyTab=="Object"){
                                listOf("Location","Rotation","Scale").forEachIndexed{g,label->
                                    Text(label,color=fg,fontSize=9.sp,fontWeight=FontWeight.Medium,modifier=Modifier.padding(top=8.dp,bottom=3.dp))
                                    val vals=when(g){0->listOf(active.location.x,active.location.y,active.location.z);1->listOf(active.rotation.x,active.rotation.y,active.rotation.z);else->listOf(active.scale.x,active.scale.y,active.scale.z)}
                                    listOf("X","Y","Z").forEachIndexed{a,axis->
                                        Row(Modifier.fillMaxWidth().padding(vertical=2.dp).background(Color(0xFF353535),RoundedCornerShape(3.dp)).padding(horizontal=3.dp,vertical=1.dp),verticalAlignment=Alignment.CenterVertically){Text(axis,color=when(axis){"X"->Color(0xFFFF6666);"Y"->Color(0xFF8BCF68);else->Color(0xFF6BA9FF)},fontSize=9.sp,fontWeight=FontWeight.Bold,modifier=Modifier.width(17.dp));Text("%.2f".format(vals[a]),color=Color.White,fontSize=8.sp,modifier=Modifier.weight(1f).background(Color(0xFF484848),RoundedCornerShape(2.dp)).padding(6.dp));Text("−",color=Color(0xFFE4E4E4),modifier=Modifier.clickable{transform(g,a,vals[a]-(if(g==2).1f else 1f))}.padding(horizontal=6.dp));Text("+",color=Color(0xFFFF9A32),fontWeight=FontWeight.Bold,modifier=Modifier.clickable{transform(g,a,vals[a]+(if(g==2).1f else 1f))}.padding(horizontal=6.dp))}
                                    }
                                }
                            }else Text(if(propertyTab=="Modifier")"Modifier stack · not implemented yet" else "$propertyTab settings are not implemented yet",color=muted,fontSize=8.sp)
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().height(18.dp).zeiPanel().padding(horizontal=6.dp),verticalAlignment=Alignment.CenterVertically){Text("Zei3D · $status",color=muted,fontSize=8.sp);Spacer(Modifier.weight(1f));Text("0.2.9",color=muted,fontSize=8.sp)}
    }
    if(showKnifeDialog){
        AlertDialog(
            onDismissRequest={showKnifeDialog=false},
            title={Text("Knife · Split Primitive")},
            text={Text("Choose an axis. The selected primitive will be split into two halves. Plane objects are not supported yet.")},
            confirmButton={Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){ listOf("X","Y","Z").forEach{axis->TextButton(onClick={if(scene.knifeSplitActive(axis))sync("Knife split · $axis")else status="Knife split unavailable for this object";showKnifeDialog=false}){Text(axis,color=BlenderOrange)}} }},
            dismissButton={TextButton(onClick={showKnifeDialog=false}){Text("Cancel")}}
        )
    }
    if(showDiscardCloseDialog){
        AlertDialog(
            onDismissRequest={showDiscardCloseDialog=false},
            title={Text("Close Without Saving?")},
            text={Text("Unsaved changes in this project will be discarded. This cannot be undone.")},
            confirmButton={TextButton(onClick={showDiscardCloseDialog=false;onBack()}){Text("Close Without Saving",color=Color(0xFFFF7043))}},
            dismissButton={TextButton(onClick={showDiscardCloseDialog=false}){Text("Cancel")}}
        )
    }
    if(showSaveCloseDialog){
        AlertDialog(
            onDismissRequest={showSaveCloseDialog=false},
            title={Text("Save and Close Project")},
            text={Column { Text("Project name",fontSize=12.sp); TextField(value=projectName,onValueChange={projectName=it},singleLine=true,placeholder={Text("Untitled")}) }},
            confirmButton={TextButton(onClick={
                runCatching {
                    val name=projectName.trim().ifBlank{"Untitled"}.replace(Regex("[^A-Za-z0-9 _-]"),"_")
                    val folder=projectFolder(context)
                    val file=File(folder, "$name.zei3d")
                    val temp=File(folder, ".$name.zei3d.tmp")
                    val payload=scene.serialize()
                    require(payload.isNotBlank()) { "Scene data is empty" }
                    ZeiScene().load(payload)
                    temp.writeText(payload)
                    require(temp.length()>0L) { "Temporary save is empty" }
                    if(file.exists() && !file.delete()) error("Could not replace old project")
                    if(!temp.renameTo(file)) {
                        file.writeText(temp.readText())
                        require(file.length()>0L) { "Final project file is empty" }
                        temp.delete()
                    }
                    ZeiScene().load(file.readText())
                    status="Saved $name"
                    showSaveCloseDialog=false
                    onBack()
                }.onFailure { status="Save failed: ${it.message}" }
            }){Text("Save & Close",color=BlenderOrange)}},
            dismissButton={TextButton(onClick={showSaveCloseDialog=false}){Text("Cancel")}}
        )
    }

}
