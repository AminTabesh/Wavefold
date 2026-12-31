package studio.wavefold

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.*
import java.io.*
import java.util.UUID

private fun Wave.preferences()=JSONObject()
    .put("glass",glass).put("fa",persian).put("lyrics",lyricsEnabled)
    .put("shuffleCover",shuffleCover).put("dynamicColor",dynamicColor)
    .put("auto",bot.auto).put("favorites",bot.favorites).put("wifi",bot.wifi)
    .put("limit",bot.limit).put("syncHours",bot.syncHours).put("offline",offline).put("demo",showDemo)

private fun Wave.applyPreferences(settings:JSONObject) {
    val editor=storage.edit()
    fun flag(name:String,old:Boolean):Boolean {
        val value=settings.opt(name) as? Boolean ?: old
        editor.putBoolean(name,value)
        return value
    }
    glass=flag("glass",glass)
    persian=flag("fa",persian)
    lyricsEnabled=flag("lyrics",lyricsEnabled)
    shuffleCover=flag("shuffleCover",shuffleCover)
    dynamicColor=flag("dynamicColor",dynamicColor)
    offline=flag("offline",offline)
    showDemo=flag("demo",showDemo)
    bot.auto=settings.optBoolean("auto",bot.auto)
    bot.favorites=settings.optBoolean("favorites",bot.favorites)
    bot.wifi=settings.optBoolean("wifi",bot.wifi)
    settings.optInt("limit").takeIf{it in listOf(512,1024,2048,4096,5120)}?.let{bot.limit=it}
    editor.apply()
    if(offline)bot.pauseWorker()
    bot.interval(settings.optInt("syncHours",bot.syncHours).takeIf{it in intervals} ?: bot.syncHours)
    bot.settings()
}

private fun Wave.audioStream(t:Track):InputStream? {
    if(t.bot)bot.local(t)?.let{return it.inputStream()}
    val uri=when {
        t.bot->matches.uri(t)
        t.source==0L->Uri.parse(t.key)
        else->null
    } ?: return null
    return runCatching{contentResolver.openInputStream(uri)}.getOrNull()
}

private suspend fun Wave.exportLibrary(uri:Uri):Pair<Int,Int> {
    val items=songs
    val indexes=items.mapIndexed{i,t->t.key to i}.toMap()
    val playlists=lists.toList()+bot.channels.values.map{it.title to it.keys}
    val settings=preferences()
    return withContext(Dispatchers.IO) {
        val metadata=JSONObject().put("settings",settings).put("tracks",JSONArray(items.map{t->
            JSONObject().put("title",t.title).put("artist",t.artist).put("album",t.album)
                .put("seconds",t.seconds.coerceAtLeast(0)).put("edited",t.edited)
                .put("telegram",if(t.bot)"bot-"+t.key.removePrefix("bot:") else "")
        })).put("lists",JSONArray(playlists.map{(name,keys)->
            JSONObject().put("name",name).put("items",JSONArray(keys.mapNotNull{indexes[it]}))
        }))
        var count=0
        checkNotNull(contentResolver.openOutputStream(uri,"wt")).use { stream->
            val output=BackupWriter(stream,metadata.toString().toByteArray())
            for(t in items) {
                if(output.blob(audioStream(t)))count++
                val art=storage.getString("art:"+t.key,null)
                output.blob(art?.let{runCatching{contentResolver.openInputStream(Uri.parse(it))}.getOrNull()},true)
            }
            output.finish()
        }
        count to items.size
    }
}

private data class Imported(val track:Track,val digest:String?,val audio:File,val art:File)
private data class Archive(val tracks:List<Imported>,val lists:List<Pair<String,List<Int>>>,val settings:JSONObject)

private fun Wave.readArchive(uri:Uri,stage:File):Archive {
    checkNotNull(contentResolver.openInputStream(uri)).use { stream->
        val input=BackupReader(stream)
        val meta=JSONObject(input.metadata())
        val tracks=meta.getJSONArray("tracks")
        val entries=List(tracks.length()){i->
            val item=tracks.getJSONObject(i)
            val id=item.getString("telegram")
            require(id.isEmpty() || Regex("bot-[A-Za-z0-9_-]{1,200}").matches(id))
            val audio=File(stage,"audio$i")
            val digest=input.blob(audio)
            val art=File(stage,"art$i")
            input.blob(art,true)
            val key=if(id.isEmpty())"" else "bot:"+id.removePrefix("bot-")
            Imported(Track(key,item.getString("title"),item.getString("artist"),item.getInt("seconds"),
                album=item.getString("album"),edited=item.optBoolean("edited"),bytes=audio.length()),digest,audio,art)
        }
        input.verify()
        val lists=meta.getJSONArray("lists")
        return Archive(entries,List(lists.length()){i->
            val list=lists.getJSONObject(i)
            val ids=list.getJSONArray("items")
            list.getString("name") to List(ids.length()){ids.getInt(it).also{index->require(index in entries.indices)}}
        },meta.getJSONObject("settings"))
    }
}

private suspend fun Wave.importLibrary(uri:Uri,settings:Boolean):Pair<Int,Int> {
    val stage=File(cacheDir,"restore-"+UUID.randomUUID())
    val before=songs
    try {
        val (archive,contents)=withContext(Dispatchers.IO) {
            check(stage.mkdir())
            val archive=readArchive(uri,stage)
            val existing=mutableMapOf<String,String>()
            val sizes=archive.tracks.mapTo(mutableSetOf()){it.audio.length()}
            for(t in before) {
                if(t.bot && bot.local(t)?.length() !in sizes && matches.uri(t)==null)continue
                val digest=runCatching{audioStream(t)?.use{it.digestHex()}}.getOrNull()
                if(digest!=null)existing[digest]=t.key
            }
            archive to existing
        }
        // Resolve against the latest library after I/O, including any simultaneous sync.
        val library=songs.associateByTo(linkedMapOf()){it.key}
        val restored=File(filesDir,"restored").apply{mkdirs()}
        val editor=storage.edit()
        val downloaded=mutableSetOf<String>()
        val ids=archive.tracks.map { item->
            val t=item.track
            val key=t.key.takeIf{it in library} ?: contents[item.digest]?.takeIf{it in library}
                ?: t.key.ifEmpty{item.digest?.let{Uri.fromFile(File(restored,it)).toString()} ?: return@map null}
            val entry=library.getOrPut(key){t.copy(key=key)}
            item.digest?.let{digest->
                contents[digest]=key
                val destination=if(entry.bot)offlineFile(File(filesDir,"offline"),key) else File(restored,digest)
                if((entry.bot || key==Uri.fromFile(destination).toString()) && !destination.exists()){
                    check(item.audio.renameTo(destination))
                }
                if(entry.bot){
                    editor.putBoolean("restored:$key",true)
                    downloaded.add(key)
                }
            }
            if(item.art.exists() && !storage.contains("art:$key")){
                val target=offlineFile(restored,"art:$key")
                check(item.art.renameTo(target))
                editor.putString("art:$key",Uri.fromFile(target).toString())
            }
            key
        }
        val added=library.size-songs.size
        val merged=lists.toMutableMap()
        for((name,indexes) in archive.lists)merged[name]=(merged[name].orEmpty()+indexes.mapNotNull{ids[it]}).distinct()
        bot.pins=bot.pins+downloaded
        editor.putStringSet("pins",bot.pins).apply()
        songs=library.values.toList()
        lists=merged
        if(settings)applyPreferences(archive.settings)
        if(songs.isNotEmpty())showDemo=false
        artVersion++
        bot.revision++
        save()
        return added to ids.size
    } finally {withContext(NonCancellable+Dispatchers.IO){stage.deleteRecursively()}}
}

class LibraryTransfer(private val app:Wave) {
    var busy by mutableStateOf(false)
    var message by mutableStateOf("")
    fun run(uri:Uri?,export:Boolean,settings:Boolean=true) {
        if(uri==null || busy)return
        busy=true
        message=""
        app.scope.launch {
            try {
                val (count,total)=if(export)app.exportLibrary(uri) else app.importLibrary(uri,settings)
                message=if(app.persian){
                    if(export)"$count از $total فایل صوتی ذخیره شد" else "$count آهنگ تازه از $total آهنگ"
                } else if(export)"Saved $count audio files for $total tracks" else "Added $count new tracks from $total entries"
            } catch(e:Exception) {
                message=if(app.persian)"فایل و فضای ذخیره‌سازی را بررسی کنید." else "Transfer failed. Check the file and available space."
            } finally {busy=false}
        }
    }
}

@Composable fun BackupPanel(app:Wave) {
    val transfer=app.transfer
    var settings by androidx.compose.runtime.saveable.rememberSaveable{mutableStateOf(true)}
    val export=rememberLauncherForActivityResult(CreateDocument("application/octet-stream")){transfer.run(it,true)}
    val restore=rememberLauncherForActivityResult(OpenDocument()){transfer.run(it,false,settings)}
    GroupHeading(tr("Transfer library","انتقال کتابخانه"))
    SurfaceGroup {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(tr("Back up songs, artwork, playlists and settings. Only audio on this device is included. Keep the file private.",
                "از آهنگ‌ها، کاورها، فهرست‌ها و تنظیمات نسخهٔ پشتیبان بگیرید. فقط صدای موجود در دستگاه ذخیره می‌شود. فایل را خصوصی نگه دارید."))
            Text(tr("Imports merge with your library and keep existing songs.","ورود اطلاعات با حفظ آهنگ‌های موجود انجام می‌شود."),color=Sea)
            Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                Text(tr("Import settings","ورود تنظیمات"),Modifier.weight(1f))
                Switch(settings,{settings=it},enabled=!transfer.busy)
            }
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Button({export.launch("Wavefold.wavefold")},enabled=!transfer.busy){Text(tr("Export","خروجی"))}
                OutlinedButton({restore.launch(arrayOf("*/*"))},enabled=!transfer.busy){Text(tr("Import","ورود"))}
            }
            if(transfer.busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            if(transfer.message.isNotEmpty())Text(transfer.message,color=Sea)
        }
    }
}
