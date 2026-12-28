package studio.wavefold

import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract as Docs
import android.provider.DocumentsContract.Document as Doc
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONArray

internal fun Track.matchesLocal(name:String,size:Long,title:String?,artist:String?,duration:Int):Boolean {
    if(!oversized || bytes!=size)return false
    val close=seconds>0 && duration>0 && kotlin.math.abs(seconds-duration)<=2
    if(seconds>0 && duration>0 && !close)return false
    if(fileName.isNotBlank() && fileName.searchKey()==name.searchKey())return true
    val key=this.title.searchKey()
    if(key.isBlank() || key=="audio")return false
    if(fileName.isBlank() && key==name.searchKey())return true
    return key==title?.searchKey() && (close || (!artist.isNullOrBlank() && artist.searchKey()==this.artist.searchKey()))
}

data class LocalChoice(val uri:Uri,val name:String)

class LocalMatches(private val app:Wave){
    private val prefs=app.storage
    private val resolver=app.contentResolver
    private var links by mutableStateOf(JSONArray(prefs.getString("localLinks","[]")).rows().associate {
        it.getString(0) to LocalChoice(Uri.parse(it.getString(1)),it.getString(2))
    })
    private var excluded by mutableStateOf(prefs.getStringSet("excludedLinks",emptySet()).orEmpty().toSet())
    var folder by mutableStateOf(prefs.getString("audioFolder",null)?.let(Uri::parse))
        private set
    var prompt by mutableStateOf<Track?>(null)
    var busy by mutableStateOf(false)
        private set
    private var choices by mutableStateOf(emptyMap<String,List<LocalChoice>>())
    private var version=0
    fun uri(t:Track)=links[t.key]?.uri
    fun label(t:Track)=links[t.key]?.name
    fun candidates(t:Track)=choices[t.key].orEmpty()
    fun blocked(t:Track)=t.key in excluded
    private fun save(){
        version++
        app.bot.revision++
        prefs.edit().putString("localLinks",JSONArray(links.map{(id,c)->JSONArray(listOf(id,c.uri.toString(),c.name))}).toString())
            .putStringSet("excludedLinks",excluded).putString("audioFolder",folder?.toString()).apply()
    }
    fun forget(ids:Set<String>){
        if(ids.isEmpty())return
        prefs.edit().apply{ids.forEach{remove("hash:"+it)}}.apply()
        links=links-ids
        choices=choices-ids
        excluded=excluded-ids
        if(prompt?.key in ids)prompt=null
        save()
    }
    fun missing(t:Track){if(uri(t)!=null){links=links-t.key;save()}}
    fun automatic(t:Track,enabled:Boolean){
        links=links-t.key
        if(!enabled)prefs.edit().remove("hash:"+t.key).apply()
        excluded=if(enabled)excluded-t.key else excluded+t.key
        save()
        if(enabled)scan(true)
    }
    private fun retain(uri:Uri)=runCatching {
        resolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }.isSuccess
    fun watch(root:Uri?){
        if(root!=null && !retain(root)){app.notifyUser("Folder unavailable");return}
        folder=root
        choices=emptyMap()
        save()
        if(root!=null)scan(true)
    }
    private fun audio(uri:Uri,accept:(MediaMetadataRetriever)->Unit):Boolean {
        val reader=MediaMetadataRetriever()
        return try {
            reader.setDataSource(app,uri)
            if(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)!="yes")false
            else {accept(reader);true}
        }catch(_:Exception){false}finally{runCatching{reader.release()}}
    }
    private fun fingerprint(uri:Uri):String?=runCatching {
        val hash=java.security.MessageDigest.getInstance("SHA-256")
        val buffer=ByteArray(131072)
        resolver.openInputStream(uri)!!.use{input->
            while(true){
                val n=input.read(buffer)
                if(n<0)break
                hash.update(buffer,0,n)
            }
        }
        android.util.Base64.encodeToString(hash.digest(),android.util.Base64.NO_WRAP)
    }.getOrNull()
    fun locate(t:Track,c:LocalChoice,manual:Boolean=false){
        app.scope.launch {
            val valid=withContext(Dispatchers.IO){audio(c.uri){} && (!manual || retain(c.uri))}
            if(!valid){app.notifyUser("File unavailable");return@launch}
            if(app.songs.none{it.key==t.key})return@launch
            val hash=withContext(Dispatchers.IO){fingerprint(c.uri)}
            if(app.songs.none{it.key==t.key})return@launch
            prefs.edit().putString("hash:"+t.key,hash).apply()
            links=links+(t.key to c)
            excluded=excluded-t.key
            choices=choices-t.key
            save()
            if(prompt==t)prompt=null
            app.notifyUser("Linked file")
        }
    }
    private fun search(root:Uri,tracks:List<Track>):Map<String,List<LocalChoice>>{
        val sizes=tracks.groupBy{it.bytes}
        val result=mutableMapOf<String,MutableList<LocalChoice>>()
        val folders=ArrayDeque<Pair<String,String>>()
        val seen=mutableSetOf<String>()
        folders.add(Docs.getTreeDocumentId(root) to "")
        while(folders.isNotEmpty()){
            val (dir,prefix)=folders.removeFirst()
            if(!seen.add(dir))continue
            val children=Docs.buildChildDocumentsUriUsingTree(root,dir)
            val columns=arrayOf(Doc.COLUMN_DOCUMENT_ID,Doc.COLUMN_DISPLAY_NAME,Doc.COLUMN_MIME_TYPE,Doc.COLUMN_SIZE)
            checkNotNull(resolver.query(children,columns,null,null,null)).use { cursor->
                while(cursor.moveToNext()){
                    val id=cursor.getString(0)
                    val name=cursor.getString(1) ?: continue
                    if(cursor.getString(2)==Doc.MIME_TYPE_DIR){folders.add(id to "$prefix$name/");continue}
                    val size=cursor.getLong(3)
                    val possible=sizes[size] ?: continue
                    val uri=Docs.buildDocumentUriUsingTree(root,id)
                    audio(uri){reader->
                        val title=reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                        val artist=reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                        val duration=(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0)/1000
                        val hash by lazy{fingerprint(uri)}
                        for(t in possible)if(prefs.getString("hash:"+t.key,null)?.let{it==hash} ?: t.matchesLocal(name,size,title,artist,duration.toInt()))
                            result.getOrPut(t.key){mutableListOf()}.add(LocalChoice(uri,prefix+name))
                    }
                }
            }
        }
        return result
    }
    private var repeatScan=false
    fun scan(manual:Boolean=false){
        if(busy){repeatScan=true;return}
        val root=folder
        val old=links
        val targets=app.songs.filter{it.oversized && !blocked(it)}
        if(old.isEmpty() && (root==null || targets.isEmpty())){
            if(manual)app.notifyUser("Scan complete")
            return
        }
        val stamp=version
        busy=true
        app.scope.launch {
            try {
                val valid=withContext(Dispatchers.IO){
                    old.filterValues{c->runCatching{resolver.openFileDescriptor(c.uri,"r")?.use{true}==true}.getOrDefault(false)}
                }
                if(stamp!=version)return@launch
                val pending=targets.filterNot{it.key in valid}
                val found=if(root==null || pending.isEmpty())emptyMap() else
                    withContext(Dispatchers.IO){runCatching{search(root,pending)}.getOrNull()}
                if(stamp!=version)return@launch
                choices=found.orEmpty().filterValues{it.size>1}
                val updated=valid+found.orEmpty().filterValues{it.size==1}.mapValues{it.value.first()}
                val hashes=withContext(Dispatchers.IO){
                    updated.filterKeys{!prefs.contains("hash:"+it)}.mapValues{fingerprint(it.value.uri)}
                }
                if(stamp!=version)return@launch
                if(hashes.isNotEmpty())prefs.edit().apply{hashes.forEach{(key,value)->putString("hash:"+key,value)}}.apply()
                if(updated!=old){links=updated;save()}
                if(manual)app.notifyUser(if(found==null)"Folder unavailable" else "Scan complete")
            }finally{
                busy=false
                if(repeatScan){repeatScan=false;scan()}
            }
        }
    }
}

@Composable private fun FolderButton(m:LocalMatches){
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()){it?.let(m::watch)}
    TextButton({picker.launch(null)}){Text(localized("Choose folder"))}
}
@Composable fun MatchingSettings(app:Wave){
    val m=app.matches
    HorizontalDivider(Modifier.padding(vertical=16.dp),color=Panel)
    Text(localized("Smart Local Matching"),style=MaterialTheme.typography.titleMedium)
    Text(localized("Save Telegram audio over 20 MB in a folder and select it here."),Modifier.padding(top=6.dp),color=Fog)
    val unmatched=app.songs.filter{it.oversized && m.uri(it)==null}
    var review by remember{mutableStateOf(false)}
    if(unmatched.isNotEmpty())TextButton({review=!review}){Text(tr("Review unmatched","بررسی فایل‌ها")+" · "+unmatched.size)}
    if(review)unmatched.forEach{track->TextButton({m.prompt=track}){Text(track.title+" · "+m.candidates(track).size,maxLines=1)}}
    m.folder?.let{Text(Docs.getTreeDocumentId(it),Modifier.padding(top=8.dp))}
    Row(Modifier.horizontalScroll(rememberScrollState())){
        FolderButton(m)
        if(m.folder!=null){
            TextButton({m.scan(true)},enabled=!m.busy){Text(localized(if(m.busy)"Scanning…" else "Scan now"))}
            TextButton({m.watch(null)}){Text(localized("Stop scanning"))}
        }
    }
}

@Composable fun MatchingDialog(app:Wave){
    val m=app.matches
    val t=m.prompt ?: return
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)m.locate(t,LocalChoice(uri,uri.lastPathSegment ?: t.title),true)
    }
    ContextPanel(onDismissRequest={m.prompt=null},title={Text(t.title,maxLines=2)},text={
        Column(Modifier.verticalScroll(rememberScrollState())){
            val name=m.label(t)
            if(name!=null){
                Text(name)
                TextButton({m.automatic(t,false)}){Text(localized("Unlink file"))}
            }else{
                Text(localized("Save the song from Telegram, then locate the file or choose its folder."))
                if(m.candidates(t).isNotEmpty())Text(localized("Choose a match"))
                m.candidates(t).forEach{c->TextButton({m.locate(t,c)}){Text(c.name)}}
                val bot=app.bot.username
                if(bot.matches(Regex("[A-Za-z0-9_]+"))){
                    val open:()->Unit={
                    runCatching{app.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://t.me/$bot")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}
                        .onFailure{app.notifyUser("Audio unavailable")}
                    Unit
                    }
                    if(!app.offline && app.bot.paired)Button({app.bot.resend(t,open)},enabled=!app.bot.sendingFile){
                        Text(tr("Resend to my Telegram chat","ارسال دوباره به چت تلگرام من"))
                    }
                    Text(tr("Save the file from the bot chat into your matching folder, then return here.","فایل را از چت ربات در پوشهٔ انتخابی ذخیره کنید و برگردید."),color=Fog)
                    TextButton(open){Text(localized("Open Telegram"))}
                }
                if(m.blocked(t))TextButton({m.automatic(t,true)}){Text(localized("Find automatically"))}
                if(m.folder==null)FolderButton(m)
                else TextButton({m.scan(true)},enabled=!m.busy){Text(localized(if(m.busy)"Scanning…" else "Scan now"))}
            }
        }
    },confirmButton={TextButton({picker.launch(arrayOf("audio/*"))}){Text(localized("Locate file"))}},
        dismissButton={TextButton({m.prompt=null}){Text(localized("Done"))}})
}
