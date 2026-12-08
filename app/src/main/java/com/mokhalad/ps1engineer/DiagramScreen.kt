package com.mokhalad.ps1engineer
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable internal fun DiagramScreen(ar:Boolean,initialPage:Int,modifier:Modifier=Modifier){
    fun tr(a:String,e:String)=if(ar)a else e
    val ctx=LocalContext.current;val prefs=remember{ctx.getSharedPreferences("local_diagram",0)}
    var uri by remember{mutableStateOf(prefs.getString("uri",null))}
    var page by remember(initialPage){mutableIntStateOf((initialPage-1).coerceAtLeast(0))}
    var count by remember{mutableIntStateOf(0)};var bitmap by remember{mutableStateOf<Bitmap?>(null)};var error by remember{mutableStateOf("")}
    var scale by remember{mutableFloatStateOf(1f)};var x by remember{mutableFloatStateOf(0f)};var y by remember{mutableFloatStateOf(0f)}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){u->if(u!=null){runCatching{ctx.contentResolver.takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION)};uri=u.toString();prefs.edit().putString("uri",uri).apply();page=0}}
    LaunchedEffect(uri,page){
        bitmap=null;error="";scale=1f;x=0f;y=0f
        val s=uri
        if(s!=null)try{
            val rendered=withContext(Dispatchers.IO){
                ctx.contentResolver.openFileDescriptor(Uri.parse(s),"r")!!.use{fd->PdfRenderer(fd).use{r->val n=r.pageCount;require(n>0);val i=page.coerceIn(0,n-1);r.openPage(i).use{p->val ratio=(1800f/maxOf(p.width,p.height)).coerceAtMost(3f);val b=Bitmap.createBitmap((p.width*ratio).toInt().coerceAtLeast(1),(p.height*ratio).toInt().coerceAtLeast(1),Bitmap.Config.ARGB_8888);b.eraseColor(android.graphics.Color.WHITE);p.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);Triple(b,n,i)}}}
            }
            count=rendered.second;page=rendered.third;bitmap=rendered.first
        }catch(e:Exception){error=tr("تعذر فتح PDF؛ اختر الملف من جديد","Unable to open PDF; select it again")}
    }
    Column(modifier,verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text(tr("مخطط مرجعي محلي، وليس بياناً حياً لحالة المعدات.","Local reference diagram, not live equipment state."),style=MaterialTheme.typography.bodySmall)
        Button(onClick={picker.launch(arrayOf("application/pdf"))}){Text(tr("فتح مخطط PDF من الهاتف","Open local PDF diagram"))}
        Row(Modifier.horizontalScroll(rememberScrollState())){
            TextButton(enabled=page>0,onClick={page--}){Text("◀")};TextButton(enabled=page+1<count,onClick={page++}){Text("▶")};TextButton(onClick={scale=(scale*1.25f).coerceAtMost(5f)}){Text("+")};TextButton(onClick={scale=(scale/1.25f).coerceAtLeast(1f)}){Text("−")};TextButton(onClick={scale=1f;x=0f;y=0f}){Text(tr("إعادة","Reset"))}
        }
        Text(if(count>0)("${page+1} / $count")else "—")
        Row(Modifier.horizontalScroll(rememberScrollState())){(1..4).forEach{i->TextButton(enabled=i<=count,onClick={page=i-1}){Text(tr("صفحة ","Page ")+i)}}}
        if(error.isNotBlank())Text(error)
        val b=bitmap
        if(b!=null)Box(Modifier.weight(1f).fillMaxWidth().pointerInput(Unit){detectTransformGestures{_,pan,zoom,_->scale=(scale*zoom).coerceIn(1f,5f);x+=pan.x;y+=pan.y}}){Image(b.asImageBitmap(),null,Modifier.fillMaxSize().graphicsLayer(scaleX=scale,scaleY=scale,translationX=x,translationY=y))}
        else Text(tr("اختر نسخة المخطط المعتمدة من جهازك.","Choose an approved diagram copy from your device."))
    }
}
