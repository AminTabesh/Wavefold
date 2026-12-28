package studio.wavefold

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class LibraryTest {
    @Test fun queueSkipsMissingLargeSongsButKeepsLinkedOnes(){
        val first=Track("a","One","Artist",100)
        val missing=Track("bot:m","Two","Artist",100,bytes=25000000L)
        val linked=missing.copy(key="bot:l")
        val queue=listOf(first,missing,linked,missing.copy(key="bot:end"))
        val playable={t:Track->!t.oversized || t.key==linked.key}
        assertEquals(linked,queue.playableNeighbor(first,1,false,playable))
        assertEquals(first,queue.playableNeighbor(linked,-1,true,playable))
        assertNull(queue.playableNeighbor(linked,1,false,playable))
        assertEquals(first,queue.playableNeighbor(linked,1,true,playable))
        assertNull(queue.playableNeighbor(first,1,true){false})
    }
    @Test fun artistMixKeepsCurrentAndSkipsUnknownOrUnavailable(){
        val t=Track("1","One"," كيان ",10)
        val next=t.copy(key="2",artist="کیان")
        val missing=t.copy(key="3")
        val other=t.copy(key="4",artist="Someone")
        val all=listOf(next,t,next,missing,other)
        assertEquals(listOf(t,next),t.artistQueue(all){it!=missing})
        assertTrue(t.copy(artist="Telegram").artistQueue(all){true}.isEmpty())
    }
    @Test fun matchingRequiresSizeAndIdentifyingInformation(){
        val t=Track("bot:1","Moon","Artist",140,bytes=22000000,fileName="Moon.wav")
        assertTrue(t.matchesLocal("moon.WAV",t.bytes,null,null,140))
        assertFalse(t.matchesLocal("moon.WAV",t.bytes-1,null,null,140))
        assertFalse(t.matchesLocal("moon.WAV",t.bytes,null,null,120))
        assertTrue(t.matchesLocal("copy.wav",t.bytes,"Moon","Artist",0))
        assertTrue(t.copy(fileName="").matchesLocal("copy.wav",t.bytes,"Moon",null,139))
        assertFalse(t.matchesLocal("copy.wav",t.bytes,"Moon",null,0))
    }
    @Test fun playNextMovesExistingTracksWithoutDuplicatingCurrent(){
        val queue=listOf("a","b","c","d")
        assertEquals(listOf("b","d","a","e","c"),queue.insertNext(listOf("d","b","a","e","a"),"b"))
        assertEquals(listOf("c","d"),emptyList<String>().insertNext(listOf("c","d"),null))
    }
    @Test fun moveQueueInBothDirections(){
        val queue=listOf(1,2,3,4)
        assertEquals(listOf(2,3,4,1),queue.moved(0,3))
        assertEquals(listOf(4,1,2,3),queue.moved(3,0))
        assertEquals(queue,queue.moved(-1,2))
    }
    @Test fun sortingPreservesSourceAndKeepsUnknownDurationLast(){
        val tracks=listOf(Track("1","Zulu","A",4),Track("2","Beta","C",0),Track("3","Alpha","B",10))
        assertEquals(listOf("3","2","1"),tracks.sortedSongs("title",false).map{it.key})
        assertEquals(listOf("2","3","1"),tracks.sortedSongs("artistDesc",false).map{it.key})
        assertEquals(listOf("3","1","2"),tracks.sortedSongs("long",false).map{it.key})
        assertEquals(listOf("1","3","2"),tracks.sortedSongs("short",false).map{it.key})
        assertEquals(listOf("1","2","3"),tracks.sortedSongs("original",false).map{it.key})
    }
    @Test fun channelsAndPlaylistsSortTogether(){
        val entries=listOf(PlaylistEntry("Z",listOf("a")),PlaylistEntry("B",listOf("a","b"),42),PlaylistEntry("A",emptyList()))
        assertEquals(listOf("A","B","Z"),entries.sortedPlaylists("title",false).map{it.name})
        assertEquals(listOf("B","Z","A"),entries.sortedPlaylists("most",false).map{it.name})
    }
    @Test fun shuffleKeepsCurrentAndAllSongs(){
        val tracks=(0..100).toList()
        val shuffled=tracks.shuffleFrom(20,Random(11))
        assertEquals(20,shuffled.first())
        assertEquals(tracks,shuffled.sorted())
    }
    @Test fun unshufflePreservesQueueEdits(){
        assertEquals(listOf(1,3,7,5),listOf(3,7,1,5).restoreOrder(listOf(1,2,3)))
    }
    @Test fun queueWrapsBothWays(){
        assertEquals(3,listOf(1,2,3).nextItem(1,-1))
        assertEquals(1,listOf(1,2,3).nextItem(3,1))
        assertNull(emptyList<Int>().nextItem(null,1))
    }
    @Test fun repeatModes(){
        assertEquals("pause",playbackAfterEnd(0,true))
        assertEquals("next",playbackAfterEnd(0,false))
        assertEquals("next",playbackAfterEnd(1,true))
        assertEquals("replay",playbackAfterEnd(2,false))
    }
    @Test fun togglingRestoresPlaylist(){
        assertEquals(listOf("a"),listOf("a").toggleItem("b").toggleItem("b"))
    }
    @Test fun mixedScriptSearch(){
        assertEquals("کی demo","  كي Demo ".searchKey())
    }
}
