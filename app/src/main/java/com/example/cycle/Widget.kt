package com.example.cycle

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Home-screen widget showing the current cycle day and days until the next period. Tap to open the app. */
class CycleWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        ids.forEach { m.updateAppWidget(it, views(c)) }
    }

    companion object {
        fun views(c: Context): RemoteViews {
            val s = Store(c)
            val f = forecast(s.load(), s.cycleLen, s.periodLen)
            val today = LocalDate.now()
            val day = f.starts.lastOrNull()?.let { ChronoUnit.DAYS.between(it, today).toInt() + 1 }
            val left = f.next?.let { ChronoUnit.DAYS.between(today, it).toInt() }
            val sub = when {
                left == null -> "Open to log your period"
                left > 0 -> "Period in $left ${if (left == 1) "day" else "days"}"
                left == 0 -> "Period expected today"
                else -> "Period ${-left} ${if (left == -1) "day" else "days"} late"
            }
            val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            return RemoteViews(c.packageName, R.layout.widget).apply {
                setTextViewText(R.id.w_title, day?.let { "Day $it" } ?: "Cycle")
                setTextViewText(R.id.w_sub, sub)
                setOnClickPendingIntent(R.id.w_root, open)
            }
        }

        fun refresh(c: Context) {
            val m = AppWidgetManager.getInstance(c)
            m.getAppWidgetIds(ComponentName(c, CycleWidget::class.java)).forEach { m.updateAppWidget(it, views(c)) }
        }
    }
}
