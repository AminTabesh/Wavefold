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
        wave.bot.sync()
        wave.bot.resumeDownloads()
    }
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        if(intent.action=="downloads")wave.showDownloads=true
        enableEdgeToEdge(statusBarStyle=SystemBarStyle.dark(0),navigationBarStyle=SystemBarStyle.dark(0))
        setContent {
            val wave=application as Wave
            val fa=wave.persian
            val family=if(fa)Dana else FontFamily.SansSerif
            val typography=remember(fa){
                val style=androidx.compose.ui.text.TextStyle(fontFamily=family)
                Typography(bodyLarge=style.copy(fontSize=16.sp),bodyMedium=style.copy(fontSize=14.sp),
                    labelLarge=style.copy(fontSize=14.sp),labelMedium=style.copy(fontSize=12.sp),
                    titleLarge=style.copy(fontSize=22.sp),headlineSmall=style.copy(fontSize=24.sp))
            }
            CompositionLocalProvider(Persian provides fa,LocalLayoutDirection provides if(fa)LayoutDirection.Rtl else LayoutDirection.Ltr){
            MaterialTheme(typography=typography,colorScheme=darkColorScheme(primary=Green,onPrimary=Ink,background=Ink,surface=Panel,onSurface=Pearl,secondaryContainer=Panel)){
                Surface(Modifier.fillMaxSize(),color=Ink,contentColor=Pearl){Home(wave)}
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
@Composable private fun Home(app:Wave){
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
    fun go(n:Int){tab=n;channelId=null;list=null;source=null;query="";search=false;queue=false;full=false}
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
            if(lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED))bot.sync()
        }
    }
    val revision=bot.revision
    val cur=app.current
    val tg=app.telegram
    val indexed=remember(app.songs){(app.songs+samples).associateBy {it.key}}
    val channel=bot.channels[channelId]
    val tracks=remember(channel,list,source,query,app.songs,app.lists,app.showDemo,queue,app.queue,app.offline,revision){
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
        if(queue || term.isEmpty()) entries else entries.filter {term in it.title.searchKey() || term in it.artist.searchKey()}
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
            queue->queue=false
            full->full=false
            search->{search=false;query=""}
            nested->go(if(source!=null)2 else tab)
            else->go(0)
        }
    }
    BackHandler(queue||full||search||nested||tab!=0){back()}
    LaunchedEffect(cur){if(cur==null){full=false;queue=false}}
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()){
        AnimatedContent(full && !queue && cur!=null,modifier=Modifier.weight(1f),
            transitionSpec={ (fadeIn(tween(270))+slideInVertically(tween(310)){it/10}) togetherWith fadeOut(tween(160)) },
            label="Player") { expanded ->
            Column(Modifier.fillMaxSize()) {
        if(expanded && cur!=null){
            PlayerScreen(app,cur,{full=false},{queue=true},{menu=cur})
        } else {
            Row(Modifier.fillMaxWidth().padding(start=if(nested||queue)4.dp else 20.dp,end=8.dp).height(72.dp),verticalAlignment=Alignment.CenterVertically){
                if(nested||queue)Glyph(Icons.Default.ArrowBack,"Back"){back()}
                Crossfade(title,Modifier.weight(1f),tween(240),label="Title"){heading->
                    Label(heading,if(nested)24 else 32)
                }
                if(app.offline && !nested && !queue)Label("Offline",12,Sea)
                if(!nested && !queue && tab==0)Glyph(Marks.download,tr("Downloads","دانلودها"),if(bot.pending.isEmpty())Pearl else Green){app.showDownloads=true}
                if(library && !queue){
                    Glyph(Icons.Default.Search,"Search"){search=!search;query=""}
                    if(list!=null && list!="Favorites")Glyph(Icons.Default.Delete,"Delete playlist"){delete=true}
                    else if(!nested)Glyph(Icons.Default.Add,"Import audio"){pick()}
                } else if(tab==1 && !queue)Glyph(Icons.Default.Add,"New playlist"){create=true}
            }
            AnimatedVisibility(search && !queue){OutlinedTextField(query,{query=it},row.padding(bottom=12.dp),singleLine=true,
                placeholder={Text(localized("Search songs and artists"))},shape=corners,trailingIcon={Glyph(Icons.Default.Close,"Close search"){back()}})}
            if(app.importing || tg.progress.isNotEmpty()){
                Text(localized(if(app.importing)"Reading audio…" else tg.progress),row,color=Sea)
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical=6.dp))
            }
            key(tab,list,queue,source,channelId){
                val visible=remember { MutableTransitionState(false).apply {targetState=true} }
                AnimatedVisibility(visible,modifier=Modifier.weight(1f),enter=fadeIn(tween(260))+slideInVertically(tween(260)){it/30}){
                Column(Modifier.fillMaxSize()){
                when {
                    library-> LazyColumn(Modifier.weight(1f)){
                        if(!search && !queue && tracks.isNotEmpty()){
                            val first=tracks.first()
                            item {
                                Box(row.height(214.dp).clip(RoundedCornerShape(26.dp)).clickable {app.play(tracks,first)}){
                                    Sleeve(first,Modifier.fillMaxSize())
                                    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(
                                        listOf(Color.Transparent,Ink.copy(.12f),Ink.copy(.88f)))))
                                    Icon(Marks.music,null,Modifier.align(Alignment.TopStart).padding(18.dp),tint=Green)
                                    Column(Modifier.align(Alignment.BottomStart).padding(18.dp).fillMaxWidth(.77f)){
                                        Label(if(channel!=null)channel.title else if(list!=null)list.orEmpty() else if(first.bot)"Telegram" else if(first.demo)"Demo collection" else app.sources[first.source] ?: "On this device",13,Sea)
                                        Spacer(Modifier.height(6.dp))
                                        Label(first.title,25)
                                        Label(first.artist,14,Pearl,false)
                                    }
                                    PlayButtonBox(Modifier.align(Alignment.BottomEnd).padding(16.dp)){app.play(tracks,first)}
                                }
                                if(first.demo && !nested && !bot.paired)Row(row,horizontalArrangement=Arrangement.SpaceBetween){
                                    TextButton({go(2)}){Text(localized("Connect Telegram"))}
                                    Glyph(Icons.Default.Add,"Import audio",Green){pick()}
                                }
                            }
                        }
                        if(tracks.isNotEmpty()){
                            item {
                                
                                Row(row.height(60.dp),verticalAlignment=Alignment.CenterVertically){
                                    Box(Modifier.weight(1f)){Label(if(tracks.size==1)"1 track" else "${tracks.size} tracks",19)}
                                    if(!app.offline && !queue && tracks.any{it.bot})
                                        Glyph(Marks.download,"Download all",Fog){bot.pin(tracks)}
                                    Transport("Shuffle",Green){app.play(tracks,tracks.random(),true)}
                                }
                            }
                            items(tracks,key={it.key}) { t->
                                Row(Modifier.fillMaxWidth().animateItem().clickable {
                                    if(queue){app.direction=if(app.queue.indexOf(t)<app.queue.indexOf(cur))-1 else 1;app.current=t;app.service?.move(0);queue=false}
                                    else if(t==cur)full=true else app.play(tracks,t)
                                }.padding(start=20.dp,end=4.dp,top=8.dp,bottom=8.dp),verticalAlignment=Alignment.CenterVertically){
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
                                    if(t.bot)DownloadIcon(app,t)
                                    else if(t==cur && app.playing)Icon(Marks.music,localized("Playing"),tint=Green)
                                    Glyph(Icons.Default.MoreVert,"Options for ${t.title}",Fog){menu=t}
                                }
                            }
                        } else item {
                            Column(row.padding(vertical=24.dp)){
                                Label(if(search)"No matching songs" else if(nested)"No tracks yet" else "Start your library",22)
                                Text(localized(when{
                                    search->"Try a different title or artist."
                                    list!=null->"Choose a song’s menu in Library to add it here."
                                    channel!=null->"Post a song or import older posts in Sources."
                                    source!=null->"Refresh your sources to scan for audio."
                                    else->"Select Telegram chats or import audio from your device."
                                }),color=Fog)
                                if(!search)TextButton({go(if(list!=null)0 else 2)}){Text(localized(if(list!=null)"Browse library" else "Open sources"))}
                            }
                        }
                        item {Spacer(Modifier.height(24.dp))}
                    }
                    tab==1-> LazyColumn(Modifier.weight(1f)){
                        items(bot.channels.values.toList(),key={it.id}) { c->
                            val songs=c.keys.mapNotNull { indexed[it] }
                            Row(Modifier.fillMaxWidth().clickable {channelId=c.id}.padding(horizontal=20.dp,vertical=10.dp),
                                verticalAlignment=Alignment.CenterVertically){
                                if(songs.isEmpty())Icon(Icons.Default.Send,null,Modifier.size(52.dp),tint=Green)
                                else SleeveSmall(songs.first())
                                Column(Modifier.weight(1f).padding(horizontal=14.dp)){
                                    Label(c.title,18)
                                    Text(localized("Telegram")+" · "+localized("${songs.size} tracks"),color=Sea,fontSize=14.sp)
                                }
                                Icon(Icons.Default.KeyboardArrowRight,null,tint=Fog)
                            }
                        }
                        items(app.lists.keys.toList()){ name->
                            val keys=app.lists[name].orEmpty()
                            Row(Modifier.fillMaxWidth().clickable{list=name}.padding(horizontal=20.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically){
                                val song=keys.firstNotNullOfOrNull{indexed[it]}
                                if(song!=null)SleeveSmall(song) else Box(Modifier.size(52.dp).clip(corners).background(Panel),contentAlignment=Alignment.Center){
                                    Icon(if(name=="Favorites")Icons.Default.Favorite else Icons.Default.List,null,tint=Green)
                                }
                                Column(Modifier.weight(1f).padding(horizontal=14.dp)){Label(name,18);Label("${keys.size} tracks",14,Fog,false)}
                                Icon(Icons.Default.KeyboardArrowRight,null,tint=Fog)
                            }
                        }
                        item {TextButton({create=true},row){Text(localized("+  New playlist"))}}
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
            if(mini!=null) Column(row.padding(vertical=5.dp).clip(corners).background(Panel).clickable{queue=false;full=true}){
                Row(Modifier.padding(8.dp),verticalAlignment=Alignment.CenterVertically){
                AnimatedContent(mini,Modifier.weight(1f).clipToBounds(),transitionSpec={
                    val dir=app.direction
                    (slideInHorizontally(tween(260)){it*dir}+fadeIn()) togetherWith
                        (slideOutHorizontally(tween(260)){-it*dir}+fadeOut())
                },label="Mini player"){song->
                    Row(verticalAlignment=Alignment.CenterVertically){
                        SleeveSmall(song)
                        Info(song,Modifier.weight(1f).padding(horizontal=10.dp))
                    }
                }
                PlayButton(app.playing,app.loading,44){app.service?.toggle()}
                Transport("Next"){app.service?.move(1)}
                }
                MiniProgress(app)
            }
            }
            NavigationBar(containerColor=Ink,tonalElevation=0.dp,windowInsets=WindowInsets(0)){
                sections.forEachIndexed { i,name->
                    NavigationBarItem(!queue && i==tab,{go(i)},icon={
                        Icon(listOf(Marks.music,Marks.list,Icons.Default.Send,Marks.sliders)[i],null)
                    },label={Text(localized(name))},colors=NavigationBarItemDefaults.colors(selectedIconColor=Green,
                        selectedTextColor=Green,unselectedIconColor=Fog,unselectedTextColor=Fog,indicatorColor=Panel))
                }
            }
        }
    }
    }
    }
    val selected=menu
    if(selected!=null && !create) AlertDialog(onDismissRequest={menu=null},title={Label(selected.title,20)},text={
        Column(Modifier.verticalScroll(rememberScrollState())){
            if(selected.bot)DownloadAction(app,selected)
            Label(if(selected.bot)"Telegram" else app.sources[selected.source] ?: if(selected.demo)"Demo" else "Device",14,Fog)
            app.lists.forEach{(name,ids)->
                Row(Modifier.fillMaxWidth().clickable{app.toggle(name,selected)}.padding(vertical=12.dp)){
                    Icon(if(selected.key in ids)Icons.Default.CheckCircle else Icons.Default.Add,null,tint=Green)
                    Spacer(Modifier.width(10.dp));Label(name)
                }
            }
            TextButton({create=true}){Text(localized("New playlist"))}
            if(cur!=null && selected!=cur)TextButton({
                val rest=app.queue.filterNot{it.key==selected.key}.toMutableList()
                rest.add((rest.indexOf(cur)+1).coerceIn(0,rest.size),selected)
                app.queue=rest
                menu=null
            }){
                Icon(Marks.next,null)
                Text(tr("  Play next","  پخش بعدی"))
            }
            if(selected !in app.queue && cur!=null)TextButton({app.queue=app.queue+selected;menu=null}){Text(localized("Add to queue"))}
            if(queue && selected in app.queue){
                val index=app.queue.indexOf(selected)
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(tr("Move in queue","جابه‌جایی در صف"),Modifier.weight(1f))
                    for(delta in listOf(-1,1)){
                        val target=index+delta
                        IconButton({
                            app.queue=app.queue.toMutableList().apply {add(target,removeAt(index))}
                        },enabled=target in app.queue.indices){
                            Icon(if(delta<0)Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                if(delta<0)tr("Move up","بالا") else tr("Move down","پایین"))
                        }
                    }
                }
            }
            if(selected in app.queue && selected!=cur)TextButton({app.queue=app.queue-selected;menu=null}){Text(localized("Remove from queue"))}
            if(selected.source==0L && !selected.demo)TextButton({if(selected.bot)bot.remove(selected);app.removeTracks{it==selected};menu=null}){Text(localized("Remove from library"))}
        }
    },confirmButton={TextButton({menu=null}){Text(localized("Done"))}})
    if(create){
        var name by remember {mutableStateOf("")}
        AlertDialog(onDismissRequest={create=false},title={Text(localized("New playlist"))},text={
            OutlinedTextField(name,{name=it},singleLine=true,label={Text(localized("Playlist name"))})
        },confirmButton={TextButton({
            app.lists=app.lists+(name.trim() to listOfNotNull(selected?.key));app.save()
            create=false;menu=null
        },enabled=name.isNotBlank() && name.trim() !in app.lists){Text(localized("Create"))}})
    }
    if(delete)AlertDialog(onDismissRequest={delete=false},title={Text(localized("Delete playlist?"))},text={Text(localized("Your songs will stay in the library."))},
        confirmButton={TextButton({app.lists=app.lists-list!!;app.save();delete=false;go(1)}){Text(localized("Delete"))}},
        dismissButton={TextButton({delete=false}){Text(localized("Cancel"))}})
}
@Composable private fun PlayButtonBox(m:Modifier,play:()->Unit){Box(m){PlayButton(false,click=play)}}

@Composable private fun Sources(app:Wave,m:Modifier,pick:()->Unit,open:(Long)->Unit,openChannel:(Long)->Unit){
    val tg=app.telegram
    var find by remember { mutableStateOf("") }
    var logout by remember {mutableStateOf(false)}
    LazyColumn(m.fillMaxWidth(),contentPadding=PaddingValues(horizontal=20.dp,vertical=8.dp)){
        item {
            SurfaceGroup {Box(Modifier.padding(14.dp)){BotPanel(app,openChannel)}}
            Spacer(Modifier.height(18.dp))
            Label("On this device",20)
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.weight(1f)){Label("${app.songs.count{it.source==0L && !it.bot}} imported tracks",14,Fog,false)}
                TextButton(pick){Text(localized("Import audio"))}
            }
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
    if(logout)AlertDialog(onDismissRequest={logout=false},title={Text(localized("Sign out?"))},text={Text(localized("Telegram tracks will be removed from this library and your playlists."))},
        confirmButton={TextButton({logout=false;tg.submit("")}){Text(localized("Sign out"))}},dismissButton={TextButton({logout=false}){Text(localized("Cancel"))}})
}
