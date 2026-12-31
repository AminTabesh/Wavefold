package studio.wavefold

import org.json.JSONObject
import java.io.File
import java.net.URL
import java.net.URLEncoder
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.*

class BotFailure(
    val status:Int,
    val retrySeconds:Long=0,
    val method:String="",
    val reason:String=""
): Exception() {
    val unavailablePost get() = method=="forwardMessage" && status in listOf(400,403) &&
        listOf("message to forward not found","message can't be forwarded","message cannot be forwarded",
            "message_id_invalid","message id is invalid","message identifier is not specified",
            "message not found","message is protected","protected content","chat_forwards_restricted",
            "message to forward is invalid","message to forward can't be forwarded",
            "message to forward is a service message","message to forward is protected")
            .any {reason.contains(it,ignoreCase=true)}
}

internal class BotApi(private val token:String) {
    val id get()=token.substringBefore(':')
    private fun connection(path:String):HttpsURLConnection {
        return (URL("https://api.telegram.org/$path").openConnection() as HttpsURLConnection).apply {
            connectTimeout=12000
            readTimeout=30000
            instanceFollowRedirects=false
            useCaches=false
        }
    }

    suspend fun call(method:String, params:Map<String,String> = emptyMap()):JSONObject = withContext(Dispatchers.IO) {
        request(method) { request->
            request.setRequestProperty("Content-Type","application/x-www-form-urlencoded")
            val body=params.entries.joinToString("&"){(k,v)->k+"="+URLEncoder.encode(v,"UTF-8")}
            request.outputStream.use { it.write(body.toByteArray()) }
        }
    }

    internal fun request(method:String,write:(HttpsURLConnection)->Unit):JSONObject {
        val request=connection("bot$token/$method")
        try {
            request.doOutput=true
            write(request)
            if(request.responseCode!=200) {
                val response=request.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val details=runCatching { JSONObject(response) }.getOrNull()
                val wait=details?.optJSONObject("parameters")?.optLong("retry_after") ?: 0L
                val reason=details?.optString("description").orEmpty().replace(token,"…").take(180)
                throw BotFailure(request.responseCode,wait,method,reason)
            }
            return JSONObject(request.inputStream.bufferedReader().use {it.readText()})
        } finally { request.disconnect() }
    }

    suspend fun download(t:Track, temp:File, transfers:Transfers?=null, progress:(Int)->Unit={}, wifiCheck:()->Unit) {
        val file=call("getFile",mapOf("file_id" to t.fileId)).getJSONObject("result")
        val expected=file.optLong("file_size",t.bytes)
        val path=file.getString("file_path")
        withContext(Dispatchers.IO) {
            val request=connection("file/bot$token/$path")
            transfers?.connection=request
            try {
                if(request.responseCode!=200) throw BotFailure(request.responseCode)
                val size=expected.takeIf{it>0} ?: request.contentLengthLong
                var previous=-1
                request.inputStream.use { input ->
                    temp.outputStream().use { output ->
                        val buffer=ByteArray(65536)
                        var checkAt=0L
                        var total=0L
                        while(true) {
                            ensureActive()
                            if(total>=checkAt) {
                                wifiCheck()
                                checkAt=total+524288
                            }
                            val count=input.read(buffer)
                            if(count<0)break
                            output.write(buffer,0,count)
                            total+=count
                            if(size>0){
                                val percent=(total*100/size).toInt().coerceIn(0,100)
                                if(percent!=previous){
                                    progress(percent)
                                    previous=percent
                                }
                            }
                        }
                        check(total>0 && (size<=0 || total==size))
                    }
                }
            } finally {
                transfers?.connection=null
                request.disconnect()
            }
        }
    }
}

fun readBotMessage(msg:JSONObject, owner:Long):Track? {
    if(owner==0L || msg.optJSONObject("from")?.optLong("id")!=owner ||
        msg.optJSONObject("chat")?.optString("type")!="private" || msg.optBoolean("has_protected_content")) return null
    return readAudio(msg)
}

internal fun readAudio(msg:JSONObject):Track? {
    if(msg.optBoolean("has_protected_content"))return null
    val audio=msg.optJSONObject("audio") ?: msg.optJSONObject("document")?.takeIf {
        it.optString("mime_type").startsWith("audio/") ||
            it.optString("file_name").substringAfterLast('.').lowercase() in listOf("mp3","ogg","wav","aac","flac","m4a","opus")
    } ?: return null
    return Track("bot:"+audio.getString("file_unique_id"),
        audio.optString("title").ifBlank {audio.optString("file_name").ifBlank {"Audio"}},
        audio.optString("performer").ifBlank {"Telegram"},audio.optInt("duration"),
        fileId=audio.getString("file_id"),bytes=audio.optLong("file_size"),fileName=audio.optString("file_name"),document=msg.optJSONObject("audio")==null)
}

internal fun pairingSender(message:JSONObject, username:String, nonce:String):Long? {
    if(nonce.isBlank() || username.isBlank())return null
    val chat=message.optJSONObject("chat") ?: return null
    val sender=message.optJSONObject("from") ?: return null
    val id=sender.optLong("id")
    if(chat.optString("type")!="private" || id<=0 || chat.optLong("id")!=id || sender.optBoolean("is_bot"))return null
    val parts=message.optString("text").trim().split(Regex("""\s+"""),limit=2)
    if(parts.size!=2 || parts[1]!=nonce)return null
    return id.takeIf {parts[0]=="/start" || parts[0].equals("/start@$username",ignoreCase=true)}
}
