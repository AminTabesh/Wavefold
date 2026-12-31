package studio.wavefold

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

@Composable fun tr(en:String,fa:String)=if(Persian.current)fa else en

object Marks {
    private fun symbol(name:String,svg:String)=ImageVector.Builder(name,24.dp,24.dp,24f,24f).apply {
        addPath(PathParser().parsePathString(svg).toNodes(),stroke=SolidColor(Color.Black),
            strokeLineWidth=1.9f,strokeLineCap=StrokeCap.Round,strokeLineJoin=StrokeJoin.Round)
    }.build()
    val shuffle=symbol("Shuffle","M3 6H6C10 6 14 18 18 18H21M18 15L21 18L18 21M3 18H6C8 18 9 16 10 15M14 9C16 6 17 6 19 6H21M18 3L21 6L18 9")
    val folder=symbol("Folder","M3 6V4H10L12 7H21V20H3ZM3 10H21")
    val sort=symbol("Sort","M3 5H15M3 11H12M3 17H9M18 5V20M14 16L18 20L22 16")
    val playlistAdd=symbol("PlaylistAdd","M3 5H14M3 10H11M3 15H8M17 10V20M12 15H22")
    val queueAdd=symbol("QueueAdd","M3 5H21M3 11H13M3 17H10M18 12V20M14 16L18 20")
    val selectAll=symbol("SelectAll","M3 7V3H7M17 3H21V7M3 17V21H7M17 21H21V17M7 12L11 16L17 9")
    val deselect=symbol("Deselect","M3 7V3H7M17 3H21V7M3 17V21H7M17 21H21V17M8 12H16")
    val download=symbol("Download","M12 3V15 M6 10L12 16L18 10 M4 16V20H20V16")
    val cloud=symbol("Cloud","M7 18H6A4 4 0 0 1 5 10A7 7 0 0 1 18 9A4.5 4.5 0 0 1 18 18H17 M12 11V21 M9 18L12 21L15 18")
    val lyrics=symbol("Lyrics","M4 5H20V17H10L5 21V17H4Z M8 9H16 M8 13H13")
    val timer=symbol("Timer","M17 3A9.4 9.4 0 1 0 21 16A9.5 9.5 0 0 1 17 3Z")
    val speed=symbol("Speed","M4 18A10 10 0 1 1 20 18 M12 15L17 9 M7 12L8 13 M12 7V8")
    val music=symbol("Library","M4 5V20 M9 5V20 M14 5L20 19")
    val list=symbol("Queue","M3 5H21M3 11H13M3 17H10M16 12L21 16L16 20Z")
    val globe=symbol("Language","M21 12A9 9 0 1 1 3 12A9 9 0 1 1 21 12M3 12H21M12 3Q4 12 12 21Q20 12 12 3")
    val sliders=symbol("Settings","M4 6H8M12 6H20M8 4H12V8H8ZM4 17H13M17 17H20M13 15H17V19H13Z")
    val next=symbol("Play next","M5 5L15 12L5 19ZM19 5V19")
    val storage=symbol("Storage","M5 4H19L22 14V19H2V14ZM2 14H22M16 16.5H18")
}

@Composable fun GroupHeading(text:String){
    Text(text,Modifier.padding(top=20.dp,bottom=9.dp),color=Sea,fontSize=15.sp,fontWeight=FontWeight.Bold)
}

@Composable fun SurfaceGroup(content:@Composable ColumnScope.()->Unit){
    Column(Modifier.fillMaxWidth().glassPanel(RoundedCornerShape(22.dp)).padding(vertical=5.dp),content=content)
}

@Composable fun SettingLine(icon:ImageVector,title:String,note:String="",onClick:()->Unit,end:@Composable ()->Unit){
    Row(Modifier.fillMaxWidth().clickable(onClick=onClick).padding(horizontal=14.dp,vertical=10.dp).heightIn(min=42.dp),
        verticalAlignment=Alignment.CenterVertically){
        Box(Modifier.size(36.dp).background(Green.copy(.09f),CircleShape),contentAlignment=Alignment.Center){
            Icon(icon,null,Modifier.size(21.dp),tint=Green)
        }
        Column(Modifier.weight(1f).padding(horizontal=12.dp)){
            Text(title,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
            if(note.isNotEmpty())Text(note,fontSize=13.sp,lineHeight=18.sp,color=Fog)
        }
        end()
    }
}

@Composable fun Toggle(icon:ImageVector,title:String,value:Boolean,note:String="",change:(Boolean)->Unit){
    SettingLine(icon,title,note,{change(!value)}){Switch(value,change)}
}

@Composable fun Preferences(app:Wave,m:Modifier){
    val bot=app.bot
    val context=LocalContext.current
    val revision=bot.revision
    val saved=remember(revision,app.songs){app.songs.filter(bot::downloaded)}
    val bytes=remember(saved){saved.sumOf{bot.local(it)?.length() ?: 0L}}
    LazyColumn(m.fillMaxWidth(),contentPadding=PaddingValues(start=18.dp,end=18.dp,bottom=28.dp)){
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(25.dp))
                .then(if(app.glass) Modifier.glassPanel(RoundedCornerShape(25.dp))
                    else Modifier.background(Brush.linearGradient(listOf(Color(0xff174f35),Color(0xff12281d)))))
                .clickable{app.showDownloads=true}.padding(20.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Icon(Marks.download,null,tint=Green)
                    Text(tr("Downloads","دانلودها"),Modifier.weight(1f).padding(horizontal=10.dp),fontWeight=FontWeight.Bold)
                    Icon(Icons.Default.KeyboardArrowRight,null)
                }
                Spacer(Modifier.height(16.dp))
                Text(android.text.format.Formatter.formatFileSize(context,bytes),fontWeight=FontWeight.Bold,fontSize=34.sp)
                Text(tr("${saved.size} tracks saved on this device","${saved.size} آهنگ روی این دستگاه"),color=Pearl.copy(.78f))
                if(bot.transfers.track!=null)TransferBar(bot)
            }
            BackupPanel(app)
            GroupHeading(tr("Appearance","ظاهر"))
            SurfaceGroup {
                Toggle(Marks.sliders,"Liquid Glass",app.glass,
                    tr("Translucent controls and softened cover art","کنترل‌های شیشه‌ای با پس‌زمینهٔ محو از کاور آهنگ")){
                    app.glass=it
                    app.storage.edit().putBoolean("glass",it).apply()
                }
            }
            GroupHeading(tr("Listening","پخش"))
            SurfaceGroup {
                Toggle(Marks.shuffle,tr("Shuffle from cover","پخش تصادفی از کاور"),app.shuffleCover,
                    tr("Shuffle the remaining songs after the featured track","پس از آهنگ روی کاور، بقیه تصادفی پخش شوند")){
                    app.shuffleCover=it
                    app.storage.edit().putBoolean("shuffleCover",it).apply()
                }
                Toggle(Marks.music,tr("Artwork colors","رنگ‌بندی بر اساس کاور"),app.dynamicColor,
                    tr("Use the playing song’s colors throughout Wavefold","رنگ اصلی برنامه از کاور آهنگ در حال پخش گرفته شود")){
                    app.dynamicColor=it
                    app.storage.edit().putBoolean("dynamicColor",it).apply()
                }
                Toggle(Marks.lyrics,tr("Online lyrics","متن آنلاین آهنگ"),app.lyricsEnabled,
                    tr("Search LRCLIB by title and artist","جستجو در LRCLIB با نام آهنگ و خواننده")){
                    app.lyricsEnabled=it
                    app.storage.edit().putBoolean("lyrics",it).apply()
                }
                Toggle(Marks.music,tr("Offline mode","حالت آفلاین"),app.offline){
                    app.offline=it
                    app.scheduleSync()
                    app.storage.edit().putBoolean("offline",it).apply()
                    if(it){
                        if(app.current?.let{t->!bot.available(t)}==true)app.service?.finishPlayback()
                        app.queue=app.queue.filter(bot::available)
                        app.originalQueue=app.originalQueue.filter(bot::available)
                        bot.pauseWorker()
                    }else{
                        bot.sync()
                        bot.resumeDownloads()
                        if(app.storage.getBoolean("connected",false))app.telegram.start()
                    }
                }
                Toggle(Icons.Default.PlayArrow,tr("Demo tracks","آهنگ‌های نمونه"),app.showDemo){app.showDemo=it;app.save()}
                SettingLine(Marks.globe,tr("Language","زبان"),onClick={
                    app.persian=!app.persian
                    app.storage.edit().putBoolean("fa",app.persian).apply()
                }){Text(tr("فارسی","English"),color=Green,fontFamily=if(!app.persian)PersianFont else androidx.compose.ui.text.font.FontFamily.SansSerif)}
            }
            GroupHeading(tr("Downloads & storage","دانلود و فضای ذخیره‌سازی"))
            SurfaceGroup {
                Toggle(Marks.cloud,tr("Save new songs","دانلود خودکار آهنگ‌های جدید"),bot.auto){bot.auto=it;bot.settings()}
                Toggle(Icons.Default.FavoriteBorder,tr("Save favorites","دانلود علاقه‌مندی‌ها"),bot.favorites){
                    bot.favorites=it
                    if(it)bot.pin(app.songs.filter{t->t.key in app.lists["Favorites"].orEmpty()}) else bot.settings()
                }
                Toggle(Marks.download,tr("Wi-Fi only","فقط با وای‌فای"),bot.wifi,tr("Applies to Telegram audio","برای صدای تلگرام")){bot.wifi=it;bot.settings()}
                SettingLine(Icons.Default.Notifications,tr("Download notifications","اعلان‌های دانلود"),onClick={
                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,context.packageName))
                }){Icon(Icons.Default.KeyboardArrowRight,null,tint=Fog)}
                HorizontalDivider(Modifier.padding(horizontal=16.dp),color=Fog.copy(.16f))
                val clear=tr("Clear cache","پاک کردن حافظهٔ موقت")
                val clearCache={bot.trim(true);app.notifyUser("Cache cleared")}
                SettingLine(Marks.storage,tr("Temporary cache","حافظهٔ موقت"),tr("Saved downloads stay on this device","دانلودهای شما حفظ می‌شوند"),clearCache){
                    Glyph(Icons.Default.Delete,clear,Fog,clearCache)
                }
                Row(Modifier.fillMaxWidth().padding(horizontal=14.dp),horizontalArrangement=Arrangement.SpaceEvenly){
                    listOf(512,1024,5120).forEach {mb->
                        FilterChip(bot.limit==mb,{bot.limit=mb;bot.trim();bot.settings()},
                            label={Text(if(mb==512)"512 MB" else "${mb/1024} GB")})
                    }
                }
            }
        }
    }
}

@Composable fun TransferBar(bot:Bot){
    val task=bot.transfers.track ?: return
    val percent=bot.transfers.percent
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text(task.title,Modifier.weight(1f),maxLines=1)
        Text(if(percent<0)"…" else "$percent%",color=Green)
        Glyph(Icons.Default.Close,"Cancel download"){bot.cancelDownloads(task.key)}
    }
    if(percent>=0)LinearProgressIndicator(progress={percent/100f},modifier=Modifier.fillMaxWidth())
    else LinearProgressIndicator(Modifier.fillMaxWidth())
}

@Composable fun DownloadList(app:Wave,m:Modifier){
    val bot=app.bot
    val saved=remember(app.songs,bot.revision){app.songs.filter(bot::downloaded)}
    val waiting=remember(bot.pins,saved,app.songs){app.songs.filter{it.key in bot.pins && !bot.downloaded(it)}}
    LazyColumn(m.fillMaxWidth(),contentPadding=PaddingValues(horizontal=18.dp,vertical=6.dp)){
        item{StorageReport(app)}
        if(waiting.isNotEmpty()){
            item{TextButton({bot.pauseQueue(!bot.paused)}){Text(if(bot.paused)tr("Resume","ادامه") else tr("Pause downloads","توقف دانلودها"))}}
            item {
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(tr("${waiting.size} remaining","${waiting.size} باقی مانده"),Modifier.weight(1f))
                    TextButton({bot.cancelDownloads()}){Text(tr("Cancel all","لغو همه"))}
                }
                TransferBar(bot)
                if(bot.error.isNotEmpty()) Text(localized(bot.error),color=MaterialTheme.colorScheme.error)
                if(!bot.paused && bot.pending.isEmpty() && !app.offline)TextButton({bot.resumeDownloads()}){Text(tr("Retry","تلاش دوباره"))}
            }
            items(waiting.filter{it!=bot.transfers.track},key={it.key}){t->
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(t.title,Modifier.weight(1f),maxLines=1)
                    TextButton({bot.priority=t.key;bot.resumeDownloads()}){Text(if(bot.priority==t.key)"✓" else tr("Next","بعدی"))}
                    Glyph(Icons.Default.Close,"Cancel download"){bot.cancelDownloads(t.key)}
                }
            }
        }
        item {GroupHeading(tr("Saved · ${saved.size}","ذخیره شده · ${saved.size}"))}
        if(saved.isEmpty())item {Text(tr("Use the download arrow on a Telegram song to keep it here.","برای ذخیرهٔ آهنگ تلگرام، پیکان دانلود را بزنید."),color=Fog)}
        items(saved,key={it.key}){t->
            Row(Modifier.fillMaxWidth().clickable{app.play(saved,t)}.padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
                Sleeve(t,Modifier.size(48.dp).clip(RoundedCornerShape(9.dp)))
                Column(Modifier.weight(1f).padding(horizontal=12.dp)){
                    Text(t.title,maxLines=1,fontWeight=FontWeight.Bold)
                    Text(t.artist,maxLines=1,color=Fog,fontSize=13.sp)
                }
                Glyph(Icons.Default.Delete,"Remove download",Fog){bot.remove(t)}
            }
        }
    }
}
