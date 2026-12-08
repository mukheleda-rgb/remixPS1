package com.mokhalad.ps1engineer

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.work.*
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException

internal fun taskDue(date:String,today:LocalDate):Boolean =
    runCatching { !LocalDate.parse(date).isAfter(today) }.getOrDefault(false)

class TaskReminderWorker(context:Context, params:WorkerParameters):CoroutineWorker(context,params){
    override suspend fun doWork():Result {
        val ctx=applicationContext
        val prefs=ctx.getSharedPreferences("task_reminders",0)
        if(!prefs.getBoolean("enabled",false))return Result.success()
        if(Build.VERSION.SDK_INT>=33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return Result.success()
        return try {
            val today=LocalDate.now()
            val count=EngineerDatabase.get(ctx).records().pendingDatedTasks().count{taskDue(it.workDate,today)}
            val manager=ctx.getSystemService(NotificationManager::class.java)
            if(count==0){manager.cancel(200);return Result.success()}
            if(prefs.getString("lastDay","")==today.toString())return Result.success()
            val ar=ctx.getSharedPreferences("mira_appearance",0).getBoolean("ar",true)
            manager.createNotificationChannel(NotificationChannel("task_due","Task reminders",NotificationManager.IMPORTANCE_DEFAULT))
            val intent=PendingIntent.getActivity(ctx,0,Intent(ctx,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            manager.notify(200,Notification.Builder(ctx,"task_due")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("PS1 AI Engineer")
                .setContentText(if(ar)"لديك مهام مستحقة. افتح التطبيق للمراجعة." else "Tasks are due. Open the app to review.")
                .setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(intent).setAutoCancel(true).build())
            prefs.edit().putString("lastDay",today.toString()).apply()
            Result.success()
        }catch(e:CancellationException){throw e}catch(e:Exception){Result.retry()}
    }
}

@Composable
internal fun ReminderScreen(ar:Boolean,modifier:Modifier=Modifier){
    fun tr(a:String,e:String)=if(ar)a else e
    val ctx=LocalContext.current
    val prefs=remember{ctx.getSharedPreferences("task_reminders",0)}
    var enabled by remember{mutableStateOf(prefs.getBoolean("enabled",false))}
    var denied by remember{mutableStateOf(false)}
    fun change(value:Boolean){
        enabled=value
        prefs.edit().putBoolean("enabled",value).apply()
        val wm=WorkManager.getInstance(ctx)
        if(value)wm.enqueueUniquePeriodicWork("ps1-task-reminders",ExistingPeriodicWorkPolicy.KEEP,PeriodicWorkRequestBuilder<TaskReminderWorker>(1,TimeUnit.HOURS).build())
        else {wm.cancelUniqueWork("ps1-task-reminders");ctx.getSystemService(NotificationManager::class.java).cancel(200)}
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->denied=!granted;if(granted)change(true)}
    Column(modifier,verticalArrangement=Arrangement.spacedBy(12.dp)){
        Text(tr("تذكيرات المهام المحلية","Local task reminders"),style=MaterialTheme.typography.titleLarge)
        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
            Text(tr("تفعيل التذكيرات","Enable reminders"),Modifier.weight(1f))
            Switch(enabled,{value->
                if(value && Build.VERSION.SDK_INT>=33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else change(value)
            })
        }
        if(denied)Text(tr("لم يتم منح إذن الإشعارات","Notification permission not granted"))
        Text(tr("فحص دوري للمهام غير المكتملة المستحقة اليوم أو قبله. إشعار عام واحد يومياً، دون تفاصيل تشغيلية. توقيت الفحص تقريبي وليس إنذاراً ميدانياً.","Periodic check for incomplete tasks due today or earlier. One generic notification daily, without operational details. Timing is approximate, not a field alarm."))
        HorizontalDivider()
        LocalRecordsScreen("Alerts",ar,MaterialTheme.colorScheme.surface,1f,Modifier.weight(1f).fillMaxWidth())
    }
}
