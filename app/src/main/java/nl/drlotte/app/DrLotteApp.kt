package nl.drlotte.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import nl.drlotte.app.data.SessionMemory
import nl.drlotte.app.data.Store
import nl.drlotte.app.reminder.Reminders

class DrLotteApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        SessionMemory.init(this)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_SESSION, "Meditatiesessie", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Loopt tijdens een begeleide Vipassana- of Anapana-sessie."
                setSound(null, null); enableVibration(false); setShowBadge(false)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDER, "Dagelijkse herinnering", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Een zachte dagelijkse uitnodiging om even te oefenen"
            },
        )
        Reminders.sync(this, Store.data.value)
    }

    companion object {
        const val CHANNEL_SESSION = "drlotte-session"
        const val CHANNEL_REMINDER = "drlotte-daily-reminder"
    }
}
