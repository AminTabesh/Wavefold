package studio.wavefold

import android.app.*
import android.content.*
import android.media.*
import android.media.session.*
import android.net.Uri
import android.os.PowerManager
import kotlinx.coroutines.*

class AudioService:Service() {
    private val app get()=application as Wave
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private lateinit var session:MediaSession
    private val audio by lazy {getSystemService(AudioManager::class.java)}
    private var player:MediaPlayer?=null
    private var prepare:Job?=null
    private var resume=false
    private var sleepJob:Job?=null
    private var target:Int?=null
    private var sentSeek=0
    fun sleep(minutes:Int){
        sleepJob?.cancel()
        app.sleepUntil=0L
        if(minutes<=0)return
        app.sleepUntil=android.os.SystemClock.elapsedRealtime()+minutes*60000L
        sleepJob=scope.launch {
            delay(minutes*60000L)
            app.sleepUntil=0L
            pause()
        }
    }

    fun volume(value:Float){
        app.volume=value.coerceIn(0f,1f)
        if(!app.loading)player?.setVolume(app.volume,app.volume)
    }

    fun speed(rate:Float){
        if(app.playing){
            try {
                player?.let { it.playbackParams=it.playbackParams.setSpeed(rate) }
            } catch(e:RuntimeException){
                app.notifyUser(if(app.persian)"تغییر سرعت ممکن نیست" else "Speed unavailable for this track")
                return
            }
        }
        app.speed=rate
        publish()
    }
    private val attrs=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val focus=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attrs)
        .setOnAudioFocusChangeListener { change ->
            when(change){
                AudioManager.AUDIOFOCUS_GAIN -> if(resume)startAudio()
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> if(app.playing){pause();resume=true}
                AudioManager.AUDIOFOCUS_LOSS -> pause()
            }
        }.build()
    private val noisy=object:BroadcastReceiver(){
        override fun onReceive(context:Context,intent:Intent){pause()}
    }
    override fun onBind(intent:Intent?)=null
    override fun onCreate(){
        super.onCreate()
        app.service=this
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("play","Playback",NotificationManager.IMPORTANCE_LOW))
        session=MediaSession(this,"Wavefold")
        session.setCallback(object:MediaSession.Callback(){
            override fun onPlay()=startAudio()
            override fun onPause()=pause()
            override fun onSkipToNext()=move(1)
            override fun onSkipToPrevious()=move(-1)
            override fun onSeekTo(pos:Long)=seek(pos.toInt())
            override fun onStop()=finishPlayback()
        })
        session.isActive=true
        registerReceiver(noisy,IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        scope.launch {
            while(isActive) {
                if(app.playing && !app.seeking) app.position=player?.currentPosition ?: 0
                delay(if(app.playing)80L else 180L)
            }
        }
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        when(intent?.action){
            "start"->load()
            "next"->move(1)
            "prev"->move(-1)
            "toggle"->toggle()
            "stop"->finishPlayback()
        }
        if(app.current==null)stopSelf()
        return START_NOT_STICKY
    }
    private fun publish(){
        val t=app.current ?: return
        val status=when {
            app.loading -> PlaybackState.STATE_BUFFERING
            app.playing -> PlaybackState.STATE_PLAYING
            else -> PlaybackState.STATE_PAUSED
        }
        session.setPlaybackState(PlaybackState.Builder().setState(status,app.position.toLong(),if(app.playing)app.speed else 0f)
            .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_SEEK_TO or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_STOP).build())
        session.setMetadata(MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,t.title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST,t.artist).putLong(MediaMetadata.METADATA_KEY_DURATION,app.duration.toLong()).build())
        fun action(key:String,icon:Int)=Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this,icon),key,
            PendingIntent.getService(this,0,Intent(this,AudioService::class.java).setAction(key),PendingIntent.FLAG_IMMUTABLE)).build()
        val open=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE)
        session.setSessionActivity(open)
        val n=Notification.Builder(this,"play").setContentTitle(t.title).setContentText(if(app.loading)translate("Preparing audio…",app.persian) else t.artist)
            .setContentIntent(open).setSmallIcon(android.R.drawable.ic_media_play)
            .addAction(action("prev",android.R.drawable.ic_media_previous))
            .addAction(action("toggle",if(app.playing)android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play))
            .addAction(action("next",android.R.drawable.ic_media_next)).addAction(action("stop",android.R.drawable.ic_menu_close_clear_cancel))
            .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0,1,2)).build()
        startForeground(1,n)
    }
    private fun load(){
        val t=app.current ?: return
        prepare?.cancel()
        player?.release()
        player=null
        resume=false
        app.loading=true
        app.playing=false
        app.seeking=false
        target=null
        app.position=0
        app.duration=t.seconds*1000
        publish()
        prepare=scope.launch {
            try {
                val uri=when{
                    t.bot -> app.bot.playback(t)
                    t.demo -> withContext(Dispatchers.IO){app.soundscape(t.key.last().digitToInt())}
                    t.source!=0L -> app.telegram.audio(t)
                    else -> Uri.parse(t.key)
                }
                val p=MediaPlayer()
                player=p
                p.setAudioAttributes(attrs)
                p.setWakeMode(this@AudioService,PowerManager.PARTIAL_WAKE_LOCK)
                p.setOnPreparedListener {
                    if(player===it){
                        app.duration=it.duration.coerceAtLeast(0)
                        app.loading=false
                        volume(app.volume)
                        startAudio()
                    }
                }
                p.setOnSeekCompleteListener { active->
                    if(active!==player)return@setOnSeekCompleteListener
                    val latest=target
                    if(latest!=null && latest!=sentSeek){
                        sendSeek(active,latest)
                    }else{
                        target=null
                        app.seeking=false
                    }
                }
                p.setOnCompletionListener {
                    if(player===it) {
                        when(playbackAfterEnd(app.repeat,app.current==app.queue.lastOrNull())){
                            "replay"->{seek(0);startAudio()}
                            "pause"->{pause();seek(0)}
                            else->move(1)
                        }
                    }
                }
                p.setOnErrorListener { failed,_,_->
                    if(player===failed){app.notifyUser("Can't play this audio file");finishPlayback()}
                    true
                }
                p.setDataSource(this@AudioService,uri)
                p.prepareAsync()
            } catch(e:Exception) {
                if(isActive){app.notifyUser(if(t.bot)app.bot.message(e) else "Audio unavailable");finishPlayback()}
            }
        }
    }
    private fun startAudio(){
        val p=player ?: return
        if(app.loading)return
        resume=false
        if(audio.requestAudioFocus(focus)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED){
            p.start()
            app.playing=true
            if(app.speed!=1f || runCatching {p.playbackParams.speed}.getOrDefault(1f)!=1f){
                runCatching { p.playbackParams=p.playbackParams.setSpeed(app.speed) }.onFailure { app.speed=1f }
            }
        } else app.notifyUser("Another app has audio focus")
        publish()
    }
    private fun pause(){
        resume=false
        if(app.loading){finishPlayback();return}
        if(app.playing)player?.pause()
        app.playing=false
        publish()
    }
    fun toggle(){if(app.playing || app.loading)pause() else startAudio()}
    private fun sendSeek(active:MediaPlayer,ms:Int){
        sentSeek=ms
        try {
            active.seekTo(ms.toLong(),MediaPlayer.SEEK_CLOSEST)
        } catch(e:IllegalStateException) {
            app.seeking=false
            target=null
        }
    }
    fun seek(ms:Int){
        val active=player ?: return
        if(app.loading)return
        app.position=ms.coerceIn(0,app.duration)
        target=app.position
        if(!app.seeking){
            app.seeking=true
            sendSeek(active,app.position)
        }
        publish()
    }
    fun move(delta:Int){
        val q=app.queue
        if(q.isEmpty())return
        if(delta!=0)app.direction=delta
        app.current=q.nextItem(app.current,delta)
        load()
    }
    fun finishPlayback(){
        sleep(0)
        prepare?.cancel()
        player?.release()
        player=null
        app.current=null
        app.playing=false
        app.loading=false
        audio.abandonAudioFocusRequest(focus)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
    override fun onDestroy(){
        scope.cancel()
        unregisterReceiver(noisy)
        session.release()
        audio.abandonAudioFocusRequest(focus)
        player?.release()
        if(app.service===this){
            app.sleepUntil=0
            app.service=null
            app.playing=false
            app.loading=false
            app.current=null
        }
        super.onDestroy()
    }
}
