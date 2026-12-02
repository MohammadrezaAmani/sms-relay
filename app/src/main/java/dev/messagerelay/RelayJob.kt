package dev.messagerelay

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors
import java.util.concurrent.Future

object Scheduler {
    private const val ID = 731
    @Synchronized fun schedule(c: Context): Boolean {
        if (!RelayStore.settings(c).enabled) return false
        val scheduler = checkNotNull(c.getSystemService(JobScheduler::class.java))
        if (scheduler.getPendingJob(ID) != null) return true
        val job = JobInfo.Builder(ID, ComponentName(c, RelayJob::class.java))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setBackoffCriteria(30_000L, JobInfo.BACKOFF_POLICY_EXPONENTIAL)
            .build()
        return scheduler.schedule(job) == JobScheduler.RESULT_SUCCESS
    }
    fun cancel(c: Context) { checkNotNull(c.getSystemService(JobScheduler::class.java)).cancel(ID) }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val s = RelayStore.settings(context)
        if (!s.autoStart) { RelayStore.pause(context); Scheduler.cancel(context); return }
        if (s.enabled && RelayStore.count(context) > 0) Scheduler.schedule(context)
    }
}

class RelayJob : JobService() {
    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var running: Future<*>? = null
    private var generation = 0
    override fun onStartJob(params: JobParameters): Boolean {
        val token = ++generation
        running = executor.submit {
            var retry = false
            try {
                while (!Thread.currentThread().isInterrupted && RelayStore.settings(this).enabled) {
                    val item = RelayStore.first(this) ?: break
                    val code = Transport.post(item)
                    if (code in 200..299) {
                        RelayStore.remove(this, item.id)
                        RelayStore.status(this, "ارسال موفق: HTTP $code")
                    } else {
                        retry = code == 408 || code == 429 || code >= 500
                        RelayStore.status(this, "خطای HTTP $code؛ پیام در صف باقی ماند.")
                        break
                    }
                }
            } catch (_: Exception) {
                retry = true
                RelayStore.status(this, "ارسال ناموفق؛ پیام در صف باقی ماند.")
            }
            main.post {
                if (token == generation) {
                    running = null
                    jobFinished(params, retry)
                    // A message may have been enqueued as the worker was finishing.
                    if (!retry && RelayStore.settings(this).enabled && RelayStore.count(this) > 0 && !RelayStore.status(this).startsWith("خطای HTTP")) {
                        Scheduler.schedule(this)
                    }
                }
            }
        }
        return true
    }
    override fun onStopJob(params: JobParameters): Boolean {
        generation++
        running?.cancel(true)
        running = null
        return RelayStore.settings(this).enabled && RelayStore.count(this) > 0
    }
    override fun onDestroy() { generation++; executor.shutdownNow(); super.onDestroy() }
}
