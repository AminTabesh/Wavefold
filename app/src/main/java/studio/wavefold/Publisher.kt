package studio.wavefold

import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import org.json.JSONArray
import java.util.UUID

internal fun newSongs(items:List<Track>, library:List<Track>, channel:MusicChannel, queue:List<String>):List<String> {
    val seen=library.mapTo(mutableSetOf()){it.key}
    seen.addAll(channel.posts.values)
    seen.addAll(queue)
    return items.map{it.key}.filter(seen::add)
}

class Publisher(private val app:Wave, private val bot:Bot) {
    private val prefs=app.storage
    var destination by mutableLongStateOf(prefs.getLong("publishChannel",0))
        private set
    var since=prefs.getLong("publishSince",0)
        private set
    var queue by mutableStateOf(JSONArray(prefs.getString("publishQueue","[]")).let{a->List(a.length()){a.getString(it)}})
        private set
    var error by mutableStateOf(prefs.getString("publishError","").orEmpty())
        private set
    var sending by mutableStateOf(false)
        private set
    private var generation=0

    fun reset(id:Long=0) {
        generation++
        destination=id
        since=System.currentTimeMillis()/1000
        queue=emptyList()
        error=""
        save()
    }

    private fun save() {
        prefs.edit().putLong("publishChannel",destination).putLong("publishSince",since)
            .putString("publishQueue",JSONArray(queue).toString()).putString("publishError",error).apply()
    }

    fun enqueue(items:List<Track>) {
        val channel=bot.channels[destination] ?: return
        if(!channel.enabled || items.isEmpty())return
        queue=queue+newSongs(items,app.songs,channel,queue)
        save()
    }

    fun retry(skip:Boolean) {
        if(sending || app.offline)return
        if(skip)queue=queue.drop(1)
        error=""
        save()
        bot.sendPending()
    }

    internal suspend fun flush(verify:suspend (Long)->BotApi, posted:(Long,Int,Track)->Unit) {
        if(sending || queue.isEmpty() || error.isNotEmpty())return
        val id=destination
        val version=generation
        fun active()=version==generation && !app.offline && bot.channels[id]?.enabled==true
        sending=true
        try {
            while(active() && queue.isNotEmpty()) {
                val track=app.songs.find{it.key==queue.first()}
                if(track!=null && track.key !in bot.channels.getValue(id).posts.values) {
                    val api=verify(id)
                    if(!active())return
                    error="Check the channel before retrying."
                    save()
                    // Persist the in-flight marker before Telegram can accept the upload.
                    withContext(Dispatchers.IO){check(prefs.edit().commit())}
                    if(!active())return
                    val result=if(track.bot) {
                        val doc=track.document==true
                        api.call(if(doc)"sendDocument" else "sendAudio",mapOf(
                            "chat_id" to id.toString(), "disable_notification" to "true",
                            (if(doc)"document" else "audio") to track.fileId))
                    } else api.upload(app,id,track,::active)
                    if(version!=generation)return
                    posted(id,result.getJSONObject("result").getInt("message_id"),track)
                    error=""
                }
                queue=queue.drop(1)
                save()
                if(queue.isNotEmpty())delay(1200)
            }
        } catch(e:Exception) {
            currentCoroutineContext().ensureActive()
            if(version==generation){
                error=(e as? BotFailure)?.reason?.takeIf{it.isNotBlank()} ?: bot.message(e)
                save()
            }
        } finally {sending=false}
    }
}

private suspend fun BotApi.upload(app:Wave,id:Long,track:Track,active:()->Boolean) = withContext(Dispatchers.IO) {
    val uri=Uri.parse(track.key)
    val resolver=app.contentResolver
    val name=resolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use {
        if(it.moveToFirst())it.getString(0) else null
    } ?: track.title
    val safe=name.replace(Regex("[\\r\\n\"/\\\\]"),"_").takeLast(180)
    val ext=safe.substringAfterLast('.',"").lowercase()
    val field=if(ext=="mp3" || ext=="m4a")"audio" else "document"
    val mime=when(ext){"mp3"->"audio/mpeg"; "m4a"->"audio/mp4"; else->"application/octet-stream"}
    val boundary="Wavefold"+UUID.randomUUID()
    val header=listOf("chat_id" to id.toString(),"disable_notification" to "true").joinToString(""){(key,value)->
        "--$boundary\r\nContent-Disposition: form-data; name=\"$key\"\r\n\r\n$value\r\n"
    }+"--$boundary\r\nContent-Disposition: form-data; name=\"$field\"; filename=\"$safe\"\r\nContent-Type: $mime\r\n\r\n"
    val stream=resolver.openInputStream(uri) ?: error("Audio unavailable")
    stream.use {input->
        request(if(field=="audio")"sendAudio" else "sendDocument") { connection->
            connection.setChunkedStreamingMode(65536)
            connection.setRequestProperty("Content-Type","multipart/form-data; boundary=$boundary")
            connection.outputStream.use { out->
                out.write(header.toByteArray())
                val buffer=ByteArray(65536)
                var total=0L
                while(true) {
                    ensureActive()
                    check(active())
                    val count=input.read(buffer)
                    if(count<0)break
                    total+=count
                    if(total>50*1024*1024)throw BotFailure(413,reason="Local uploads are limited to 50 MB.")
                    out.write(buffer,0,count)
                }
                check(total>0 && active())
                out.write("\r\n--$boundary--\r\n".toByteArray())
            }
        }
    }
}
