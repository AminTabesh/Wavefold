package studio.wavefold

import android.net.Uri
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import org.drinkless.tdlib.JsonClient
import org.json.JSONObject
import java.io.File

private fun obj(type:String,vararg fields:Pair<String,Any>) =
    JSONObject().put("@type",type).apply { fields.forEach { put(it.first,it.second) } }

class Telegram(private val app:Wave) {
    var state by mutableStateOf("Disconnected")
    var error by mutableStateOf("")
    var chats by mutableStateOf(mapOf<Long,String>())
    var progress by mutableStateOf("")
    private var client=0
    private var serial=0
    private val pending=mutableMapOf<Int,CompletableDeferred<JSONObject>>()
    private var syncJob:Job?=null
    private var refresh:Job?=null
    private var signedIn=false

    private fun task(block:suspend ()->Unit)=app.scope.launch {
        try { block() }
        catch(e:TimeoutCancellationException){error="Request timed out. Check your connection."}
        catch(e:CancellationException){throw e}
        catch(e:Exception){error=e.message ?: "Telegram request failed"}
    }
    private suspend fun call(type:String,vararg args:Pair<String,Any>):JSONObject {
        check(client!=0) { "Connect Telegram first" }
        val id=++serial
        val response=CompletableDeferred<JSONObject>()
        pending[id]=response
        try {
            JsonClient.send(client,obj(type,*args).put("@extra",id).toString())
            val result=withTimeout(if(type=="downloadFile") 300000L else 60000L){response.await()}
            if(result.optString("@type")=="error") {
                if(type=="loadChats" && result.optInt("code")==404) return obj("finished")
                error(result.getString("message"))
            }
            return result
        } finally {pending.remove(id)}
    }
    fun start() {
        if(client!=0)return
        if(BuildConfig.TG_ID<=0 || BuildConfig.TG_HASH.isBlank()) {
            error="This preview has no Telegram credentials. Use the connected build described in the README."
            return
        }
        try {
            System.loadLibrary("tdjsonjava")
            JsonClient.execute(obj("setLogVerbosityLevel","new_verbosity_level" to 0).toString())
            client=JsonClient.createClientId()
        } catch(e:LinkageError){error="TDLib is missing for this device. See the connected build instructions.";return}
        state="Connecting"
        error=""
        app.scope.launch(Dispatchers.IO) {
            while(isActive) {
                val raw=JsonClient.receive(1.0) ?: continue
                val update=JSONObject(raw)
                val closed=withContext(Dispatchers.Main) {
                    if(update.optInt("@client_id")==client) handle(update)
                    client==0
                }
                if(closed)break
            }
        }
        task { call("getAuthorizationState") }
    }
    private fun handle(o:JSONObject) {
        if(o.has("@extra")) {pending[o.getInt("@extra")]?.complete(o);return}
        when(o.optString("@type")) {
            "updateAuthorizationState" -> {
                val s=o.getJSONObject("authorization_state").getString("@type").removePrefix("authorizationState")
                state=s
                when(s) {
                    "WaitTdlibParameters" -> task {
                        call("setTdlibParameters","api_id" to BuildConfig.TG_ID,"api_hash" to BuildConfig.TG_HASH,
                            "database_directory" to File(app.noBackupFilesDir,"telegram").path,
                            "files_directory" to File(app.cacheDir,"telegram").path,
                            "use_file_database" to true,"use_chat_info_database" to true,
                            "use_message_database" to true,"use_secret_chats" to false,
                            "system_language_code" to "en","device_model" to android.os.Build.MODEL,
                            "system_version" to android.os.Build.VERSION.RELEASE,"application_version" to "0.1")
                    }
                    "Ready" -> {
                        signedIn=true
                        app.storage.edit().putBoolean("connected",true).apply()
                        loadChats()
                        sync()
                    }
                    "LoggingOut","Closed" -> {
                        if(s=="LoggingOut")clearAccount()
                        if(s=="Closed"){
                            client=0
                            pending.values.toList().forEach { it.cancel() }
                            state="Disconnected"
                        }
                    }
                    "WaitPhoneNumber" -> if(signedIn || app.storage.getBoolean("connected",false)) clearAccount()
                }
            }
            "updateNewMessage","updateMessageContent","updateDeleteMessages" -> {
                val id=o.optJSONObject("message")?.optLong("chat_id") ?: o.optLong("chat_id")
                if(id in app.sources && state=="Ready") {
                    if(o.optBoolean("is_permanent")) {
                        val ids=o.getJSONArray("message_ids")
                        val keys=List(ids.length()){ "$id:"+ids.getLong(it) }.toSet()
                        app.removeTracks { it.key in keys }
                    }
                    if(o.optJSONObject("message")?.optJSONObject("content")?.optString("@type")=="messageAudio" ||
                        o.optJSONObject("new_content")?.optString("@type")=="messageAudio") {
                        refresh?.cancel()
                        refresh=task {delay(3000);syncJob?.join();sync()}
                    }
                }
            }
        }
    }
    private fun clearAccount(){
        signedIn=false
        refresh?.cancel()
        syncJob?.cancel()
        chats=emptyMap()
        app.sources=emptyMap()
        app.removeTracks { it.source!=0L }
        app.storage.edit().remove("connected").apply()
    }
    fun submit(value:String) = task {
        error=""
        when(state){
            "WaitPhoneNumber" -> call("setAuthenticationPhoneNumber","phone_number" to value.trim())
            "WaitCode" -> call("checkAuthenticationCode","code" to value.trim())
            "WaitPassword" -> call("checkAuthenticationPassword","password" to value)
            "WaitEmailAddress" -> call("setAuthenticationEmailAddress","email_address" to value.trim())
            "WaitEmailCode" -> call("checkAuthenticationEmailCode","code" to obj("emailAddressAuthenticationCode","code" to value.trim()))
            "Ready" -> call("logOut")
            else -> call("close")
        }
    }
    fun loadChats()=task {
        error=""
        val found=linkedMapOf<Long,String>()
        for(kind in listOf("chatListMain","chatListArchive")){
            val list=obj(kind)
            while(state=="Ready"){
                val ids=call("getChats","chat_list" to list,"limit" to 10000).getJSONArray("chat_ids")
                for(i in 0 until ids.length()){
                    val id=ids.getLong(i)
                    if(id in found)continue
                    val c=call("getChat","chat_id" to id)
                    if(c.getJSONObject("type").getString("@type")!="chatTypeSecret" && !c.optBoolean("has_protected_content"))
                        found[id]=c.getString("title")
                }
                chats=found.toMap()
                if(call("loadChats","chat_list" to list,"limit" to 100).optString("@type")=="finished")break
            }
        }
    }
    fun select(id:Long,title:String) {
        syncJob?.cancel()
        if(id in app.sources) {
            app.sources=app.sources-id
            app.removeTracks { it.source==id }
        } else {
            app.sources=app.sources+(id to title)
            app.save()
        }
        sync()
    }
    fun sync(){
        if(state!="Ready" || syncJob?.isActive==true)return
        error=""
        syncJob=task {
            try {
                for((id,title) in app.sources){
                    val tracks=linkedMapOf<String,Track>()
                    var cursor=0L
                    do {
                        progress="Scanning $title · ${tracks.size} songs"
                        val page=call("searchChatMessages","chat_id" to id,"query" to "",
                            "from_message_id" to cursor,"offset" to 0,"limit" to 100,
                            "filter" to obj("searchMessagesFilterAudio"))
                        val msgs=page.getJSONArray("messages")
                        for(i in 0 until msgs.length()){
                            val msg=msgs.getJSONObject(i)
                            val a=msg.getJSONObject("content").optJSONObject("audio") ?: continue
                            val key="$id:"+msg.getLong("id")
                            tracks[key]=Track(key,a.optString("title").ifBlank { a.optString("file_name","Untitled") },
                                a.optString("performer").ifBlank { title },a.optInt("duration"),id)
                        }
                        if(cursor==0L && tracks.isNotEmpty()){
                            app.showDemo=false
                            app.songs=(tracks.values+app.songs).distinctBy { it.key }
                        }
                        val next=page.optLong("next_from_message_id")
                        check(next==0L || next!=cursor){"Scan stalled. Refresh to retry."}
                        cursor=next
                    } while(cursor!=0L)
                    app.removeTracks {it.source==id && it.key !in tracks}
                    app.songs=tracks.values+app.songs.filter {it.source!=id}
                    app.save()
                }
            } finally {progress=""}
        }
    }
    suspend fun audio(t:Track):Uri {
        check(state=="Ready" && t.source in app.sources){"Reconnect Telegram to play this track"}
        val args=arrayOf("chat_id" to t.source,"message_id" to t.key.substringAfter(':').toLong())
        val msg=call("getMessage",*args)
        check(call("getMessageProperties",*args).optBoolean("can_be_saved")){"This track is protected"}
        val file=msg.getJSONObject("content").getJSONObject("audio").getJSONObject("audio")
        val local=call("downloadFile","file_id" to file.getInt("id"),"priority" to 32,
            "offset" to 0,"limit" to 0,"synchronous" to true).getJSONObject("local")
        check(local.optBoolean("is_downloading_completed")){"Download interrupted"}
        return Uri.fromFile(File(local.getString("path")))
    }
}
