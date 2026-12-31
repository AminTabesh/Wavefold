package studio.wavefold

import android.app.job.*
import android.content.ComponentName
import kotlinx.coroutines.*

internal const val HOUR = 3600000L
internal val intervals = listOf(0, 1, 6, 24)
internal fun syncDue(hours:Int, last:Long, now:Long) =
    hours == 0 || last <= 0 || now < last || now - last >= hours * HOUR

internal fun Wave.scheduleSync() {
    val scheduler = getSystemService(JobScheduler::class.java)
    val id = 1056
    if (!bot.paired || offline) {
        scheduler.cancel(id)
        return
    }
    val period = bot.syncHours.coerceAtLeast(1) * HOUR
    if (scheduler.getPendingJob(id)?.intervalMillis == period) return
    scheduler.schedule(JobInfo.Builder(id, ComponentName(this, ChannelSync::class.java))
        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
        .setPersisted(true)
        .setPeriodic(period)
        .build())
}

class ChannelSync : JobService() {
    private var task:Job? = null
    override fun onStartJob(params:JobParameters):Boolean {
        val app = application as Wave
        if (!app.bot.paired || app.offline) return false
        val job = app.bot.sync(background=true) ?: return false
        task = job
        job.invokeOnCompletion {
            app.scope.launch {
                if (task === job) {
                    task = null
                    jobFinished(params, app.bot.error.isNotEmpty())
                }
            }
        }
        return true
    }

    override fun onStopJob(params:JobParameters):Boolean {
        val job = task
        task = null
        job?.cancel()
        return true
    }
}
