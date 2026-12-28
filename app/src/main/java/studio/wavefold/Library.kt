package studio.wavefold

import kotlin.random.Random

fun <T> List<T>.shuffleFrom(item:T, random:Random=Random.Default): List<T> =
    listOf(item) + (this - item).shuffled(random)

fun <T> List<T>.toggleItem(item:T) = if(item in this) this-item else this+item

fun <T> List<T>.restoreOrder(original:List<T>):List<T> {
    val positions=original.withIndex().associate { it.value to it.index }
    return sortedBy { positions[it] ?: Int.MAX_VALUE }
}

fun <T> List<T>.nextItem(current:T?, delta:Int):T? =
    if(isEmpty()) null else get((indexOfFirst { it==current }+delta).mod(size))

fun playbackAfterEnd(repeat:Int, atEnd:Boolean) = when {
    repeat==2 -> "replay"
    repeat==0 && atEnd -> "pause"
    else -> "next"
}

fun String.searchKey()=replace('ي','ی').replace('ك','ک').trim().lowercase()

// Keep the v0.2+ file names stable across APK upgrades.
fun offlineFile(directory:java.io.File,key:String)=
    java.io.File(directory,java.util.UUID.nameUUIDFromBytes(key.toByteArray()).toString())

fun cancellableKeys(pins:Set<String>,single:String?,complete:(String)->Boolean)=
    pins.filterTo(mutableSetOf()) { (single==null || it==single) && !complete(it) }

fun <T> List<T>.insertNext(items:List<T>, current:T?):List<T> {
    val additions=items.distinct().filterNot { it==current }
    val rest=filterNot { it in additions }
    val start=rest.indexOfFirst { it==current }+1
    return rest.take(start)+additions+rest.drop(start)
}

fun <T> List<T>.moved(from:Int,to:Int):List<T> {
    if(from !in indices || to !in indices || from==to)return this
    return toMutableList().apply { add(to,removeAt(from)) }
}

data class PlaylistEntry(val name:String,val keys:List<String>,val channelId:Long?=null)

private fun nameOrder(persian:Boolean):Comparator<String> {
    val collator=java.text.Collator.getInstance(if(persian)java.util.Locale("fa") else java.util.Locale.ENGLISH)
    return Comparator { a,b->collator.compare(a.searchKey(),b.searchKey()) }
}

fun List<Track>.sortedSongs(order:String,persian:Boolean):List<Track> {
    if(order=="original")return this
    val names=nameOrder(persian)
    val title=compareBy<Track,String>(names){it.title}
    val artist=compareBy<Track,String>(names){it.artist}
    return when(order){
        "title"->sortedWith(title)
        "titleDesc"->sortedWith(title.reversed())
        "artist"->sortedWith(artist.then(title))
        "artistDesc"->sortedWith(artist.reversed().then(title))
        "short","long"->sortedWith(compareBy<Track>{it.seconds<=0}.thenBy{if(order=="short")it.seconds else -it.seconds})
        else->this
    }
}

fun List<PlaylistEntry>.sortedPlaylists(order:String,persian:Boolean):List<PlaylistEntry> {
    if(order=="original")return this
    val name=compareBy<PlaylistEntry,String>(nameOrder(persian)){translate(it.name,persian)}
    return when(order){
        "title"->sortedWith(name)
        "titleDesc"->sortedWith(name.reversed())
        "most"->sortedWith(compareByDescending<PlaylistEntry>{it.keys.size}.then(name))
        "fewest"->sortedWith(compareBy<PlaylistEntry>{it.keys.size}.then(name))
        else->this
    }
}

fun Track.artistQueue(library:List<Track>,available:(Track)->Boolean):List<Track>{
    val name=artist.searchKey()
    if(name in setOf("","on this device","telegram","unknown","unknown artist"))return emptyList()
    return (listOf(this)+library.filter{it.artist.searchKey()==name && available(it)}).distinctBy{it.key}
}

fun List<Track>.playableNeighbor(current:Track,delta:Int,wrap:Boolean,playable:(Track)->Boolean):Track? {
    val index=indexOfFirst{it.key==current.key}
    if(index<0)return null
    for(step in 1..size){
        val next=index+step*delta
        if(!wrap && next !in indices)return null
        val track=this[next.mod(size)]
        if(playable(track))return track
    }
    return null
}
