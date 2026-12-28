package studio.wavefold

import android.app.*
import android.content.*
import android.net.Uri
import kotlinx.coroutines.*
import javax.net.ssl.HttpsURLConnection
import android.os.SystemClock
import androidx.compose.runtime.*

class CancelDownload:BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent){
        val bot=(context.applicationContext as Wave).bot
        val key=intent.data?.schemeSpecificPart ?: return
        if(key=="all")bot.cancelDownloads() else bot.cancelDownloads(key)
    }
}

class DownloadService:Service(){
    private val app get()=application as Wave
    override fun onBind(intent:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        val state=app.bot.transfers
        startForeground(Transfers.ID,state.notification())
        if(state.track==null)stopSelf(startId)
        return START_NOT_STICKY
    }
    override fun onTimeout(startId:Int,fgsType:Int){
        app.bot.pauseWorker()
        stopSelf(startId)
    }
}

class Transfers(private val app:Wave){
    companion object { const val ID=57 }
    private val manager=app.getSystemService(NotificationManager::class.java)
    private val service=Intent(app,DownloadService::class.java)
    private var lastUpdate=0L
    var track by mutableStateOf<Track?>(null)
        private set
    var percent by mutableIntStateOf(-1)
        private set

    init {
        manager.createNotificationChannel(NotificationChannel("downloads","Downloads",NotificationManager.IMPORTANCE_LOW))
    }

    private fun cancel(key:String,label:String):Notification.Action {
        val intent=Intent(app,CancelDownload::class.java).setData(Uri.fromParts("wavefold",key,null))
        val action=PendingIntent.getBroadcast(app,0,intent,PendingIntent.FLAG_IMMUTABLE)
        return Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(app,android.R.drawable.ic_delete),label,action).build()
    }

    fun notification():Notification {
        val current=track
        val open=Intent(app,MainActivity::class.java).setAction("downloads").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val label=if(app.persian)"در حال دانلود" else "Downloading"
        val text=if(percent<0)label else "$label · $percent%"
        return Notification.Builder(app,"downloads")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentIntent(PendingIntent.getActivity(app,0,open,PendingIntent.FLAG_IMMUTABLE))
            .setContentTitle(current?.title ?: "Wavefold").setContentText(text)
            .setOnlyAlertOnce(true).setOngoing(true).setShowWhen(false)
            .setProgress(100,percent.coerceAtLeast(0),percent<0)
            .apply {
                if(current!=null)addAction(cancel(current.key,if(app.persian)"لغو آهنگ" else "Cancel track"))
                addAction(cancel("all",if(app.persian)"لغو همه" else "Cancel all"))
            }.build()
    }
    @Volatile var connection:HttpsURLConnection?=null
    fun cancelCurrent(){
        val active=connection
        if(active!=null)app.scope.launch(Dispatchers.IO){runCatching { active.disconnect() }}
        track=null
        manager.cancel(ID)
    }
    private var started=false
    fun begin(t:Track){
        track=t
        percent=-1
        lastUpdate=0L
        if(started){
            manager.notify(ID,notification())
            return
        }
        try {
            app.startForegroundService(service)
            started=true
        }
        catch(e:IllegalStateException){ manager.notify(ID,notification()) }
    }
    fun update(t:Track,value:Int){
        if(t!=track || value==percent)return
        percent=value
        val now=SystemClock.elapsedRealtime()
        if(now-lastUpdate>=450){
            lastUpdate=now
            manager.notify(ID,notification())
        }
    }
    fun end(){
        track=null
        percent=-1
        if(started)app.stopService(service)
        started=false
        manager.cancel(ID)
    }
}
