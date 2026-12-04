package com.example.cycle

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.*
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

class ReminderWorker(private val c: Context, params: WorkerParameters) : Worker(c, params) {
    override fun doWork(): Result {
        val s = Store(c)
        val n = s.remindDays
        if (n <= 0) return Result.success()
        val next = forecast(s.load(), s.cycleLen, s.periodLen).next ?: return Result.success()
        val left = ChronoUnit.DAYS.between(LocalDate.now(), next).toInt()
        if (left != n && left != 0) return Result.success()
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("period", "Period reminders", NotificationManager.IMPORTANCE_DEFAULT))
        val msg = if (left == 0) "Your period is expected today." else "Your period is expected in $left days."
        nm.notify(1, NotificationCompat.Builder(c, "period")
            .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Cycle").setContentText(msg).build())
        return Result.success()
    }
}

/** Runs once a day. Android decides the exact time, so reminders arrive some time that day. */
fun scheduleReminders(c: Context) {
    WorkManager.getInstance(c).enqueueUniquePeriodicWork(
        "period-reminder", ExistingPeriodicWorkPolicy.UPDATE,
        PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS).build(),
    )
}
