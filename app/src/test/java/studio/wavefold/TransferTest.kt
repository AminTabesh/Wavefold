package studio.wavefold

import org.junit.Test
import org.junit.Assert.*
import org.junit.rules.TemporaryFolder
import org.junit.Rule
import java.io.ByteArrayOutputStream

class TransferTest {
    @get:Rule val folder=TemporaryFolder()

    @Test fun desktopFixtureReadsAndReencodesByteForByte(){
        val bytes=checkNotNull(javaClass.getResourceAsStream("/transfer.wavefold")).use{it.readBytes()}
        val input=BackupReader(bytes.inputStream())
        val text=input.metadata()
        assertTrue(text.contains("نمونه"))
        val audio=folder.newFile()
        assertNotNull(input.blob(audio))
        assertNull(input.blob(folder.newFile(),true))
        input.verify()
        assertArrayEquals(byteArrayOf(1,2,3,4),audio.readBytes())
        val output=ByteArrayOutputStream()
        BackupWriter(output,text.toByteArray()).apply {
            blob(audio.inputStream())
            blob(null,true)
            finish()
        }
        assertArrayEquals(bytes,output.toByteArray())
    }

    @Test fun corruptArchiveIsRejected(){
        val bytes=ByteArrayOutputStream().also { sink->
            BackupWriter(sink,"{}".toByteArray()).apply {
                blob(ByteArray(200000){it.toByte()}.inputStream())
                finish()
            }
        }.toByteArray()
        bytes[50]=6
        val input=BackupReader(bytes.inputStream())
        input.metadata()
        input.blob(folder.newFile())
        assertThrows(IllegalArgumentException::class.java){input.verify()}
    }

    @Test fun elapsedTimeAndNewSongsOnly(){
        assertTrue(syncDue(0,200,201))
        for(h in listOf(1,6,24)){
            assertFalse(syncDue(h,200,199+h*HOUR))
            assertTrue(syncDue(h,200,200+h*HOUR))
            assertTrue(syncDue(h,200,100))
        }
        val channel=MusicChannel(-10,"Channel",posts=mapOf(5 to "published"))
        val tracks=listOf("published","queued","old","new","new").map{Track(it,"","",0)}
        assertEquals(listOf("new"),newSongs(tracks,listOf(tracks[2]),channel,listOf("queued")))
    }
}
