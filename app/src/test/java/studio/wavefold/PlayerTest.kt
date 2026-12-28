package studio.wavefold

import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files
import java.util.UUID

class PlayerTest {
    @Test fun cancelPreservesCompletedFilesAcrossUpgrades(){
        val dir=Files.createTempDirectory("wavefold-test").toFile()
        try {
            val previous=UUID.nameUUIDFromBytes("bot:saved".toByteArray()).toString()
            dir.resolve(previous).writeText("fixture")
            val pins=setOf("bot:saved","bot:active","bot:queued")
            fun cancel(key:String?)=cancellableKeys(pins,key){offlineFile(dir,it).isFile}
            assertEquals(setOf("bot:active"),cancel("bot:active"))
            assertEquals(setOf("bot:queued"),cancel("bot:queued"))
            assertTrue(cancel("bot:saved").isEmpty())
            assertEquals(setOf("bot:active","bot:queued"),cancel(null))
            assertEquals("fixture",offlineFile(dir,"bot:saved").readText())
        } finally {dir.deleteRecursively()}
    }

    @Test fun timedTextHandlesRepeatedTimestampsAndVariablePrecision(){
        val lines=parseLyrics("[ar:Artist]\n[00:03.025][00:01.5]A\n[00:02.30]B","fallback")
        assertEquals(listOf(1500,2300,3025),lines.map {it.ms})
        assertEquals(listOf("A","B","A"),lines.map {it.words})
    }

    @Test fun malformedTimingFallsBackToPlainText(){
        assertEquals(listOf(Verse(-1,"A"),Verse(-1,"B")),parseLyrics("[ar:Unknown]","A\n\nB"))
        assertTrue(parseLyrics("","").isEmpty())
    }
}
