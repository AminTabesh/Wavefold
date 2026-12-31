package studio.wavefold

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.*
import kotlin.math.*

@Composable fun Timeline(app:Wave,t:Track) {
    var drag by remember(t.key){mutableStateOf<Float?>(null)}
    val duration=app.duration.coerceAtLeast(1)
    val progress by animateFloatAsState((app.position.toFloat()/duration).coerceIn(0f,1f),
        if(app.seeking || !app.playing)snap() else tween(80,easing=LinearEasing),label="Playback")
    val level=drag ?: if(app.seeking)app.position.toFloat()/duration else progress
    val emphasis by animateFloatAsState(if(drag!=null)1.3f else 1f,tween(140),label="Scrub")
    val title=translate("Seek",app.persian)
    Column {
        Canvas(Modifier.fillMaxWidth().height(64.dp).semantics {
            contentDescription=title
            progressBarRangeInfo=ProgressBarRangeInfo(level,0f..1f)
            setProgress {app.service?.seek((duration*it).toInt());true}
        }.pointerInput(t.key,duration,app.loading){
            if(app.loading)return@pointerInput
            awaitEachGesture {
                val down=awaitFirstDown()
                down.consume()
                fun fraction(x:Float)=((x-8.dp.toPx())/(size.width-16.dp.toPx())).coerceIn(0f,1f)
                drag=fraction(down.position.x)
                try {
                    while(true){
                        val change=awaitPointerEvent().changes.firstOrNull{it.id==down.id} ?: break
                        if(change.isConsumed)break
                        change.consume()
                        drag=fraction(change.position.x)
                        if(!change.pressed){
                            app.service?.seek((duration*drag!!).roundToInt())
                            break
                        }
                    }
                } finally {drag=null}
            }
        }){
            val edge=8.dp.toPx()
            val span=size.width-edge*2
            val x=edge+span*level
            val y=center.y
            val count=(span/4.dp.toPx()).roundToInt().coerceAtLeast(2)
            val seed=(t.title.hashCode()%31).toFloat()
            repeat(count+1){i->
                val bar=edge+span*i/count
                val wave=abs(sin(i*.23f+seed)*.52f+cos(i*.49f)*.25f+sin(i*1.63f)*.23f)
                val half=(3f+wave*14f)*density*emphasis
                drawLine(if(bar<=x)Green else Color(0xff46584c),Offset(bar,y-half),Offset(bar,y+half),2.3.dp.toPx(),StrokeCap.Round)
            }
            drawCircle(Green.copy(.18f),11.dp.toPx()*emphasis,Offset(x,y))
            drawCircle(Green,6.dp.toPx()*emphasis,Offset(x,y))
            drawCircle(Ink,2.dp.toPx(),Offset(x,y))
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
            Text(time((drag?.let{it*duration}?.toInt() ?: app.position)/1000),color=Fog,fontSize=13.sp)
            if(app.loading)Text(translate("Preparing audio…",app.persian),color=Green)
            Text(time(app.duration/1000),color=Fog,fontSize=13.sp)
        }
    }
}

@Composable fun BotPanel(app:Wave,open:(Long)->Unit) {
    val bot=app.bot
    val context=LocalContext.current
    var token by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    fun tr(en:String,fa:String)=if(app.persian)fa else en
    Column(Modifier.fillMaxWidth().animateContentSize(),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(tr("Telegram bot","ربات تلگرام"),fontSize=22.sp)
        if(bot.error.isNotEmpty())Text(translate(bot.error,app.persian),color=MaterialTheme.colorScheme.error)
        if(bot.username.isBlank()){
            Text(tr("Create a dedicated bot with /newbot in @BotFather. Paste the full token here.",
                "با دستور ‎/newbot در ‎@BotFather یک ربات اختصاصی بسازید و توکن کامل را وارد کنید."),color=Fog)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr){
                OutlinedTextField(token,{token=it},Modifier.fillMaxWidth(),singleLine=true,
                    visualTransformation=PasswordVisualTransformation(),shape=RoundedCornerShape(16.dp),
                    label={Text(tr("Bot token","توکن ربات"))})
            }
            Button({bot.connect(token);token=""},enabled=token.isNotBlank() && !app.offline && !bot.busy){
                Text(tr("Connect bot","اتصال ربات"))
            }
        } else {
            Text("@"+bot.username,color=Green)
            if(!bot.paired){
                val clipboard=LocalClipboardManager.current
                val command="/start "+bot.nonce
                val copied=tr("Pairing command copied","دستور اتصال کپی شد")
                val status=when {
                    app.offline->tr("Turn off offline mode to pair.","برای اتصال، حالت آفلاین را خاموش کنید.")
                    bot.unmatchedStart->tr("Start received without the matching code.","دستور شروع با کد صحیح دریافت نشد.")
                    bot.lastSync>0->tr("Waiting for your pairing command","در انتظار دستور اتصال شما")
                    else->tr("Pair your account","اتصال حساب شما")
                }
                Text(status,color=Sea)
                Text(tr("Tap Start in Telegram. If you already did, copy the command below and send it privately to this bot. Return here for confirmation.",
                    "در تلگرام شروع را بزنید. اگر قبلاً این کار را کرده‌اید، دستور زیر را کپی کنید و در گفتگوی خصوصی همین ربات بفرستید. برای تأیید به اینجا برگردید."))
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr){
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(command, color=Green, fontSize=14.sp)
                    }
                }
                OutlinedButton({
                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(command))
                    app.notifyUser(copied)
                }){Text(tr("Copy pairing command","کپی دستور اتصال"))}
                Button({
                    val url="https://t.me/${bot.username}?start=${bot.nonce}"
                    runCatching {context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}
                        .onFailure{app.notifyUser("Open Telegram")}
                },enabled=!app.offline){ Text(tr("Open Telegram","باز کردن تلگرام")) }
            } else {
                Text(tr("Account paired","حساب متصل شد"),color=Green)
                Text(tr("Forward songs to this bot. Open Wavefold within 24 hours to collect them.",
                    "آهنگ‌ها را به ربات بفرستید و تا ۲۴ ساعت بعد برنامه را برای دریافت آن‌ها باز کنید."),color=Fog)
                Text(tr("Bot tracks","آهنگ‌های ربات")+"  "+app.songs.count{it.bot},color=Green)
            }
            Row {
                Button({bot.sync()},enabled=!app.offline && !bot.busy){
                    Icon(Icons.Default.Refresh,null,Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if(bot.paired)tr("Sync now","همگام‌سازی") else tr("Check pairing","بررسی اتصال"))
                }
                TextButton({confirm=true}){Text(tr("Disconnect","قطع اتصال"))}
            }
            if(bot.paired) {
                ChannelPanel(app,open)
            }
        }
        AnimatedVisibility(bot.busy || bot.pending.isNotEmpty()){LinearProgressIndicator(Modifier.fillMaxWidth())}
        HorizontalDivider(Modifier.padding(vertical=12.dp),color=Panel)
    }
    if(confirm)ContextPanel(onDismissRequest={confirm=false},title={Text(tr("Disconnect bot?","اتصال ربات قطع شود؟"))},
        text={Text(tr("This removes all bot songs, downloads and their playlist entries.","آهنگ‌ها و دانلودهای ربات از دستگاه و فهرست‌ها حذف می‌شوند."))},
        confirmButton={TextButton({bot.disconnect();confirm=false}){Text(tr("Disconnect","قطع اتصال"))}},
        dismissButton={TextButton({confirm=false}){Text(tr("Cancel","لغو"))}})
}

@Composable fun DownloadAction(app:Wave,t:Track){
    val bot=app.bot
    if(t.fileId.isBlank() && !bot.available(t)){
        Text(tr("Audio missing","فایل موجود نیست"),color=Fog,fontSize=11.sp)
        return
    }
    val state=remember(bot.revision,bot.pending,bot.pins,t){bot.status(t)}
    val pinned=t.key in bot.pins
    Row(Modifier.fillMaxWidth().animateContentSize(),verticalAlignment=Alignment.CenterVertically){
        Text(localized(state),Modifier.weight(1f),color=Sea,fontSize=13.sp)
        if(t.bytes<=20*1024*1024)TextButton({
            if(bot.downloaded(t))bot.remove(t) else if(pinned)bot.cancelDownloads(t.key) else bot.pin(listOf(t))
        }){
            Text(localized(if(!pinned)"Download" else if(state=="Downloaded")"Remove download" else "Cancel download"))
        }
    }
}

@Composable fun MiniProgress(app:Wave){
    val played by animateFloatAsState((app.position.toFloat()/app.duration.coerceAtLeast(1)).coerceIn(0f,1f),
        if(app.seeking || !app.playing)snap() else tween(80,easing=LinearEasing),label="Mini progress")
    Canvas(Modifier.fillMaxWidth().height(2.dp)){
        drawRect(Green.copy(.12f))
        drawRect(Green,size=size.copy(width=size.width*played))
    }
}
