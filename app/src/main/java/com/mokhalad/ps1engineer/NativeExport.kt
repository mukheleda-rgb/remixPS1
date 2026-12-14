package com.mokhalad.ps1engineer

import android.content.Context
import android.content.Intent
import android.graphics.Color as Ink
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.*
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal object NativeExport {
    private fun csvCell(s:String):String {
        val safe=if(s.startsWith("=")||s.startsWith("+")||s.startsWith("@")||(s.startsWith("-")&&s.toDoubleOrNull()==null))"'"+s else s
        return "\""+safe.replace("\""," \"".trim()+"\"")+"\""
    }
    fun csv(report:ExportReport,out:OutputStream){
        out.writer(Charsets.UTF_8).apply{
            write("\uFEFF");write(csvCell(report.title)+"\n");write(csvCell(report.notes)+"\n")
            report.tables.forEach{t->write("\n"+csvCell(t.title)+"\n");write(t.headers.joinToString(","){csvCell(it)}+"\n");t.rows.forEach{write(it.joinToString(","){v->csvCell(v)}+"\n")}}
            flush()
        }
    }
    private fun xml(s:String)=s.filter{it=='\n'||it=='\r'||it=='\t'||it.code>=32}.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;")
    private fun col(i:Int):String {var n=i+1;var s="";while(n>0){n--;s=('A'+n%26)+s;n/=26};return s}
    fun xlsx(report:ExportReport,out:OutputStream){
        val tables=listOf(ExportTable("Report",listOf("Title","Notes"),listOf(listOf(report.title,report.notes))))+report.tables
        ZipOutputStream(out).use{z->
            fun put(name:String,body:String){z.putNextEntry(ZipEntry(name));z.write(body.toByteArray(Charsets.UTF_8));z.closeEntry()}
            val ns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
            val rel="http://schemas.openxmlformats.org/package/2006/relationships"
            val office="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
            put("[Content_Types].xml","<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"+tables.indices.joinToString(""){"<Override PartName=\"/xl/worksheets/sheet"+(it+1)+".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"}+"</Types>")
            put("_rels/.rels","<Relationships xmlns=\""+rel+"\"><Relationship Id=\"rId1\" Type=\""+office+"/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>")
            put("xl/workbook.xml","<workbook xmlns=\""+ns+"\" xmlns:r=\""+office+"\"><sheets>"+tables.mapIndexed{i,t->"<sheet name=\""+xml((""+(i+1)+" "+t.title).replace(Regex("[\\\\/:?*\\[\\]]")," ").take(31))+"\" sheetId=\""+(i+1)+"\" r:id=\"rId"+(i+1)+"\"/>"}.joinToString("")+"</sheets></workbook>")
            put("xl/_rels/workbook.xml.rels","<Relationships xmlns=\""+rel+"\">"+tables.indices.joinToString(""){"<Relationship Id=\"rId"+(it+1)+"\" Type=\""+office+"/worksheet\" Target=\"worksheets/sheet"+(it+1)+".xml\"/>"}+"</Relationships>")
            tables.forEachIndexed{i,t->
                val body=buildString{append("<worksheet xmlns=\""+ns+"\"><sheetData>");(listOf(t.headers)+t.rows).forEachIndexed{r,row->append("<row r=\""+(r+1)+"\">");row.forEachIndexed{c,v->val ref=col(c)+(r+1);if(r>0&&v.toDoubleOrNull()?.isFinite()==true)append("<c r=\""+ref+"\"><v>"+v+"</v></c>")else append("<c r=\""+ref+"\" t=\"inlineStr\"><is><t xml:space=\"preserve\">"+xml(v)+"</t></is></c>")};append("</row>")};append("</sheetData></worksheet>")}
                put("xl/worksheets/sheet"+(i+1)+".xml",body)
            }
        }
    }
    fun pdf(report:ExportReport,out:OutputStream,a3:Boolean){
        val w=if(a3)1191 else 842;val h=if(a3)842 else 595
        val pdf=PdfDocument();val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{textSize=10f;color=Ink.BLACK}
        var pageNo=0
        fun page(title:String,headers:List<String>,rows:List<List<String>>,notesPage:Boolean=false){
            val page=pdf.startPage(PdfDocument.PageInfo.Builder(w,h,++pageNo).create());val c=page.canvas
            paint.color=Ink.rgb(23,36,58);paint.textSize=16f;c.drawText(report.title.take(90),24f,28f,paint)
            paint.textSize=11f;c.drawText(title.take(110),24f,48f,paint)
            val cw=(w-48f)/headers.size.coerceAtLeast(1);val rh=22f
            fun line(values:List<String>,y:Float,head:Boolean){
                values.forEachIndexed{i,v->val x=24f+i*cw;paint.color=if(head)Ink.rgb(224,233,243)else Ink.WHITE;c.drawRect(x,y,x+cw,y+rh,paint);paint.color=Ink.LTGRAY;paint.style=Paint.Style.STROKE;c.drawRect(x,y,x+cw,y+rh,paint);paint.style=Paint.Style.FILL;paint.color=Ink.BLACK;paint.textSize=9f
                    val text=if(notesPage&&!head)v else v.take(paint.breakText(v,true,(cw-6).coerceAtLeast(1f),null));c.drawText(text,x+3,y+14,paint)}
            }
            line(headers,60f,true);rows.forEachIndexed{i,r->line(r,82f+i*rh,false)}
            paint.color=Ink.DKGRAY;paint.textSize=9f;c.drawText("Page "+pageNo+" | Legacy calculations - verify before operational use",24f,h-18f,paint);pdf.finishPage(page)
        }
        try{
            val maxCols=if(a3)14 else 10;val maxRows=((h-120)/22).coerceAtLeast(1)
            paint.textSize=9f
            val notePages=pdfNotePages(report.notes,maxRows){line,start->
                paint.breakText(line,start,line.length,true,w-54f,null)
            }
            notePages.forEachIndexed{index,rows->
                val title=if(index==0)"Report information" else "Report information (continued)"
                page(title,listOf("Notes"),rows.map{listOf(it)},notesPage=true)
            }
            report.tables.forEach{t->
                val rest=(1 until t.headers.size).toList()
                val groups=if(rest.isEmpty())listOf(emptyList())else rest.chunked(maxCols-1)
                groups.forEach{g->val cols=listOf(0)+g;val chunks=t.rows.chunked(maxRows).ifEmpty{listOf(emptyList())};chunks.forEach{rs->page(t.title,cols.map{t.headers[it]},rs.map{r->cols.map{r.getOrElse(it){""}}})}}
            }
            pdf.writeTo(out)
        }finally{pdf.close()}
    }
    fun write(format:String,report:ExportReport,out:OutputStream,a3:Boolean){when(format){"pdf"->pdf(report,out,a3);"xlsx"->xlsx(report,out);else->csv(report,out)}}
    fun mime(format:String)=when(format){"pdf"->"application/pdf";"xlsx"->"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";else->"text/csv"}
}
@Composable internal fun ExportActions(ar:Boolean,report:ExportReport?){
    val ctx=LocalContext.current;val scope=rememberCoroutineScope()
    var message by remember{mutableStateOf("")};var a3 by remember{mutableStateOf(false)}
    var pending by remember{mutableStateOf<ExportReport?>(null)};var format by remember{mutableStateOf("pdf")};var busy by remember{mutableStateOf(false)}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){r->
        val uri=r.data?.data;val data=pending;val f=format;val large=a3
        if(uri!=null&&data!=null){busy=true;scope.launch{try{withContext(Dispatchers.IO){ctx.contentResolver.openOutputStream(uri)?.use{NativeExport.write(f,data,it,large)}?:error("No output")};message=if(ar)"تم الحفظ" else "Saved"}catch(e:Exception){message=if(ar)"تعذر التصدير" else "Export failed"}finally{busy=false;pending=null}}}
    }
    fun save(f:String){if(report==null)return;pending=report;format=f;picker.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(NativeExport.mime(f)).putExtra(Intent.EXTRA_TITLE,"PS1-report."+f))}
    Row{FilterChip(selected=!a3,onClick={a3=false},label={Text("A4")});Spacer(Modifier.width(6.dp));FilterChip(selected=a3,onClick={a3=true},label={Text("A3")})}
    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("pdf","xlsx","csv").forEach{f->OutlinedButton(enabled=report!=null&&!busy,onClick={save(f)},contentPadding=PaddingValues(8.dp)){Text(f.uppercase())}}}
    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
        TextButton(enabled=report!=null&&!busy,onClick={val data=report?:return@TextButton;busy=true;scope.launch{try{val file=withContext(Dispatchers.IO){val dir=File(ctx.cacheDir,"exports").apply{mkdirs()};File(dir,"PS1-"+System.currentTimeMillis()+".pdf").also{it.outputStream().use{o->NativeExport.pdf(data,o,a3)}}};val uri=FileProvider.getUriForFile(ctx,ctx.packageName+".exports",file);ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),null))}catch(e:Exception){message=if(ar)"تعذرت المشاركة" else "Share failed"}finally{busy=false}}}){Text(if(ar)"مشاركة PDF" else "Share PDF")}
        TextButton(enabled=report!=null&&!busy,onClick={val data=report?:return@TextButton;val large=a3;val pm=ctx.getSystemService(Context.PRINT_SERVICE) as PrintManager;pm.print("PS1 report",object:PrintDocumentAdapter(){
            override fun onLayout(old:PrintAttributes?,new:PrintAttributes?,cancel:CancellationSignal?,cb:LayoutResultCallback?,extras:Bundle?){if(cancel?.isCanceled==true)cb?.onLayoutCancelled()else cb?.onLayoutFinished(PrintDocumentInfo.Builder("PS1.pdf").setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build(),true)}
            override fun onWrite(pages:Array<out android.print.PageRange>?,destination:ParcelFileDescriptor?,cancel:CancellationSignal?,cb:WriteResultCallback?){try{if(cancel?.isCanceled==true){cb?.onWriteCancelled();return};checkNotNull(destination);FileOutputStream(destination.fileDescriptor).use{NativeExport.pdf(data,it,large)};cb?.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))}catch(e:Exception){cb?.onWriteFailed(e.message)}}
        },PrintAttributes.Builder().setMediaSize((if(large)PrintAttributes.MediaSize.ISO_A3 else PrintAttributes.MediaSize.ISO_A4).asLandscape()).build())}){Text(if(ar)"طباعة" else "Print")}
    }
    if(message.isNotBlank())Text(message)
}
