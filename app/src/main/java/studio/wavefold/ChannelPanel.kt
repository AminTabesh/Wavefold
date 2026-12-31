package studio.wavefold

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable fun ChannelPanel(app:Wave,open:(Long)->Unit){
    val bot=app.bot
    var link by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Long?>(null) }
    fun tr(en:String,fa:String)=if(app.persian)fa else en
    Column(Modifier.fillMaxWidth().animateContentSize(),verticalArrangement=Arrangement.spacedBy(8.dp)){
        HorizontalDivider(color=Panel)
        Text(tr("Automatic sync","همگام‌سازی خودکار"),fontSize=20.sp)
        Text(tr("Checks your bot and channels. Live checks hourly in the background. Android may delay sync.",
            "ربات و کانال‌ها بررسی می‌شوند. در حالت زنده، بررسی پس‌زمینه هر ساعت است. اندروید ممکن است همگام‌سازی را به تأخیر بیندازد."),color=Fog)
        val labels=listOf(tr("Live","زنده"),tr("1 hour","۱ ساعت"),tr("6 hours","۶ ساعت"),tr("Daily","روزانه"))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            intervals.forEachIndexed{i,h->
                FilterChip(bot.syncHours==h,{bot.interval(h)},label={Text(labels[i],fontSize=12.sp)})
            }
        }
        if(bot.syncHours==24)Text(tr("Telegram keeps updates for 24 hours. Daily sync may miss posts.",
            "تلگرام به‌روزرسانی‌ها را تا ۲۴ ساعت نگه می‌دارد. ممکن است در حالت روزانه پست‌هایی از دست بروند."),color=Sea)
        val publisher=bot.publisher
        var confirm by remember{mutableStateOf<MusicChannel?>(null)}
        val warning=tr("Post new local imports and private bot songs here? This replaces any previous destination and clears its queue.",
            "آهنگ‌های جدید محلی و پیام خصوصی ربات اینجا منتشر شوند؟ مقصد قبلی جایگزین و صف آن پاک می‌شود.")
        confirm?.let{channel->
            AlertDialog(onDismissRequest={confirm=null},title={Text(channel.title)},text={Text(warning)},
                confirmButton={TextButton({confirm=null;bot.enablePosting(channel.id)}){Text(tr("Enable posting","فعال‌سازی انتشار"))}},
                dismissButton={TextButton({confirm=null}){Text(tr("Cancel","لغو"))}})
        }
        Text(tr("Channels","کانال‌ها"),fontSize=22.sp)
        Text(tr("Make the bot an admin, then post a song or paste a channel post link. New songs appear in Playlists.",
            "ربات را مدیر کنید و آهنگی بفرستید یا لینک یک پست را وارد کنید. آهنگ‌های جدید در فهرست‌ها نمایش داده می‌شوند."),color=Fog)
        OutlinedTextField(link,{link=it},Modifier.fillMaxWidth(),singleLine=true,
            label={Text(tr("Post link or @channel","لینک پست یا نام کاربری کانال"))})
        Button({bot.addChannel(link)},enabled=!app.offline && !bot.adding && link.isNotBlank()){
            Text(tr("Add channel","افزودن کانال"))
        }
        if(bot.adding)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(bot.channelError.isNotEmpty())Text(localized(bot.channelError),color=MaterialTheme.colorScheme.error)
        for(c in bot.channels.values)key(c.id){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Text(c.title,fontSize=18.sp)
                    Text(if(c.enabled)localized("${c.keys.size} tracks") else tr("Paused","متوقف"),color=Sea)
                }
                Switch(c.enabled,{if(it)bot.addChannel(c.id.toString()) else bot.pauseChannel(c.id)},
                    enabled=!app.offline && !bot.adding)
            }
            Row {
                TextButton({open(c.id)}){Text(tr("Play playlist","نمایش فهرست"))}
                TextButton({selected=c.id},enabled=c.enabled && !bot.importing && !app.offline){
                    Text(tr("Import older posts","ورود پست‌های قبلی"))
                }
            }
            if(c.enabled) {
                val posting=publisher.destination==c.id
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text(tr("Post new songs here","انتشار آهنگ‌های جدید در این کانال"),Modifier.weight(1f))
                    Switch(posting,{if(it)confirm=c else publisher.reset()},enabled=posting || (!bot.adding && !app.offline))
                }
                if(posting && publisher.queue.isNotEmpty()){
                    Text(tr("Queued","در صف")+" · "+publisher.queue.size,color=Sea)
                    if(!publisher.sending && publisher.error.isNotEmpty()){
                        Text(localized(publisher.error),color=MaterialTheme.colorScheme.error)
                        Text(tr("Check the channel before retrying.","پیش از تلاش دوباره کانال را بررسی کنید."))
                        Row {
                            TextButton({publisher.retry(false)},enabled=!app.offline){Text(tr("Retry","تلاش دوباره"))}
                            TextButton({publisher.retry(true)},enabled=!app.offline){Text(tr("Skip","رد کردن"))}
                        }
                    }
                }
            }
            val run=bot.runs[c.id]
            if(run!=null){
                val active=bot.historyChannel==c.id && bot.importing
                val status=when {
                    run.complete->tr("Complete","پایان")
                    !active->tr("Paused","متوقف")
                    bot.waitSeconds>0->tr("Telegram wait · ${bot.waitSeconds}s","انتظار تلگرام · ${bot.waitSeconds} ثانیه")
                    else->tr("Post ${run.next}","پست ${run.next}")
                }
                Text("$status · ${run.processed} / ${run.total}")
                LinearProgressIndicator(progress={run.processed.toFloat()/run.total},modifier=Modifier.fillMaxWidth())
                Text(tr("${run.audio} audio · ${run.other} other · ${run.skipped} skipped",
                    "${run.audio} صدا · ${run.other} سایر · ${run.skipped} رد شده"),color=Sea)
                if(active){
                    TextButton({bot.stopImport()}){Text(tr("Pause","مکث"))}
                } else if(!run.complete){
                    Button({bot.importHistory(c.id,run)},enabled=c.enabled && !bot.importing && !app.offline){
                        Text(tr("Resume from post ${run.next}","ادامه از پست ${run.next}"))
                    }
                }
            }
            HorizontalDivider(color=Panel)
        }
    }
    val channel=bot.channels[selected] ?: return
    var all by remember(channel.id){mutableStateOf(true)}
    var startText by remember(channel.id){mutableStateOf(maxOf(1,channel.latest-9).toString())}
    var endText by remember(channel.id){mutableStateOf(channel.latest.takeIf {it>0}?.toString().orEmpty())}
    val first=if(all)1 else startText.toIntOrNull() ?: 0
    val last=endText.toIntOrNull() ?: 0
    val valid=first>0 && last in first until Int.MAX_VALUE
    ContextPanel(onDismissRequest={selected=null},title={Text(channel.title)},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                FilterChip(all,{all=true},label={Text(tr("All posts","همهٔ پست‌ها"))})
                FilterChip(!all,{all=false},label={Text(tr("Range","بازه"))})
            }
            Text(tr("Check the last number against the newest post link. Wavefold suggests the latest ID it has seen.",
                "شماره آخرین پست را با انتهای لینک جدیدترین پست مقایسه کنید. عدد پیشنهادی آخرین شماره‌ای است که برنامه دیده است."))
            val numeric=KeyboardOptions(keyboardType=KeyboardType.Number)
            AnimatedVisibility(!all){
                OutlinedTextField(startText,{startText=it.filter(Char::isDigit)},singleLine=true,keyboardOptions=numeric,
                    label={Text(tr("First post","اولین پست"))})
            }
            OutlinedTextField(endText,{endText=it.filter(Char::isDigit)},singleLine=true,keyboardOptions=numeric,
                label={Text(tr("Last post","آخرین پست"))})
            Text(tr("Each accessible post goes to your private bot chat, including text and photos. Only audio enters the library. Keep Wavefold open or resume later.",
                "هر پست قابل ارسال، شامل متن و عکس، به گفتگوی خصوصی ربات می‌رود. فقط صدا وارد کتابخانه می‌شود. برنامه را باز نگه دارید یا بعداً ادامه دهید."))
            Text(if(all)tr("Starts at post 1 and forwards previously imported posts again.",
                "از پست ۱ شروع می‌کند و پست‌های قبلی را دوباره می‌فرستد.")
                else tr("Skips audio already in your channel playlist.","آهنگ‌های موجود در فهرست کانال رد می‌شوند."),color=Fog)
            if(bot.runs[channel.id]?.complete==false){
                Text(tr("Starting over replaces your saved progress for this channel.",
                    "شروع مجدد جایگزین پیشرفت ذخیره‌شدهٔ این کانال می‌شود."),color=MaterialTheme.colorScheme.error)
            }
            if(valid)Text(tr("Up to ${last-first+1} forwards","حداکثر ${last-first+1} پیام"),color=Green)
        }
    },confirmButton={
        TextButton({
            bot.importHistory(channel.id,HistoryRun(first,last,all))
            selected=null
        },enabled=valid && !bot.importing && !app.offline && channel.enabled){
            Text(if(all)tr("Forward all","ارسال همه") else tr("Forward range","ارسال بازه"))
        }
    },dismissButton={TextButton({selected=null}){Text(localized("Cancel"))}})
}
