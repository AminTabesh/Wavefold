package studio.wavefold

import android.os.Bundle
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.delay
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import kotlin.math.abs
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

class MainActivity:ComponentActivity(){
    private val wave get()=application as Wave
    override fun onNewIntent(intent:android.content.Intent){
        super.onNewIntent(intent)
        if(intent.action=="downloads")wave.showDownloads=true
    }
    override fun onResume(){
        super.onResume()
        wave.matches.scan()
        wave.bot.autoSync()
        wave.bot.resumeDownloads()
    }
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        if(intent.action=="downloads")wave.showDownloads=true
        enableEdgeToEdge(statusBarStyle=SystemBarStyle.dark(0),navigationBarStyle=SystemBarStyle.dark(0))
        setContent {
            val wave=application as Wave
            val fa=wave.persian
            val artwork=wave.artColor?.takeIf{wave.dynamicColor && it.first==wave.current?.key}?.second
            LaunchedEffect(artwork){activeAccent=readableAccent(artwork)}
            val family=if(fa)PersianFont else FontFamily.SansSerif
            val typography=remember(fa){
                val style=androidx.compose.ui.text.TextStyle(fontFamily=family)
                Typography(bodyLarge=style.copy(fontSize=16.sp),bodyMedium=style.copy(fontSize=14.sp),
                    labelLarge=style.copy(fontSize=14.sp),labelMedium=style.copy(fontSize=12.sp),
                    titleLarge=style.copy(fontSize=22.sp),headlineSmall=style.copy(fontSize=24.sp))
            }
            CompositionLocalProvider(LocalGlass provides wave.glass,Persian provides fa,LocalLayoutDirection provides if(fa)LayoutDirection.Rtl else LayoutDirection.Ltr){
            MaterialTheme(typography=typography,colorScheme=darkColorScheme(primary=Green,onPrimary=Ink,background=Ink,surface=Panel,onSurface=Pearl,secondaryContainer=Panel)){
                Surface(Modifier.fillMaxSize(),color=Ink,contentColor=Pearl){
                    Box(Modifier.fillMaxSize()){
                        if(wave.glass)GlassBackdrop(wave)
                        Home(wave)
                    }
                }
            }
            }
        }
    }
}

private val row=Modifier.fillMaxWidth().padding(horizontal=20.dp)
private val corners=RoundedCornerShape(14.dp)
fun time(sec:Int)="${sec/60}:${(sec%60).toString().padStart(2,'0')}"
@Composable private fun Label(s:String,size:Int=16,color:Color=Pearl,bold:Boolean=true){
    Text(localized(s),fontSize=size.sp,lineHeight=(size+5).sp,color=color,fontWeight=if(bold)FontWeight.SemiBold else FontWeight.Normal,
        maxLines=1,overflow=TextOverflow.Ellipsis,letterSpacing=if(size>24 && !Persian.current)(-1).sp else 0.sp)
}
@Composable private fun Info(t:Track,m:Modifier){
    Column(m){Label(t.title);Label(t.artist,13,Fog,false)}
}
@Composable private fun SleeveSmall(t:Track){
    Sleeve(t,Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)))
}
@Composable private fun SortButton(playlists:Boolean,order:String,onChange:(String)->Unit){
    var open by remember { mutableStateOf(false) }
    val choices=if(playlists)listOf("title" to "Name A–Z","titleDesc" to "Name Z–A",
        "most" to "Most songs","fewest" to "Fewest songs")
    else listOf("title" to "Title A–Z","titleDesc" to "Title Z–A","artist" to "Artist A–Z",
        "artistDesc" to "Artist Z–A","short" to "Shortest first","long" to "Longest first")
    Box{
        Glyph(Marks.sort,if(playlists)"Sort playlists" else "Sort songs",if(order=="original")Fog else Green){open=true}
        if(open)ContextPanel(onDismissRequest={open=false},title={Text(localized(if(playlists)"Sort playlists" else "Sort songs"))},text={ Column(Modifier.verticalScroll(rememberScrollState())){
            for((value,label) in listOf("original" to "Original order")+choices){
                DropdownMenuItem(text={Text(localized(label))},trailingIcon={
                    if(value==order)Icon(Icons.Default.Check,null,tint=Green)
                },onClick={open=false;onChange(value)})
            }
        }})
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable private fun Home(app:Wave){
    var selecting by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf(emptySet<String>()) }
    var pickList by remember { mutableStateOf(false) }
    var shuffleScope by remember { mutableStateOf(false) }
    var clearQueue by remember { mutableStateOf(false) }
    fun resetSelection(){ selecting=false;chosen=emptySet();pickList=false }

    var tab by remember {mutableIntStateOf(0)}
    var list by remember {mutableStateOf<String?>(null)}
    var channelId by remember {mutableStateOf<Long?>(null)}
    var source by remember {mutableStateOf<Long?>(null)}
    var query by remember {mutableStateOf("")}
    var search by remember {mutableStateOf(false)}
    var full by remember {mutableStateOf(false)}
    var queue by remember {mutableStateOf(false)}
    var menu by remember {mutableStateOf<Track?>(null)}
    var create by remember {mutableStateOf(false)}
    var delete by remember {mutableStateOf(false)}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){app.importFiles(it)}
    fun pick(){picker.launch(arrayOf("audio/*"))}
    fun go(n:Int){resetSelection();tab=n;channelId=null;list=null;source=null;query="";search=false;queue=false;full=false}
    val bot=app.bot
    val notifications=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
        if(!granted)app.notifyUser(if(app.persian)"پیشرفت در بخش دانلودها نمایش داده می‌شود" else "View progress in Downloads")
    }
    val needsPermission=bot.transfers.track!=null || bot.auto || bot.favorites
    LaunchedEffect(needsPermission){
        if(needsPermission && android.os.Build.VERSION.SDK_INT>=33 &&
            !app.storage.getBoolean("askedNotifications",false) &&
            app.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
            app.storage.edit().putBoolean("askedNotifications",true).apply()
            notifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    MatchingDialog(app)
    var editing by remember{mutableStateOf<Track?>(null)}
    editing?.let{EditSong(app,it){editing=null}}
    var artworkTrack by remember { mutableStateOf<Track?>(null) }
    artworkTrack?.let { song ->
        ContextPanel(
            onDismissRequest = { artworkTrack = null },
            title = { Text(tr("Track artwork","تصویر آهنگ")) },
            text = { ArtPicker(app, song.key) },
            confirmButton = { TextButton({ artworkTrack = null }) { Text(localized("Done")) } },
        )
    }
    if(app.showDownloads){
        BackHandler{app.showDownloads=false}
        Column(Modifier.fillMaxSize().systemBarsPadding()){
            Row(Modifier.height(70.dp),verticalAlignment=Alignment.CenterVertically){
                Glyph(Icons.Default.ArrowBack,"Back"){app.showDownloads=false}
                Label(tr("Downloads","دانلودها"),26)
            }
            DownloadList(app,Modifier.weight(1f))
        }
        return
    }
    val lifecycle=androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle,bot.username){
        while(true){
            delay(if(bot.paired)30000L else 5000L)
            if(lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)){bot.autoSync();if(bot.paired)app.matches.scan()}
        }
    }
    val revision=bot.revision
    val cur=app.current
    val tg=app.telegram
    val indexed=remember(app.songs){(app.songs+samples).associateBy {it.key}}
    val channel=bot.channels[channelId]
    val sortKey=if(list!=null || channel!=null)"playlistSongsSort" else "songsSort"
    var songOrder by remember(sortKey){mutableStateOf(app.storage.getString(sortKey,null) ?: "original")}
    var playlistOrder by remember{mutableStateOf(app.storage.getString("playlistSort",null) ?: "original")}
    val tracks=remember(songOrder,app.persian,channel,list,source,query,app.songs,app.lists,app.showDemo,queue,app.queue,app.offline,revision){
        val all=when{
            queue->app.queue
            channel!=null->channel.keys.mapNotNull{indexed[it]}
            list!=null->app.lists[list].orEmpty().mapNotNull{indexed[it]}
            source!=null->app.songs.filter{it.source==source}
            app.showDemo->app.songs+samples
            else->app.songs
        }
        val entries=if(app.offline)all.filter(bot::available) else all
        val term=query.searchKey()
        val filtered=if(queue || term.isEmpty())entries else entries.filter {term in it.title.searchKey() || term in it.artist.searchKey() || term in it.album.searchKey()}
        if(queue)filtered else filtered.sortedSongs(songOrder,app.persian)
    }
    val playable=remember(tracks,revision,app.offline){tracks.filter(app::playable)}
    val featured=remember(tab,list,channelId,source,playable,tracks){
        playable.randomOrNull() ?: tracks.firstOrNull()
    }
    fun playCover(t:Track){
        val i=playable.indexOf(t).coerceAtLeast(0)
        app.play(if(app.shuffleCover)playable else playable.drop(i)+playable.take(i),t,app.shuffleCover)
    }
    val selection=tracks.filter { it.key in chosen }
    fun shuffleSongs(items:List<Track>){
        val pick=items.filter(app::playable).randomOrNull()
        if(pick!=null)app.play(items,pick,true)
        else items.firstOrNull{it.oversized}?.let{app.matches.prompt=it}
        shuffleScope=false
        resetSelection()
    }
    fun mix(){
        if(!queue && query.isNotBlank())shuffleScope=true
        else shuffleSongs(if(selecting)selection else tracks)
    }
    fun addSelection(next:Boolean){
        app.enqueue(selection,next)
        resetSelection()
        app.notifyUser("Added to queue")
    }
    val sections=listOf("Library","Playlists","Sources","Settings")
    val title=when {
        queue->"Play queue"
        else->channel?.title ?: list ?: app.sources[source] ?: sections[tab]
    }
    val library=channel!=null || tab==0 || list!=null || queue
    val nested=channel!=null || list!=null || source!=null
    fun back(){
        when{
            selecting->resetSelection()
            queue->queue=false
            full->full=false
            search->{search=false;query=""}
            nested->go(if(source!=null)2 else tab)
            else->go(0)
        }
    }
    BackHandler(selecting||queue||full||search||nested||tab!=0){back()}
    LaunchedEffect(cur){if(cur==null)full=false}
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()){
        AnimatedContent(full && !queue && cur!=null,modifier=Modifier.weight(1f),
            transitionSpec={ (fadeIn(tween(270))+slideInVertically(tween(310)){it/10}) togetherWith fadeOut(tween(160)) },
            label="Player") { expanded ->
            Column(Modifier.fillMaxSize()) {
        if(expanded && cur!=null){
            PlayerScreen(app,cur,{full=false},{resetSelection();queue=true},{menu=cur})
        } else {
            Row(Modifier.fillMaxWidth().padding(start=if(nested||queue)4.dp else 20.dp,end=8.dp).height(72.dp),verticalAlignment=Alignment.CenterVertically){
                if(nested||queue)Glyph(Icons.Default.ArrowBack,"Back"){back()}
                Crossfade(title,Modifier.weight(1f),tween(240),label="Title"){heading->
                    Label(heading,if(nested||queue)24 else 32)
                }
                if(app.offline && !nested && !queue)Label("Offline",12,Sea)
                if(queue){
                    Glyph(Icons.Default.Add,"Add songs"){go(0);selecting=true}
                    if(app.queue.isNotEmpty())Glyph(Icons.Default.Delete,"Clear queue"){clearQueue=true}
                }
                if(!nested && !queue && tab==0 && !search)Glyph(Marks.list,"Play queue"){resetSelection();queue=true}
                if(!nested && !queue && tab==0 && !search)Glyph(Marks.download,tr("Downloads","دانلودها"),if(bot.pending.isEmpty())Pearl else Green){app.showDownloads=true}
                if(library && !queue){
                    Glyph(Icons.Default.Search,"Search"){search=!search;query="";chosen=emptySet()}
                    if(list!=null && list!="Favorites")Glyph(Icons.Default.Delete,"Delete playlist"){delete=true}
                    else if(!nested)Glyph(Icons.Default.Add,"Import audio"){pick()}
                } else if(tab==1 && !queue){
                    SortButton(true,playlistOrder){
                        playlistOrder=it
                        app.storage.edit().putString("playlistSort",it).apply()
                    }
                    Glyph(Icons.Default.Add,"New playlist"){create=true}
                }
            }
            AnimatedVisibility(search && !queue){OutlinedTextField(query,{query=it;chosen=emptySet()},row.padding(bottom=12.dp),singleLine=true,
                placeholder={Text(localized("Search songs and artists"))},shape=corners,trailingIcon={Glyph(Icons.Default.Close,"Close search"){back()}})}
            if(app.importing || tg.progress.isNotEmpty()){
                Text(localized(if(app.importing)"Reading audio…" else tg.progress),row,color=Sea)
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical=6.dp))
            }
            if(selecting && library){
                val allSelected=tracks.isNotEmpty() && selection.size==tracks.size
                Column(row.padding(bottom=12.dp).glassPanel(corners)){
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Glyph(if(allSelected)Marks.deselect else Marks.selectAll,
                            if(allSelected)"Deselect all" else "Select all",Green){
                            chosen=if(allSelected)emptySet() else tracks.map{it.key}.toSet()
                        }
                        Box(Modifier.weight(1f)){Label("${selection.size} tracks",14)}
                        Glyph(Icons.Default.Close,"Done"){resetSelection()}
                    }
                    if(selection.isNotEmpty()){
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly,
                            verticalAlignment=Alignment.CenterVertically){
                            Glyph(Icons.Default.PlayArrow,"Play selected",Green){
                                app.play(selection,selection.firstOrNull(app::playable) ?: selection.first())
                                resetSelection()
                            }
                            Glyph(Marks.playlistAdd,"Add to playlist"){pickList=true}
                            if(queue)Glyph(Icons.Default.Delete,"Remove from queue"){
                                app.editQueue(app.queue.filterNot{it.key in chosen})
                                resetSelection()
                            } else Glyph(Marks.queueAdd,"Add to queue"){addSelection(false)}
                            if(cur!=null)Glyph(Marks.next,"Play next"){addSelection(true)}
                            Transport("Shuffle",Green){mix()}
                        }
                    }
                }
            }
            key(tab,list,queue,source,channelId){
                val visible=remember { MutableTransitionState(false).apply {targetState=true} }
                AnimatedVisibility(visible,modifier=Modifier.weight(1f),enter=fadeIn(tween(260))+slideInVertically(tween(260)){it/30}){
                Column(Modifier.fillMaxSize()){
                val songList=rememberLazyListState()
                val drag=remember(songList){QueueDrag(app,songList)}
                if(queue && !selecting)drag.AutoScroll()
                when {
                    library-> LazyColumn(Modifier.weight(1f),state=songList){
                        val nowPlaying = cur.takeUnless { nested || queue }
                        val heroSong = nowPlaying ?: featured
                        if(!selecting && !search && !queue && heroSong != null){
                            val first = heroSong
                            val onPlay = {
                                if (nowPlaying != null) app.service?.toggle()
                                else playCover(first)
                                Unit
                            }
                            app.artVersion
                            if(list!=null)item{ArtPicker(app,"list:$list")}
                            item {
                                Box(row.height(214.dp).glassRim(RoundedCornerShape(26.dp)).clip(RoundedCornerShape(26.dp)).clickable(onClick = onPlay)){
                                    Sleeve(if(list!=null && app.storage.contains("art:list:$list"))first.copy(key="list:$list") else first,Modifier.fillMaxSize())
                                    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(
                                        listOf(Color.Transparent,Ink.copy(.12f),Ink.copy(.88f)))))
                                    Icon(Marks.music,null,Modifier.align(Alignment.TopStart).padding(18.dp),tint=Green)
                                    Column(Modifier.align(Alignment.BottomStart).padding(18.dp).fillMaxWidth(.77f)){
                                        Label(if(nowPlaying != null) "Now playing" else if(channel!=null)channel.title else if(list!=null)list.orEmpty() else if(first.bot)"Telegram" else if(first.demo)"Demo collection" else app.sources[first.source] ?: "On this device",13,Sea)
                                        Spacer(Modifier.height(6.dp))
                                        Label(first.title,25)
                                        Label(first.artist,14,Pearl,false)
                                    }
                                    Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
                                        PlayButton(nowPlaying != null && app.playing, nowPlaying != null && app.loading, click = onPlay)
                                    }
                                }
                                if(first.demo && !nested && !bot.paired)Row(row,horizontalArrangement=Arrangement.SpaceBetween){
                                    TextButton({go(2)}){Text(localized("Connect Telegram"))}
                                    Glyph(Icons.Default.Add,"Import audio",Green){pick()}
                                }
                            }
                        }
                        if(tracks.isNotEmpty()){
                            if(!selecting)item {
                                
                                Row(row.height(60.dp),verticalAlignment=Alignment.CenterVertically){
                                    Box(Modifier.weight(1f)){Label(if(tracks.size==1)"1 track" else "${tracks.size} tracks",19)}
                                    if(!app.offline && !queue && tracks.any{it.bot})
                                        Glyph(Marks.download,"Download all",Fog){bot.pin(tracks)}
                                    if(!queue)SortButton(false,songOrder){
                                        songOrder=it
                                        app.storage.edit().putString(sortKey,it).apply()
                                    }
                                    Glyph(Marks.selectAll,"Select",Green){selecting=true}
                                    Transport("Shuffle",Green){mix()}
                                }
                            }
                            items(tracks,key={it.key}) { t->
                                val checked=t.key in chosen
                                fun toggleTrack(){ chosen=if(checked)chosen-t.key else chosen+t.key }
                                val layout=if(queue)drag.row(t) else Modifier.animateItem()
                                Row(Modifier.fillMaxWidth().then(layout)
                                    .then(if(app.glass && (checked || t.key==cur?.key))
                                        Modifier.padding(horizontal=6.dp).glassPanel(RoundedCornerShape(20.dp))
                                        else Modifier.background(if(checked)Panel else Color.Transparent))
                                    .combinedClickable(
                                        onLongClick={ selecting=true;toggleTrack() },
                                        onClick={
                                            when{
                                                selecting->toggleTrack()
                                                t.oversized && !app.playable(t)->app.matches.prompt=t
                                                queue->{
                                                    if(cur==null || app.service==null)app.play(app.queue,t)
                                                    else if(cur.key!=t.key){
                                                        app.direction=if(app.queue.indexOf(t)<app.queue.indexOf(cur))-1 else 1
                                                        app.current=t
                                                        app.service?.move(0)
                                                    }else app.service?.toggle()
                                                }
                                                t==cur->full=true
                                                else->app.play(tracks,t)
                                            }
                                        }
                                    ).padding(start=if(queue||selecting)4.dp else 20.dp,end=4.dp,top=8.dp,bottom=8.dp),
                                    verticalAlignment=Alignment.CenterVertically){
                                    if(selecting)Checkbox(checked,{toggleTrack()})
                                    else if(queue)drag.Handle(t)
                                    SleeveSmall(t)
                                    Column(Modifier.weight(1f).padding(start=12.dp,end=6.dp)){
                                        Label(t.title,16,if(t==cur)Green else Pearl)
                                        Row(verticalAlignment=Alignment.CenterVertically){
                                            if(t.bot && bot.status(t)=="Cached")
                                                Icon(Marks.cloud,localized("Cached"),Modifier.size(16.dp).padding(end=3.dp),tint=Sea)
                                            Box(Modifier.weight(1f,fill=false)){Label(t.artist,13,Fog,false)}
                                            if(t.seconds>0)Label("  ·  "+time(t.seconds),12,Fog,false)
                                        }
                                    }
                                    if(queue && !selecting)Glyph(Icons.Default.Close,"Remove from queue",Fog){
                                        app.editQueue(app.queue.filterNot { it.key==t.key })
                                    } else if(t.bot && !selecting)DownloadIcon(app,t)
                                    else if(t==cur && app.playing)Icon(Marks.music,localized("Playing"),tint=Green)
                                    if(!selecting)Glyph(Icons.Default.MoreVert,"Options for ${t.title}",Fog){menu=t}
                                }
                            }
                        } else item {
                            Column(row.padding(vertical=24.dp)){
                                Label(if(queue)"No tracks yet" else if(search)"No matching songs" else if(nested)"No tracks yet" else "Start your library",22)
                                Text(localized(when{
                                    queue->"Add songs"
                                    search->"Try a different title or artist."
                                    list!=null->"Choose a song’s menu in Library to add it here."
                                    channel!=null->"Post a song or import older posts in Sources."
                                    source!=null->"Refresh your sources to scan for audio."
                                    else->"Select Telegram chats or import audio from your device."
                                }),color=Fog)
                                if(queue)TextButton({go(0);selecting=true}){Text(localized("Browse library"))}
                                else if(!search)TextButton({go(if(list!=null)0 else 2)}){Text(localized(if(list!=null)"Browse library" else "Open sources"))}
                            }
                        }
                        item {Spacer(Modifier.height(24.dp))}
                    }
                    tab==1-> key(playlistOrder){
                        val entries=remember(bot.channels,app.lists,playlistOrder,app.persian){
                            (bot.channels.values.map{PlaylistEntry(it.title,it.keys,it.id)}+
                                app.lists.map{PlaylistEntry(it.key,it.value)}).sortedPlaylists(playlistOrder,app.persian)
                        }
                        LazyColumn(Modifier.weight(1f)){
                            items(entries,key={it.channelId ?: it.name}){ entry->
                                val song=entry.keys.firstNotNullOfOrNull{indexed[it]}
                                Row(Modifier.fillMaxWidth().then(if(app.glass)
                                    Modifier.padding(horizontal=12.dp,vertical=4.dp).glassPanel(RoundedCornerShape(22.dp))
                                    else Modifier).clickable{
                                    if(entry.channelId!=null)channelId=entry.channelId else list=entry.name
                                }.padding(horizontal=20.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically){
                                    app.artVersion
                                    if(entry.channelId==null && app.storage.contains("art:list:"+entry.name))SleeveSmall(Track("list:"+entry.name,"","",0))
                                    else if(entry.keys.size>=4 && entry.keys.take(4).all{it in indexed}){
                                        Column(Modifier.size(52.dp).clip(RoundedCornerShape(10.dp))){
                                            entry.keys.take(4).chunked(2).forEach{pair->
                                                Row{pair.forEach{id->Sleeve(indexed.getValue(id),Modifier.size(26.dp))}}
                                            }
                                        }
                                    }else if(song!=null)SleeveSmall(song)
                                    else Box(Modifier.size(52.dp).clip(corners).background(Panel),contentAlignment=Alignment.Center){
                                        val icon=when{
                                            entry.channelId!=null->Icons.Default.Send
                                            entry.name=="Favorites"->Icons.Default.Favorite
                                            else->Marks.list
                                        }
                                        Icon(icon,null,tint=Green)
                                    }
                                    Column(Modifier.weight(1f).padding(horizontal=14.dp)){
                                        Label(entry.name,18)
                                        val count=localized("${entry.keys.size} tracks")
                                        if(entry.channelId!=null)Text(localized("Telegram")+" · "+count,color=Sea,fontSize=14.sp)
                                        else Label(count,14,Fog,false)
                                    }
                                    Icon(Icons.Default.KeyboardArrowRight,null,tint=Fog)
                                }
                            }
                            item {TextButton({create=true},row){Text(localized("+  New playlist"))}}
                        }
                    }
                    tab==3->Preferences(app,Modifier.weight(1f))
                    else->Sources(app,Modifier.weight(1f),{pick()},{go(0);source=it},{go(1);channelId=it})
                }
            }
            } }
            AnimatedVisibility(cur!=null,enter=fadeIn()+expandVertically(),exit=fadeOut()+shrinkVertically()){
            val last=remember {mutableStateOf(cur)}
            SideEffect { if(cur!=null)last.value=cur }
            val mini=cur ?: last.value
            if (mini != null) MiniPlayer(app, mini) { resetSelection(); queue = false; full = true }
            }
            NavigationBar(
                modifier=if(app.glass)Modifier.padding(horizontal=10.dp,vertical=6.dp)
                    .glassPanel(RoundedCornerShape(34.dp)) else Modifier,
                containerColor=if(app.glass)Color.Transparent else Ink,tonalElevation=0.dp,windowInsets=WindowInsets(0)){
                sections.forEachIndexed { i,name->
                    NavigationBarItem(!queue && i==tab,{go(i)},icon={
                        Icon(listOf(Marks.music,Marks.list,Icons.Default.Send,Marks.sliders)[i],null)
                    },label={Text(localized(name))},colors=NavigationBarItemDefaults.colors(selectedIconColor=Green,
                        selectedTextColor=Green,unselectedIconColor=Fog,unselectedTextColor=Fog,indicatorColor=if(app.glass)Green.copy(.16f) else Panel))
                }
            }
        }
    }
    }
    }
    if(shuffleScope)ContextPanel(onDismissRequest={shuffleScope=false},title={Text(localized("Shuffle"))},text={
        Column{
            if(selecting && selection.size<tracks.size)TextButton({shuffleSongs(selection)}){Text(localized("Selected songs"))}
            TextButton({shuffleSongs(tracks)}){Text(localized("Search results"))}
            TextButton({
                val all=if(app.showDemo)app.songs+samples else app.songs
                shuffleSongs(if(app.offline)all.filter(bot::available) else all)
            }){Text(localized("Entire library"))}
        }
    },confirmButton={TextButton({shuffleScope=false}){Text(localized("Cancel"))}})
    if(clearQueue)ContextPanel(onDismissRequest={clearQueue=false},title={Text(localized("Clear queue?"))},
        confirmButton={TextButton({clearQueue=false;resetSelection();app.editQueue(emptyList())}){Text(localized("Clear queue"))}},
        dismissButton={TextButton({clearQueue=false}){Text(localized("Cancel"))}})
    if(pickList && !create)ContextPanel(onDismissRequest={pickList=false},title={Text(localized("Add to playlist"))},text={
        Column(Modifier.verticalScroll(rememberScrollState())){
            app.lists.keys.forEach { name->
                TextButton({app.addToPlaylist(name,selection);resetSelection();app.notifyUser("Added to playlist")}){
                    Text(localized(name))
                }
            }
            TextButton({create=true}){Text(localized("New playlist"))}
        }
    },confirmButton={TextButton({pickList=false}){Text(localized("Cancel"))}})
    val selected=menu
    var listMenu by remember(selected?.key){mutableStateOf(false)}
    if(selected!=null && !create) ContextPanel(onDismissRequest={menu=null},title={
        Row(verticalAlignment=Alignment.CenterVertically){
            SleeveSmall(selected)
            Info(selected,Modifier.weight(1f).padding(horizontal=12.dp))
            Glyph(Icons.Default.Close,"Close"){menu=null}
        }
    },text={
        Column(Modifier.verticalScroll(rememberScrollState())){
            if(listMenu){
                MenuLine(Icons.Default.ArrowBack,localized("Back")){listMenu=false}
                app.lists.forEach{(name,ids)->
                    val added=selected.key in ids
                    MenuLine(if(added)Icons.Default.CheckCircle else Icons.Default.Add,localized(name),if(added)Green else Pearl){app.toggle(name,selected)}
                }
                MenuLine(Icons.Default.Add,localized("New playlist"),Sea){create=true}
            }else{
            if(selected.key==cur?.key)MenuLine(Marks.shuffle,tr("Shuffle this artist","پخش تصادفی از این خواننده"),Sea){
                val pool=selected.artistQueue(app.songs+if(selected.demo)samples else emptyList()){
                    bot.available(it)||(!app.offline&&!it.oversized)
                }
                if(pool.size<2)app.notifyUser(if(app.persian)"آهنگ دیگری از این خواننده پیدا نشد" else "No other available songs by this artist")
                else{
                    app.originalQueue=pool
                    app.queue=pool.shuffleFrom(selected)
                    app.shuffle=true
                    if(app.repeat==2)app.repeat=0
                    app.notifyUser(if(app.persian)"${pool.size} آهنگ" else "${pool.size} songs · ${selected.artist}")
                }
                menu=null
            }
            val liked=selected.key in app.lists["Favorites"].orEmpty()
            MenuLine(Icons.Default.Favorite,tr(if(liked)"Remove from favorites" else "Add to favorites",if(liked)"حذف از علاقه‌مندی‌ها" else "افزودن به علاقه‌مندی‌ها"),if(liked)Green else Pearl){app.toggle("Favorites",selected)}
            MenuLine(Marks.playlistAdd,localized("Add to playlist")){listMenu=true}
            if(cur!=null && selected!=cur)MenuLine(Marks.next,tr("Play next","پخش بعدی")){app.enqueue(listOf(selected),true);menu=null}
            if(app.queue.none{it.key==selected.key})MenuLine(Marks.queueAdd,localized("Add to queue")){app.enqueue(listOf(selected));menu=null;app.notifyUser("Added to queue")}
            HorizontalDivider(color=Fog.copy(.16f))
            MenuLine(Marks.music,tr("Choose artwork","انتخاب تصویر")){artworkTrack=selected;menu=null}
            if(!selected.demo && selected.source==0L)MenuLine(Marks.sliders,tr("Edit details","ویرایش اطلاعات")){editing=selected;menu=null}
            if(selected.oversized)MenuLine(Marks.folder,localized(if(app.matches.uri(selected)==null)"Locate file" else "Linked file")){menu=null;app.matches.prompt=selected}
            else if(selected.bot)DownloadAction(app,selected)
            if(queue && selected in app.queue){
                val index=app.queue.indexOf(selected)
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(tr("Move in queue","جابه‌جایی در صف"),Modifier.weight(1f))
                    for(delta in listOf(-1,1)){
                        val target=index+delta
                        IconButton({
                            app.editQueue(app.queue.moved(index,target))
                        },enabled=target in app.queue.indices){
                            Icon(if(delta<0)Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                if(delta<0)tr("Move up","بالا") else tr("Move down","پایین"))
                        }
                    }
                }
            }
            if(queue && selected in app.queue){
                val index=app.queue.indexOf(selected)
                if(index>0)MenuLine(Icons.Default.KeyboardArrowUp,localized("Move to top")){app.editQueue(app.queue.moved(index,0));menu=null}
                if(index<app.queue.lastIndex)MenuLine(Icons.Default.KeyboardArrowDown,localized("Move to end")){app.editQueue(app.queue.moved(index,app.queue.lastIndex));menu=null}
            }
            if(app.queue.any{it.key==selected.key})MenuLine(Icons.Default.Close,localized("Remove from queue")){app.editQueue(app.queue.filterNot{it.key==selected.key});menu=null}
            if(selected.source==0L && !selected.demo)MenuLine(Icons.Default.Delete,localized("Remove from library"),Color(0xffff928c)){if(selected.bot)bot.remove(selected);app.removeTracks{it.key==selected.key};menu=null}
            }
        }
    })
    if(create){
        var name by remember {mutableStateOf("")}
        ContextPanel(onDismissRequest={create=false},title={Text(localized("New playlist"))},text={
            OutlinedTextField(name,{name=it},singleLine=true,label={Text(localized("Playlist name"))})
        },confirmButton={TextButton({
            app.addToPlaylist(name.trim(),if(pickList)selection else listOfNotNull(selected))
            resetSelection()
            create=false;menu=null
        },enabled=name.isNotBlank() && name.trim() !in app.lists){Text(localized("Create"))}})
    }
    if(delete)ContextPanel(onDismissRequest={delete=false},title={Text(localized("Delete playlist?"))},text={Text(localized("Your songs will stay in the library."))},
        confirmButton={TextButton({app.storage.edit().remove("art:list:$list").apply();app.lists=app.lists-list!!;app.save();delete=false;go(1)}){Text(localized("Delete"))}},
        dismissButton={TextButton({delete=false}){Text(localized("Cancel"))}})
}
@Composable private fun MiniPlayer(app: Wave, song: Track, openPlayer: () -> Unit) {
    val canSkip = app.queue.count(app::playable) > 1
    val previous = localized("Previous")
    var drag by remember(song.key) { mutableFloatStateOf(0f) }
    var dragging by remember(song.key) { mutableStateOf(false) }
    val translation by animateFloatAsState(drag, if (dragging) snap() else spring(), label = "Mini player drag")
    Column(
        row.padding(vertical = 5.dp)
            .glassPanel(if (app.glass) RoundedCornerShape(22.dp) else corners)
            .semantics {
                if (canSkip) customActions = listOf(CustomAccessibilityAction(previous) {
                    app.service?.move(-1)
                    true
                })
            }
            .pointerInput(song.key, canSkip) {
                if (!canSkip) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { dragging = true },
                    onDragCancel = { dragging = false; drag = 0f },
                    onDragEnd = {
                        val offset = drag
                        dragging = false
                        drag = 0f
                        if (abs(offset) >= minOf(56.dp.toPx(), size.width * .18f)) {
                            app.service?.move(if (offset < 0) 1 else -1)
                        }
                    },
                ) { _, delta -> drag = (drag + delta).coerceIn(-size.width.toFloat(), size.width.toFloat()) }
            }
            .clickable(onClick = openPlayer),
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(song, Modifier.weight(1f).clipToBounds(), transitionSpec = {
                val direction = app.direction
                (slideInHorizontally(tween(260)) { it * direction } + fadeIn()) togetherWith
                    (slideOutHorizontally(tween(260)) { -it * direction } + fadeOut())
            }, label = "Mini player") { track ->
                Row(Modifier.graphicsLayer { translationX = translation }, verticalAlignment = Alignment.CenterVertically) {
                    SleeveSmall(track)
                    Info(track, Modifier.weight(1f).padding(horizontal = 10.dp))
                }
            }
            PlayButton(app.playing, app.loading, 44) { app.service?.toggle() }
            Transport("Next") { app.service?.move(1) }
        }
        MiniProgress(app)
    }
}

@Composable private fun Sources(app:Wave,m:Modifier,pick:()->Unit,open:(Long)->Unit,openChannel:(Long)->Unit){
    val tg=app.telegram
    var find by remember { mutableStateOf("") }
    var logout by remember {mutableStateOf(false)}
    var help by remember { mutableStateOf(false) }
    if (help) GettingStarted(app) { help = false }
    LazyColumn(m.fillMaxWidth(),contentPadding=PaddingValues(horizontal=20.dp,vertical=8.dp)){
        item {
            SurfaceGroup {
                MenuLine(Marks.music, tr("Getting started","شروع کار")) { help = true }
            }
            Spacer(Modifier.height(12.dp))
            SurfaceGroup {Box(Modifier.padding(14.dp)){BotPanel(app,openChannel)}}
            Spacer(Modifier.height(18.dp))
            Label("On this device",20)
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.weight(1f)){Label("${app.songs.count{it.source==0L && !it.bot}} imported tracks",14,Fog,false)}
                TextButton(pick){Text(localized("Import audio"))}
            }
            MatchingSettings(app)
            if(BuildConfig.TG_ID==0 || app.offline)return@item
            HorizontalDivider(Modifier.padding(vertical=18.dp),color=Panel)
            Label("Telegram",20)
            if(tg.state!="Ready")Text(localized("Wavefold uses the Telegram API. Signing in grants a full client session. Only chats you choose are scanned for music."),Modifier.padding(vertical=10.dp),color=Fog)
            if(tg.error.isNotBlank())Text(tg.error,color=MaterialTheme.colorScheme.error)
            when(tg.state){
                "Disconnected"->Button({tg.start()}){Text(localized("Connect Telegram"))}
                "Ready"->{
                    Row {
                        TextButton({tg.loadChats();tg.sync()}){Text(localized("Refresh"))}
                        TextButton({logout=true}){Text(localized("Sign out"))}
                    }
                    Text(localized("Select chats to sync. Deselecting removes their songs and playlist entries."),color=Fog)
                    OutlinedTextField(find,{find=it},Modifier.fillMaxWidth().padding(vertical=8.dp),placeholder={Text(localized("Find chats"))},singleLine=true)
                }
                else-> key(tg.state){
                    val label=mapOf("WaitPhoneNumber" to "Phone with country code","WaitCode" to "Login code",
                        "WaitEmailAddress" to "Email","WaitEmailCode" to "Email code","WaitPassword" to "Two-step password")[tg.state]
                    if(label!=null){
                        var value by remember {mutableStateOf("")}
                        OutlinedTextField(value,{value=it},singleLine=true,label={Text(localized(label))},
                            keyboardOptions=KeyboardOptions(keyboardType=if(tg.state=="WaitPhoneNumber")KeyboardType.Phone else KeyboardType.Password),
                            visualTransformation=if(tg.state=="WaitPassword")PasswordVisualTransformation() else VisualTransformation.None)
                        Button({tg.submit(value);value=""},enabled=value.isNotBlank()){Text(localized("Continue"))}
                    } else {
                        Text(when(tg.state){
                            "Connecting","WaitTdlibParameters"->"Connecting…"
                            "LoggingOut","Closing"->"Disconnecting…"
                            else->"This login step is unsupported. Use an existing Telegram account."
                        })
                        TextButton({tg.submit("")}){Text(localized("Cancel"))}
                    }
                }
            }
        }
        if(tg.state=="Ready" && !app.offline)items((app.sources+tg.chats).entries.filter{it.value.contains(find,true)},key={it.key}){(id,title)->
            Row(Modifier.fillMaxWidth().padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
                Checkbox(id in app.sources,{tg.select(id,title)})
                Box(Modifier.weight(1f)){Label(title)}
                if(id in app.sources)TextButton({open(id)}){Text(localized("View"))}
            }
        }
    }
    if(logout)ContextPanel(onDismissRequest={logout=false},title={Text(localized("Sign out?"))},text={Text(localized("Telegram tracks will be removed from this library and your playlists."))},
        confirmButton={TextButton({logout=false;tg.submit("")}){Text(localized("Sign out"))}},dismissButton={TextButton({logout=false}){Text(localized("Cancel"))}})
}
