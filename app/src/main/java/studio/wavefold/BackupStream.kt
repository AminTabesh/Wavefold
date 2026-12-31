package studio.wavefold

import java.io.*
import java.security.DigestInputStream
import java.security.DigestOutputStream
import java.security.MessageDigest

private const val MAX_METADATA=32*1024*1024
private val magic="WAVEBK01".toByteArray()
internal fun ByteArray.hexString()=joinToString(""){"%02x".format(it)}

internal fun InputStream.digestHex():String {
    val hash=MessageDigest.getInstance("SHA-256")
    DigestInputStream(this,hash).copyTo(object:OutputStream(){
        override fun write(b:Int) {}
        override fun write(b:ByteArray,off:Int,len:Int) {}
    })
    return hash.digest().hexString()
}

// Both clients use network byte order. A zero-length chunk terminates each media stream.
internal class BackupWriter(destination:OutputStream,metadata:ByteArray) {
    private val hash=MessageDigest.getInstance("SHA-256")
    private val sink=destination.buffered(65536)
    private val data=DataOutputStream(DigestOutputStream(sink,hash))
    private val buf=ByteArray(65536)
    init {
        require(metadata.size<=MAX_METADATA)
        data.write(magic)
        data.writeInt(metadata.size)
        data.write(metadata)
    }
    fun blob(source:InputStream?,art:Boolean=false):Boolean {
        var total=0L
        source?.use {
            while(true) {
                val n=it.read(buf)
                if(n<0)break
                if(n==0)continue
                total+=n
                require(!art || total<=MAX_METADATA)
                data.writeInt(n)
                data.write(buf,0,n)
            }
        }
        data.writeInt(0)
        return total>0
    }
    fun finish() {
        sink.write(hash.digest())
        sink.flush()
    }
}

internal class BackupReader(source:InputStream) {
    private val hash=MessageDigest.getInstance("SHA-256")
    private val input=source.buffered(65536)
    private val data=DataInputStream(DigestInputStream(input,hash))
    private val buf=ByteArray(65536)
    fun metadata():String {
        require(ByteArray(magic.size).also(data::readFully).contentEquals(magic))
        val size=data.readInt()
        require(size in 1..MAX_METADATA)
        return ByteArray(size).also(data::readFully).toString(Charsets.UTF_8)
    }
    fun blob(file:File,art:Boolean=false):String? {
        var n=data.readInt()
        if(n==0)return null
        val digest=MessageDigest.getInstance("SHA-256")
        var total=0L
        file.outputStream().buffered(65536).use { out->
            while(n!=0) {
                require(n in 1..buf.size)
                total+=n
                require(!art || total<=MAX_METADATA)
                data.readFully(buf,0,n)
                digest.update(buf,0,n)
                out.write(buf,0,n)
                n=data.readInt()
            }
        }
        return digest.digest().hexString()
    }
    fun verify() {
        val expected=ByteArray(32)
        DataInputStream(input).readFully(expected)
        require(expected.contentEquals(hash.digest()) && input.read()==-1)
    }
}
