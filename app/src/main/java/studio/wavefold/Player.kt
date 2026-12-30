package studio.wavefold

import android.os.SystemClock
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlin.math.*

@Composable fun CoverCarousel(app:Wave,t:Track,modifier:Modifier){
    Box(modifier.clipToBounds()){
        AnimatedContent(t,transitionSpec={
            val direction=app.direction
            (slideInHorizontally(tween(300)){it*direction}+fadeIn(tween(190))) togetherWith
                (slideOutHorizontally(tween(300)){-it*direction}+fadeOut(tween(260)))
        },label="Track cover"){song->
            var displacement by remember {mutableFloatStateOf(0f)}
            var dragging by remember {mutableStateOf(false)}
            val shift by animateFloatAsState(displacement,
                if(dragging)snap() else spring(stiffness=480f),label="Cover drag")
            Sleeve(song,Modifier.fillMaxSize().pointerInput(song.key){
                detectHorizontalDragGestures(
                    onDragStart={dragging=true},
                    onDragCancel={dragging=false;displacement=0f},
                    onDragEnd={
                        val skip=abs(displacement)>size.width*.17f && app.queue.size>1
                        if(skip && app.service!=null && app.current==song){
                            // Keep the outgoing cover at the release offset as it slides away.
                            app.service?.move(if(displacement<0)1 else -1)
                        }else{
                            dragging=false
                            displacement=0f
                        }
                    }
                ){change,amount->
                    change.consume()
                    displacement=(displacement+amount).coerceIn(-size.width.toFloat(),size.width.toFloat())
                }
            }.graphicsLayer {translationX=shift}.clip(RoundedCornerShape(22.dp)))
        }
    }
}

@Composable fun PlayerScreen(app:Wave,t:Track,close:()->Unit,queue:()->Unit,more:()->Unit){
    val view=androidx.compose.ui.platform.LocalView.current
    DisposableEffect(view){
        val controls=androidx.core.view.ViewCompat.getWindowInsetsController(view)
        val bars=androidx.core.view.WindowInsetsCompat.Type.systemBars()
        val previous=controls?.systemBarsBehavior
        controls?.systemBarsBehavior=androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controls?.hide(bars)
        onDispose{
            controls?.show(bars)
            if(previous!=null)controls.systemBarsBehavior=previous
        }
    }
    val liked=t.key in app.lists["Favorites"].orEmpty()
    var tools by remember {mutableStateOf(false)}
    val scroll=rememberScrollState()
    val accent by animateColorAsState(app.tint?.takeIf{it.first==t.key}?.second ?: listOf(Color(0xff174730),Color(0xff163d44),Color(0xff3f263c),
        Color(0xff283a54))[t.key.hashCode().mod(4)],tween(520),label="Cover tint")
    BoxWithConstraints(Modifier.fillMaxSize().then(if(app.glass)Modifier
        else Modifier.background(Brush.verticalGradient(listOf(accent,Ink,Ink))))){
        val side=minOf(maxWidth-44.dp,maxHeight*.43f,430.dp).coerceAtLeast(155.dp)
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal=22.dp).padding(bottom=28.dp),
            horizontalAlignment=Alignment.CenterHorizontally){
            Row(Modifier.fillMaxWidth().height(58.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                Glyph(Icons.Default.KeyboardArrowDown,"Minimize",click=close)
                Column(horizontalAlignment=Alignment.CenterHorizontally){
                    Text(localized("Now playing"),fontSize=14.sp,fontWeight=FontWeight.Bold)
                    Text("${app.queue.indexOf(t)+1} / ${app.queue.size}",fontSize=12.sp,color=Fog)
                }
                Glyph(Icons.Default.MoreVert,"Options",click=more)
            }
            CoverCarousel(app,t,Modifier.size(side).glassRim(RoundedCornerShape(22.dp)))
            Row(Modifier.padding(top=16.dp),verticalAlignment=Alignment.CenterVertically){
                Crossfade(t,Modifier.weight(1f),tween(180),label="Title"){song->
                    Column{
                        Text(song.title,fontSize=25.sp,lineHeight=32.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text(listOf(localized(song.artist),song.album).filter{it.isNotBlank()}.joinToString(" · "),color=Fog,fontSize=16.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                }
                if(t.bot)DownloadIcon(app,t)
                Glyph(if(liked)Icons.Default.Favorite else Icons.Default.FavoriteBorder,"Favorite",if(liked)Green else Pearl){app.toggle("Favorites",t)}
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr){
                key(t.key){Timeline(app,t)}
                Row(Modifier.fillMaxWidth().padding(vertical=10.dp).then(if(app.glass)
                    Modifier.glassPanel(RoundedCornerShape(44.dp)).padding(horizontal=5.dp,vertical=5.dp)
                    else Modifier),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                    Transport("Shuffle",if(app.shuffle)Green else Fog){
                        app.shuffle=!app.shuffle
                        app.queue=if(app.shuffle)app.queue.shuffleFrom(t) else app.queue.restoreOrder(app.originalQueue)
                    }
                    Transport("Previous"){app.service?.move(-1)}
                    PlayButton(app.playing,app.loading,70){app.service?.toggle()}
                    Transport("Next"){app.service?.move(1)}
                    Box {
                        Transport("Repeat",if(app.repeat==0)Fog else Green){
                            app.repeat=(app.repeat+1)%3
                            app.notifyUser(listOf("Repeat off","Repeat queue","Repeat song")[app.repeat])
                        }
                        if(app.repeat==2)Text("1",Modifier.align(Alignment.TopEnd),color=Green)
                    }
                }
                Row(Modifier.fillMaxWidth().glassPanel(RoundedCornerShape(28.dp),Panel.copy(.72f)),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically){
                    Glyph(Marks.speed,tr("Playback tools","کنترل پخش"),if(app.speed!=1f)Green else Fog){tools=true}
                    for(delta in listOf(-10,10)){
                        IconButton({app.service?.seek(app.position+delta*1000)}){
                            Text(if(delta<0)"−10" else "+10",fontWeight=FontWeight.Bold)
                        }
                    }
                    Glyph(Marks.timer,tr("Sleep timer","زمان‌سنج خواب"),if(app.sleepUntil>0)Green else Fog){tools=true}
                    Glyph(Marks.list,"Play queue",Fog,queue)
                }
            }
            Spacer(Modifier.height(18.dp))
            key(t.key){Lyrics(app,t)}
        }
    }
    if(tools)PlaybackTools(app){tools=false}
}

@Composable fun PlaybackTools(app:Wave,close:()->Unit){
    var now by remember {mutableLongStateOf(SystemClock.elapsedRealtime())}
    LaunchedEffect(app.sleepUntil){
        while(app.sleepUntil>0){now=SystemClock.elapsedRealtime();delay(1000)}
    }
    ContextPanel(onDismissRequest=close,title={Text(tr("Playback","پخش"))},text={
        Column(Modifier.verticalScroll(rememberScrollState())){
            GroupHeading(tr("Player volume","صدای پخش‌کننده")+" · ${(app.volume*100).roundToInt()}%")
            Slider(app.volume,{app.service?.volume(it)})
            GroupHeading(tr("Speed","سرعت")+" · ${app.speed}×")
            Slider(app.speed,{app.service?.speed((it*4).roundToInt()/4f)},valueRange=.5f..2f,steps=5)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                for(rate in listOf(.75f,1f,1.5f,2f))TextButton({app.service?.speed(rate)},Modifier.weight(1f),contentPadding=PaddingValues(0.dp)){Text("$rate×")}
            }
            val remaining=((app.sleepUntil-now)/1000).coerceAtLeast(0).toInt()
            GroupHeading(tr("Sleep timer","زمان‌سنج خواب")+if(remaining>0)" · "+time(remaining) else "")
            for(minutes in listOf(15,30,45,60,0)){
                Row(Modifier.fillMaxWidth().clickable { app.service?.sleep(minutes);close() }.padding(vertical=11.dp)){
                    Icon(Marks.timer,null,tint=Fog)
                    Spacer(Modifier.width(10.dp))
                    Text(if(minutes==0)tr("Turn off","خاموش") else tr("$minutes minutes","$minutes دقیقه"))
                }
            }
        }
    },confirmButton={TextButton(close){Text(localized("Done"))}})
}

@Composable fun DownloadIcon(app:Wave,t:Track){
    val bot=app.bot
    if(t.oversized){
        val linked=app.matches.uri(t)!=null
        Glyph(if(linked)Icons.Default.CheckCircle else Marks.folder,if(linked)"Linked file" else "Locate file",if(linked)Green else Sea){
            app.matches.prompt=t
        }
        return
    }
    val saved=remember(t,bot.revision){bot.downloaded(t)}
    val queued=t.key in bot.pins && !saved
    val active=bot.transfers.track==t
    if(saved){
        Icon(Icons.Default.CheckCircle,localized("Downloaded"),Modifier.padding(12.dp).size(24.dp),tint=Green)
    }else if(queued){
        Box(contentAlignment=Alignment.Center){
            if(active)CircularProgressIndicator(progress={bot.transfers.percent.coerceAtLeast(0)/100f},modifier=Modifier.size(34.dp),strokeWidth=2.dp)
            Glyph(Icons.Default.Close,"Cancel download",Green){bot.cancelDownloads(t.key)}
        }
    }else Glyph(Marks.download,"Download"){bot.pin(listOf(t))}
}
