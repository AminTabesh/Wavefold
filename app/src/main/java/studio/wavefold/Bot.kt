package studio.wavefold

import android.net.*
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.*
import java.io.File
import java.util.UUID

class Bot(private val app:Wave) {
    private val prefs=app.storage
    private val cache=File(app.cacheDir,"bot").apply { mkdirs() }
    private val kept=File(app.filesDir,"offline").apply { mkdirs() }
    private val lock=Mutex()
    private var api:BotApi?=null
    val transfers=Transfers(app)
    private var worker: Job?=null
    private var activeTransfer:Job?=null
    fun pauseWorker(){
        worker?.cancel()
        transfers.cancelCurrent()
        pending=emptySet()
        transfers.end()
    }
    fun downloaded(t:Track)=t.bot && saved(t).isFile
    fun cancelDownloads(key:String?=null){
        val cancelled=cancellableKeys(pins,key){ id->offlineFile(kept,id).isFile }
        pins=pins-cancelled
        prefs.edit().putStringSet("pins",pins).apply()
        if(pending.any { it in cancelled }){
            transfers.cancelCurrent()
            activeTransfer?.cancel()
        }
        revision++
    }
    private var session=SupervisorJob()
    private var owner=prefs.getLong("owner",0)
    private var offset=prefs.getLong("offset",0)
    var username by mutableStateOf(prefs.getString("bot","").orEmpty())
    var nonce by mutableStateOf(prefs.getString("nonce","").orEmpty())
    var unmatchedStart by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
    var error by mutableStateOf("")
    var pending by mutableStateOf(setOf<String>())
    var pins by mutableStateOf(prefs.getStringSet("pins",emptySet()).orEmpty().toSet())
    var auto by mutableStateOf(prefs.getBoolean("auto",false))
    var favorites by mutableStateOf(prefs.getBoolean("autoFav",false))
    var wifi by mutableStateOf(prefs.getBoolean("wifi",false))
    var limit by mutableIntStateOf(prefs.getInt("limit",512))
    var revision by mutableIntStateOf(0)
    var lastSync by mutableLongStateOf(prefs.getLong("last",0))
    val paired get()=username.isNotBlank() && nonce.isBlank()
    private fun launch(block:suspend ()->Unit)=app.scope.launch(session) {
        try { block() }
        catch(e:CancellationException){throw e}
        catch(e:Exception){if(isActive)error=message(e)}
    }
    fun message(e:Exception)=when((e as? BotFailure)?.status){
        400->"Telegram rejected this file or request"
        401,404->"Check the bot token"
        409->"Another app is using this bot"
        429->"Telegram rate limit reached. Try later"
        413->"Over the 20 MB bot limit"
        403->"Use a dedicated bot without a webhook"
        10->"Waiting for Wi-Fi"
        11->"Offline mode is on"
        else->"Transfer failed. Check connection and storage"
    }
    fun connect(raw:String){
        if(busy || app.offline || username.isNotEmpty())return
        val token=raw.trim()
        if(!Regex("[0-9]+:[A-Za-z0-9_-]{20,}").matches(token)){error="Check the bot token";return}
        launch {
            busy=true
            error=""
            try {
                val client=BotApi(token)
                val name=client.call("getMe").getJSONObject("result").getString("username")
                if(client.call("getWebhookInfo").getJSONObject("result").optString("url").isNotEmpty())throw BotFailure(403)
                val sealed=withContext(Dispatchers.IO){Vault.seal(token)}
                val code=UUID.randomUUID().toString().replace("-","")
                prefs.edit().putString("secret",sealed).putString("nonce",code).putString("bot",name).apply()
                api=client
                nonce=code
                username=name
            } finally {busy=false}
        }
    }
    private suspend fun client():BotApi {
        api?.let{return it}
        val token=withContext(Dispatchers.IO){Vault.open(prefs.getString("secret","").orEmpty())}
        return BotApi(token).also {api=it}
    }
    var channels by mutableStateOf(JSONArray(prefs.getString("channels","[]")).rows()
        .map(MusicChannel::parse).associateBy { it.id })
        private set
    val publisher=Publisher(app,this)
    var syncHours by mutableIntStateOf(prefs.getInt("syncHours",0))
        private set

    fun interval(hours:Int) {
        require(hours in intervals)
        syncHours=hours
        prefs.edit().putInt("syncHours",hours).apply()
        app.scheduleSync()
    }

    fun autoSync() {
        if(!paired || syncDue(syncHours,lastSync,System.currentTimeMillis()))sync()
        else sendPending()
    }

    private suspend fun postingClient(id:Long):BotApi {
        check(!app.offline && paired && channels[id]?.enabled==true)
        val api=client()
        check(api.verifyChannel(id.toString(),owner,api.id,true).id==id)
        return api
    }

    fun enablePosting(id:Long){
        if(adding || app.offline)return
        launch {
            adding=true
            channelError=""
            try {
                postingClient(id)
                if(!app.offline && channels[id]?.enabled==true)publisher.reset(id)
            } catch(e:Exception){
                currentCoroutineContext().ensureActive()
                channelFailure(e)
            } finally {adding=false}
        }
    }

    private suspend fun flushPosts() {
        publisher.flush(::postingClient){id,number,track->
            channels=channels+(id to channels.getValue(id).update(number,track))
            saveChannels()
        }
    }

    fun sendPending() {
        if(paired && !app.offline && publisher.queue.isNotEmpty())launch{flushPosts()}
    }

    var adding by mutableStateOf(false)
    var importing by mutableStateOf(false)
    private val historyPrefs=app.getSharedPreferences("history",0)
    var runs by mutableStateOf(historyPrefs.all.entries.associate {
        it.key.toLong() to HistoryRun.decode(it.value as String)
    })
        private set
    var waitSeconds by mutableLongStateOf(0)
    var historyChannel by mutableLongStateOf(0)
    var channelError by mutableStateOf("")
    private var stopRequested=false
    private var retryAt=prefs.getLong("botRetry",0L)

    private fun saveChannels(){
        prefs.edit().putString("channels",JSONArray(channels.values.map {it.json()}).toString())
            .putStringSet("pins",pins).apply()
    }

    private fun mergeTracks(tracks:List<Track>){
        if(tracks.isEmpty())return
        val edits=app.songs.filter{it.edited}.associateBy{it.key}
        app.songs=(tracks.asReversed().map{t->edits[t.key]?.copy(fileId=t.fileId) ?: t}+app.songs).distinctBy{it.key}
        if(tracks.any{it.oversized})app.matches.scan()
        app.showDemo=false
        if(auto)pins=pins+tracks.filter {it.bytes<=20*1024*1024}.map{it.key}
        app.save()
    }

    private suspend fun verify(address:String):MusicChannel {
        if(app.offline)throw BotFailure(11)
        val client=client()
        val verified=client.verifyChannel(address,owner,client.id)
        if(app.offline)throw BotFailure(11)
        return verified
    }

    private fun channelFailure(e:Exception,post:Int?=null) {
        if(e is BotFailure && e.status==429){
            retryAt=System.currentTimeMillis()+1000L*maxOf(e.retrySeconds,60L)
            prefs.edit().putLong("botRetry",retryAt).apply()
        }
        val step=if(post!=null) {
            if(app.persian)"ارسال پست $post" else "Forwarding post $post"
        } else if(app.persian)"بررسی کانال" else "Checking channel"
        val detail=when {
            e is BotFailure && e.reason.isNotBlank()->translate(e.reason,app.persian)
            e is BotFailure && e.method.isNotEmpty()->"${e.method} (HTTP ${e.status})"
            else->translate(message(e),app.persian)
        }
        channelError="$step — $detail"
    }

    fun addChannel(input:String) {
        if(!paired || adding || app.offline)return
        val ref=channelRef(input)
        if(ref==null){channelError="Enter a channel username or a Telegram post link";return}
        if(System.currentTimeMillis()<retryAt){channelError=message(BotFailure(429));return}
        launch {
            adding=true
            channelError=""
            try {
                val verified=verify(ref.address)
                val existing=channels[verified.id] ?: verified
                channels=channels+(verified.id to existing.copy(title=verified.title,enabled=true,
                    latest=maxOf(existing.latest,ref.post)))
                saveChannels()
            } catch(e:Exception){
                currentCoroutineContext().ensureActive()
                channelFailure(e)
            } finally {adding=false}
        }
    }

    fun pauseChannel(id:Long){
        val channel=channels[id] ?: return
        if(historyChannel==id)stopRequested=true
        if(publisher.destination==id)publisher.reset()
        channels=channels+(id to channel.copy(enabled=false))
        saveChannels()
    }

    private suspend fun processChannels(updates:List<JSONObject>,incoming:MutableList<Track>){
        if(owner==0L)return
        val grouped=updates.mapNotNull {update->
            update.optJSONObject("channel_post") ?: update.optJSONObject("edited_channel_post")
                ?: update.optJSONObject("my_chat_member")
        }.filter {it.optJSONObject("chat")?.optString("type")=="channel"}
            .groupBy {it.getJSONObject("chat").getLong("id")}
        for((id,posts) in grouped){
            if(channels[id]?.enabled==false)continue
            val verified=try {verify(id.toString())} catch(e:BotFailure){
                if(e.status !in listOf(400,403,12)){
                    channelFailure(e)
                    throw e
                }
                if(id in channels)pauseChannel(id)
                continue
            }
            if(channels[id]?.enabled==false)continue
            var channel=(channels[id] ?: verified).copy(title=verified.title)
            val edits=updates.mapNotNull{it.optJSONObject("edited_channel_post")}.toSet()
            for(post in posts){
                val number=post.optInt("message_id")
                if(number<=0 || (number in channel.posts && post !in edits))continue
                val track=readAudio(post)
                channel=channel.update(number,track)
                if(track!=null)incoming.add(track)
            }
            channels=channels+(id to channel)
        }
    }

    fun stopImport(){stopRequested=true}

    private suspend fun checkpoint(id:Long,run:HistoryRun) {
        runs=runs+(id to run)
        val edit=historyPrefs.edit().putString(id.toString(),run.encode())
        withContext(Dispatchers.IO){check(edit.commit())}
    }

    private fun canContinue(id:Long)=!stopRequested && !app.offline && channels[id]?.enabled==true

    private suspend fun waitForTelegram(id:Long):Boolean {
        while(canContinue(id)){
            val remaining=retryAt-System.currentTimeMillis()
            if(remaining<=0){
                waitSeconds=0
                return true
            }
            waitSeconds=(remaining+999)/1000
            delay(minOf(remaining,1000L))
        }
        return false
    }

    fun importHistory(id:Long,initial:HistoryRun){
        if(importing || initial.complete || !paired || app.offline || channels[id]?.enabled!=true)return
        launch {
            importing=true
            stopRequested=false
            channelError=""
            historyChannel=id
            var run=initial
            var verified=false
            try {
                checkpoint(id,run)
                val api=client()
                while(!run.complete && waitForTelegram(id)){
                    val number=run.next
                    try {
                        if(!verified){
                            verify(id.toString())
                            verified=true
                            if(!canContinue(id))break
                        }
                        val known=channels.getValue(id).posts[number]
                        if(!run.all && known!=null && app.songs.any {it.key==known}){
                            run=run.advance(null,true)
                            checkpoint(id,run)
                            continue
                        }
                        val track=api.forwardAudio(id,number,owner)
                        if(track!=null){
                            mergeTracks(listOf(track))
                            channels=channels+(id to channels.getValue(id).update(number,track))
                            saveChannels()
                        }
                        run=run.advance(track,false)
                    } catch(e:BotFailure){
                        when {
                            e.status==429->{
                                val seconds=e.retrySeconds.takeIf{it>0} ?: 60L
                                retryAt=maxOf(retryAt,System.currentTimeMillis()+seconds*1000L)
                                prefs.edit().putLong("botRetry",retryAt).apply()
                                continue
                            }
                            e.unavailablePost->run=run.advance(null,true)
                            else->throw e
                        }
                    }
                    checkpoint(id,run)
                    if(!run.complete && canContinue(id))delay(1200)
                }
            } catch(e:Exception) {
                currentCoroutineContext().ensureActive()
                channelFailure(e,if(verified)run.next else null)
            } finally {
                if(currentCoroutineContext().isActive){
                    waitSeconds=0
                    importing=false
                    resumeDownloads()
                }
            }
        }
    }

    fun sync(background:Boolean=false):Job? {
        if(busy || username.isBlank() || app.offline || System.currentTimeMillis()<retryAt)return null
        return launch {
            busy=true
            error=""
            try {
                val bot=client()
                do {
                    val updates=bot.call("getUpdates",mapOf("offset" to offset.toString(),"allowed_updates" to "[\"message\",\"channel_post\",\"edited_channel_post\",\"my_chat_member\"]")).getJSONArray("result")
                    if(app.offline)return@launch
                    val incoming=mutableListOf<Track>()
                    val privateTracks=mutableListOf<Track>()
                    val messages=List(updates.length()){updates.getJSONObject(it)}
                    if(owner==0L) {
                        for(update in messages){
                            val msg=update.optJSONObject("message") ?: continue
                            val id=pairingSender(msg,username,nonce)
                            if(id!=null){
                                owner=id
                                nonce=""
                                unmatchedStart=false
                                app.scheduleSync()
                                prefs.edit().putLong("owner",owner).remove("nonce").apply()
                                break
                            }
                            if(msg.optJSONObject("chat")?.optString("type")=="private" &&
                                msg.optString("text").trim().startsWith("/start"))unmatchedStart=true
                        }
                    }
                    for(update in messages){
                        val msg=update.optJSONObject("message") ?: continue
                        val track=readBotMessage(msg,owner) ?: continue
                        incoming.add(track)
                        val origin=msg.optJSONObject("forward_origin")
                        val chat=origin?.optJSONObject("chat") ?: origin?.optJSONObject("sender_chat") ?: msg.optJSONObject("forward_from_chat")
                        if(chat!=null && chat.optLong("id")!=0L && chat.optString("title").isNotBlank() && chat.optLong("id") !in channels){
                            val sourceKey="sourceList:"+chat.optLong("id")
                            val name=prefs.getString(sourceKey,null) ?: generateSequence("↗ "+chat.optString("title")){it+" ·"}.first{it !in app.lists}
                            prefs.edit().putString(sourceKey,name).apply()
                            app.lists=app.lists+(name to (app.lists[name].orEmpty()+track.key).distinct())
                        }
                        if(msg.optLong("date")>=publisher.since && chat?.optLong("id")!=publisher.destination)privateTracks.add(track)
                        val (id,number)=forwardedChannelPost(msg) ?: continue
                        val channel=channels[id] ?: continue
                        if(channel.enabled)channels=channels+(id to channel.update(number,track))
                    }
                    processChannels(messages,incoming)
                    publisher.enqueue(privateTracks)
                    mergeTracks(incoming)
                    if(messages.isNotEmpty())saveChannels()
                    offset=messages.lastOrNull()?.getLong("update_id")?.plus(1) ?: offset
                    lastSync=System.currentTimeMillis()
                    val edit=prefs.edit().putLong("offset",offset).putLong("owner",owner).putString("nonce",nonce)
                        .putLong("last",lastSync).putStringSet("pins",pins)
                    withContext(Dispatchers.IO){check(edit.commit())}
                } while(updates.length()==100 && !app.offline)
                if(!background)resumeDownloads()
                flushPosts()
            } finally {busy=false}
        }
    }
    fun disconnect(){
        transfers.end()
        session.cancel()
        channels=emptyMap()
        historyChannel=0
        runs=emptyMap()
        waitSeconds=0
        historyPrefs.edit().clear().apply()
        channelError=""
        adding=false
        importing=false
        retryAt=0
        worker=null
        session=SupervisorJob()
        if(app.current?.bot==true)app.service?.finishPlayback()
        val autoLists=prefs.all.filterKeys{it.startsWith("sourceList:")}
        app.lists=app.lists-autoLists.values.filterIsInstance<String>().filter{app.lists[it].orEmpty().all{key->key.startsWith("bot:")}}.toSet()
        prefs.edit().apply{autoLists.keys.forEach{remove(it)}}.apply()
        val restored=app.songs.filter{it.bot && prefs.getBoolean("restored:"+it.key,false) && saved(it).exists()}
        val retained=restored.mapTo(mutableSetOf()){saved(it)}
        app.removeTracks {it.bot && saved(it) !in retained}
        app.songs=app.songs.map{if(it.bot)it.copy(fileId="") else it}
        app.save()
        api=null
        username=""
        publisher.reset()
        app.scheduleSync()
        nonce=""
        owner=0
        unmatchedStart=false
        offset=0
        lastSync=0
        error=""
        busy=false
        pins=emptySet()
        pending=emptySet()
        cache.listFiles()?.forEach {it.delete()}
        kept.listFiles()?.filterNot{it in retained}?.forEach {it.delete()}
        prefs.edit().apply {
            for(k in listOf("bot","secret","nonce","owner","offset","pins","last","channels","botRetry"))remove(k)
        }.apply()
        revision++
    }
    private fun saved(t:Track)=offlineFile(kept,t.key)
    private fun cached(t:Track)=offlineFile(cache,t.key)
    fun local(t:Track):File?=if(t.bot) saved(t).takeIf{it.exists()} ?: cached(t).takeIf{it.exists()} else null
    fun available(t:Track)=if(t.bot)local(t)!=null || app.matches.uri(t)!=null else t.source==0L
    fun status(t:Track)=when {
        app.matches.uri(t)!=null->"Linked file"
        saved(t).exists()->"Downloaded"
        t.key in pending->"Downloading…"
        t.bytes>20*1024*1024->"Over the 20 MB bot limit"
        t.key in pins->"Queued"
        cached(t).exists()->"Cached"
        else->"Cloud"
    }
    fun settings(){
        prefs.edit().putBoolean("auto",auto).putBoolean("autoFav",favorites).putBoolean("wifi",wifi)
            .putInt("limit",limit).putStringSet("pins",pins).apply()
        resumeDownloads()
    }
    fun pin(items:List<Track>){
        val tracks=items.filter{it.bot && it.bytes<=20*1024*1024}
        if(items.any{it.oversized && !available(it)})app.notifyUser("Use Locate file for songs over 20 MB")
        pins=pins+tracks.map{it.key}
        settings()
    }
    fun remove(t:Track){
        if(t.key in pending)cancelDownloads(t.key)
        pins=pins-t.key
        prefs.edit().putStringSet("pins",pins).apply()
        prefs.edit().remove("restored:"+t.key).apply()
        saved(t).delete()
        cached(t).delete()
        revision++
    }
    fun trim(clear:Boolean=false){
        val files=cache.listFiles().orEmpty().sortedBy{it.lastModified()}
        var size=files.sumOf{it.length()}
        for(file in files){
            if(!clear && size<=limit*1024L*1024)break
            if(app.current?.let{it.bot && cached(it)==file}==true)continue
            val bytes=file.length()
            if(file.delete())size-=bytes
        }
        revision++
    }
    private fun network(){
        if(app.offline)throw BotFailure(11)
        val manager=app.getSystemService(ConnectivityManager::class.java)
        if(wifi && manager.getNetworkCapabilities(manager.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)!=true)
            throw BotFailure(10)
    }
    var paused by mutableStateOf(prefs.getBoolean("pausedDownloads",false))
    var priority by mutableStateOf("")
    fun pauseQueue(value:Boolean){
        paused=value
        prefs.edit().putBoolean("pausedDownloads",value).apply()
        if(value)pauseWorker() else resumeDownloads()
    }
    fun resumeDownloads(){
        if(paused)return
        if(worker?.isActive==true || pins.isEmpty())return
        worker=launch {
            val tried=mutableSetOf<String>()
            val generation=session
            val thisJob=currentCoroutineContext()[Job]
            try {
                while(currentCoroutineContext().isActive){
                    val next=app.songs.sortedByDescending{it.key==priority}.firstOrNull {
                        it.bot && it.fileId.isNotBlank() && it.key in pins && it.key !in tried && !saved(it).exists() &&
                            (!app.offline || cached(it).exists())
                    } ?: break
                    tried.add(next.key)
                    pending=setOf(next.key)
                    try {
                        if(!cached(next).exists())transfers.begin(next)
                        supervisorScope {
                            val task=async { audio(next,true) }
                            activeTransfer=task
                            task.await()
                        }
                    } catch(e:CancellationException){
                        currentCoroutineContext().ensureActive()
                    } catch(e:Exception){
                        error=message(e)
                        if(e !is BotFailure || e.status!=400)break
                    }
                    yield()
                }
            } finally {
                if(generation===session && (worker===thisJob || worker?.isActive!=true)){
                    pending=emptySet()
                    activeTransfer=null
                    transfers.end()
                }
            }
        }
    }

    var sendingFile by mutableStateOf(false)
        private set
    fun resend(t:Track,open:()->Unit){
        if(!paired || owner==0L || !t.oversized || app.offline || sendingFile)return
        val recipient=owner.toString()
        sendingFile=true
        launch {
            try {
                suspend fun send(document:Boolean){
                    val field=if(document)"document" else "audio"
                    client().call(if(document)"sendDocument" else "sendAudio",
                        mapOf("chat_id" to recipient,field to t.fileId,"disable_notification" to "true"))
                }
                try{send(t.document==true)}catch(e:BotFailure){
                    if(t.document!=null || e.status!=400)throw e
                    send(true)
                }
                app.notifyUser("Sent to your bot chat. Save the file in your matching folder.")
                if(app.matches.prompt?.key==t.key)open()
            }catch(e:CancellationException){throw e}
            catch(e:Exception){app.notifyUser(message(e))}
            finally{sendingFile=false}
        }
    }

    suspend fun playback(t:Track):Uri {
        app.matches.uri(t)?.let{return it}
        local(t)?.let {file->
            file.setLastModified(System.currentTimeMillis())
            return Uri.fromFile(file)
        }
        if(t.fileId.isBlank())error("Audio unavailable")
        if(t.oversized)error("Over the 20 MB bot limit")
        return audio(t)
    }
    suspend fun audio(t:Track,background:Boolean=false):Uri=lock.withLock {
        val persistent=saved(t)
        if(persistent.exists())return Uri.fromFile(persistent)
        val copy=cached(t)
        val generation=session
        if(username.isEmpty())throw CancellationException()
        if(background && t.key !in pins)throw CancellationException()
        if(!copy.exists()){
            if(t.bytes>20*1024*1024)throw BotFailure(413)
            network()
            val temp=File.createTempFile("bot-", ".part",app.cacheDir)
            try {
                client().download(t,temp,if(background)transfers else null,{ value->
                    if(background)app.scope.launch { transfers.update(t,value) }
                }){
                    generation.ensureActive()
                    if(background && t.key !in pins)throw CancellationException()
                    network()
                }
                currentCoroutineContext().ensureActive()
                generation.ensureActive()
                if(background && t.key !in pins)throw CancellationException()
                check(temp.renameTo(copy))
            } finally {temp.delete()}
        }
        if(t.key in pins)check(copy.renameTo(persistent))
        else copy.setLastModified(System.currentTimeMillis())
        trim()
        Uri.fromFile(if(persistent.exists())persistent else copy)
    }
}
