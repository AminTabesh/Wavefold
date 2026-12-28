package studio.wavefold

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable fun ArtPicker(app:Wave,key:String){
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)runCatching {
            app.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
            app.storage.edit().putString("art:$key",uri.toString()).apply()
            app.artVersion++
            if(key==app.current?.key)app.service?.reloadCover()
        }.onFailure{app.notifyUser("Image unavailable")}
    }
    app.artVersion
    Row{
        TextButton({picker.launch(arrayOf("image/*"))}){Text(tr("Choose artwork","انتخاب تصویر"))}
        if(app.storage.contains("art:$key"))TextButton({
            app.storage.edit().remove("art:$key").apply()
            app.artVersion++
            if(key==app.current?.key)app.service?.reloadCover()
        }){Text(tr("Reset","بازنشانی"))}
    }
}
@Composable fun EditSong(app:Wave,t:Track,close:()->Unit){
    var title by remember{mutableStateOf(t.title)}
    var artist by remember{mutableStateOf(t.artist)}
    var album by remember{mutableStateOf(t.album)}
    ContextPanel(onDismissRequest=close,title={Text(tr("Edit details","ویرایش اطلاعات"))},text={
        Column(Modifier.verticalScroll(rememberScrollState())){
            OutlinedTextField(title,{title=it},singleLine=true,label={Text(tr("Title","عنوان"))})
            OutlinedTextField(artist,{artist=it},singleLine=true,label={Text(tr("Artist","هنرمند"))})
            OutlinedTextField(album,{album=it},singleLine=true,label={Text(tr("Album","آلبوم"))})
            ArtPicker(app,t.key)
        }
    },confirmButton={TextButton({
        fun update(old:Track)=if(old.key!=t.key)old else old.copy(title=title.trim(),artist=artist.trim(),album=album.trim(),edited=true)
        app.songs=app.songs.map(::update)
        app.queue=app.queue.map(::update)
        app.originalQueue=app.originalQueue.map(::update)
        app.current=app.current?.let(::update)
        app.save()
        app.refreshWidgets()
        if(t.key==app.current?.key)app.service?.reloadCover()
        close()
    },enabled=title.isNotBlank()){Text(tr("Save","ذخیره"))}},dismissButton={TextButton(close){Text(tr("Close","بستن"))}})
}

@Composable fun StorageReport(app:Wave){
    var open by remember{mutableStateOf(false)}
    TextButton({open=!open}){Text(tr("Storage by source, format and playlist","فضای مصرفی"))}
    if(!open)return
    val bot=app.bot
    val files=remember(app.songs,bot.revision){app.songs.mapNotNull{t->bot.local(t)?.let{t to it.length()}}.toMap()}
    fun size(items:Collection<Track>)="%.1f MB".format(items.sumOf{files[it]?:0L}/1048576.0)
    Text("Telegram · "+size(files.keys),color=Sea)
    files.keys.groupBy{it.fileName.substringAfterLast('.',"").lowercase().ifBlank{"Audio"}}.forEach{(n,v)->Text("$n · "+size(v))}
    app.lists.forEach{(name,ids)->
        val group=files.keys.filter{it.key in ids}
        if(group.isNotEmpty())Text("$name · "+size(group))
    }
    bot.channels.values.forEach{c->Text(c.title+" · "+size(files.keys.filter{it.key in c.keys}))}
    Text(tr("Saved and cached audio only. Playlists can overlap.","فقط آهنگ‌های ذخیره‌شده و کش"),color=Fog)
}
