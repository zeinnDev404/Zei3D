package com.zei3d.app

import android.app.Activity
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.input.pointer.pointerInput
import java.io.BufferedReader
import java.io.File

private val BlenderOrange=Color(0xFF4777B5)
private val DarkBg=Color(0xFF282828)
private val DarkPanel=Color(0xFF303030)
private val DarkPanelAlt=Color(0xFF3B3B3B)
private val LightBg=Color(0xFFD6D6D6)
private val LightPanel=Color(0xFFFFFFFF)
private val LightPanelAlt=Color(0xFFE5E5E5)
private fun Modifier.zeiPanel(dark:Boolean=true):Modifier=this
    .background(if(dark) Color(0xFF303030) else Color(0xFFE2E2E2))
    .border(1.dp,if(dark) Color(0xFF1C1C1C) else Color(0xFFB8B8B8))


private data class HomeProject(val name:String,val file:File)
private fun projectFolder(context:android.content.Context)=File(context.filesDir,"projects").apply{mkdirs()}
private fun listHomeProjects(context:android.content.Context):List<HomeProject> =
    projectFolder(context).listFiles()?.filter{it.isFile&&it.extension=="zei3d"}?.sortedByDescending{it.lastModified()}?.map{HomeProject(it.nameWithoutExtension,it)}?: emptyList()

class MainActivity:ComponentActivity(){
    private var pendingBlendUri by mutableStateOf<Uri?>(null)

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
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        pendingBlendUri=if(intent?.action==android.content.Intent.ACTION_VIEW) intent?.data else null
        hideSystemBars()
        setContent{Zei3DApp(pendingBlendUri){pendingBlendUri=null}}
    }
    override fun onNewIntent(intent:android.content.Intent){
        super.onNewIntent(intent)
        setIntent(intent)
        if(intent.action==android.content.Intent.ACTION_VIEW) pendingBlendUri=intent.data
    }
    override fun onWindowFocusChanged(hasFocus:Boolean){super.onWindowFocusChanged(hasFocus);if(hasFocus)hideSystemBars()}
}

@Composable private fun Zei3DApp(externalBlendUri:Uri?=null,onExternalBlendHandled:()->Unit={}){
    val context=LocalContext.current
    LaunchedEffect(externalBlendUri){
        val uri=externalBlendUri ?: return@LaunchedEffect
        try {
            BlenderRuntime.launch(context, uri)
        } catch(error:Exception) {
            android.widget.Toast.makeText(context,error.message ?: "Unable to open Blender project",android.widget.Toast.LENGTH_LONG).show()
        } finally {
            onExternalBlendHandled()
        }
    }
    var dark by remember{mutableStateOf(true)}
    var accentName by remember{mutableStateOf("Blue")}
    val accent=when(accentName){"Orange"->Color(0xFFF28C28);"Violet"->Color(0xFF9875D5);"Moss Green"->Color(0xFF788B45);"Cyan"->Color(0xFF35AFC0);else->Color(0xFF2878E5)}
    var workspace by remember{mutableStateOf(false)};var homeRefresh by remember{mutableIntStateOf(0)};var projectToLoad by remember{mutableStateOf<String?>(null)}
    val accountPrefs=context.getSharedPreferences("zei3d_account_ui",android.content.Context.MODE_PRIVATE)
    var loginPrompt by remember { mutableStateOf(!accountPrefs.getBoolean("login_prompt_seen",false)) }
    var showAccount by remember { mutableStateOf(false) }
    MaterialTheme(colorScheme=if(dark)darkColorScheme(primary=accent,secondary=accent,background=DarkBg,surface=DarkPanel)else lightColorScheme(primary=accent,secondary=accent,background=LightBg,surface=LightPanel)){
        Surface(Modifier.fillMaxSize(),color=if(dark)DarkBg else LightBg){
            if(workspace)EditorScreen(dark,accent,accentName,{accentName=it},projectToLoad,{dark=!dark},{workspace=false;projectToLoad=null;homeRefresh++})
            else if(showAccount) ZeiAccountScreen(dark,accent){showAccount=false;accountPrefs.edit().putBoolean("login_prompt_seen",true).apply()}
            else if(loginPrompt) LoginWelcomeScreen(dark,accent,
                onContinue={loginPrompt=false;showAccount=true},
                onLater={loginPrompt=false;accountPrefs.edit().putBoolean("login_prompt_seen",true).apply()}
            )
            else HomeScreen(dark,accent,homeRefresh,{dark=!dark},{showAccount=true},{
                if (BlenderRuntime.isAvailable()) {
                    runCatching { BlenderRuntime.launch(context) }
                        .onFailure { android.widget.Toast.makeText(context, it.message ?: "Unable to start Blender", android.widget.Toast.LENGTH_LONG).show() }
                } else {
                    android.widget.Toast.makeText(
                        context,
                        "Blender runtime is unavailable or requires Android 12+. The placeholder editor will not be opened.",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                }
            },{payload->
                projectToLoad=payload
                workspace=true
                homeRefresh++
            })
        }
    }
}

@Composable private fun HomeScreen(dark:Boolean,accent:Color,refresh:Int,toggle:()->Unit,onLogin:()->Unit,openNew:()->Unit,openSaved:(String)->Unit){
    val context=LocalContext.current
    val projects=remember(refresh){listHomeProjects(context)}
    val fg=if(dark)Color.White else Color(0xFF20313A)
    val muted=fg.copy(alpha=.6f)
    val panel=if(dark)DarkPanel else LightPanel
    var showRecover by remember { mutableStateOf(false) }
    var showWhatsNew by remember { mutableStateOf(false) }
    var openError by remember { mutableStateOf<String?>(null) }
    val openProjectLauncher=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri:Uri?->
        if(uri!=null) runCatching {
            val header=context.contentResolver.openInputStream(uri)?.use { input ->
                ByteArray(7).also { buffer ->
                    var offset=0
                    while(offset<buffer.size) {
                        val count=input.read(buffer,offset,buffer.size-offset)
                        if(count<0) break
                        offset+=count
                    }
                }
            } ?: error("Cannot read selected file")
            if(String(header, Charsets.US_ASCII)=="BLENDER") {
                check(BuildConfig.BLENDER_RUNTIME_AVAILABLE && android.os.Build.VERSION.SDK_INT>=31) {
                    "The native Blender runtime requires Android 12 or newer in this build."
                }
                BlenderRuntime.launch(context, uri)
            } else {
                val payload=context.contentResolver.openInputStream(uri)?.bufferedReader()?.use{it.readText()} ?: error("Cannot read selected project")
                openSaved(payload)
            }
        }.onFailure { openError=it.message ?: "Unable to open project" }
    }
    val openBlendLauncher=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri:Uri?->
        if(uri!=null){
            if(BlenderRuntime.isAvailable()){
                runCatching { BlenderRuntime.launch(context, uri) }
                    .onFailure { openError=it.message ?: "Unable to open Blender project" }
            } else {
                openError="The Blender runtime is not packaged in this build, or Android 12+ is required."
            }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=24.dp,vertical=18.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.weight(1f).height(58.dp),contentAlignment=Alignment.CenterStart){
                ZeiIcon("cube",tint=accent.copy(alpha=.13f),size=58.dp,modifier=Modifier.align(Alignment.CenterEnd).padding(end=22.dp))
                Column(Modifier.padding(start=2.dp)){
                    Text("Zei3D",color=accent,fontSize=30.sp,fontWeight=FontWeight.Bold)
                    Text("3D MODELING WORKSPACE · ${BuildConfig.VERSION_NAME}",color=muted,fontSize=10.sp)
                }
            }
            TextButton(onClick=onLogin,contentPadding=PaddingValues(horizontal=9.dp,vertical=4.dp)){Text("Login",color=accent,fontSize=11.sp)}
            ZeiIcon(if(dark)"sun" else "moon",tint=fg,size=20.dp,modifier=Modifier.clickable{toggle()}.padding(8.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text("Welcome to Zei3D",color=fg,fontSize=24.sp,fontWeight=FontWeight.SemiBold)
        Text("Create, open, and continue your 3D projects.",color=muted,fontSize=12.sp)
        Surface(color=panel,shape=RoundedCornerShape(7.dp),modifier=Modifier.fillMaxWidth().clickable{openNew()}){
            Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){
                ZeiIcon("plus",tint=accent,size=25.dp);Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)){Text("New Project",color=fg,fontSize=15.sp,fontWeight=FontWeight.SemiBold);Text("Start with a clean scene",color=muted,fontSize=11.sp)}
                Text("›",color=accent,fontSize=22.sp)
            }
        }
        if (BlenderRuntime.isAvailable()) {
            Surface(color=panel,shape=RoundedCornerShape(7.dp),modifier=Modifier.fillMaxWidth().clickable {
                BlenderRuntime.launch(context)
            }) {
                Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically) {
                    ZeiIcon("blender",tint=accent,size=27.dp);Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Open Blender Engine",color=fg,fontSize=15.sp,fontWeight=FontWeight.SemiBold)
                        Text("Blender 5.3.0 Wide Support · native full editor",color=muted,fontSize=11.sp)
                    }
                    Text("›",color=accent,fontSize=22.sp)
                }
            }
        }
        if (BuildConfig.BLENDER_RUNTIME_AVAILABLE && android.os.Build.VERSION.SDK_INT >= 31) {
            Surface(color=panel,shape=RoundedCornerShape(7.dp),modifier=Modifier.fillMaxWidth().clickable {
                openBlendLauncher.launch(arrayOf("application/octet-stream","application/x-blender","*/*"))
            }) {
                Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
                    ZeiIcon("folder-open",tint=accent,size=21.dp);Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Open Blender Project (.blend)",color=fg,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                        Text("Load an existing native Blender scene",color=muted,fontSize=10.sp)
                    }
                    Text("›",color=accent,fontSize=22.sp)
                }
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp),modifier=Modifier.fillMaxWidth()){
            Surface(color=panel,shape=RoundedCornerShape(7.dp),modifier=Modifier.weight(1f).clickable{openProjectLauncher.launch(arrayOf("application/json","application/octet-stream","*/*"))}){
                Row(Modifier.padding(13.dp),verticalAlignment=Alignment.CenterVertically){ZeiIcon("folder-open",tint=accent,size=19.dp);Spacer(Modifier.width(9.dp));Column{Text("Open Project",color=fg,fontSize=12.sp,fontWeight=FontWeight.Medium);Text("Browse files",color=muted,fontSize=9.sp)}}
            }
            Surface(color=panel,shape=RoundedCornerShape(7.dp),modifier=Modifier.weight(1f).clickable{showRecover=true}){
                Row(Modifier.padding(13.dp),verticalAlignment=Alignment.CenterVertically){ZeiIcon("save",tint=accent,size=19.dp);Spacer(Modifier.width(9.dp));Column{Text("Recover Project",color=fg,fontSize=12.sp,fontWeight=FontWeight.Medium);Text("Restore a saved file",color=muted,fontSize=9.sp)}}
            }
        }
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment=Alignment.CenterVertically){Text("Recent Projects",color=fg,fontSize=18.sp,fontWeight=FontWeight.SemiBold);Spacer(Modifier.weight(1f));Text("${projects.size} projects",color=muted,fontSize=10.sp)}
        if(projects.isEmpty()){
            Surface(color=panel,shape=RoundedCornerShape(7.dp),modifier=Modifier.fillMaxWidth()){
                Column(Modifier.padding(16.dp)){Text("No recent projects",color=fg,fontSize=13.sp,fontWeight=FontWeight.Medium);Text("Projects saved inside Zei3D will appear here.",color=muted,fontSize=11.sp)}
            }
        }else projects.forEach{project->
            Surface(color=panel,shape=RoundedCornerShape(7.dp),modifier=Modifier.fillMaxWidth().clickable{runCatching{openSaved(project.file.readText())}.onFailure{openError=it.message ?: "Unable to open project"}}){
                Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically){
                    ZeiIcon("cube",tint=accent,size=21.dp);Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)){Text(project.name,color=fg,fontSize=13.sp,fontWeight=FontWeight.Medium);Text("Zei3D Project · ${project.file.length()/1024} KB",color=muted,fontSize=10.sp);Text("Updated ${java.text.SimpleDateFormat("dd MMM yyyy, HH:mm",java.util.Locale.getDefault()).format(java.util.Date(project.file.lastModified()))}",color=muted.copy(alpha=.8f),fontSize=9.sp)}
                    Text("Open  ›",color=accent,fontSize=11.sp)
                }
            }
        }
        Surface(color=panel,shape=RoundedCornerShape(7.dp),modifier=Modifier.fillMaxWidth().clickable{showWhatsNew=true}){
            Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically){ZeiIcon("lightbulb",tint=accent,size=19.dp);Spacer(Modifier.width(11.dp));Column(Modifier.weight(1f)){Text("What's New",color=fg,fontSize=12.sp,fontWeight=FontWeight.Medium);Text("See what's included in Zei3D ${BuildConfig.VERSION_NAME}",color=muted,fontSize=10.sp)};Text("›",color=accent,fontSize=20.sp)}
        }
    }
    if(showRecover){
        AlertDialog(onDismissRequest={showRecover=false},title={Text("Recover Project")},text={
            if(projects.isEmpty()) Text("There are no saved Zei3D projects to recover.")
            else Column(Modifier.heightIn(max=280.dp).verticalScroll(rememberScrollState())){
                Text("Choose a saved project to reopen.",color=muted,fontSize=11.sp)
                projects.forEach{p->TextButton(onClick={runCatching{openSaved(p.file.readText());showRecover=false}.onFailure{openError=it.message ?: "Recovery failed"}}){
                    Row(verticalAlignment=Alignment.CenterVertically){ZeiIcon("folder-open",tint=accent,size=16.dp);Spacer(Modifier.width(8.dp));Text(p.name,color=fg)}
                }}
            }
        },confirmButton={TextButton(onClick={showRecover=false}){Text("Close",color=accent)}})
    }
    if(showWhatsNew){
        AlertDialog(onDismissRequest={showWhatsNew=false},title={Text("What's New · ${BuildConfig.VERSION_NAME}")},text={
            Column(verticalArrangement=Arrangement.spacedBy(7.dp)){
                Text("Zei3D modeling workspace",color=fg,fontWeight=FontWeight.SemiBold)
                Text("• Blender-inspired mobile editor layout",color=muted,fontSize=12.sp)
                Text("• Object and Edit Mode tools",color=muted,fontSize=12.sp)
                Text("• Inset, Extrude, Subdivide, and Merge mesh actions",color=muted,fontSize=12.sp)
                Text("• Local project save, open, and recovery",color=muted,fontSize=12.sp)
                Text("• OBJ, STL, PLY, and Roblox model export",color=muted,fontSize=12.sp)
            }
        },confirmButton={TextButton(onClick={showWhatsNew=false}){Text("OK",color=accent)}})
    }
    if(openError!=null){
        AlertDialog(onDismissRequest={openError=null},title={Text("Couldn't Open Project")},text={Text(openError ?: "Unknown error")},confirmButton={TextButton(onClick={openError=null}){Text("OK",color=accent)}})
    }
}

@Composable private fun DragSplitter(vertical:Boolean,onDelta:(Float)->Unit){
    Box(
        Modifier
            .then(if(vertical) Modifier.width(8.dp).fillMaxHeight() else Modifier.fillMaxWidth().height(8.dp))
            .background(Color(0xFF202020))
            .pointerInput(vertical){
                detectDragGestures { change, amount ->
                    change.consume()
                    onDelta(if(vertical) amount.x else amount.y)
                }
            },
        contentAlignment=Alignment.Center
    ){
        Box((if(vertical) Modifier.width(2.dp).fillMaxHeight(.72f) else Modifier.height(2.dp).fillMaxWidth(.72f)).background(Color(0xFF777777),RoundedCornerShape(2.dp)))
    }
}

@Composable private fun EditorScreen(dark:Boolean,accent:Color,accentName:String,onAccentChange:(String)->Unit,initialProject:String?,toggleTheme:()->Unit,onBack:()->Unit){
    val BlenderOrange=accent
    val context=LocalContext.current
    val scene= remember(initialProject) { ZeiScene().also { loaded -> if(initialProject!=null) runCatching { loaded.load(initialProject) } } }
    var revision by remember { mutableIntStateOf(0) }
    var selectedId by remember { mutableStateOf(scene.activeId) }
    var activeTool by remember { mutableStateOf("Select Box") }
    var editMode by remember { mutableStateOf(false) }
    var workspace by remember { mutableStateOf("Layout") }
    var propertyTab by remember { mutableStateOf("Object") }
    var showOutliner by remember { mutableStateOf(true) }
    var showProperties by remember { mutableStateOf(true) }
    val configuration=LocalConfiguration.current
    val screenWidthDp=configuration.screenWidthDp.toFloat()
    val screenHeightDp=configuration.screenHeightDp.toFloat()
    var rightPanelWidthDp by remember { mutableFloatStateOf((screenWidthDp*.34f).coerceIn(145f,260f)) }
    var outlinerShare by remember { mutableFloatStateOf(.30f) }
    var timelineHeightDp by remember { mutableFloatStateOf(38f) }
    var viewport by remember { mutableStateOf<ZeiViewport?>(null) }
    var panMode by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Ready") }
    var showAdd by remember { mutableStateOf(false) }
    var showMoreWorkspaces by remember { mutableStateOf(false) }
    var showFile by remember { mutableStateOf(false) }
    var showEdit by remember { mutableStateOf(false) }
    var showObject by remember { mutableStateOf(false) }
    var savedPayload by remember { mutableStateOf("") }
    var exportPayload by remember { mutableStateOf("") }
    var exportFileName by remember { mutableStateOf("Scene.obj") }
    var projectName by remember(initialProject) { mutableStateOf("Untitled") }
    var showSaveCloseDialog by remember { mutableStateOf(false) }
    var showDiscardCloseDialog by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showRecoverDialog by remember { mutableStateOf(false) }
    var showOpenRecentDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showLanguageMenu by remember { mutableStateOf(false) }
    var showThemeMenu by remember { mutableStateOf(false) }
    var showExportFormats by remember { mutableStateOf(false) }
    var language by remember { mutableStateOf("English") }
    var meshMode by remember { mutableStateOf(MeshElementMode.VERTEX) }
    var meshRevision by remember { mutableIntStateOf(0) }
    var editableMesh by remember(selectedId) { mutableStateOf(scene.meshFor(selectedId) ?: EditableMesh.cube()) }
    val objects=remember(revision){scene.snapshot()}
    val active=objects.firstOrNull{it.id==selectedId}
    val fg=if(dark)Color(0xFFD6D6D6) else Color(0xFF252525)
    val muted=if(dark)Color(0xFFA0A0A0) else Color(0xFF666666)
    val panel=if(dark)DarkPanel else LightPanel
    val alt=if(dark)DarkPanelAlt else LightPanelAlt
    fun sync(message:String="Ready"){
        selectedId=scene.activeId
        editableMesh=scene.meshFor(selectedId) ?: EditableMesh.cube()
        viewport?.setEditableMesh(editableMesh,meshMode)
        revision++
        status=message
    }
    fun add(type:PrimitiveType){val name=when(type){PrimitiveType.CUBE->"Cube";PrimitiveType.PLANE->"Plane";PrimitiveType.UV_SPHERE->"Sphere";PrimitiveType.CYLINDER->"Cylinder"};scene.add(type,name);sync("$name added")}
    // Mesh operations update a detached topology copy before publishing it to the GL viewport.
    fun applyMeshEdit(message:String, operation:(EditableMesh)->Boolean) {
        val copy=editableMesh.deepCopy()
        if(operation(copy)){
            val id=selectedId
            if(id==null || !scene.setMesh(id,copy)){status="No active object";return}
            editableMesh=copy;meshRevision++;revision++;status=message;viewport?.setEditableMesh(copy,meshMode)
        }
        else status="Mesh operation needs a valid selection"
    }
    fun selectNextMeshElement(additive:Boolean=false) {
        val copy=editableMesh.deepCopy()
        when(meshMode){
            MeshElementMode.VERTEX -> { val index=((copy.selectedVertices.maxOrNull() ?: -1)+1)%copy.vertices.size;copy.selectVertex(index,additive) }
            MeshElementMode.EDGE -> { val all=copy.edges;if(all.isNotEmpty()){val current=all.indexOf(copy.selectedEdges.lastOrNull()).coerceAtLeast(-1);copy.selectEdge(all[(current+1)%all.size],additive)} }
            MeshElementMode.FACE -> { val index=((copy.selectedFaces.maxOrNull() ?: -1)+1)%copy.faces.size;copy.selectFace(index,additive) }
        }
        editableMesh=copy;meshRevision++;viewport?.setEditableMesh(copy,meshMode);status="Selected ${meshMode.name.lowercase()}"
    }
    fun selectAllMeshElements() {
        val copy=editableMesh.deepCopy();copy.clearSelection()
        when(meshMode){MeshElementMode.VERTEX->copy.selectedVertices.addAll(copy.vertices.indices);MeshElementMode.EDGE->copy.selectedEdges.addAll(copy.edges);MeshElementMode.FACE->copy.selectedFaces.addAll(copy.faces.indices)}
        editableMesh=copy;meshRevision++;viewport?.setEditableMesh(copy,meshMode);status="All ${meshMode.name.lowercase()} elements selected"
    }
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
    LaunchedEffect(editMode,meshRevision,meshMode,viewport){viewport?.setEditableMesh(if(editMode) editableMesh else null,meshMode)}
    LaunchedEffect(dark,viewport){viewport?.setLightTheme(!dark)}
    Column(Modifier.fillMaxSize().background(if(dark) DarkBg else LightBg)){
        Row(Modifier.fillMaxWidth().height(40.dp).background(if(dark)Color(0xFF1B1B1B) else Color(0xFFD0D0D0)).border(1.dp,if(dark)Color(0xFF171717) else Color(0xFFB8B8B8)).padding(horizontal=6.dp),verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.padding(horizontal=7.dp).size(24.dp),contentAlignment=Alignment.Center){ Text("Z",color=BlenderOrange,fontSize=21.sp,fontWeight=FontWeight.Black) }
            Box {
                Text("File ▾", color=fg, fontSize=10.sp, modifier=Modifier.clickable { showFile=true }.padding(8.dp))
                DropdownMenu(expanded=showFile, onDismissRequest={showFile=false}, modifier=Modifier.width(238.dp).background(Brush.verticalGradient(listOf(Color(0xFF414141),Color(0xFF292929),Color(0xFF242424))),RoundedCornerShape(6.dp)).border(1.dp,Color(0xFF555555),RoundedCornerShape(6.dp))) {
                    Text("PROJECT",color=muted,fontSize=9.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(start=14.dp,top=8.dp,bottom=3.dp))
                    DropdownMenuItem(text={Row(verticalAlignment=Alignment.CenterVertically){ZeiIcon("plus",tint=fg,size=17.dp);Spacer(Modifier.width(12.dp));Text("New",color=fg)}},onClick={scene.clear();scene.add(PrimitiveType.CUBE,"Cube",false);sync("New project");showFile=false})
                    DropdownMenuItem(text={Row(verticalAlignment=Alignment.CenterVertically){ZeiIcon("folder-open",tint=fg,size=17.dp);Spacer(Modifier.width(12.dp));Text("Open Recent",color=fg)}},onClick={showOpenRecentDialog=true;showFile=false})
                    DropdownMenuItem(text={Row(verticalAlignment=Alignment.CenterVertically){ZeiIcon("save",tint=fg,size=17.dp);Spacer(Modifier.width(12.dp));Text("Recover",color=fg)}},onClick={showRecoverDialog=true;showFile=false})
                    Divider(color=muted.copy(alpha=.25f))
                    Text("SAVE",color=muted,fontSize=9.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(start=14.dp,top=7.dp,bottom=3.dp))
                    DropdownMenuItem(text={Row(verticalAlignment=Alignment.CenterVertically){ZeiIcon("save",tint=fg,size=17.dp);Spacer(Modifier.width(12.dp));Text("Save",color=fg)}},onClick={showSaveDialog=true;showFile=false})
                    DropdownMenuItem(text={Row(verticalAlignment=Alignment.CenterVertically){ZeiIcon("save",tint=fg,size=17.dp);Spacer(Modifier.width(12.dp));Text("Save and close project",color=fg)}},onClick={showSaveCloseDialog=true;showFile=false})
                    DropdownMenuItem(text={Row(verticalAlignment=Alignment.CenterVertically){ZeiIcon("arrow-left",tint=fg,size=17.dp);Spacer(Modifier.width(12.dp));Text("Close without saving",color=fg)}},onClick={showDiscardCloseDialog=true;showFile=false})
                    Divider(color=muted.copy(alpha=.25f))
                    Text("EXPORT",color=muted,fontSize=9.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(start=14.dp,top=7.dp,bottom=3.dp))
                    DropdownMenuItem(text={Row(verticalAlignment=Alignment.CenterVertically){ZeiIcon("save",tint=fg,size=17.dp);Spacer(Modifier.width(12.dp));Text("Export as .obj",color=fg)}},onClick={showFile=false;exportAs("Scene.obj",exportObj(scene.snapshot()))})
                    Box {
                        DropdownMenuItem(text={Row(verticalAlignment=Alignment.CenterVertically){ZeiIcon("layers",tint=fg,size=17.dp);Spacer(Modifier.width(12.dp));Text("Export as  ›",color=fg)}},onClick={showExportFormats=true})
                        DropdownMenu(expanded=showExportFormats,onDismissRequest={showExportFormats=false},modifier=Modifier.background(Color(0xFF303030),RoundedCornerShape(6.dp))){
                            DropdownMenuItem(text={Text("Wavefront OBJ (.obj)",color=fg)},onClick={showExportFormats=false;showFile=false;exportAs("Scene.obj",exportObj(scene.snapshot()))})
                            DropdownMenuItem(text={Text("STL (.stl)",color=fg)},onClick={showExportFormats=false;showFile=false;exportAs("Scene.stl",exportStl(scene.snapshot()))})
                            DropdownMenuItem(text={Text("PLY (.ply)",color=fg)},onClick={showExportFormats=false;showFile=false;exportAs("Scene.ply",exportPly(scene.snapshot()))})
                            DropdownMenuItem(text={Text("glTF 2.0 (.gltf)",color=fg)},onClick={showExportFormats=false;showFile=false;exportAs("Scene.gltf",exportGltf(scene.snapshot()))})
                            DropdownMenuItem(text={Text("Autodesk FBX ASCII (.fbx)",color=fg)},onClick={showExportFormats=false;showFile=false;exportAs("Scene.fbx",exportFbxAscii(scene.snapshot()))})
                            DropdownMenuItem(text={Text("COLLADA (.dae)",color=fg)},onClick={showExportFormats=false;showFile=false;exportAs("Scene.dae",exportDae(scene.snapshot()))})
                            DropdownMenuItem(text={Text("X3D (.x3d)",color=fg)},onClick={showExportFormats=false;showFile=false;exportAs("Scene.x3d",exportX3d(scene.snapshot()))})
                            DropdownMenuItem(text={Text("OFF Mesh (.off)",color=fg)},onClick={showExportFormats=false;showFile=false;exportAs("Scene.off",exportOff(scene.snapshot()))})
                            DropdownMenuItem(text={Text("XYZ Point Cloud (.xyz)",color=fg)},onClick={showExportFormats=false;showFile=false;exportAs("Scene.xyz",exportXyz(scene.snapshot()))})
                        }
                    }
                    DropdownMenuItem(text={Row(verticalAlignment=Alignment.CenterVertically){ZeiIcon("cube",tint=BlenderOrange,size=17.dp);Spacer(Modifier.width(12.dp));Text("Export to Roblox (.rbxmx)",color=fg)}},onClick={showFile=false;exportAs("Zei3D_Model.rbxmx",exportRobloxModel(scene.snapshot()))})
                    Divider(color=muted.copy(alpha=.25f))
                    Text("IMPORT",color=muted,fontSize=9.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(start=14.dp,top=7.dp,bottom=3.dp))
                    DropdownMenuItem(text={Row(verticalAlignment=Alignment.CenterVertically){ZeiIcon("folder-open",tint=fg,size=17.dp);Spacer(Modifier.width(12.dp));Text("Import project",color=fg)}},onClick={showFile=false;openLauncher.launch(arrayOf("application/json","application/octet-stream"))})
                    DropdownMenuItem(text={Row(verticalAlignment=Alignment.CenterVertically){ZeiIcon("cube",tint=fg,size=17.dp);Spacer(Modifier.width(12.dp));Text("Import object",color=fg)}},onClick={showFile=false;status="Object import is not implemented yet"})
                    Divider(color=muted.copy(alpha=.25f))
                    Text("FEATURES",color=muted,fontSize=9.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(start=14.dp,top=7.dp,bottom=3.dp))
                    Box {
                        DropdownMenuItem(text={Row(verticalAlignment=Alignment.CenterVertically){ZeiIcon("settings",tint=fg,size=17.dp);Spacer(Modifier.width(12.dp));Text("Language  ›",color=fg)}},onClick={showLanguageMenu=true})
                        DropdownMenu(expanded=showLanguageMenu,onDismissRequest={showLanguageMenu=false},modifier=Modifier.background(Color(0xFF303030),RoundedCornerShape(6.dp))){
                            listOf("English","Bahasa Indonesia").forEach{lang->DropdownMenuItem(text={Text(lang,color=fg)},onClick={language=lang;showLanguageMenu=false;status="Language preference: $lang (translation not yet complete)"})}
                        }
                    }
                    Box {
                        DropdownMenuItem(text={Row(verticalAlignment=Alignment.CenterVertically){ZeiIcon(if(dark)"sun" else "moon",tint=fg,size=17.dp);Spacer(Modifier.width(12.dp));Text("Theme  ›",color=fg)}},onClick={showThemeMenu=true})
                        DropdownMenu(expanded=showThemeMenu,onDismissRequest={showThemeMenu=false},modifier=Modifier.background(Color(0xFF303030),RoundedCornerShape(6.dp))){
                            Text("APPEARANCE",color=Color(0xFFAAAAAA),fontSize=8.sp,modifier=Modifier.padding(start=14.dp,top=8.dp,bottom=3.dp))
                            DropdownMenuItem(text={Text("Dark",color=fg)},onClick={showThemeMenu=false;if(!dark)toggleTheme()})
                            DropdownMenuItem(text={Text("Light",color=fg)},onClick={showThemeMenu=false;if(dark)toggleTheme()})
                            Divider(color=Color.White.copy(alpha=.12f))
                            Text("ACCENT COLOR",color=Color(0xFFAAAAAA),fontSize=8.sp,modifier=Modifier.padding(start=14.dp,top=7.dp,bottom=3.dp))
                            listOf("Blue","Orange","Violet","Moss Green","Cyan").forEach{choice->
                                val swatch=when(choice){"Orange"->Color(0xFFF28C28);"Violet"->Color(0xFF9875D5);"Moss Green"->Color(0xFF788B45);"Cyan"->Color(0xFF35AFC0);else->Color(0xFF2878E5)}
                                DropdownMenuItem(text={Row(verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(13.dp).background(swatch,CircleShape));Spacer(Modifier.width(10.dp));Text(choice,color=fg);Spacer(Modifier.weight(1f));if(accentName==choice)Text("✓",color=swatch,fontSize=12.sp)}},onClick={onAccentChange(choice);showThemeMenu=false})
                            }
                        }
                    }
                    DropdownMenuItem(text={Row(verticalAlignment=Alignment.CenterVertically){ZeiIcon("settings",tint=fg,size=17.dp);Spacer(Modifier.width(12.dp));Text("Settings",color=fg)}},onClick={showFile=false;showSettingsDialog=true})
                    Divider(color=muted.copy(alpha=.25f))
                    DropdownMenuItem(text={Row(verticalAlignment=Alignment.CenterVertically){ZeiIcon("arrow-left",tint=BlenderOrange,size=17.dp);Spacer(Modifier.width(12.dp));Text("Quit",color=BlenderOrange)}},onClick={showFile=false;(context as? Activity)?.finish()})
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
            Text("Render",color=muted,fontSize=10.sp,modifier=Modifier.padding(horizontal=7.dp))
            Text("Window",color=muted,fontSize=10.sp,modifier=Modifier.padding(horizontal=7.dp))
            Text("Help",color=muted,fontSize=10.sp,modifier=Modifier.padding(horizontal=5.dp))
            Spacer(Modifier.width(10.dp))
            listOf("Layout","Modeling","Sculpting","UV Editing").forEach{w->
                Box(Modifier.padding(horizontal=2.dp).background(if(workspace==w)Color(0xFF454545) else Color.Transparent,RoundedCornerShape(3.dp)).clickable{workspace=w}.padding(horizontal=7.dp,vertical=5.dp)){
                    Text(w,color=if(workspace==w)fg else muted,fontSize=8.sp,fontWeight=if(workspace==w)FontWeight.SemiBold else FontWeight.Normal)
                }
            }
            Box {
                Text("⋮",color=fg,fontSize=18.sp,modifier=Modifier.clickable{showMoreWorkspaces=true}.padding(horizontal=7.dp,vertical=2.dp))
                DropdownMenu(expanded=showMoreWorkspaces,onDismissRequest={showMoreWorkspaces=false},modifier=Modifier.background(Color(0xFF303030),RoundedCornerShape(6.dp))){
                    listOf("Texture Paint","Shading","Animation","Rendering","Compositing","Geometry Nodes","Scripting").forEach{w->
                        DropdownMenuItem(text={Text(w,color=fg,fontSize=12.sp)},onClick={workspace=w;showMoreWorkspaces=false})
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.padding(horizontal=5.dp).background(Color(0xFF303030),RoundedCornerShape(4.dp)).padding(horizontal=7.dp,vertical=5.dp),verticalAlignment=Alignment.CenterVertically){
                ZeiIcon("bl-scene_data",tint=null,size=16.dp);Spacer(Modifier.width(5.dp));Text("Scene",color=fg,fontSize=9.sp);Text("⌄",color=muted,fontSize=9.sp,modifier=Modifier.padding(start=6.dp))
            }
            Row(Modifier.padding(horizontal=4.dp).background(Color(0xFF303030),RoundedCornerShape(4.dp)).padding(horizontal=7.dp,vertical=5.dp),verticalAlignment=Alignment.CenterVertically){
                ZeiIcon("bl-layer_active",tint=null,size=16.dp);Spacer(Modifier.width(5.dp));Text("ViewLayer",color=fg,fontSize=9.sp);Text("⌄",color=muted,fontSize=9.sp,modifier=Modifier.padding(start=6.dp))
            }
        }
        Row(Modifier.weight(1f).fillMaxWidth()){
            Column(Modifier.weight(1f).fillMaxHeight()){
                Row(Modifier.fillMaxWidth().height(32.dp).zeiPanel(dark).horizontalScroll(rememberScrollState()).padding(horizontal=5.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(2.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.clickable{editMode=!editMode;status=if(!editMode)"Edit Mode · Mesh tools ready" else "Object Mode"}.padding(horizontal=6.dp,vertical=5.dp)){ZeiIcon(if(editMode)"blueprint" else "cube",tint=BlenderOrange,size=14.dp);Spacer(Modifier.width(4.dp));Text(if(editMode)"Edit Mode" else "Object Mode",color=fg,fontSize=9.sp);Text(" ▾",color=muted,fontSize=8.sp)}
                    Box{Text("View",color=fg,fontSize=10.sp,modifier=Modifier.clickable{viewport?.resetView()}.padding(6.dp))}
                    Box{
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Text("Select",color=fg,fontSize=10.sp,modifier=Modifier.clickable{activeTool="Select Box";status="Select tool"}.padding(6.dp))
                            Text("Add",color=fg,fontSize=10.sp,modifier=Modifier.clickable{showAdd=true}.padding(6.dp))
                        }
                        DropdownMenu(showAdd,{showAdd=false},modifier=Modifier.background(Brush.verticalGradient(listOf(Color(0xFF414141),Color(0xFF292929),Color(0xFF242424))),RoundedCornerShape(6.dp)).border(1.dp,Color(0xFF555555),RoundedCornerShape(6.dp))){listOf("Cube","UV Sphere","Cylinder","Plane").forEach{label->DropdownMenuItem(text={Text(label,color=fg)},onClick={add(when(label){"Cube"->PrimitiveType.CUBE;"UV Sphere"->PrimitiveType.UV_SPHERE;"Cylinder"->PrimitiveType.CYLINDER;else->PrimitiveType.PLANE});showAdd=false})}}
                    }
                    Box{Text("Object ▾",color=fg,fontSize=9.sp,modifier=Modifier.clickable{showObject=true}.padding(6.dp));DropdownMenu(showObject,{showObject=false},modifier=Modifier.background(Brush.verticalGradient(listOf(Color(0xFF414141),Color(0xFF292929),Color(0xFF242424))),RoundedCornerShape(6.dp))){DropdownMenuItem(text={Text("Duplicate",color=fg)},onClick={scene.duplicateActive()?.let{sync("Duplicated")}?:run{status="No active object"};showObject=false});DropdownMenuItem(text={Text("Delete",color=fg)},onClick={if(scene.deleteActive())sync("Object deleted")else status="No active object";showObject=false})}}
                    Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.background(Color(0xFF252525),RoundedCornerShape(3.dp)).clickable{status="Transform orientation: Global"}.padding(horizontal=7.dp,vertical=5.dp)){
                        ZeiIcon("bl-orientation_global",tint=fg,size=14.dp);Spacer(Modifier.width(5.dp));Text("Global",color=fg,fontSize=9.sp);Text("⌄",color=muted,fontSize=8.sp,modifier=Modifier.padding(start=4.dp))
                    }
                    ZeiIcon("bl-con_pivot",tint=fg,size=16.dp,modifier=Modifier.clickable{status="Pivot point options"}.padding(4.dp))
                    ZeiIcon("bl-snap_on",tint=fg,size=16.dp,modifier=Modifier.clickable{status="Snapping options"}.padding(4.dp))
                    Divider(Modifier.height(20.dp).width(1.dp),color=muted.copy(alpha=.4f))
                    if(editMode){
                        listOf("Vertex","Edge","Face").forEach{label->
                            val mode=when(label){"Vertex"->MeshElementMode.VERTEX;"Edge"->MeshElementMode.EDGE;else->MeshElementMode.FACE}
                            Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.background(if(meshMode==mode)BlenderOrange.copy(alpha=.15f) else Color.Transparent,RoundedCornerShape(3.dp)).clickable{meshMode=mode;editableMesh=editableMesh.deepCopy().also{it.elementMode=mode};viewport?.setEditableMesh(editableMesh,mode)}.padding(horizontal=5.dp,vertical=5.dp)){
                                ZeiIcon(when(label){"Vertex"->"cursor";"Edge"->"move";else->"cube"},tint=if(meshMode==mode)BlenderOrange else fg,size=13.dp);Spacer(Modifier.width(3.dp));Text(label,color=if(meshMode==mode)BlenderOrange else fg,fontSize=8.sp)
                            }
                        }
                        Divider(Modifier.height(18.dp).width(1.dp),color=muted.copy(alpha=.4f))
                        listOf("Next","+Next","All").forEach{label->
                            Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.background(Color(0xFF292929),RoundedCornerShape(3.dp)).border(1.dp,Color(0xFF505050),RoundedCornerShape(3.dp)).clickable{when(label){"Next"->selectNextMeshElement(false);"+Next"->selectNextMeshElement(true);else->selectAllMeshElements()}}.padding(horizontal=5.dp,vertical=4.dp)){
                                ZeiIcon(when(label){"Next"->"cursor";"+Next"->"plus";else->"grid"},tint=fg,size=12.dp);Spacer(Modifier.width(3.dp));Text(label,color=fg,fontSize=8.sp)
                            }
                        }
                        Divider(Modifier.height(18.dp).width(1.dp),color=muted.copy(alpha=.4f))
                        listOf("Inset","Extrude","Subdivide","Merge","Triangulate","Flip").forEach{label->
                            Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.clickable{
                                when(label){
                                    "Inset"->{if(meshMode!=MeshElementMode.FACE)meshMode=MeshElementMode.FACE;if(editableMesh.selectedFaces.isEmpty())editableMesh=editableMesh.deepCopy().also{it.selectFace(0)};applyMeshEdit("Face inset"){it.insetSelectedFaces(.15f)}}
                                    "Extrude"->{if(meshMode!=MeshElementMode.FACE)meshMode=MeshElementMode.FACE;if(editableMesh.selectedFaces.isEmpty())editableMesh=editableMesh.deepCopy().also{it.selectFace(0)};applyMeshEdit("Face extruded"){it.extrudeSelectedFaces(.5f)}}
                                    "Subdivide"->{if(editableMesh.selectedEdges.isEmpty()){val first=editableMesh.edges.firstOrNull();if(first!=null)editableMesh=editableMesh.deepCopy().also{it.selectEdge(first)}};applyMeshEdit("Edges subdivided"){val changed=it.subdivideSelectedEdges();if(changed)meshMode=MeshElementMode.VERTEX;changed}}
                                    "Triangulate"->{
                                        if(meshMode!=MeshElementMode.FACE)meshMode=MeshElementMode.FACE
                                        if(editableMesh.selectedFaces.isEmpty())editableMesh=editableMesh.deepCopy().also{it.selectFace(0)}
                                        applyMeshEdit("Faces triangulated"){it.triangulateSelectedFaces()}
                                    }
                                    "Flip"->{
                                        if(meshMode!=MeshElementMode.FACE)meshMode=MeshElementMode.FACE
                                        if(editableMesh.selectedFaces.isEmpty())editableMesh=editableMesh.deepCopy().also{it.selectFace(0)}
                                        applyMeshEdit("Face normals flipped"){it.flipSelectedFaces()}
                                    }
                                    else->applyMeshEdit("Vertices merged"){it.mergeSelectedVertices()}
                                }
                            }.padding(horizontal=4.dp,vertical=5.dp)){
                                ZeiIcon(when(label){"Inset"->"blueprint";"Extrude"->"extrude";"Subdivide","Triangulate"->"grid";"Flip"->"rotate";else->"blueprint"},tint=if(label=="Inset"||label=="Extrude")BlenderOrange else fg,size=13.dp);Spacer(Modifier.width(3.dp));Text(label,color=if(label=="Inset"||label=="Extrude")BlenderOrange else fg,fontSize=8.sp)
                            }
                        }
                    }else{
                        Divider(Modifier.height(18.dp).width(1.dp),color=muted.copy(alpha=.4f))
                        Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.clickable{scene.duplicateActive()?.let{sync("Duplicated")}?:run{status="No active object"}}.padding(horizontal=5.dp,vertical=5.dp)){ZeiIcon("cube",tint=fg,size=14.dp);Spacer(Modifier.width(3.dp));Text("Duplicate",color=fg,fontSize=8.sp)}
                        Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.clickable{if(scene.deleteActive())sync("Object deleted")else status="No active object"}.padding(horizontal=5.dp,vertical=5.dp)){ZeiIcon("layers",tint=fg,size=14.dp);Spacer(Modifier.width(3.dp));Text("Delete",color=fg,fontSize=8.sp)}
                    }
                    Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.clickable{showAdd=true}.padding(horizontal=6.dp,vertical=5.dp)){ZeiIcon("plus",tint=BlenderOrange,size=15.dp);Spacer(Modifier.width(3.dp));Text("Add",color=BlenderOrange,fontSize=8.sp)}
                    ZeiIcon("blueprint",tint=fg,size=16.dp,modifier=Modifier.clickable{viewport?.frameSelected()}.padding(4.dp))
                }
                Row(Modifier.fillMaxWidth().height(26.dp).background(Color(0xFF303030)).padding(horizontal=9.dp),verticalAlignment=Alignment.CenterVertically){
                    Text("Orientation:",color=muted,fontSize=9.sp)
                    Row(Modifier.padding(start=6.dp).background(Color(0xFF202020),RoundedCornerShape(3.dp)).clickable{status="Orientation: Default"}.padding(horizontal=7.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
                        ZeiIcon("bl-orientation_global",tint=fg,size=13.dp);Spacer(Modifier.width(5.dp));Text("Default",color=fg,fontSize=9.sp);Text("⌄",color=muted,fontSize=9.sp,modifier=Modifier.padding(start=6.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Text("Drag:",color=muted,fontSize=9.sp)
                    Row(Modifier.padding(start=6.dp).background(Color(0xFF202020),RoundedCornerShape(3.dp)).clickable{status="Drag: Select Box"}.padding(horizontal=7.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
                        Text("Select Box",color=fg,fontSize=9.sp);Text("⌄",color=muted,fontSize=9.sp,modifier=Modifier.padding(start=6.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Text("Options  ⌄",color=fg,fontSize=9.sp,modifier=Modifier.background(Color(0xFF202020),RoundedCornerShape(3.dp)).clickable{status="Viewport options"}.padding(horizontal=8.dp,vertical=4.dp))
                }
                Row(Modifier.weight(1f).fillMaxWidth()){
                    Column(
                        Modifier.width(52.dp).fillMaxHeight()
                            .background(Color(0xFF303030))
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal=5.dp, vertical=7.dp),
                        horizontalAlignment=Alignment.CenterHorizontally
                    ){
                        val sidebarTools = listOf(
                            "Select Box","3D Cursor","Move","Rotate","Scale","Transform",
                            "Annotate","Measure","Add Cube","Extrude","Inset","Bevel",
                            "Loop Cut","Knife","Poly Build","Spin","Smooth","Randomize",
                            "Edge Slide","Vertex Slide","Shrink/Fatten","Push/Pull","Shear","To Sphere","Rip Region"
                        )
                        sidebarTools.forEachIndexed { index, tool ->
                            val iconName = when(tool) {
                                "Select Box" -> "bl-select"
                                "3D Cursor" -> "bl-cursor"
                                "Move" -> "bl-move"
                                "Rotate" -> "bl-rotate"
                                "Scale" -> "bl-scale"
                                "Transform" -> "bl-transform"
                                "Annotate" -> "bl-annotate"
                                "Measure" -> "bl-measure"
                                "Add Cube" -> "bl-cube"
                                "Extrude" -> "bl-extrude"
                                "Inset" -> "bl-inset"
                                "Bevel" -> "bl-bevel"
                                "Loop Cut" -> "bl-loopcut"
                                "Knife" -> "bl-knife"
                                "Poly Build" -> "bl-polybuild"
                                "Spin" -> "bl-spin"
                                "Smooth" -> "bl-smooth"
                                "Randomize" -> "bl-randomize"
                                "Edge Slide" -> "bl-edgeslide"
                                "Vertex Slide" -> "bl-vertexslide"
                                "Shrink/Fatten" -> "bl-shrink"
                                "Push/Pull" -> "bl-pushpull"
                                "Shear" -> "bl-shear"
                                "To Sphere" -> "bl-sphere"
                                "Rip Region" -> "bl-rip"
                                else -> "bl-select"
                            }
                            Box(
                                Modifier.fillMaxWidth()
                                    .padding(bottom=if(index==5 || index==7 || index==8) 8.dp else 2.dp)
                                    .height(44.dp)
                                    .background(
                                        if(activeTool==tool) Color(0xFF477DBB) else Color(0xFF242424),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        activeTool = tool
                                        if(index >= 9 && !editMode) {
                                            editMode = true
                                            status = "$tool · Edit Mode enabled"
                                        } else status = "$tool tool selected"
                                    },
                                contentAlignment=Alignment.Center
                            ) {
                                ZeiIcon(iconName,tint=null,size=26.dp)
                            }
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxHeight()){
                        AndroidView(
                            factory = { ctx ->
                                ZeiViewport(ctx).also { view ->
                                    viewport = view
                                    view.setScene(objects, selectedId)
                                    view.setTool(activeTool)
                                    view.setEditableMesh(editableMesh, meshMode)
                                    view.setInteractionCallbacks(
                                        { id ->
                                            scene.select(id)
                                            sync(if (id == null) "Selection cleared" else "Object selected")
                                        },
                                        { id, axis, amount, _ ->
                                            scene.updateObject(id) { o ->
                                                when (activeTool) {
                                                    "Move" -> when (axis) { "X" -> o.location.x += amount; "Y" -> o.location.y += amount; "Z" -> o.location.z += amount }
                                                    "Rotate" -> when (axis) { "X" -> o.rotation.x += amount * 90f; "Y" -> o.rotation.y += amount * 90f; "Z" -> o.rotation.z += amount * 90f }
                                                    "Scale" -> { val factor = (1f + amount).coerceIn(.05f, 4f); when (axis) { "X" -> o.scale.x *= factor; "Y" -> o.scale.y *= factor; "Z" -> o.scale.z *= factor } }
                                                }
                                            }
                                            sync("Transform $activeTool · $axis")
                                        },
                                        { selectedMesh ->
                                            val id = selectedId
                                            if (id != null && scene.setMesh(id, selectedMesh)) {
                                                editableMesh = selectedMesh
                                                meshRevision++
                                                revision++
                                                status = "Mesh element selected"
                                                viewport?.setEditableMesh(selectedMesh, meshMode)
                                            }
                                        }
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                            update = { it.setScene(objects, selectedId); it.setTool(activeTool); it.setEditableMesh(editableMesh, meshMode) }
                        )
                        Text("User Perspective\n(1) Collection | ${active?.name ?: "No Selection"}",color=Color.White.copy(alpha=.88f),fontSize=10.sp,lineHeight=14.sp,modifier=Modifier.align(Alignment.TopStart).padding(10.dp))
                        Column(Modifier.align(Alignment.CenterEnd).padding(end=7.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)){
                            Box(Modifier.size(34.dp).background(Color(0xFF383838).copy(alpha=.96f),CircleShape).border(1.dp,Color(0xFF555555),CircleShape),contentAlignment=Alignment.Center){
                                Text("Z",color=Color(0xFF4388E8),fontSize=11.sp,fontWeight=FontWeight.Bold,modifier=Modifier.align(Alignment.TopCenter).clickable{viewport?.orientToAxis("Z")}.padding(top=2.dp))
                                Text("X",color=Color(0xFFE05A57),fontSize=11.sp,fontWeight=FontWeight.Bold,modifier=Modifier.align(Alignment.CenterStart).clickable{viewport?.orientToAxis("X")}.padding(start=2.dp))
                                Text("Y",color=Color(0xFF8BC34A),fontSize=11.sp,fontWeight=FontWeight.Bold,modifier=Modifier.align(Alignment.CenterEnd).clickable{viewport?.orientToAxis("Y")}.padding(end=2.dp))
                                Box(Modifier.size(9.dp).background(Color(0xFFE05A57),CircleShape).border(1.dp,Color.White,CircleShape))
                            }
                            listOf("zoom-in","zoom-out","pan","camera","grid").forEach{action->
                                Box(Modifier.size(31.dp).background(Color(0xFF383838).copy(alpha=.96f),RoundedCornerShape(5.dp)).border(1.dp,Color(0xFF505050),RoundedCornerShape(5.dp)).clickable{
                                    when(action){"zoom-in"->viewport?.zoomStep(1);"zoom-out"->viewport?.zoomStep(-1);"pan"->{panMode=!panMode;viewport?.setPanMode(panMode)};"camera"->viewport?.frameSelected();"grid"->viewport?.toggleGrid()}
                                },contentAlignment=Alignment.Center){
                                    if(action=="zoom-out") Text("−",color=Color(0xFFD0D0D0),fontSize=18.sp) else ZeiIcon(when(action){"zoom-in"->"plus";"pan"->"move";"camera"->"camera";else->"grid"},tint=if(action=="pan"&&panMode)BlenderOrange else Color(0xFFD0D0D0),size=16.dp)
                                }
                            }
                            Box(Modifier.size(31.dp).background(Color(0xFF292929).copy(alpha=.9f),RoundedCornerShape(5.dp)).border(1.dp,Color(0xFF505050),RoundedCornerShape(5.dp)).clickable{viewport?.resetView()},contentAlignment=Alignment.Center){Text("1",color=fg,fontSize=10.sp)}
                        }
                    }
                }
                DragSplitter(vertical=false){delta->timelineHeightDp=(timelineHeightDp-delta).coerceIn(30f,(screenHeightDp*.45f).coerceAtMost(240f))}
                Row(Modifier.fillMaxWidth().height(timelineHeightDp.dp).background(Color(0xFF303030)).border(1.dp,Color(0xFF1B1B1B)).padding(horizontal=7.dp),verticalAlignment=Alignment.CenterVertically){
                    Text("◉",color=fg,fontSize=15.sp,modifier=Modifier.padding(end=5.dp))
                    Text("View",color=fg,fontSize=9.sp,modifier=Modifier.clickable{status="Timeline View menu"}.padding(horizontal=6.dp,vertical=5.dp))
                    Text("Marker",color=fg,fontSize=9.sp,modifier=Modifier.clickable{status="Timeline Marker menu"}.padding(horizontal=6.dp,vertical=5.dp))
                    Text("Playback ⌄",color=fg,fontSize=9.sp,modifier=Modifier.background(Color(0xFF242424),RoundedCornerShape(3.dp)).padding(horizontal=7.dp,vertical=5.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("◆",color=Color(0xFFE0B33E),fontSize=12.sp,modifier=Modifier.padding(horizontal=4.dp))
                    Text("Ⅰ◀",color=fg,fontSize=11.sp,modifier=Modifier.padding(horizontal=3.dp))
                    Text("◀◀",color=fg,fontSize=11.sp,modifier=Modifier.padding(horizontal=3.dp))
                    Text("◀",color=fg,fontSize=11.sp,modifier=Modifier.padding(horizontal=3.dp))
                    Text("▶",color=fg,fontSize=13.sp,modifier=Modifier.background(Color(0xFF242424),RoundedCornerShape(3.dp)).padding(horizontal=5.dp,vertical=3.dp))
                    Text("▶",color=fg,fontSize=11.sp,modifier=Modifier.padding(horizontal=3.dp))
                    Text("▶▶",color=fg,fontSize=11.sp,modifier=Modifier.padding(horizontal=3.dp))
                    Text("▶Ⅰ",color=fg,fontSize=11.sp,modifier=Modifier.padding(horizontal=3.dp))
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.width(68.dp).height(27.dp).background(Color(0xFF454545),RoundedCornerShape(3.dp)),contentAlignment=Alignment.Center){Text("1",color=fg,fontSize=9.sp)}
                    Spacer(Modifier.width(7.dp))
                    ZeiIcon("bl-keyframe",tint=fg,size=16.dp)
                    Spacer(Modifier.width(7.dp))
                    Text("Start 1",color=muted,fontSize=8.sp)
                    Text("End 250",color=muted,fontSize=8.sp,modifier=Modifier.padding(start=7.dp))
                    Spacer(Modifier.weight(1f))
                    Text(status,color=BlenderOrange,fontSize=8.sp,maxLines=1)
                }
            }
            if(showOutliner||showProperties){
                DragSplitter(vertical=true){delta->rightPanelWidthDp=(rightPanelWidthDp-delta).coerceIn(130f,(screenWidthDp*.60f).coerceAtLeast(150f))}
                Column(Modifier.width(rightPanelWidthDp.dp).fillMaxHeight().padding(start=1.dp)){
                    if(showOutliner){
                    Column(Modifier.weight(if(showProperties) outlinerShare else 1f).fillMaxWidth().zeiPanel()){
                        var outlinerQuery by remember { mutableStateOf("") }
                        Row(Modifier.fillMaxWidth().height(34.dp).padding(horizontal=7.dp),verticalAlignment=Alignment.CenterVertically){
                            ZeiIcon("bl-outliner",tint=fg,size=17.dp)
                            Box(Modifier.weight(1f).padding(horizontal=6.dp).height(26.dp).background(Color(0xFF1F1F1F),RoundedCornerShape(4.dp)).border(1.dp,Color(0xFF454545),RoundedCornerShape(4.dp)).padding(horizontal=7.dp),contentAlignment=Alignment.CenterStart){
                                Row(verticalAlignment=Alignment.CenterVertically){
                                    ZeiIcon("bl-viewzoom",tint=muted,size=13.dp);Spacer(Modifier.width(5.dp))
                                    Box(Modifier.weight(1f)){
                                        if(outlinerQuery.isEmpty()) Text("Search",color=muted,fontSize=9.sp)
                                        BasicTextField(value=outlinerQuery,onValueChange={outlinerQuery=it},singleLine=true,textStyle=androidx.compose.ui.text.TextStyle(color=fg,fontSize=9.sp),modifier=Modifier.fillMaxWidth())
                                    }
                                }
                            }
                            ZeiIcon("bl-outliner_collection",tint=fg,size=17.dp,modifier=Modifier.clickable{status="Outliner display options"}.padding(3.dp))
                        }
                        Divider(color=Color(0xFF171717))
                        Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical=5.dp)){
                            Row(Modifier.fillMaxWidth().padding(horizontal=9.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
                                ZeiIcon("bl-outliner_collection",tint=fg,size=16.dp)
                                Text("Scene Collection",color=fg,fontSize=10.sp,modifier=Modifier.padding(start=7.dp))
                            }
                            Row(Modifier.fillMaxWidth().padding(start=15.dp,end=7.dp,top=3.dp,bottom=4.dp),verticalAlignment=Alignment.CenterVertically){
                                Text("⌄",color=muted,fontSize=14.sp)
                                ZeiIcon("bl-outliner_collection",tint=fg,size=17.dp,modifier=Modifier.padding(start=5.dp))
                                Text("Collection",color=fg,fontSize=10.sp,modifier=Modifier.weight(1f).padding(start=6.dp))
                                ZeiIcon("bl-checkbox_hlt",tint=fg,size=15.dp)
                                ZeiIcon("bl-restrict_view_off",tint=fg,size=16.dp,modifier=Modifier.padding(horizontal=5.dp))
                                ZeiIcon("bl-camera_data",tint=fg,size=16.dp)
                            }
                            objects.filter{it.name.contains(outlinerQuery,true)}.forEach{o->
                                Row(Modifier.fillMaxWidth().background(if(o.id==selectedId)Color(0xFF454545)else Color.Transparent).clickable{scene.select(o.id);sync("Selected ${o.name}")}.padding(start=34.dp,end=7.dp,top=4.dp,bottom=4.dp),verticalAlignment=Alignment.CenterVertically){
                                    Text("›",color=muted,fontSize=15.sp)
                                    val objectIcon=when(o.type.name){"CAMERA"->"bl-outliner_ob_camera";"LIGHT"->"bl-outliner_ob_light";else->"bl-outliner_ob_mesh"}
                                    ZeiIcon(objectIcon,tint=Color.Unspecified,size=19.dp,modifier=Modifier.padding(horizontal=5.dp))
                                    Text(o.name,color=fg,fontSize=10.sp,modifier=Modifier.weight(1f))
                                    ZeiIcon("bl-outliner_data_mesh",tint=Color(0xFF26B99A),size=16.dp,modifier=Modifier.padding(end=7.dp))
                                    ZeiIcon(if(o.visible)"bl-restrict_view_off" else "bl-restrict_view_on",tint=fg,size=16.dp,modifier=Modifier.clickable{scene.setVisibility(o.id,!o.visible);sync("Visibility changed")}.padding(end=7.dp))
                                    ZeiIcon("bl-camera_data",tint=fg,size=16.dp)
                                }
                            }
                        }
                    }
                    }
                    if(showOutliner&&showProperties) DragSplitter(vertical=false){delta->outlinerShare=(outlinerShare+delta/(screenHeightDp*.65f).coerceAtLeast(1f)).coerceIn(.18f,.78f)}
                    if(showProperties){
                    Column(Modifier.weight(if(showOutliner) (1f-outlinerShare) else 1f).fillMaxWidth().zeiPanel()){
                        var propertiesQuery by remember { mutableStateOf("") }
                        Row(Modifier.fillMaxWidth().height(34.dp).padding(horizontal=7.dp),verticalAlignment=Alignment.CenterVertically){
                            ZeiIcon("bl-properties",tint=fg,size=17.dp)
                            Box(Modifier.weight(1f).padding(horizontal=6.dp).height(26.dp).background(Color(0xFF1F1F1F),RoundedCornerShape(4.dp)).border(1.dp,Color(0xFF454545),RoundedCornerShape(4.dp)).padding(horizontal=7.dp),contentAlignment=Alignment.CenterStart){
                                Row(verticalAlignment=Alignment.CenterVertically){
                                    ZeiIcon("bl-viewzoom",tint=muted,size=13.dp);Spacer(Modifier.width(5.dp))
                                    Box(Modifier.weight(1f)){
                                        if(propertiesQuery.isEmpty()) Text("Search",color=muted,fontSize=9.sp)
                                        BasicTextField(value=propertiesQuery,onValueChange={propertiesQuery=it},singleLine=true,textStyle=androidx.compose.ui.text.TextStyle(color=fg,fontSize=9.sp),modifier=Modifier.fillMaxWidth())
                                    }
                                }
                            }
                            Text("⌄",color=muted,fontSize=13.sp)
                        }
                        Divider(color=muted.copy(alpha=.25f))
                        Row(Modifier.weight(1f)){
                            Column(Modifier.width(36.dp).fillMaxHeight().background(Color(0xFF242424)).verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally){
                                listOf("Tool","Render","Output","View Layer","Scene","World","Collection","Object","Modifier","Particles","Physics","Constraints","Data","Material").forEach{tab->
                                    val icon=when(tab){"Tool"->"bl-tool_settings";"Render"->"bl-renderlayers";"Output"->"bl-output";"View Layer"->"bl-layer_active";"Scene"->"bl-scene_data";"World"->"bl-world_data";"Collection"->"bl-outliner_collection";"Object"->"bl-object_data";"Modifier"->"bl-modifier";"Particles"->"bl-particle_data";"Physics"->"bl-physics";"Constraints"->"bl-constraint";"Data"->"bl-mesh_data";else->"bl-material_data"}
                                    Box(Modifier.fillMaxWidth().height(31.dp).background(if(propertyTab==tab)Color(0xFF3A3029)else Color.Transparent).clickable{propertyTab=tab}.padding(vertical=5.dp),contentAlignment=Alignment.Center){ZeiIcon(icon,tint=if(propertyTab==tab)Color(0xFFC58A5A) else null,size=19.dp)}
                                }
                            }
                            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(6.dp)){
                                if(propertyTab!="Object") Text(when(propertyTab){"Tool"->"Active Tool";"Render"->"Viewport";"Output"->"Output Settings";"World"->"World";"Modifier"->"Modifier Stack";"Data"->"Object Data";else->propertyTab},color=fg,fontSize=10.sp,fontWeight=FontWeight.SemiBold)
                                if(propertyTab=="Object" && active!=null){
                                    Row(Modifier.fillMaxWidth().padding(vertical=5.dp),verticalAlignment=Alignment.CenterVertically){
                                        ZeiIcon("bl-object_data",tint=fg,size=19.dp)
                                        Text(active.name,color=fg,fontSize=11.sp,modifier=Modifier.padding(start=7.dp).weight(1f))
                                        ZeiIcon("bl-pinned",tint=muted,size=17.dp)
                                    }
                                    Row(Modifier.fillMaxWidth().height(29.dp).background(Color(0xFF252525),RoundedCornerShape(3.dp)).border(1.dp,Color(0xFF555555),RoundedCornerShape(3.dp)).padding(horizontal=7.dp),verticalAlignment=Alignment.CenterVertically){
                                        ZeiIcon("bl-object_data",tint=fg,size=16.dp);Text(active.name,color=fg,fontSize=9.sp,modifier=Modifier.padding(start=7.dp).weight(1f));Text("⌄",color=muted,fontSize=11.sp)
                                    }
                                }
                                when(propertyTab){
                                    "Tool" -> {
                                        listOf("Select Box","Move","Rotate","Scale").forEach{tool->
                                            Row(Modifier.fillMaxWidth().padding(vertical=2.dp).background(if(activeTool==tool)BlenderOrange.copy(alpha=.18f) else alt,RoundedCornerShape(3.dp)).clickable{activeTool=tool;status="$tool tool selected"}.padding(7.dp),verticalAlignment=Alignment.CenterVertically){
                                                Text(tool,color=if(activeTool==tool)BlenderOrange else fg,fontSize=9.sp)
                                                Spacer(Modifier.weight(1f))
                                                if(activeTool==tool)Text("ACTIVE",color=BlenderOrange,fontSize=7.sp)
                                            }
                                        }
                                        Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.padding(top=7.dp)){
                                            Text("Edit Mode",color=fg,fontSize=9.sp,modifier=Modifier.weight(1f))
                                            Switch(checked=editMode,onCheckedChange={editMode=it;status=if(it)"Edit Mode enabled" else "Object Mode enabled"})
                                        }
                                    }
                                    "Render" -> {
                                        Text("Viewport display",color=muted,fontSize=8.sp,modifier=Modifier.padding(top=7.dp))
                                        Button(onClick={viewport?.toggleGrid();status="Grid visibility toggled"},modifier=Modifier.fillMaxWidth().padding(top=5.dp),contentPadding=PaddingValues(6.dp)){Text("Toggle Grid",fontSize=9.sp)}
                                        Button(onClick={viewport?.frameSelected();status="Framed selected object"},modifier=Modifier.fillMaxWidth().padding(top=4.dp),contentPadding=PaddingValues(6.dp)){Text("Frame Selected",fontSize=9.sp)}
                                        Text("Preview renderer: OpenGL ES 2.0. Final image rendering is not implemented.",color=muted,fontSize=8.sp,modifier=Modifier.padding(top=6.dp))
                                    }
                                    "Output" -> {
                                        var outputWidth by remember { mutableStateOf("1920") }
                                        var outputHeight by remember { mutableStateOf("1080") }
                                        Text("Resolution (preferences)",color=muted,fontSize=8.sp,modifier=Modifier.padding(top=7.dp))
                                        OutlinedTextField(value=outputWidth,onValueChange={outputWidth=it.filter{ch->ch.isDigit()}.take(5)},label={Text("Width")},singleLine=true,modifier=Modifier.fillMaxWidth(),textStyle=MaterialTheme.typography.bodySmall)
                                        OutlinedTextField(value=outputHeight,onValueChange={outputHeight=it.filter{ch->ch.isDigit()}.take(5)},label={Text("Height")},singleLine=true,modifier=Modifier.fillMaxWidth().padding(top=4.dp),textStyle=MaterialTheme.typography.bodySmall)
                                        Text("Configured: ${outputWidth.ifBlank{"0"}} × ${outputHeight.ifBlank{"0"}} px",color=fg,fontSize=8.sp,modifier=Modifier.padding(top=5.dp))
                                        Text("These values currently configure the output panel only; no render/export pipeline consumes them yet.",color=muted,fontSize=8.sp,modifier=Modifier.padding(top=4.dp))
                                    }
                                    "World" -> {
                                        Text("Viewport environment",color=muted,fontSize=8.sp,modifier=Modifier.padding(top=7.dp))
                                        Button(onClick={viewport?.resetView();status="Viewport reset"},modifier=Modifier.fillMaxWidth().padding(top=5.dp),contentPadding=PaddingValues(6.dp)){Text("Reset View",fontSize=9.sp)}
                                        Button(onClick={viewport?.orientToAxis("Z");status="Top view"},modifier=Modifier.fillMaxWidth().padding(top=4.dp),contentPadding=PaddingValues(6.dp)){Text("Top View",fontSize=9.sp)}
                                        Button(onClick={viewport?.orientToAxis("X");status="Front view"},modifier=Modifier.fillMaxWidth().padding(top=4.dp),contentPadding=PaddingValues(6.dp)){Text("Front View",fontSize=9.sp)}
                                        Text("World lighting and background color are not exposed by the current renderer.",color=muted,fontSize=8.sp,modifier=Modifier.padding(top=5.dp))
                                    }
                                    "Object" -> {
                                        if(active==null) Text("Select an object in the Outliner or viewport.",color=muted,fontSize=8.sp,modifier=Modifier.padding(top=7.dp))
                                        else {
                                            listOf("Location","Rotation","Scale").forEachIndexed{g,label->
                                                Row(Modifier.fillMaxWidth().height(27.dp).background(Color(0xFF454545),RoundedCornerShape(4.dp)).padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically){Text("⌄",color=fg,fontSize=12.sp);Text(label,color=fg,fontSize=9.sp,fontWeight=FontWeight.Medium,modifier=Modifier.padding(start=6.dp));Spacer(Modifier.weight(1f));ZeiIcon("bl-three_dots",tint=muted,size=13.dp)}
                                                val vals=when(g){0->listOf(active.location.x,active.location.y,active.location.z);1->listOf(active.rotation.x,active.rotation.y,active.rotation.z);else->listOf(active.scale.x,active.scale.y,active.scale.z)}
                                                listOf("X","Y","Z").forEachIndexed{a,axis->
                                                    Row(Modifier.fillMaxWidth().padding(vertical=1.dp),verticalAlignment=Alignment.CenterVertically){
                                                        Text(axis,color=muted,fontSize=9.sp,modifier=Modifier.width(18.dp))
                                                        Box(Modifier.weight(1f).height(25.dp).background(Color(0xFF555555),RoundedCornerShape(2.dp)).clickable{transform(g,a,vals[a]+(if(g==2).1f else 1f))}.padding(horizontal=6.dp),contentAlignment=Alignment.Center){Text(if(g==2)"%.3f".format(vals[a]) else if(g==1)"%.0f°".format(vals[a]) else "%.2f m".format(vals[a]),color=fg,fontSize=9.sp)}
                                                        ZeiIcon("bl-decorate_locked",tint=muted,size=14.dp,modifier=Modifier.padding(horizontal=4.dp))
                                                        ZeiIcon("bl-dot",tint=fg,size=10.dp,modifier=Modifier.clickable{status="Keyframe control"})
                                                    }
                                                }
                                            }
                                            Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.padding(top=7.dp)){
                                                Text("Visible",color=fg,fontSize=9.sp,modifier=Modifier.weight(1f))
                                                Switch(checked=active.visible,onCheckedChange={v->scene.setVisibility(active.id,v);sync("Object visibility updated")})
                                            }
                                        }
                                    }
                                    "Modifier" -> {
                                        Text("Modifier stack is not available yet.",color=muted,fontSize=8.sp,modifier=Modifier.padding(top=8.dp))
                                        Text("The geometry engine needs modifier support before operations such as bevel, mirror, or subdivision can safely alter the mesh.",color=muted,fontSize=8.sp,modifier=Modifier.padding(top=5.dp))
                                    }
                                    "Data" -> {
                                        if(active==null) Text("Select an object to inspect its data.",color=muted,fontSize=8.sp,modifier=Modifier.padding(top=7.dp))
                                        else {
                                            var objectName by remember(active.id,active.name){mutableStateOf(active.name)}
                                            Text("Object Name",color=muted,fontSize=8.sp,modifier=Modifier.padding(top=7.dp))
                                            OutlinedTextField(value=objectName,onValueChange={objectName=it},singleLine=true,modifier=Modifier.fillMaxWidth(),textStyle=MaterialTheme.typography.bodySmall)
                                            Button(onClick={if(scene.renameActive(objectName))sync("Object renamed") else status="Name cannot be empty"},modifier=Modifier.fillMaxWidth().padding(top=4.dp),contentPadding=PaddingValues(6.dp)){Text("Apply Name",fontSize=9.sp)}
                                            Text("Type: ${active.type.name}",color=fg,fontSize=8.sp,modifier=Modifier.padding(top=7.dp))
                                            Text("Object ID: ${active.id.take(8)}…",color=muted,fontSize=7.sp,modifier=Modifier.padding(top=3.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            }        }
        Row(Modifier.fillMaxWidth().height(18.dp).background(Color(0xFF202020)).padding(horizontal=6.dp),verticalAlignment=Alignment.CenterVertically){Text("▤  KEYBOARD",color=fg,fontSize=8.sp);Text("◩ Resize",color=muted,fontSize=8.sp,modifier=Modifier.padding(start=12.dp));Text("⚙ Options",color=muted,fontSize=8.sp,modifier=Modifier.padding(start=10.dp));Spacer(Modifier.weight(1f));Text("Zei3D · $status",color=muted,fontSize=8.sp);Text(BuildConfig.VERSION_NAME,color=muted,fontSize=8.sp,modifier=Modifier.padding(start=8.dp))}
    }
    if(showSaveDialog){
        AlertDialog(onDismissRequest={showSaveDialog=false},title={Text("Save Project")},text={Column{Text("Project name",fontSize=12.sp);TextField(value=projectName,onValueChange={projectName=it},singleLine=true,placeholder={Text("Untitled")})}},confirmButton={TextButton(onClick={
            runCatching{val name=projectName.trim().ifBlank{"Untitled"}.replace(Regex("[^A-Za-z0-9 _-]"),"_");File(projectFolder(context),"$name.zei3d").writeText(scene.serialize());status="Saved $name";showSaveDialog=false}.onFailure{status="Save failed: ${it.message}"}
        }){Text("Save",color=BlenderOrange)}},dismissButton={TextButton(onClick={showSaveDialog=false}){Text("Cancel")}})
    }
    if(showOpenRecentDialog){
        val recentProjects=listHomeProjects(context)
        AlertDialog(onDismissRequest={showOpenRecentDialog=false},title={Text("Open Recent")},text={
            if(recentProjects.isEmpty()) Text("No saved projects yet.")
            else Column(Modifier.heightIn(max=300.dp).verticalScroll(rememberScrollState())) {
                recentProjects.forEach { project ->
                    TextButton(onClick={
                        runCatching {
                            scene.load(project.file.readText())
                            projectName=project.name
                            sync("Opened ${project.name}")
                            showOpenRecentDialog=false
                        }.onFailure { status="Open failed: ${it.message}" }
                    }) {
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                            ZeiIcon("folder-open",tint=BlenderOrange,size=17.dp)
                            Spacer(Modifier.width(9.dp))
                            Column(Modifier.weight(1f),horizontalAlignment=Alignment.Start) {
                                Text(project.name,color=fg)
                                Text("${project.file.length()/1024} KB · ${java.text.SimpleDateFormat("dd MMM yyyy, HH:mm",java.util.Locale.getDefault()).format(java.util.Date(project.file.lastModified()))}",color=muted,fontSize=9.sp)
                            }
                            Text("Open ›",color=BlenderOrange,fontSize=10.sp)
                        }
                    }
                }
            }
        },confirmButton={TextButton(onClick={showOpenRecentDialog=false}){Text("Close")}})
    }
    if(showRecoverDialog){
        val recoverable=listHomeProjects(context)
        AlertDialog(onDismissRequest={showRecoverDialog=false},title={Text("Recover Project")},text={if(recoverable.isEmpty())Text("No saved project is available to recover.") else Column(Modifier.heightIn(max=260.dp).verticalScroll(rememberScrollState())){recoverable.forEach{p->TextButton(onClick={runCatching{scene.load(p.file.readText());projectName=p.name;sync("Recovered ${p.name}");showRecoverDialog=false}.onFailure{status="Recovery failed: ${it.message}"}}){Row(verticalAlignment=Alignment.CenterVertically){ZeiIcon("folder-open",tint=BlenderOrange,size=16.dp);Spacer(Modifier.width(8.dp));Text(p.name)}}}}},confirmButton={TextButton(onClick={showRecoverDialog=false}){Text("Close")}})
    }
    if(showSettingsDialog){
        AlertDialog(onDismissRequest={showSettingsDialog=false},title={Text("Settings")},text={Text("Editor settings will be added here. Theme can be changed from File → Features → Theme.")},confirmButton={TextButton(onClick={showSettingsDialog=false}){Text("OK",color=BlenderOrange)}})
    }
    if(showDiscardCloseDialog){
        AlertDialog(
            onDismissRequest={showDiscardCloseDialog=false},
            title={Text("Close Without Saving?")},
            text={Text("Unsaved changes in this session will be discarded. Saved projects will remain unchanged.")},
            confirmButton={TextButton(onClick={
                showDiscardCloseDialog=false
                onBack()
            }){Text("Discard & Close",color=BlenderOrange)}},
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
                    val file=File(projectFolder(context),"$name.zei3d")
                    file.writeText(scene.serialize())
                    status="Saved $name"
                    showSaveCloseDialog=false
                    onBack()
                }.onFailure { status="Save failed: ${it.message}" }
            }){Text("Save & Close",color=BlenderOrange)}},
            dismissButton={TextButton(onClick={showSaveCloseDialog=false}){Text("Cancel")}}
        )
    }

}

@Composable
private fun LoginWelcomeScreen(
    dark:Boolean,
    accent:Color,
    onContinue:()->Unit,
    onLater:()->Unit
) {
    val fg=if(dark)Color.White else Color(0xFF20313A)
    val muted=fg.copy(alpha=.68f)
    Column(
        Modifier.fillMaxSize().background(if(dark)DarkBg else LightBg).padding(24.dp),
        horizontalAlignment=Alignment.CenterHorizontally,
        verticalArrangement=Arrangement.Center
    ) {
        Surface(color=if(dark)DarkPanel else LightPanel,shape=RoundedCornerShape(14.dp),modifier=Modifier.fillMaxWidth().widthIn(max=440.dp)) {
            Column(Modifier.padding(26.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(14.dp)) {
                Text("Zei3D",color=accent,fontSize=32.sp,fontWeight=FontWeight.Bold)
                Text("Welcome",color=fg,fontSize=22.sp,fontWeight=FontWeight.SemiBold)
                Text("Sign in or create an account to use account features and sync when the service becomes available. You can also use Zei3D without signing in.",color=muted,fontSize=12.sp)
                Button(onClick=onContinue,modifier=Modifier.fillMaxWidth()) { Text("Continue") }
                OutlinedButton(onClick=onLater,modifier=Modifier.fillMaxWidth()) { Text("Not now") }
                Text("This choice will not delete or modify your local projects.",color=muted,fontSize=10.sp)
            }
        }
    }
}
