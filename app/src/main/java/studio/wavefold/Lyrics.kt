package studio.wavefold

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder
import javax.net.ssl.HttpsURLConnection
import kotlin.math.abs

data class Verse(val ms:Int,val words:String)

private val stamp=Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
fun parseLyrics(timed:String,plain:String):List<Verse>{
    val lines=timed.lines().flatMap { row->
        val words=row.replace(stamp,"").trim()
        if(words.isEmpty())return@flatMap emptyList()
        stamp.findAll(row).map { match->
            val (minutes,seconds,fraction)=match.destructured
            Verse(minutes.toInt()*60000+seconds.toInt()*1000+fraction.padEnd(3,'0').toInt(),words)
        }.toList()
    }
    if(lines.isNotEmpty())return lines.sortedBy {it.ms}
    return plain.lines().filter {it.isNotBlank()}.map { Verse(-1,it) }
}

private fun fetch(path:String):String{
    val connection=URL("https://lrclib.net/api/$path").openConnection() as HttpsURLConnection
    return try {
        connection.setRequestProperty("User-Agent","Wavefold/0.5 (Android music player)")
        connection.connectTimeout=9000
        connection.readTimeout=12000
        connection.instanceFollowRedirects=false
        connection.inputStream.bufferedReader().use {it.readText()}
    }finally {connection.disconnect()}
}

private fun JSONObject.field(name:String)=if(isNull(name))"" else optString(name)
internal fun matchLyrics(rows:JSONArray,track:Track):JSONObject?{
    fun normalized(text:String)=text.searchKey().filter(Char::isLetterOrDigit)
    val title=normalized(track.title)
    return List(rows.length()){rows.getJSONObject(it)}.filter {
        normalized(it.field("trackName"))==title &&
            (track.seconds==0 || it.optInt("duration")==0 || abs(it.optInt("duration")-track.seconds)<12)
    }.minByOrNull {
        abs(it.optInt("duration")-track.seconds)+(if(it.field("syncedLyrics").isBlank())3 else 0)+
            (if(normalized(it.field("artistName"))==normalized(track.artist))0 else 20)
    }
}

private val lyricCache by lazy {android.util.LruCache<String,List<Verse>>(12)}
private suspend fun lookup(t:Track):List<Verse> = withContext(Dispatchers.IO){
    fun encode(value:String)=URLEncoder.encode(value,"UTF-8")
    val raw=t.title.replace(Regex("""(?i)\.(mp3|m4a|flac|ogg|wav|aac)$"""),"")
    val artist=t.artist.takeUnless{it.isBlank() || it in listOf("On this device","Telegram") || t.source!=0L}
    val title=if(artist==null)raw.substringAfter(" - ") else raw
    val knownArtist=artist ?: raw.substringBefore(" - ","").takeIf{it.isNotBlank()}
    val query="track_name="+encode(title)+(knownArtist?.let{"&artist_name="+encode(it)} ?: "")
    val results=JSONArray(fetch("search?$query"))
    val target=t.copy(title=title)
    val result=matchLyrics(results,target) ?: return@withContext emptyList()
    ensureActive()
    val record=if(!result.has("syncedLyrics") && !result.has("plainLyrics"))fetch("get/"+result.getLong("id")).let(::JSONObject) else result
    parseLyrics(record.field("syncedLyrics"),record.field("plainLyrics"))
}

@Composable fun Lyrics(app:Wave,t:Track){
    if(!app.lyricsEnabled || t.demo)return
    var retry by remember(t.key){mutableIntStateOf(0)}
    var failed by remember(t.key){mutableStateOf(false)}
    var lines by remember(t.key){mutableStateOf(lyricCache.get(t.key))}
    LaunchedEffect(t.key,app.offline,retry){
        if(app.offline || lines!=null)return@LaunchedEffect
        failed=false
        delay(500)
        try {
            val result=lookup(t)
            lines=result
            if(result.isNotEmpty())lyricCache.put(t.key,result)
        }catch(e:CancellationException){throw e}
        catch(e:Exception){failed=true}
    }
    var style by remember{mutableStateOf(false)}
    var offset by remember{mutableIntStateOf(app.storage.getInt("lyricOffset",0))}
    var size by remember{mutableIntStateOf(app.storage.getInt("lyricSize",23))}
    var center by remember{mutableStateOf(app.storage.getBoolean("lyricCenter",false))}
    var mint by remember{mutableStateOf(app.storage.getBoolean("lyricMint",false))}
    LaunchedEffect(offset,size,center,mint){app.storage.edit().putInt("lyricOffset",offset).putInt("lyricSize",size).putBoolean("lyricCenter",center).putBoolean("lyricMint",mint).apply()}
    val verses=lines
    val fa=app.persian
    val timed=verses?.firstOrNull()?.ms?.let{it>=0}==true
    Column(Modifier.fillMaxWidth().background(Color(0xff174b36),RoundedCornerShape(24.dp)).padding(20.dp)){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
            Text(if(fa)"متن آهنگ" else "Lyrics",fontWeight=FontWeight.Bold,fontSize=18.sp)
            Text("LRCLIB  ·  Aa",Modifier.clickable{style=!style}.padding(6.dp),color=Sea)
        }
        if(style){
            Text("$size sp")
            Slider(size.toFloat(),{size=it.toInt()},valueRange=14f..36f)
            Text("$offset ms")
            Slider(offset.toFloat(),{offset=it.toInt()},valueRange=-5000f..5000f,steps=99)
            Row{TextButton({center=!center}){Text("Alignment")};TextButton({mint=!mint}){Text("Color")};TextButton({offset=0}){Text("Sync 0")}}
        }
        Spacer(Modifier.height(14.dp))
        if(verses.isNullOrEmpty()){
            when {
                app.offline->Text(if(fa)"در حالت آفلاین" else "Offline")
                failed->TextButton({retry++}){Text(if(fa)"تلاش دوباره" else "Retry lyrics search")}
                verses==null->LinearProgressIndicator(Modifier.fillMaxWidth())
                else->Text(if(fa)"متنی یافت نشد" else "No matching lyrics")
            }
        }else{
            val listState=rememberLazyListState()
            val active by remember(verses){derivedStateOf {
                if(timed)verses.indexOfLast {it.ms<=app.position+offset} else -1
            }}
            LaunchedEffect(active){
                if(active>=0)listState.animateScrollToItem((active-1).coerceAtLeast(0))
            }
            LazyColumn(Modifier.heightIn(max=340.dp),state=listState){
                itemsIndexed(verses){index,line->
                    val color by animateColorAsState(if(!timed || index==active)(if(mint)Green else Pearl) else if(index<active)Sea else Pearl.copy(.55f),label="Line")
                    val rtl=line.words.any{it in '؀'..'ۿ' && it.isLetter()}
                    Text(line.words,Modifier.fillMaxWidth().clickable(enabled=timed){app.service?.seek((line.ms-offset).coerceAtLeast(0))}.padding(vertical=7.dp),
                        style=LocalTextStyle.current.copy(textDirection=if(rtl)androidx.compose.ui.text.style.TextDirection.Rtl else androidx.compose.ui.text.style.TextDirection.ContentOrLtr),
                        textAlign=if(center)androidx.compose.ui.text.style.TextAlign.Center else if(rtl)androidx.compose.ui.text.style.TextAlign.Right else androidx.compose.ui.text.style.TextAlign.Left,fontSize=size.sp,lineHeight=(size+9).sp,fontWeight=FontWeight.Bold,color=color)
                }
            }
        }
    }
}
