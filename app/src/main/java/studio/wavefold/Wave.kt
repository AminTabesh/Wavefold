package studio.wavefold

import android.app.Application
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import org.json.*
import java.io.File
import kotlin.math.*

data class Track(val key:String, val title:String, val artist:String, val seconds:Int, val source:Long=0, val fileId:String="", val bytes:Long=0, val fileName:String="",val album:String="",val edited:Boolean=false,val document:Boolean?=null) {
    val oversized get()=bot && bytes>20L*1024*1024
    val bot get() = key.startsWith("bot:")
    val demo get() = key.startsWith("demo:")
    fun json() = JSONArray(listOf(key,title,artist,seconds,source,fileId,bytes,fileName,album,edited,document))
}

fun JSONArray.rows() = List(length()) { getJSONArray(it) }
val samples = listOf("Midnight tide","Soft rain","Alpine air","Pink horizon","Breakwater").mapIndexed { i,t ->
    Track("demo:$i",t,"Wavefold • Soundscapes",30)
}

class Wave : Application() {
    val scope = CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    val storage by lazy { getSharedPreferences("wave", MODE_PRIVATE) }
    var artVersion by mutableIntStateOf(0)
    var shuffleCover by mutableStateOf(true)
    var glass by mutableStateOf(true)
    var glassCover by mutableStateOf<android.graphics.Bitmap?>(null)
    var dynamicColor by mutableStateOf(false)
    var artColor by mutableStateOf<Pair<String,androidx.compose.ui.graphics.Color>?>(null)
    var tint by mutableStateOf<Pair<String,androidx.compose.ui.graphics.Color>?>(null)
    val matches by lazy { LocalMatches(this) }
    val transfer by lazy { LibraryTransfer(this) }
    val bot by lazy { Bot(this) }
    var showDownloads by mutableStateOf(false)
    var direction by mutableIntStateOf(1)
    var volume by mutableFloatStateOf(1f)
    var speed by mutableFloatStateOf(1f)
    var sleepUntil by mutableLongStateOf(0L)
    var seeking by mutableStateOf(false)
    var lyricsEnabled by mutableStateOf(false)
    var persian by mutableStateOf(false)
    var offline by mutableStateOf(false)
    val telegram by lazy { Telegram(this) }
    var songs by mutableStateOf(listOf<Track>())
    var lists by mutableStateOf(mapOf<String,List<String>>())
    var sources by mutableStateOf(mapOf<Long,String>())
    var showDemo by mutableStateOf(true)
    var originalQueue=listOf<Track>()
    var queue by mutableStateOf(listOf<Track>())
    var current by mutableStateOf<Track?>(null)
    var playing by mutableStateOf(false)
    var loading by mutableStateOf(false)
    var position by mutableIntStateOf(0)
    var duration by mutableIntStateOf(0)
    var repeat by mutableIntStateOf(0)
    var shuffle by mutableStateOf(false)
    var service:AudioService?=null
    var importing by mutableStateOf(false)

    override fun onCreate() {
        super.onCreate()
        shuffleCover=storage.getBoolean("shuffleCover",true)
        glass=storage.getBoolean("glass",true)
        dynamicColor=storage.getBoolean("dynamicColor",false)
        lyricsEnabled=storage.getBoolean("lyrics",false)
        persian=storage.getBoolean("fa",false)
        offline=storage.getBoolean("offline",false)
        cacheDir.listFiles()?.filter {it.name.startsWith("bot-") && it.extension=="part"}?.forEach {it.delete()}
        fun read(k:String) = JSONArray(storage.getString(k,"[]")).rows()
        sources = read("sources").associate { it.getLong(0) to it.getString(1) }
        songs = read("tracks").map { Track(it.getString(0),it.getString(1),it.getString(2),it.getInt(3),it.getLong(4),it.optString(5,""),it.optLong(6),it.optString(7,""),it.optString(8,""),it.optBoolean(9),if(it.isNull(10))null else it.optBoolean(10)) }
        lists = mapOf("Favorites" to emptyList<String>()) + read("lists").associate {
            val ids=it.getJSONArray(1)
            it.getString(0) to List(ids.length()){i->ids.getString(i)}
        }
        showDemo=storage.getBoolean("demo",songs.isEmpty())
        scheduleSync()
        if (!offline && storage.getBoolean("connected",false)) telegram.start()
    }
    fun save() {
        storage.edit().putString("sources",JSONArray(sources.map { JSONArray(listOf(it.key,it.value)) }).toString())
            .putString("tracks",JSONArray(songs.map { it.json() }).toString())
            .putString("lists",JSONArray(lists.map { JSONArray().put(it.key).put(JSONArray(it.value)) }).toString())
            .putBoolean("demo",showDemo).apply()
    }
    fun notifyUser(s:String) = Toast.makeText(this,translate(s,persian),Toast.LENGTH_LONG).show()
    fun toggle(name:String,t:Track) {
        val old=lists[name].orEmpty()
        lists=lists+(name to old.toggleItem(t.key))
        if(name=="Favorites" && current?.key==t.key)refreshWidgets()
        if(name=="Favorites" && t.bot && bot.favorites && t.key !in old)bot.pin(listOf(t))
        save()
    }
    fun addToPlaylist(name:String,items:List<Track>){
        val existing=lists[name].orEmpty()
        val additions=items.filterNot { it.key in existing }
        lists=lists+(name to (existing+additions.map { it.key }).distinct())
        save()
        if(name=="Favorites" && bot.favorites)bot.pin(additions.filter { it.bot })
    }

    fun editQueue(items:List<Track>){
        val previous=queue
        val playingTrack=current
        queue=items.distinctBy { it.key }
        originalQueue=queue
        shuffle=false
        if(playingTrack!=null && queue.none { it.key==playingTrack.key }){
            val next=previous.drop(previous.indexOfFirst { it.key==playingTrack.key }+1)
                .firstOrNull { it in queue } ?: queue.firstOrNull()
            if(next!=null && (playing || loading)){
                play(queue,next)
            }else{
                service?.finishPlayback()
                current=null
            }
        }
    }

    fun enqueue(items:List<Track>,next:Boolean=false){
        val byKey=(items+queue).associateBy { it.key }
        val ordered=if(next) queue.map{it.key}.insertNext(items.map{it.key},current?.key)
            else (queue+items).map{it.key}.distinct()
        if(ordered!=queue.map{it.key})editQueue(ordered.map { byKey.getValue(it) })
    }

    fun removeTracks(filter:(Track)->Boolean) {
        val removed=songs.filter(filter).map { it.key }.toSet()
        for(key in removed){
            val directory=File(filesDir,"restored")
            val path=Uri.parse(key).path?.let{File(it)}
            if(path?.parentFile==directory)path.delete()
            offlineFile(directory,"art:$key").delete()
        }
        matches.forget(removed)
        storage.edit().apply{removed.forEach{remove("art:"+it)}}.apply()
        songs=songs.filterNot(filter)
        lists=lists.mapValues { it.value-removed }
        if(current?.key in removed) service?.finishPlayback()
        queue=queue.filterNot(filter)
        originalQueue=originalQueue.filterNot(filter)
        save()
    }
    fun playable(t:Track)=when {
        t.bot && t.fileId.isBlank()->bot.available(t)
        t.oversized->bot.available(t)
        offline->bot.available(t)
        else->true
    }
    fun play(items:List<Track>, t:Track, mix:Boolean=false) {
        if(t.oversized && !playable(t)){matches.prompt=t;return}
        shuffle=mix
        originalQueue=if(mix)items.filter(::playable) else items
        queue=if(mix)originalQueue.shuffleFrom(t) else items
        direction=1
        current=t
        startForegroundService(Intent(this,AudioService::class.java).setAction("start"))
    }
    fun importFiles(uris:List<Uri>) {
        if(uris.isEmpty() || importing) return
        importing=true
        scope.launch {
            val result=withContext(Dispatchers.IO) {
                uris.mapNotNull { uri -> runCatching {
                    contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    val m=MediaMetadataRetriever()
                    try {
                        m.setDataSource(this@Wave,uri)
                        fun tag(i:Int)=m.extractMetadata(i)?.takeIf { it.isNotBlank() }
                        require(tag(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)=="yes")
                        Track(uri.toString(),tag(MediaMetadataRetriever.METADATA_KEY_TITLE) ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Audio",
                            tag(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: "On this device",(tag(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.div(1000) ?: 0).toInt())
                    } finally { m.release() }
                }.getOrNull() }
            }
            if(result.size<uris.size) notifyUser("Some files could not be opened")
            if(result.isNotEmpty()) {
                bot.publisher.enqueue(result)
                songs=(result+songs).distinctBy { it.key }
                showDemo=false
                save()
                bot.sendPending()
            }
            importing=false
        }
    }
}

// Short, non-musical environmental noise studies for testing without a session.
fun Wave.soundscape(i:Int):Uri {
    val f=File(cacheDir,"coast-$i.wav")
    if(f.length()!=960044L) {
        val buf=java.nio.ByteBuffer.allocate(960044).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        fun ascii(s:String) { buf.put(s.toByteArray()) }
        ascii("RIFF"); buf.putInt(960036); ascii("WAVEfmt "); buf.putInt(16)
        buf.putShort(1);buf.putShort(1);buf.putInt(16000);buf.putInt(32000)
        buf.putShort(2);buf.putShort(16);ascii("data");buf.putInt(960000)
        val rng=java.util.Random(i.toLong())
        var low=0.0
        val smooth=listOf(.08,.52,.025,.18,.12)[i]
        repeat(480000) { j ->
            val t=j/16000.0
            low+=(rng.nextDouble()*2-1-low)*smooth
            val level=(.62+.26*sin(t*(.8+i*.23))+.1*sin(3.1*t))*minOf(1.0,t*3,(30-t)*3)
            buf.putShort((low*level*16000/sqrt(smooth*5)).toInt().coerceIn(-32000,32000).toShort())
        }
        f.writeBytes(buf.array())
    }
    return Uri.fromFile(f)
}
