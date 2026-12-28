package studio.wavefold

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class LibraryTest {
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
