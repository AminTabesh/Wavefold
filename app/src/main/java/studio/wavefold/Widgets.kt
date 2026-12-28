package studio.wavefold

import android.app.PendingIntent
import android.appwidget.*
import android.content.*
import android.widget.RemoteViews
import android.graphics.*
import kotlin.math.*

class StripWidget:PlayerWidget()
class CardWidget:PlayerWidget(){
    override fun onAppWidgetOptionsChanged(context:Context,manager:AppWidgetManager,id:Int,options:android.os.Bundle){
        (context.applicationContext as Wave).refreshWidgets()
    }
    override fun onDisabled(context:Context){
        (context.applicationContext as Wave).service?.widgetVisible=false
    }
}
open class PlayerWidget:AppWidgetProvider(){
    override fun onUpdate(context:Context,manager:AppWidgetManager,ids:IntArray){
        (context.applicationContext as Wave).refreshWidgets()
    }
    override fun onReceive(context:Context,intent:Intent){
        val action=intent.action
        if(action !in listOf("toggle","prev","next","like"))return super.onReceive(context,intent)
        val app=context.applicationContext as Wave
        if(action=="like"){
            app.current?.let{app.toggle("Favorites",it)}
            return
        }
        val service=app.service
        if(service!=null && app.current!=null){
            when(action){
                "toggle"->service.toggle()
                "prev"->service.move(-1)
                else->service.move(1)
            }
        }else{
            val tracks=(app.songs+if(app.showDemo)samples else emptyList()).filter{app.bot.available(it)||(!app.offline&&!it.oversized)}
            if(tracks.isEmpty()){app.notifyUser("Open Wavefold to choose music");return}
            val last=app.storage.getString("lastTrack",null)
            val index=tracks.indexOfFirst{it.key==last}
            val delta=when(action){"prev"->-1;"next"->1;else->0}
            app.play(tracks,tracks[if(index<0)0 else (index+delta).mod(tracks.size)])
        }
    }
}

fun Wave.refreshWidgets(){
    val manager=AppWidgetManager.getInstance(this)
    val flags=PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    current?.let{storage.edit().putString("lastTrack",it.key).apply()}
    for(cls in listOf(StripWidget::class.java,CardWidget::class.java)){
        val component=ComponentName(this,cls)
        val ids=manager.getAppWidgetIds(component)
        val card=cls==CardWidget::class.java
        if(card)service?.widgetVisible=ids.isNotEmpty()
        for((layout,group) in ids.groupBy{if(card)manager.cardLayout(it) else R.layout.strip}){
            val views=RemoteViews(packageName,layout)
            val art=service?.artwork
            val accent=art?.accent ?: 0xff56ef99.toInt()
            views.setImageViewBitmap(R.id.widget_tint,art?.backdrop)
            if(card){
                if(art!=null)views.setImageViewBitmap(R.id.widget_cover,art.thumbnail)
                else views.setImageViewResource(R.id.widget_cover,R.drawable.mark)
                setProgress(views,layout)
                val liked=current?.key in lists["Favorites"].orEmpty()
                views.setImageViewBitmap(R.id.widget_like,widgetIcon(R.drawable.widget_heart,if(liked)accent else 0x80ffffff.toInt()))
                views.setContentDescription(R.id.widget_like,if(liked)"Remove from favorites" else "Add to favorites")
                views.setViewVisibility(R.id.widget_like,if(current==null)android.view.View.GONE else android.view.View.VISIBLE)
                views.setOnClickPendingIntent(R.id.widget_like,PendingIntent.getBroadcast(this,91,Intent(this,cls).setAction("like"),flags))
                views.setTextViewText(R.id.song,current?.title ?: "Wavefold")
                views.setTextViewText(R.id.artist,current?.artist ?: "Tap play to start")
            }
            views.setOnClickPendingIntent(R.id.widget,PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),flags))
            val active=playing||loading
            views.setImageViewBitmap(R.id.toggle,widgetIcon(if(active)R.drawable.widget_pause else R.drawable.widget_play,accent,true))
            views.setContentDescription(R.id.toggle,if(active)"Pause" else "Play")
            for((id,key) in listOf(R.id.prev to "prev",R.id.toggle to "toggle",R.id.next to "next"))
                views.setOnClickPendingIntent(id,PendingIntent.getBroadcast(this,id,Intent(this,cls).setAction(key),flags))
            manager.updateAppWidget(group.toIntArray(),views)
        }
    }
}

private fun Wave.widgetWave():Bitmap {
    val bitmap=Bitmap.createBitmap(480,60,Bitmap.Config.ARGB_8888)
    val canvas=Canvas(bitmap)
    val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{strokeCap=Paint.Cap.ROUND;strokeWidth=4.5f}
    val seed=(current?.title?.hashCode() ?: 0)%31
    val accent=service?.artwork?.accent ?: 0xff56ef99.toInt()
    val progress=if(current==null)0f else (position.toFloat()/duration.coerceAtLeast(1)).coerceIn(0f,1f)
    val thumb=8f+progress*464f
    for(i in 0..58){
        val x=8f+8*i
        val half=(4+23*abs(sin(i*.23+seed)*.52+cos(i*.49)*.25+sin(i*1.63)*.23)).toFloat()
        paint.color=if(x<=thumb)accent else 0x55ffffff
        canvas.drawLine(x,30f-half,x,30f+half,paint)
    }
    paint.color=accent
    canvas.drawCircle(thumb,30f,7f,paint)
    return bitmap
}

fun Wave.updateWaveform(){
    val manager=AppWidgetManager.getInstance(this)
    val ids=manager.getAppWidgetIds(ComponentName(this,CardWidget::class.java))
    if(ids.isEmpty())return
    for((layout,group) in ids.groupBy{manager.cardLayout(it)}){
        val views=RemoteViews(packageName,layout)
        setProgress(views,layout)
        manager.partiallyUpdateAppWidget(group.toIntArray(),views)
    }
}

private fun AppWidgetManager.cardLayout(id:Int)=
    if(getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)>=380)
        R.layout.card_wide else R.layout.card

private fun Wave.setProgress(views:RemoteViews,layout:Int){
    views.setImageViewBitmap(R.id.widget_wave,widgetWave())
    if(layout==R.layout.card_wide){
        views.setTextViewText(R.id.widget_elapsed,time(if(current==null)0 else position/1000))
        views.setTextViewText(R.id.widget_duration,time(if(current==null)0 else duration/1000))
    }
}

private fun Wave.widgetIcon(resource:Int,color:Int,circle:Boolean=false):Bitmap {
    val size=if(circle)42 else 21
    val px=(size*resources.displayMetrics.density).roundToInt().coerceIn(1,168)
    val image=Bitmap.createBitmap(px,px,Bitmap.Config.ARGB_8888)
    image.density=resources.displayMetrics.densityDpi
    val canvas=Canvas(image)
    if(circle)canvas.drawCircle(px/2f,px/2f,px/2f,Paint(Paint.ANTI_ALIAS_FLAG).apply{this.color=color})
    val inset=if(circle)px/5 else 0
    getDrawable(resource)?.mutate()?.apply{
        if(!circle)setTint(color)
        setBounds(inset,inset,px-inset,px-inset)
        draw(canvas)
    }
    return image
}
