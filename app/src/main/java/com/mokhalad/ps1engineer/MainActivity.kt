package com.mokhalad.ps1engineer

import android.os.Bundle
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import java.io.File
import kotlin.math.sin

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { EngineerApp { finish() } }
    }
}

private data class Palette(val name: String, val accent: Color, val bg: Color, val panel: Color, val second: Color)
private val palettes = listOf(
    Palette("Midnight Mint", Color(0xFF72E0C0), Color(0xFF10131A), Color(0xFF202733), Color(0xFFB6A0FF)),
    Palette("Ocean Blue", Color(0xFF63B8FF), Color(0xFF081522), Color(0xFF14283A), Color(0xFF8BD8FF)),
    Palette("Royal Purple", Color(0xFFC3A0FF), Color(0xFF140F20), Color(0xFF261C38), Color(0xFF8D79FF)),
    Palette("Sunset", Color(0xFFFFA36C), Color(0xFF1C1112), Color(0xFF302020), Color(0xFFFFD08A)),
    Palette("Emerald", Color(0xFF64D99B), Color(0xFF0C1914), Color(0xFF1A3025), Color(0xFFA2F0C2)),
    Palette("Rose", Color(0xFFFF8FAE), Color(0xFF1D1018), Color(0xFF321D2A), Color(0xFFFFC1D2)),
    Palette("Graphite", Color(0xFFE0E0E0), Color(0xFF111111), Color(0xFF252525), Color(0xFFAAAAAA)),
    Palette("Amber", Color(0xFFFFC45C), Color(0xFF1B160B), Color(0xFF302714), Color(0xFFFFE0A0)),
    Palette("Arctic", Color(0xFF8DE8E8), Color(0xFF0B171A), Color(0xFF193034), Color(0xFFB6F5F5)),
    Palette("Neon", Color(0xFFB6FF4A), Color(0xFF10140A), Color(0xFF242D16), Color(0xFFE0FF9C)),
    Palette(
        "Midnight Blue",
        Color(StationBlue.ACCENT),
        Color(StationBlue.BACKGROUND),
        Color(StationBlue.PANEL),
        Color(StationBlue.SECOND)
    )
)
internal data class Section(val ar:String,val en:String,val symbol:String)
private val groups = listOf(
    listOf(Section("الخزانات","Tanks","▤"),Section("الاستلام والضخ","Receive & pump","⇄"),Section("القراءات","Readings","≡"),Section("الحسابات","Calculations","∑")),
    listOf(Section("المضخات","Pumps","◉"),Section("التوربينات","Turbines","✳"),Section("الصمامات","Valves","◇"),Section("المنظومات المساندة","Auxiliary systems","⊕")),
    listOf(Section("التقارير","Reports","▧"),Section("المناوبات","Shifts","◷"),Section("المهام","Tasks","✓"),Section("التنبيهات","Alerts","!")),
    listOf(Section("الدليل الفني","Technical guide","▣"),Section("المخططات","Diagrams","⌘"),Section("السلامة","Safety","△"),Section("المساعد الذكي","AI assistant","✦"))
)

@Composable
private fun EngineerApp(exit:()->Unit) {
    val ctx=LocalContext.current
    val prefs=remember { ctx.getSharedPreferences("mira_appearance",0) }
    var ar by remember { mutableStateOf(prefs.getBoolean("ar",true)) }
    fun tr(a:String,e:String)=if(ar)a else e
    var theme by remember {
        mutableIntStateOf(StationBlue.resolveTheme(prefs.getInt("theme", StationBlue.THEME_INDEX), palettes.size))
    }
    var mode by remember { mutableIntStateOf(prefs.getInt("mode",0)) }
    var effect by remember { mutableIntStateOf(prefs.getInt("effect",1)) }
    var font by remember { mutableIntStateOf(prefs.getInt("font",0)) }
    var grid by remember { mutableStateOf(prefs.getBoolean("grid",true)) }
    var transparent by remember { mutableStateOf(prefs.getBoolean("transparent",false)) }
    var alpha by remember { mutableFloatStateOf(prefs.getFloat("alpha",.8f)) }
    var builtInWallpaper by remember {
        mutableStateOf(StationWallpaper.fromId(prefs.getString(StationWallpaper.PREF, null)))
    }
    fun chooseWallpaper(wallpaper: StationWallpaper?) {
        builtInWallpaper = wallpaper
        prefs.edit().putString(StationWallpaper.PREF, wallpaper?.id).apply()
    }
    var bgMode by remember { mutableIntStateOf(prefs.getInt("bgMode",0)) }
    var dim by remember { mutableFloatStateOf(prefs.getFloat("dim",.45f)) }
    var blur by remember { mutableFloatStateOf(prefs.getFloat("blur",0f)) }
    var crop by remember { mutableFloatStateOf(prefs.getFloat("crop",.5f)) }
    var imagesVersion by remember { mutableIntStateOf(0) }
    var target by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }
    var section by remember { mutableStateOf<Section?>(null) }
    var parentSection by remember { mutableStateOf<Section?>(null) }
    fun closeSection(){section=parentSection;parentSection=null}
    var diagramPage by remember { mutableIntStateOf(0) }
    var diagramLocate by remember { mutableStateOf<DiagramLocate?>(null) }
    var guidePage by remember { mutableIntStateOf(0) }
    var settingsOpen by remember { mutableStateOf(false) }
    var returnToSettings by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val datePrefs=remember{ctx.getSharedPreferences("station_dashboard",0)}
    var reportDate by remember{mutableStateOf(runCatching{java.time.LocalDate.parse(datePrefs.getString("date",null))}.getOrDefault(java.time.LocalDate.now()))}
    fun changeDate(value:java.time.LocalDate){reportDate=value;datePrefs.edit().putString("date",value.toString()).apply()}
    val pager=rememberPagerState { 5 }
    val pageStates=rememberSaveableStateHolder()
    val scope=rememberCoroutineScope()
    val history=remember { mutableListOf<Int>() }
    val palette=palettes[theme]
    val dark=when(mode){1->false;2->isSystemInDarkTheme();else->true}
    val useStationBlue = StationBlue.showGradient(theme, dark)
    val bg=if(dark)palette.bg else Color(0xFFF3F5F8)
    val bodyBackground = if (useStationBlue || builtInWallpaper != null) Color.Transparent else bg
    val panel=if(dark)palette.panel else Color.White
    val ink=if(dark)Color.White else Color(0xFF17202A)
    val accent=if(dark)palette.accent else palette.accent.copy(red=palette.accent.red*.45f,green=palette.accent.green*.45f,blue=palette.accent.blue*.45f)
    val baseScheme = if (dark) {
        darkColorScheme(primary = accent, background = bg, surface = panel, onSurface = ink, onBackground = ink)
    } else {
        lightColorScheme(primary = accent, background = bg, surface = panel, onSurface = ink, onBackground = ink)
    }
    val scheme = if (useStationBlue) baseScheme.copy(onPrimary = bg) else baseScheme
    val imagePicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null) runCatching {
            ctx.contentResolver.openInputStream(uri)!!.use { input -> File(ctx.filesDir,"bg_$target").outputStream().use { input.copyTo(it) } }
            chooseWallpaper(null)
            imagesVersion++
        }.onFailure { message=tr("تعذر حفظ الصورة","Unable to save image") }
    }
    val fontPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null) runCatching {
            val temp=File(ctx.filesDir,"font_temp")
            ctx.contentResolver.openInputStream(uri)!!.use { input -> temp.outputStream().use { input.copyTo(it) } }
            Typeface.createFromFile(temp)
            temp.copyTo(File(ctx.filesDir,"custom_font"),overwrite=true);temp.delete()
            font=5;imagesVersion++
        }.onFailure { message=tr("خط غير صالح","Invalid font") }
    }
    val family=remember(font,imagesVersion) { when(font){
        1->FontFamily.Serif;2->FontFamily.Monospace;3->FontFamily.Cursive
        4->FontFamily(Typeface.create("sans-serif-condensed",Typeface.NORMAL))
        5->runCatching { FontFamily(Typeface.createFromFile(File(ctx.filesDir,"custom_font"))) }.getOrDefault(FontFamily.SansSerif)
        else->FontFamily.SansSerif
    } }
    val typography=Typography().run { copy(displayLarge=displayLarge.copy(fontFamily=family),displayMedium=displayMedium.copy(fontFamily=family),displaySmall=displaySmall.copy(fontFamily=family),headlineLarge=headlineLarge.copy(fontFamily=family),headlineMedium=headlineMedium.copy(fontFamily=family),headlineSmall=headlineSmall.copy(fontFamily=family),titleLarge=titleLarge.copy(fontFamily=family),titleMedium=titleMedium.copy(fontFamily=family),titleSmall=titleSmall.copy(fontFamily=family),bodyLarge=bodyLarge.copy(fontFamily=family),bodyMedium=bodyMedium.copy(fontFamily=family),bodySmall=bodySmall.copy(fontFamily=family),labelLarge=labelLarge.copy(fontFamily=family),labelMedium=labelMedium.copy(fontFamily=family),labelSmall=labelSmall.copy(fontFamily=family)) }
    LaunchedEffect(ar,theme,mode,effect,font,grid,transparent,alpha,bgMode,dim,blur,crop){
        prefs.edit().putBoolean("ar",ar).putInt("theme",theme).putInt("mode",mode).putInt("effect",effect).putInt("font",font).putBoolean("grid",grid).putBoolean("transparent",transparent).putFloat("alpha",alpha).putInt("bgMode",bgMode).putFloat("dim",dim).putFloat("blur",blur).putFloat("crop",crop).apply()
    }
    LaunchedEffect(pager.settledPage){ if(history.lastOrNull()!=pager.settledPage) history.add(pager.settledPage) }
    BackHandler {
        when {
            settingsOpen->settingsOpen=false
            section!=null->{closeSection();if(returnToSettings){returnToSettings=false;settingsOpen=true}}
            history.size>1->{history.removeAt(history.lastIndex);val previous=history.last();scope.launch{pager.animateScrollToPage(previous)}}
            pager.currentPage!=0->scope.launch{pager.animateScrollToPage(0)}
            else->confirm=true
        }
    }
    CompositionLocalProvider(LocalLayoutDirection provides if(ar)LayoutDirection.Rtl else LayoutDirection.Ltr) {
        MaterialTheme(colorScheme=scheme,typography=typography) {
            Scaffold(containerColor=bg,bottomBar={
                NavigationBar(containerColor=panel){
                    listOf(tr("الرئيسية","Home"),tr("القراءات","Readings"),tr("المخططات","Diagrams"),tr("الصمامات","Valves"),tr("المهام","Tasks")).forEachIndexed { i,label ->
                        NavigationBarItem(selected=pager.currentPage==i,onClick={section=null;parentSection=null;returnToSettings=false;settingsOpen=false;scope.launch{pager.animateScrollToPage(i)}},icon={Text(listOf("⌂","▤","⌘","◇","✓")[i],fontSize=22.sp)},label={Text(label,fontSize=10.sp,maxLines=1)})
                    }
                }
            }) { pad ->
                Box(
                    Modifier.fillMaxSize()
                        .padding(pad)
                        .stationBlueBackground(useStationBlue)
                ) {
                    builtInWallpaper?.let { wallpaper ->
                        StationWallpaperImage(wallpaper, Modifier.matchParentSize().blur(blur.dp))
                        Box(
                            Modifier.matchParentSize().background(
                                (if (dark) Color.Black else bg).copy(alpha = wallpaperScrim(dim, dark))
                            )
                        )
                    }
                    if(section!=null && !settingsOpen){
                        Column(Modifier.fillMaxSize().background(bodyBackground).padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
                            Button(onClick={closeSection();if(returnToSettings){returnToSettings=false;settingsOpen=true}}){Text(tr("رجوع","Back"))}
                            Text(if(ar)section!!.ar else section!!.en,style=MaterialTheme.typography.headlineMedium)
                            if (section!!.en == "Tanks") {
                                TankRegister(ar, panel, if (transparent) alpha else 1f, Modifier.weight(1f).fillMaxWidth())
                            } else if (section!!.en == "Alerts") {
                                ReminderScreen(ar,Modifier.weight(1f).fillMaxWidth())
                            } else if (section!!.en == "Backup") {
                                BackupScreen(ar,Modifier.weight(1f).fillMaxWidth())
                            } else if (section!!.en == "AI assistant") {
                                AdvisoryScreen(ar,reportDate,Modifier.weight(1f).fillMaxWidth()){page->parentSection=section;guidePage=page;section=Section("الدليل الفني","Technical guide","▣")}
                            } else if (section!!.en == "Technical guide") {
                                DiagramWorkspace(ar, Modifier.weight(1f).fillMaxWidth(), startWithGuide = true, initialPage = guidePage)
                            } else if (section!!.en == "Hydraulic simulator") {
                                SimulatorScreen(ar, Modifier.weight(1f).fillMaxWidth())
                            } else if (section!!.en == "Diagrams") {
                                DiagramWorkspace(ar, Modifier.weight(1f).fillMaxWidth(), initialPage = diagramPage, locate = diagramLocate)
                            } else if (section!!.en == "Valves") {
                                ValveRegister(ar, Modifier.weight(1f).fillMaxWidth()) { valve ->
                                    parentSection = section
                                    diagramPage = valve.page.coerceAtLeast(1)
                                    diagramLocate = DiagramLocate(valve.name, valve.page)
                                    section = Section("المخططات الفنية", "Diagrams", "⌘")
                                }
                            } else if (section!!.en == "Smart entry") {
                                SmartEntryScreen(ar,reportDate,Modifier.weight(1f).fillMaxWidth()){section=null;scope.launch{pager.animateScrollToPage(1)}}
                            } else if (section!!.en == "Custom reports") {
                                CustomReports(ar,reportDate,Modifier.weight(1f).fillMaxWidth())
                            } else if (section!!.en == "BOC report") {
                                BocReportScreen(ar,reportDate,Modifier.weight(1f).fillMaxWidth())
                            } else if (section!!.en == "Reports") {
                                ReportArchive(ar,panel,if(transparent)alpha else 1f,reportDate,{restored->changeDate(restored);section=null;scope.launch{pager.animateScrollToPage(1)}},Modifier.weight(1f).fillMaxWidth())
                            } else if (section!!.en == "Calculations") {
                                CalculationNavigation(ar,Modifier.weight(1f).fillMaxWidth()){section=null;scope.launch{pager.animateScrollToPage(1)}}
                            } else if (section!!.en in listOf("Pumps", "Turbines", "Auxiliary systems", "Safety", "Readings", "Shifts", "Tasks", "BOC report", "Custom reports", "Branches", "Receive & pump", "Oil received", "Oil pumped", "Valves", "Alerts")) {
                                LocalRecordsScreen(section!!.en, ar, panel, if (transparent) alpha else 1f, Modifier.weight(1f).fillMaxWidth())
                            } else Text(tr("القسم قيد التطوير. لا توجد بيانات تشغيلية متصلة.","Section under development. No live operational data."))
                        }
                    }else{
                        HorizontalPager(state=pager,modifier=Modifier.fillMaxSize(), userScrollEnabled=!settingsOpen, beyondViewportPageCount=1) { page ->
                            BoxWithConstraints(Modifier.fillMaxSize().background(bodyBackground)){
                                val pageWidth=maxWidth
                                val file=File(ctx.filesDir,"bg_${if(bgMode==0)page else 5}")
                                val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null,file.path,imagesVersion,builtInWallpaper){
                                    value=withContext(Dispatchers.IO){runCatching{
                                    if(builtInWallpaper != null || !file.exists()) null else {
                                        val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
                                        BitmapFactory.decodeFile(file.path,bounds)
                                        var sample=1
                                        while(maxOf(bounds.outWidth,bounds.outHeight)/sample>4096)sample*=2
                                        BitmapFactory.decodeFile(file.path,BitmapFactory.Options().apply{inSampleSize=sample})?.asImageBitmap()
                                    }
                                }.getOrNull()}
                                }
                                val pageBitmap=bitmap
                                if(pageBitmap!=null && builtInWallpaper == null){
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr){
                                        if(bgMode==2){
                                            val logicalPage=if(ar)4-page else page
                                            Image(pageBitmap,null,contentScale=ContentScale.Crop,alignment=BiasAlignment(0f,crop*2f-1f),modifier=Modifier.align(Alignment.Center).requiredWidth(pageWidth*5).fillMaxHeight().offset(x=pageWidth*(2-logicalPage)).blur(blur.dp))
                                        }else Image(pageBitmap,null,contentScale=ContentScale.Crop,modifier=Modifier.fillMaxSize().blur(blur.dp))
                                    }
                                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=dim)))
                                }
                                pageStates.SaveableStateProvider(page){
                                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                                    Brand(accent,palette.second,effect,family)
                                    if(!settingsOpen){
                                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){
                                            TextButton(onClick={settingsOpen=true}){Text(tr("⚙ الإعدادات","⚙ Settings"))}
                                        }
                                        when(page){
                                            0 -> StationDashboard(ar,panel,accent,if(transparent)alpha else 1f,grid,reportDate,{changeDate(it)},{section=it},{scope.launch{pager.animateScrollToPage(1)}})
                                            1 -> ReadingOverview(ar,panel,accent,if(transparent)alpha else 1f,reportDate,{changeDate(it)},{section=it},pager.settledPage==1&&!pager.isScrollInProgress)
                                            2 -> StationLinks(ar,listOf(Section("المخططات الفنية","Diagrams","⌘"),Section("الدليل الفني","Technical guide","▣"),Section("محاكي الضخ","Hydraulic simulator","⇄"),Section("المساعد الاستشاري","AI assistant","✦")),accent,panel,if(transparent)alpha else 1f,{diagramLocate=null;diagramPage=0;guidePage=0;section=it})
                                            3 -> StationLinks(ar,listOf(Section("سجل الصمامات","Valves","◇"),Section("المضخات","Pumps","◉"),Section("التوربينات","Turbines","✳"),Section("المنظومات المساندة","Auxiliary systems","⊕")),accent,panel,if(transparent)alpha else 1f,{section=it})
                                            else -> StationLinks(ar,listOf(Section("إدارة المهام","Tasks","✓"),Section("تسليم واستلام المناوبة","Shifts","◷"),Section("التنبيهات","Alerts","!"),Section("السلامة","Safety","△")),accent,panel,if(transparent)alpha else 1f,{section=it})
                                        }
                                    }else{
                                        TextButton(onClick={settingsOpen=false}){Text(tr("رجوع","Back"))}
                                        Card(colors=CardDefaults.cardColors(containerColor=panel.copy(alpha=if(transparent)alpha else 1f))){
                                            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                                                Text(tr("المظهر واللغة","Appearance & language"),style=MaterialTheme.typography.titleLarge)
                                                OutlinedButton(onClick={returnToSettings=true;settingsOpen=false;section=Section("النسخ الاحتياطي","Backup","▣")}){Text(tr("النسخ الاحتياطي والاستعادة","Backup and restore"))}
                                                Choices(listOf("العربية","English"),if(ar)0 else 1){ar=it==0}
                                                Choices(listOf(tr("داكن","Dark"),tr("فاتح","Light"),tr("النظام","System")),mode){mode=it}
                                                palettes.chunked(2).forEachIndexed{r,items->Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){items.forEachIndexed{c,p->
                                                    FilterChip(selected=theme==r*2+c,onClick={theme=r*2+c},label={
                                                        val name = if (r * 2 + c == StationBlue.THEME_INDEX) {
                                                            tr("أزرق ليلي", p.name)
                                                        } else p.name
                                                        Text(name, fontSize = 11.sp)
                                                    },leadingIcon={Box(Modifier.size(12.dp).background(p.accent,RoundedCornerShape(6.dp)))},modifier=Modifier.weight(1f))
                                                }}}
                                                Text(tr("الخط","Font"))
                                                Choices(listOf(tr("افتراضي","Default"),"Serif","Mono","Cursive","Condensed",tr("مخصص","Custom")),font){if(it==5 && !File(ctx.filesDir,"custom_font").exists())fontPicker.launch(arrayOf("*/*"))else font=it}
                                                OutlinedButton(onClick={fontPicker.launch(arrayOf("*/*"))}){Text(tr("استيراد أو استبدال الخط المخصص","Import or replace custom font"))}
                                                Text(tr("تأثير الاسم","Title effect"))
                                                Choices(listOf(tr("بدون","None"),tr("موجات","Waves"),tr("نقاط","Dots"),tr("توهج","Glow")),effect){effect=it}
                                                Text(tr("طريقة العرض","Display"))
                                                Choices(listOf(tr("بطاقات","Cards"),tr("قائمة","List")),if(grid)0 else 1){grid=it==0}
                                                Row(verticalAlignment=Alignment.CenterVertically){Text(tr("شفافية البطاقات","Card transparency"),Modifier.weight(1f));Switch(transparent,{transparent=it})}
                                                if(transparent)Slider(alpha,{alpha=it},valueRange=.2f..1f)
                                            }
                                        }
                                        Card(colors=CardDefaults.cardColors(containerColor=panel)){
                                            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                                                Text(tr("الخلفيات","Backgrounds"),style=MaterialTheme.typography.titleLarge)
                                                StationWallpaperGallery(ar, builtInWallpaper, ::chooseWallpaper)
                                                Choices(listOf(tr("لكل تبويب","Per tab"),tr("خلفية تطبيق واحد","Shared"),tr("بانورامية","Panorama")),bgMode){bgMode=it;chooseWallpaper(null)}
                                                if(bgMode==0)Choices(listOf(tr("الرئيسية","Home"),tr("القراءات","Readings"),tr("المخططات","Diagrams"),tr("الصمامات","Valves"),tr("المهام","Tasks")),target.coerceIn(0,4)){target=it}
                                                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                                    Button(onClick={target=if(bgMode==0)target.coerceIn(0,4)else 5;imagePicker.launch(arrayOf("image/*"))}){Text(tr("اختيار صورة","Choose image"))}
                                                    OutlinedButton(onClick={File(ctx.filesDir,"bg_${if(bgMode==0)target.coerceIn(0,4)else 5}").delete();imagesVersion++}){Text(tr("إزالة","Remove"))}
                                                }
                                                val effectiveDim = if (builtInWallpaper != null) wallpaperScrim(dim, dark) else dim
                                                Text(tr("التعتيم","Dim")+" "+(effectiveDim*100).toInt()+"%")
                                                val minimumDim = if (builtInWallpaper != null) wallpaperScrim(0f, dark) else 0f
                                                Slider(effectiveDim,{dim=it},valueRange=minimumDim..0.9f)
                                                Text(tr("التمويه","Blur"));Slider(blur,{blur=it},valueRange=0f..24f)
                                                if(bgMode==2 && builtInWallpaper == null){Text(tr("موضع القص العمودي","Vertical crop"));Slider(crop,{crop=it})}
                                            }
                                        }
                                    }
                                }
                                }
                            }
                        }
                    }
                }
            }
            if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text(tr("الخروج من التطبيق","Exit app"))},text={Text(tr("هل تريد الخروج؟","Do you want to exit?"))},confirmButton={TextButton(onClick=exit){Text(tr("خروج","Exit"))}},dismissButton={TextButton(onClick={confirm=false}){Text(tr("إلغاء","Cancel"))}})
            if(message.isNotEmpty())AlertDialog(onDismissRequest={message=""},text={Text(message)},confirmButton={TextButton(onClick={message=""}){Text("OK")}})
        }
    }
}

@Composable private fun Choices(items:List<String>,selected:Int,onSelect:(Int)->Unit){
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        items.forEachIndexed{i,label->FilterChip(selected==i,{onSelect(i)},{Text(label)})}
    }
}

@Composable private fun ModuleCard(item:Section,ar:Boolean,accent:Color,panel:Color,alpha:Float,modifier:Modifier,onClick:()->Unit){
    Card(onClick=onClick,modifier=modifier,shape=RoundedCornerShape(22.dp),colors=CardDefaults.cardColors(containerColor=panel.copy(alpha=alpha))){
        Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(item.symbol,color=accent,fontSize=30.sp)
            Text(if(ar)item.ar else item.en,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
            Text(if(item.en in listOf("Tanks","Readings","Reports","Shifts","Tasks")) (if(ar)"سجل محلي" else "Local records") else (if(ar)"قيد التطوير" else "In development"),style=MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable private fun Brand(accent:Color,second:Color,effect:Int,family:FontFamily){
    Box(Modifier.fillMaxWidth().height(118.dp),contentAlignment=Alignment.Center){
        if(effect!=0){
            val transition=rememberInfiniteTransition(label="brand")
            val phaseState=transition.animateFloat(0f,6.28318f,infiniteRepeatable(tween(5000,easing=LinearEasing)),label="phase")
            Canvas(Modifier.fillMaxSize()){
            val phase=phaseState.value
            if(effect==1)for(j in 0..2){
                val path=Path()
                for(x in 0..100){val px=size.width*x/100f;val y=size.height*(.4f+j*.12f)+sin(x*.08f+phase+j)*size.height*.12f;if(x==0)path.moveTo(px,y)else path.lineTo(px,y)}
                drawPath(path,accent.copy(alpha=.14f),style=androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
            }else if(effect==2)for(i in 0..28){val x=size.width*((i*37%101)/100f);val y=size.height*((i*23%97)/100f);drawCircle(accent.copy(alpha=(.12f+.1f*sin(phase+i)).coerceIn(0f,1f)),(2+i%4).dp.toPx(),Offset(x,y))}
            else drawCircle(Brush.radialGradient(listOf(accent.copy(alpha=.18f+.08f*sin(phase)),Color.Transparent),center=Offset(size.width / 2f, size.height / 2f),radius=size.width*.45f),radius=size.width*.45f,center=Offset(size.width / 2f, size.height / 2f))
        }
        }
        Column(horizontalAlignment=Alignment.CenterHorizontally){
            Text("PS1 AI Engineer",style=MaterialTheme.typography.headlineLarge.copy(fontFamily=family,fontWeight=FontWeight.Black,brush=Brush.horizontalGradient(listOf(accent,second))),textAlign=TextAlign.Center)
            Text("by MOKHALAD",color=accent,fontSize=10.sp,letterSpacing=2.5.sp)
        }
    }
}
