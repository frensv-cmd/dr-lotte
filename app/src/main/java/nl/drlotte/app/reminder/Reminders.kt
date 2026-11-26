package nl.drlotte.app.reminder

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import nl.drlotte.app.DrLotteApp
import nl.drlotte.app.MainActivity
import nl.drlotte.app.R
import nl.drlotte.app.content.Suggestions
import nl.drlotte.app.data.AppData
import nl.drlotte.app.data.Store
import java.util.Calendar
import java.util.concurrent.TimeUnit

object Reminders {
    private const val WORK = "drlotte-daily-reminder"

    /** Schedules (or cancels) one gentle notification per day at the chosen hour. */
    fun sync(context: Context, data: AppData) = runCatching {
        val wm = WorkManager.getInstance(context)
        if (!data.reminderEnabled) { wm.cancelUniqueWork(WORK); return@runCatching }
        val now = Calendar.getInstance()
        val next = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, data.reminderHour); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            if (before(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        val req = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(next.timeInMillis - now.timeInMillis, TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, req)
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        Store.init(applicationContext)
        val data = Store.data.value
        if (!data.reminderEnabled || Store.practicedToday(data)) return Result.success()
        if (ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED && android.os.Build.VERSION.SDK_INT >= 33
        ) return Result.success()
        val s = Suggestions.forNow()
        val open = PendingIntent.getActivity(
            applicationContext, 0,
            Intent(applicationContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(applicationContext, DrLotteApp.CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_stat_lotte)
            .setContentTitle("${s.moment}: ${s.title}")
            .setContentText(s.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(s.text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(applicationContext).notify(7, n) }
        return Result.success()
    }
}
