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
