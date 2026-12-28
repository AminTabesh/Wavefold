package studio.wavefold

import org.json.JSONArray

data class HistoryRun(
    val first:Int,
    val last:Int,
    val all:Boolean,
    val next:Int=first,
    val audio:Int=0,
    val other:Int=0,
    val skipped:Int=0
){
    init {
        require(first>0 && last in first until Int.MAX_VALUE && next in first..last+1)
        require(!all || first==1)
    }
    val complete get()=next>last
    val total get()=last-first+1
    val processed get()=next-first

    fun advance(track:Track?,unavailable:Boolean):HistoryRun {
        check(!complete)
        return when {
            unavailable->copy(next=next+1,skipped=skipped+1)
            track!=null->copy(next=next+1,audio=audio+1)
            else->copy(next=next+1,other=other+1)
        }
    }

    fun encode()=JSONArray(listOf(first,last,all,next,audio,other,skipped)).toString()

    companion object {
        fun decode(raw:String):HistoryRun {
            val row=JSONArray(raw)
            return HistoryRun(row.getInt(0),row.getInt(1),row.getBoolean(2),row.getInt(3),
                row.getInt(4),row.getInt(5),row.getInt(6))
        }
    }
}
