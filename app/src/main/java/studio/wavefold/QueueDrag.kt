package studio.wavefold

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay

// The list keeps ownership of scrolling. Only the handle initiates a reorder.
class QueueDrag(private val app:Wave, private val state:LazyListState){
    var key by mutableStateOf<String?>(null)
        private set
    private var center by mutableFloatStateOf(0f)
    private fun item()=state.layoutInfo.visibleItemsInfo.firstOrNull { it.key==key }

    private fun move(){
        val from=app.queue.indexOfFirst { it.key==key }
        val target=state.layoutInfo.visibleItemsInfo.firstOrNull {
            center>=it.offset && center<it.offset+it.size && it.key is String
        } ?: return
        val to=app.queue.indexOfFirst { it.key==target.key }
        if(from>=0 && to>=0 && from!=to)app.editQueue(app.queue.moved(from,to))
    }

    @Composable fun AutoScroll(){
        LaunchedEffect(key){
            while(key!=null){
                val layout=state.layoutInfo
                val edge=(item()?.size ?: 0)*.75f
                val delta=when{
                    center<edge -> -edge/6
                    center>layout.viewportEndOffset-edge -> edge/6
                    else -> 0f
                }
                if(delta!=0f && state.scrollBy(delta)!=0f)move()
                delay(16)
            }
        }
    }

    fun row(track:Track):Modifier {
        if(key!=track.key)return Modifier
        return Modifier.zIndex(1f).graphicsLayer {
            val current=item()
            translationY=if(current==null)0f else center-current.offset-current.size/2f
        }.background(Panel)
    }

    @Composable fun Handle(track:Track){
        Icon(Icons.Default.Menu,localized("Drag to reorder"),tint=if(key==track.key)Green else Fog,
            modifier=Modifier.size(44.dp).pointerInput(track.key){
                try {
                    detectDragGestures(
                        onDragStart={
                            key=track.key
                            val row=item()
                            if(row!=null)center=row.offset+row.size/2f
                        },
                        onDragCancel={key=null},
                        onDragEnd={key=null}
                    ){change,amount->
                        change.consume()
                        val half=(item()?.size ?: 0)/2f
                        center=(center+amount.y).coerceIn(half,maxOf(half,state.layoutInfo.viewportEndOffset-half))
                        move()
                    }
                } finally { if(key==track.key)key=null }
            }.padding(11.dp))
    }
}
