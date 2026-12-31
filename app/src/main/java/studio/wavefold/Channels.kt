package studio.wavefold

import org.json.JSONArray
import org.json.JSONObject

data class ChannelRef(val address:String, val post:Int=0)

fun channelRef(input:String):ChannelRef? {
    val value=input.trim().substringBefore('?').trimEnd('/')
    if(Regex("-100[0-9]{5,16}").matches(value))return ChannelRef(value)
    val match=Regex("""(?:(?:https?://)?t\.me/)?(@?[a-zA-Z][a-zA-Z0-9_]{3,31}|c/[0-9]{5,16})(?:/([0-9]+))?""")
        .matchEntire(value) ?: return null
    val name=match.groupValues[1]
    val id=if(name.startsWith("c/")) "-100"+name.substringAfter('/') else "@"+name.removePrefix("@")
    return ChannelRef(id,match.groupValues[2].toIntOrNull() ?: 0)
}

data class MusicChannel(
    val id:Long,
    val title:String,
    val latest:Int=0,
    val posts:Map<Int,String> = emptyMap(),
    val enabled:Boolean=true
) {
    val keys get()=posts.toSortedMap(reverseOrder()).values.distinct()
    fun update(post:Int, track:Track?):MusicChannel {
        if(post<=0)return this
        val entries=if(track==null) posts-post else posts+(post to track.key)
        return copy(latest=maxOf(latest,post),posts=entries)
    }
    fun json()=JSONArray().put(id).put(title).put(latest).put(enabled)
        .put(JSONArray(posts.map {JSONArray().put(it.key).put(it.value)}))

    companion object {
        fun parse(row:JSONArray)=MusicChannel(row.getLong(0),row.getString(1),row.getInt(2),
            row.getJSONArray(4).rows().associate{it.getInt(0) to it.getString(1)},row.getBoolean(3))
    }
}

internal suspend fun BotApi.verifyChannel(address:String,owner:Long,botId:String,posting:Boolean=false):MusicChannel {
    require(owner!=0L)
    val chat=call("getChat",mapOf("chat_id" to address)).getJSONObject("result")
    if(chat.optString("type")!="channel")throw BotFailure(12,reason="This link does not identify a channel.")
    if(chat.optBoolean("has_protected_content"))throw BotFailure(12,reason="This channel restricts forwarding.")
    val id=chat.getLong("id")
    suspend fun role(user:String)=call("getChatMember",mapOf("chat_id" to id.toString(),"user_id" to user))
        .getJSONObject("result")
    val bot=role(botId)
    if(bot.getString("status")!="administrator")throw BotFailure(12,reason="The bot needs channel admin access.")
    if(posting && !bot.optBoolean("can_post_messages"))
        throw BotFailure(12,reason="Give the bot permission to post messages.")
    if(role(owner.toString()).getString("status") !in setOf("creator","administrator"))
        throw BotFailure(12,reason="The paired account needs channel admin access.")
    return MusicChannel(id,chat.getString("title"))
}

internal suspend fun BotApi.forwardAudio(channel:Long,post:Int,owner:Long):Track? {
    require(owner>0 && channel<0 && post>0)
    val message=call("forwardMessage",mapOf(
        "chat_id" to owner.toString(), "from_chat_id" to channel.toString(),
        "message_id" to post.toString(),"disable_notification" to "true"
    )).getJSONObject("result")
    return readAudio(message)
}

internal fun forwardedChannelPost(message:JSONObject):Pair<Long,Int>? {
    val origin=message.optJSONObject("forward_origin")
    if(origin!=null && origin.optString("type")!="channel")return null
    val chat=if(origin!=null)origin.optJSONObject("chat") else message.optJSONObject("forward_from_chat")
    if(chat==null || chat.optString("type")!="channel")return null
    val channel=chat.optLong("id")
    val post=origin?.optInt("message_id") ?: message.optInt("forward_from_message_id")
    return if(channel<0 && post>0)channel to post else null
}
