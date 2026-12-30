package studio.wavefold

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable fun ContextPanel(
    onDismissRequest:()->Unit,
    title:@Composable ()->Unit,
    text:(@Composable ()->Unit)?=null,
    dismissButton:(@Composable ()->Unit)?=null,
    confirmButton:(@Composable ()->Unit)?=null
){
    Dialog(onDismissRequest,properties=DialogProperties(usePlatformDefaultWidth=false)){
        val reveal=remember{Animatable(0f)}
        LaunchedEffect(Unit){reveal.animateTo(1f,tween(205,easing=FastOutSlowInEasing))}
        val shape=RoundedCornerShape(22.dp)
        Column(Modifier.padding(18.dp).widthIn(max=404.dp).fillMaxWidth().heightIn(max=650.dp)
            .graphicsLayer{
                alpha=reveal.value
                scaleX=.95f+.05f*alpha
                scaleY=scaleX
                translationY=(1f-alpha)*18.dp.toPx()
            }.shadow(18.dp,shape).then(if(LocalGlass.current)Modifier.glassPanel(shape,dense=true)
                else Modifier.background(Color(0xff17201c),shape).border(1.dp,Color.White.copy(.09f),shape).clip(shape)).padding(horizontal=16.dp,vertical=10.dp)){
            CompositionLocalProvider(LocalContentColor provides Pearl){
                Box(Modifier.fillMaxWidth().padding(vertical=10.dp)){
                    ProvideTextStyle(MaterialTheme.typography.titleMedium.copy(fontWeight=FontWeight.Bold)){title()}
                }
                if(text!=null){
                    HorizontalDivider(color=Color.White.copy(.09f))
                    Box(Modifier.weight(1f,false).fillMaxWidth().padding(vertical=6.dp)){
                        ProvideTextStyle(MaterialTheme.typography.bodyMedium){text()}
                    }
                }
                if(confirmButton!=null || dismissButton!=null){
                    HorizontalDivider(color=Color.White.copy(.09f))
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){
                        dismissButton?.invoke()
                        confirmButton?.invoke()
                    }
                }
            }
        }
    }
}

@Composable fun MenuLine(icon:ImageVector,label:String,color:Color=Pearl,action:()->Unit){
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick=action)
        .heightIn(min=48.dp).padding(horizontal=8.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
        Icon(icon,null,Modifier.size(21.dp),tint=if(color==Pearl)Fog else color)
        Spacer(Modifier.width(14.dp))
        Text(label,color=color,fontSize=15.sp,fontWeight=FontWeight.Medium)
    }
}
