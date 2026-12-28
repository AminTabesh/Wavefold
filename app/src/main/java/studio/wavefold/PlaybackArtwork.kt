package studio.wavefold

import android.graphics.*
import android.net.Uri
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.*

data class PlaybackArtwork(val cover:Bitmap,val thumbnail:Bitmap,val backdrop:Bitmap,val accent:Int)

internal suspend fun Wave.playbackArtwork(t:Track,uri:Uri):PlaybackArtwork {
    val custom=storage.getString("art:"+t.key,null)
    val linked=if(t.oversized)matches.uri(t) else null
    val art=readCover(t,linked,custom,uri)
    return withContext(Dispatchers.Default){
        val source=art?.asAndroidBitmap() ?: landscapeBitmap(t)
        val side=minOf(source.width,source.height)
        val left=(source.width-side)/2
        val top=(source.height-side)/2
        val cover=Bitmap.createBitmap(320,320,Bitmap.Config.ARGB_8888)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        Canvas(cover).drawBitmap(source,Rect(left,top,left+side,top+side),Rect(0,0,320,320),paint)
        val thumb=Bitmap.createBitmap(224,224,Bitmap.Config.ARGB_8888)
        paint.shader=BitmapShader(cover,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP)
        Canvas(thumb).apply{scale(.7f,.7f);drawRoundRect(0f,0f,320f,320f,44f,44f,paint)}
        val sample=Bitmap.createScaledBitmap(cover,16,16,true)
        var r=0;var g=0;var b=0
        for(y in 0..15)for(x in 0..15){
            val color=sample.getPixel(x,y)
            r+=Color.red(color);g+=Color.green(color);b+=Color.blue(color)
        }
        val avg=Color.rgb(r/256,g/256,b/256)
        val accent=readableAccent(androidx.compose.ui.graphics.Color(avg)).toArgb()
        val backdrop=Bitmap.createBitmap(240,96,Bitmap.Config.ARGB_8888)
        paint.shader=LinearGradient(0f,0f,240f,96f,Color.rgb(9+r/700,14+g/700,15+b/700),
            Color.rgb(6+r/2500,10+g/2500,14+b/2500),Shader.TileMode.CLAMP)
        Canvas(backdrop).drawRect(0f,0f,240f,96f,paint)
        PlaybackArtwork(cover,thumb,backdrop,accent)
    }
}
