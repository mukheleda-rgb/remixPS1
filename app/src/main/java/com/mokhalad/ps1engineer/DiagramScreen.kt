package com.mokhalad.ps1engineer
import android.os.ParcelFileDescriptor
import java.io.File
import androidx.compose.ui.draw.clipToBounds
import kotlinx.coroutines.launch
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable internal fun DiagramScreen(ar:Boolean,initialPage:Int,modifier:Modifier=Modifier,guide:Boolean=false){
    fun tr(a:String,e:String)=if(ar)a else e
    val ctx=LocalContext.current;val scope=rememberCoroutineScope()
    val local=remember(guide){File(ctx.filesDir,if(guide)"technical-guide.pdf" else "diagram-override.pdf")}
    fun renderer(file:File):PdfRenderer {
        val fd=ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY)
        return try { PdfRenderer(fd) } catch(e:Exception) { fd.close(); throw e }
    }
    var importing by remember{mutableStateOf(false)}
    var uri by remember(guide){mutableStateOf(if(local.exists())local.toURI().toString() else if(guide)null else "asset:diagram.pdf")}
    var page by remember(initialPage){mutableIntStateOf((initialPage-1).coerceAtLeast(0))}
    var count by remember{mutableIntStateOf(0)};var bitmap by remember{mutableStateOf<Bitmap?>(null)};var error by remember{mutableStateOf("")}
    var scale by remember{mutableFloatStateOf(1f)};var x by remember{mutableFloatStateOf(0f)};var y by remember{mutableFloatStateOf(0f)}
    var revision by remember{mutableIntStateOf(0)}
    var loading by remember{mutableStateOf(false)}
    var importError by remember{mutableStateOf("")}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){u->if(u!=null){
        importing=true;importError=""
        scope.launch{
            try{
                withContext(Dispatchers.IO){
                    installLocalPdf(local, { checkNotNull(ctx.contentResolver.openInputStream(u)) }) { file ->
                        renderer(file).use { require(it.pageCount>0) }
                    }
                }
                uri=local.toURI().toString();page=0;revision++
            }catch(e:CancellationException){throw e}
            catch(e:Exception){importError=tr("تعذر استيراد الملف. بقي الملف السابق محفوظاً.","Import failed. The previous file was kept.")}
            finally{importing=false}
        }
    }}
    LaunchedEffect(uri,page,revision){
        bitmap=null;error="";scale=1f;x=0f;y=0f
        val source=uri
        loading=source!=null
        if(source==null){count=0;return@LaunchedEffect}
        try{
            val rendered=withContext(Dispatchers.IO){
                val file=if(source.startsWith("asset:")){
                    // New cache name avoids reusing partially copied files from older versions.
                    val cached=File(ctx.cacheDir,"bundled-diagram-v2.pdf")
                    if(!cached.isFile)installLocalPdf(cached,{ctx.assets.open("diagram.pdf")}) { checked ->
                        renderer(checked).use { require(it.pageCount>0) }
                    }
                    cached
                }else local
                renderer(file).use{r->
                    val n=r.pageCount;require(n>0)
                    val i=page.coerceIn(0,n-1)
                    r.openPage(i).use{p->
                        val ratio=(1800f/maxOf(p.width,p.height)).coerceAtMost(3f)
                        val b=Bitmap.createBitmap((p.width*ratio).toInt().coerceAtLeast(1),(p.height*ratio).toInt().coerceAtLeast(1),Bitmap.Config.ARGB_8888)
                        try {
                            b.eraseColor(android.graphics.Color.WHITE)
                            p.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        } catch(e:Exception) {
                            b.recycle()
                            throw e
                        }
                        Triple(b,n,i)
                    }
                }
            }
            count=rendered.second;page=rendered.third;bitmap=rendered.first;loading=false
        }catch(e:CancellationException){throw e}
        catch(e:Exception){count=0;loading=false;error=tr("تعذر فتح PDF؛ اختر الملف من جديد","Unable to open PDF; select it again")}
    }
    var query by remember{mutableStateOf("")}
    var searchOpen by remember{mutableStateOf(false)}
    var searchRequest by remember{mutableStateOf("")}
    val matches by produceState<Result<Pair<List<Int>,Boolean>>?>(null,searchRequest,revision,searchOpen){
        value=null
        if(searchOpen&&searchRequest.isNotBlank()&&local.exists()){
            value=withContext(Dispatchers.IO){
                try{Result.success(searchGuide(ctx,local,searchRequest))}
                catch(e:kotlinx.coroutines.CancellationException){throw e}
                catch(e:Exception){Result.failure(e)}
            }
        }
    }
    if(guide&&searchOpen)AlertDialog(
        onDismissRequest={searchOpen=false},
        title={Text(tr("بحث في الدليل الفني","Search technical guide"))},
        text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            OutlinedTextField(query,{query=it.take(150)},singleLine=true,label={Text(tr("كلمة أو عبارة","Word or phrase"))})
            Button(enabled=normalizeGuideText(query).isNotBlank(),onClick={searchRequest=query.trim()}){Text(tr("بحث","Search"))}
            val result=matches
            if(searchRequest.isNotBlank()){
                if(result==null)CircularProgressIndicator()
                else if(result.isFailure)Text(tr("تعذر استخراج النص","Unable to extract text"))
                else{
                    val (pages,hasText)=result.getOrThrow()
                    Text(if(!hasText)tr("لا توجد طبقة نصية قابلة للبحث","No searchable text layer")else tr("الصفحات المطابقة: ","Matching pages: ")+pages.size)
                    Column(Modifier.heightIn(max=240.dp).verticalScroll(rememberScrollState())){
                        pages.forEach{n->TextButton(onClick={page=n-1;searchOpen=false}){Text(tr("صفحة ","Page ")+n)}}
                    }
                }
            }
        }},
        confirmButton={TextButton(onClick={searchOpen=false}){Text(tr("إغلاق","Close"))}}
    )
    Column(modifier,verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text(if(guide)tr("الدليل الفني — نسخة خاصة محفوظة داخل التطبيق","Technical guide — private local copy")else tr("المخطط الأصلي من تطبيق الويب — مرجع وليس بياناً حياً","Original web diagram — reference, not live state"),style=MaterialTheme.typography.bodySmall)
        Button(enabled=!importing,onClick={picker.launch(arrayOf("application/pdf"))}){Text(if(guide)tr("استيراد الدليل PDF (مرة واحدة)","Import guide PDF once")else tr("استبدال المخطط PDF","Replace diagram PDF"))}
        if(!guide&&uri!="asset:diagram.pdf")TextButton(enabled=!importing,onClick={
            importError=""
            if(!local.exists()||local.delete()){uri="asset:diagram.pdf";page=0;revision++}
            else importError=tr("تعذر الرجوع للمخطط الأصلي","Unable to restore the original diagram")
        }){Text(tr("المخطط الأصلي","Original diagram"))}
        if(guide&&local.exists())OutlinedButton(enabled=!importing,onClick={searchRequest="";searchOpen=true}){Text(tr("بحث في الدليل","Search guide"))}
        if(importing)CircularProgressIndicator()
        Row(Modifier.horizontalScroll(rememberScrollState())){
            TextButton(enabled=page>0,onClick={page--}){Text("◀")};TextButton(enabled=page+1<count,onClick={page++}){Text("▶")};TextButton(onClick={scale=(scale*1.25f).coerceAtMost(5f)}){Text("+")};TextButton(onClick={scale=(scale/1.25f).coerceAtLeast(1f)}){Text("−")};TextButton(onClick={scale=1f;x=0f;y=0f}){Text(tr("إعادة","Reset"))}
        }
        Text(if(count>0)("${page+1} / $count")else "—")
        Row(Modifier.horizontalScroll(rememberScrollState())){(1..4).forEach{i->TextButton(enabled=i<=count,onClick={page=i-1}){Text(tr("صفحة ","Page ")+i)}}}
        if(importError.isNotBlank())Text(importError,color=MaterialTheme.colorScheme.error)
        if(error.isNotBlank()){
            Text(error,color=MaterialTheme.colorScheme.error)
            TextButton(onClick={revision++}){Text(tr("إعادة المحاولة","Retry"))}
        }
        var jump by remember{mutableStateOf("")}
        val target=pdfPageFromInput(jump,count)
        if(count>0)Row{
            OutlinedTextField(jump,{jump=it.take(8)},modifier=Modifier.weight(1f),singleLine=true,label={Text(tr("رقم الصفحة","Page number"))})
            TextButton(enabled=target!=null,onClick={target?.let{page=it}}){Text(tr("انتقال","Go"))}
        }
        val b=bitmap
        if(b!=null)Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().pointerInput(Unit){detectTransformGestures{_,pan,zoom,_->scale=(scale*zoom).coerceIn(1f,5f);x+=pan.x;y+=pan.y}}){Image(b.asImageBitmap(),null,Modifier.fillMaxSize().graphicsLayer(scaleX=scale,scaleY=scale,translationX=x,translationY=y))}
        else if(loading)CircularProgressIndicator()
        else if(uri==null&&guide)Text(tr("استورد نسخة PDF من الدليل الفني الخاص بك مرة واحدة.","Import your private guide PDF once."))
    }
}
