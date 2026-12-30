package studio.wavefold

import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlin.math.*
import kotlin.random.Random

val Ink=Color(0xff0a0d0b)
val Panel=Color(0xff19221d)
private val defaultGreen=Color(0xff35f47b)
var activeAccent by mutableStateOf(defaultGreen)
val Green get()=activeAccent
fun readableAccent(color:Color?):Color {
    if(color==null)return defaultGreen
    val hsv=FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(),hsv)
    if(hsv[1]<.06f)return Color(0xffdae4ea)
    return Color.hsv(hsv[0],hsv[1].coerceIn(.35f,.7f),1f).let{
        if(it.luminance()<.42f)lerp(it,Color.White,.42f) else it
    }
}
val Fog=Color(0xffa4b6ab)
val Pearl=Color(0xfff4fff7)
val Sea get()=if(Green==defaultGreen)Color(0xff56ef99) else lerp(Green,Color.White,.22f)
private val skies=listOf(
    listOf(0xff064438,0xff31ce82,0xffdcffa4,0xff073324),
    listOf(0xff154464,0xff44aaa9,0xffc9ffce,0xff0f4053),
    listOf(0xff8c3f6b,0xfffa987b,0xffffdc90,0xff642557),
    listOf(0xff532a8b,0xfff086bd,0xffffd6c6,0xff492469),
    listOf(0xff174a98,0xff70bcfd,0xfff4e3bf,0xff162b68)
).map { row->row.map { Color(it) } }

private val covers=android.util.LruCache<String,ImageBitmap>(20)
private val coverIO=Dispatchers.IO.limitedParallelism(2)
internal suspend fun Wave.readCover(t:Track,link:Uri?,custom:String?,audioUri:Uri?=null):ImageBitmap?{
    val context=this
    val coverKey=t.key+"|"+link+"|"+custom
    covers.get(coverKey)?.let{return it}
    if(t.demo || (t.source!=0L && audioUri==null))return null
    return withContext(coverIO){
        runCatching {
                    if(custom!=null){
                        val uri=Uri.parse(custom)
                        val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true}
                        context.contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,opts)}
                        while(max(opts.outWidth,opts.outHeight)/opts.inSampleSize>800)opts.inSampleSize*=2
                        opts.inJustDecodeBounds=false
                        return@runCatching context.contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,opts)}?.asImageBitmap()?.also{covers.put(coverKey,it)}
                    }
                    val r=MediaMetadataRetriever()
                    val data=try{
                        if(audioUri!=null)r.setDataSource(context,audioUri) else if(link!=null)r.setDataSource(context,link) else if(t.bot)r.setDataSource(bot.local(t)?.path ?: return@runCatching null) else r.setDataSource(context,Uri.parse(t.key))
                        r.embeddedPicture
                    } finally {r.release()} ?: return@runCatching null
                    val opts=BitmapFactory.Options().apply {inJustDecodeBounds=true}
                    BitmapFactory.decodeByteArray(data,0,data.size,opts)
                    opts.inJustDecodeBounds=false
                    opts.inSampleSize=1
                    while(max(opts.outWidth,opts.outHeight)/opts.inSampleSize>800)opts.inSampleSize*=2
                    BitmapFactory.decodeByteArray(data,0,data.size,opts)?.asImageBitmap()?.also{covers.put(coverKey,it)}
                }.getOrNull()
    }
}

@Composable fun Sleeve(t:Track,m:Modifier){
    val context=LocalContext.current
    val bot=(context.applicationContext as Wave).bot
    val revision=if(t.bot)bot.revision else 0
    val link=if(t.oversized)(context.applicationContext as Wave).matches.uri(t) else null
    val app=context.applicationContext as Wave
    app.artVersion
    val custom=app.storage.getString("art:"+t.key,null)
    val coverKey=t.key+"|"+link+"|"+custom
    val art by produceState<ImageBitmap?>(covers.get(coverKey),coverKey,revision){
        value=null
        value=app.readCover(t,link,custom)
    }
    if(app.current?.key==t.key)LaunchedEffect(art,t.key){
        val bitmap=art?.asAndroidBitmap()
        val color=if(bitmap!=null)Color(android.graphics.Bitmap.createScaledBitmap(bitmap,1,1,true).getPixel(0,0))
            else skies[(if(t.demo)t.key.last().digitToInt() else t.title.hashCode()).mod(skies.size)][1]
        app.artColor=t.key to color
        app.tint=t.key to lerp(Ink,color,.52f)
    }
    Crossfade(art,modifier=m,animationSpec=tween(330),label="Cover") { image->
        if(image!=null){
            Image(image,null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
            Canvas(Modifier.fillMaxSize()){
                if(size.width>size.height*1.3f)drawRect(Brush.horizontalGradient(listOf(Ink.copy(.9f),Ink.copy(.54f),Color.Transparent)))
            }
        } else Landscape(t)
    }
}
@Composable private fun Landscape(t:Track){
    Canvas(Modifier.fillMaxSize()){drawLandscape(t)}
}
internal fun landscapeBitmap(t:Track):android.graphics.Bitmap {
    val bitmap=ImageBitmap(320,320)
    androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
        androidx.compose.ui.unit.Density(1f),androidx.compose.ui.unit.LayoutDirection.Ltr,
        Canvas(bitmap),Size(320f,320f)
    ){drawLandscape(t)}
    return bitmap.asAndroidBitmap()
}
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLandscape(t:Track){
    val seed=if(t.demo)t.key.last().digitToInt() else t.title.hashCode()
    val colors=skies[seed.mod(skies.size)]
        val w=size.width
        val h=size.height
        val rand=Random(seed)
        drawRect(Brush.verticalGradient(listOf(colors[0],colors[1],colors[2]),endY=h*.7f))
        val center=Offset(w*(if(w>h*1.3f).755f else .38f+rand.nextFloat()*.28f),h*.37f)
        drawCircle(Brush.radialGradient(listOf(colors[2].copy(.52f),Color.Transparent),center,h*.4f),h*.4f,center)
        drawCircle(colors[2],h*.166f,center)
        repeat(75){
            drawCircle(Pearl.copy(rand.nextFloat()*.75f),h*(.001f+rand.nextFloat()*.0026f),Offset(w*rand.nextFloat(),h*.48f*rand.nextFloat()))
        }
        repeat(5){layer->
            val phase=rand.nextFloat()*6f
            val path=Path()
            path.moveTo(0f,h)
            for(j in 0..180){
                val x=j/180f
                val y=.49f+layer*.106f+.085f*sin(x*6+phase)+.029f*sin(x*17+phase)+.011f*sin(x*39+phase)+.009f*rand.nextFloat()
                path.lineTo(x*w,h*y)
            }
            path.lineTo(w,h);path.close()
            drawPath(path,lerp(colors[1],colors[3],.28f+layer*.18f))
        }
        if(w>h*1.3f)drawRect(Brush.horizontalGradient(listOf(Ink.copy(.84f),Ink.copy(.46f),Color.Transparent)))
}
@Composable fun Glyph(icon:ImageVector,label:String,color:Color=Pearl,click:()->Unit){
    val tint by animateColorAsState(color,tween(220),label="Icon")
    IconButton(onClick=click){Icon(icon,localized(label),tint=tint)}
}
@Composable fun Transport(kind:String,color:Color=Pearl,click:()->Unit){
    val description=localized(kind)
    IconButton(onClick=click,modifier=Modifier.semantics {contentDescription=description}){
        Canvas(Modifier.size(25.dp)){
            val x=size.width/24
            fun line(a:Int,b:Int,c:Int,d:Int)=drawLine(color,Offset(a*x,b*x),Offset(c*x,d*x),2*x,StrokeCap.Round)
            when(kind){
                "Shuffle"->{
                    line(3,5,6,5);line(6,5,16,19);line(16,19,21,19);line(18,16,21,19);line(18,22,21,19)
                    line(3,19,6,19);line(6,19,9,15);line(13,9,16,5);line(16,5,21,5);line(18,2,21,5);line(18,8,21,5)
                }
                "Repeat"->{
                    line(4,12,4,6);line(4,6,19,6);line(16,3,19,6);line(16,9,19,6)
                    line(20,12,20,18);line(20,18,5,18);line(8,15,5,18);line(8,21,5,18)
                }
                else->{
                    val next=kind=="Next"
                    val a=if(next)5 else 19
                    val b=24-a
                    drawPath(Path().apply{moveTo(a*x,4*x);lineTo(b*x,12*x);lineTo(a*x,20*x);close()},color)
                    line(b,5,b,19)
                }
            }
        }
    }
}
@Composable fun PlayButton(active:Boolean,loading:Boolean=false,diameter:Int=52,click:()->Unit){
    val action=if(loading)"Cancel" else if(active)"Pause" else "Play"
    val description=localized(action)
    IconButton(onClick=click,modifier=Modifier.size(diameter.dp).clip(CircleShape).background(Green).glassRim(CircleShape)
        .semantics{contentDescription=description}){
        Crossfade(action,animationSpec=tween(170),label="Transport"){state->
        Box(Modifier.fillMaxSize(),contentAlignment=androidx.compose.ui.Alignment.Center){
        if(state=="Cancel")CircularProgressIndicator(Modifier.size(24.dp),color=Ink,strokeWidth=2.dp)
        else if(state=="Pause")Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
            repeat(2){ Box(Modifier.size((diameter/11).dp,(diameter/3).dp).background(Ink)) }
        } else Icon(Icons.Default.PlayArrow,null,Modifier.size((diameter*.62f).dp),tint=Ink)
        }
        }
    }
}
