package studio.wavefold

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp

val LocalGlass=compositionLocalOf { false }

// Blur only the artwork. Older Android versions use the interpolated low-resolution image.
@Composable fun GlassBackdrop(app:Wave){
    val source=app.glassCover
    val haze=remember(source){
        source?.let{Bitmap.createScaledBitmap(it,10,10,true).asImageBitmap()}
    }
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(
        Color(0xff22404f),Color(0xff0a121b),Color(0xff252945))))){
        Crossfade(haze,animationSpec=tween(540),label="Cover light"){image->
            if(image!=null)Image(image,null,Modifier.fillMaxSize().scale(1.25f).blur(42.dp),
                alpha=.43f,contentScale=ContentScale.Crop,filterQuality=FilterQuality.Medium)
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
            Color(0x22071221),Color(0x9906111b),Color(0x68040a15)))))
    }
}

private val rim=Brush.linearGradient(listOf(Color(0x6affffff),Color(0x17f1faff),
    Color(0x10c2d7ff),Color(0x45e2f2ff)))
private val sheen=Brush.linearGradient(listOf(Color(0x20ffffff),Color(0x08ffffff),
    Color(0x03ffffff),Color(0x10dcf0ff)))

@Composable fun Modifier.glassPanel(shape:Shape,flat:Color=Panel,dense:Boolean=false):Modifier {
    if(!LocalGlass.current)return clip(shape).background(flat)
    return clip(shape).background(if(dense)Color(0xea101925) else Color(0x78121d2b))
        .background(sheen).border(1.dp,rim,shape)
}
@Composable fun Modifier.glassRim(shape:Shape):Modifier =
    if(LocalGlass.current)border(1.dp,rim,shape) else this
