package com.focuslock.service

import android.app.*
import android.content.*
import androidx.core.app.NotificationCompat
import com.focuslock.R
import com.focuslock.data.local.SessionDao
import com.focuslock.ui.MainActivity
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlinx.coroutines.*

class StreakReminder : BroadcastReceiver() {
    @dagger.hilt.EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps { fun dao(): SessionDao }

    override fun onReceive(context: Context, intent: Intent) {
        // Boot and app updates only need the alarm put back.
        if (intent.action != FIRE) return schedule(context)
        if (!context.getSharedPreferences("app", Context.MODE_PRIVATE).getBoolean("reminder_enabled", false)) return
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = EntryPointAccessors.fromApplication(app, Deps::class.java).dao()
                if (dao.studySecondsOn(LocalDate.now()) == 0L) notify(app)
            } finally {
                schedule(app)
                pending.finish()
            }
        }
    }

    private fun notify(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("reminder", "Streak reminder", NotificationManager.IMPORTANCE_DEFAULT))
        manager.notify(3, NotificationCompat.Builder(context, "reminder")
            .setSmallIcon(R.drawable.ic_focus)
            .setContentTitle("Daily streak")
            .setContentText("Keep your study streak alive — start a FocusLock session.")
            .setContentIntent(PendingIntent.getActivity(context, 3,
                Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .setAutoCancel(true)
            .build())
    }

    companion object {
        private const val FIRE = "com.focuslock.STREAK_REMINDER"

        /** Sets the next alarm, or cancels it when the reminder is off. */
        fun schedule(context: Context) {
            val prefs = context.getSharedPreferences("app", Context.MODE_PRIVATE)
            val alarms = context.getSystemService(AlarmManager::class.java)
            val intent = PendingIntent.getBroadcast(context, 0,
                Intent(context, StreakReminder::class.java).setAction(FIRE),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            alarms.cancel(intent)
            if (!prefs.getBoolean("reminder_enabled", false)) return
            val now = ZonedDateTime.now()
            var next = now.toLocalDate().atTime(prefs.getInt("reminder_hour", 20), 0).atZone(now.zone)
            if (!next.isAfter(now)) next = next.plusDays(1)
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), intent)
        }
    }
}
