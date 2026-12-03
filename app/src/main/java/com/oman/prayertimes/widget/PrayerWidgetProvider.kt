package com.oman.prayertimes.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.oman.prayertimes.MainActivity
import com.oman.prayertimes.R
import com.oman.prayertimes.data.local.PrayerStorage
import com.oman.prayertimes.data.model.DailyPrayerTimes
import com.oman.prayertimes.data.model.OmanWilayatsRepository
import com.oman.prayertimes.utils.TimeFormatHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

class PrayerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val saved = PrayerStorage(context).savedPrayerTimes.first()
                for (id in appWidgetIds) {
                    appWidgetManager.updateAppWidget(id, buildWidgetViews(context, saved, id))
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_MANUAL_REFRESH) {
            updateAllWidgets(context)
        }
    }

    companion object {
        const val ACTION_MANUAL_REFRESH = "com.oman.prayertimes.widget.ACTION_MANUAL_REFRESH"

        fun updateAllWidgets(context: Context, latestTimes: DailyPrayerTimes? = null) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, PrayerWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return

            CoroutineScope(Dispatchers.IO).launch {
                val times = latestTimes ?: PrayerStorage(context).savedPrayerTimes.first()
                for (id in ids) {
                    manager.updateAppWidget(id, buildWidgetViews(context, times, id))
                }
            }
        }

        private fun buildWidgetViews(
            context: Context,
            saved: DailyPrayerTimes?,
            widgetId: Int
        ): RemoteViews {
            val wilayatName = OmanWilayatsRepository.wilayats
                .find { it.id == saved?.wilayatId }?.nameAr ?: "مسقط"

            val views = RemoteViews(context.packageName, R.layout.prayer_widget_layout)
            views.setTextViewText(R.id.widget_wilayat, "مواقيت $wilayatName")

            if (saved != null) {
                val (nextName, remaining) = findNextPrayerWithCountdown(
                    listOf(
                        "الفجر" to saved.fajr,
                        "الظهر" to saved.dhuhr,
                        "العصر" to saved.asr,
                        "المغرب" to saved.maghrib,
                        "العشاء" to saved.isha
                    )
                )
                views.setTextViewText(R.id.widget_next_prayer, "القادمة: $nextName ($remaining)")
                views.setTextViewText(
                    R.id.widget_times_row1,
                    "الفجر: ${TimeFormatHelper.to12HourArabic(saved.fajr)}  |  الظهر: ${TimeFormatHelper.to12HourArabic(saved.dhuhr)}"
                )
                views.setTextViewText(
                    R.id.widget_times_row2,
                    "العصر: ${TimeFormatHelper.to12HourArabic(saved.asr)}  |  المغرب: ${TimeFormatHelper.to12HourArabic(saved.maghrib)}  |  العشاء: ${TimeFormatHelper.to12HourArabic(saved.isha)}"
                )
            } else {
                views.setTextViewText(R.id.widget_next_prayer, "افتح التطبيق")
            }

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                widgetId,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPending)

            val refreshIntent = Intent(context, PrayerWidgetProvider::class.java).apply {
                action = ACTION_MANUAL_REFRESH
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                widgetId + 5000,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_refresh_btn, refreshPending)

            return views
        }

        private fun findNextPrayerWithCountdown(prayers: List<Pair<String, String>>): Pair<String, String> {
            val now = Calendar.getInstance()
            for ((name, raw) in prayers) {
                val parts = raw.split(":")
                if (parts.size == 2) {
                    val h = parts[0].toIntOrNull() ?: continue
                    val m = parts[1].toIntOrNull() ?: continue
                    val target = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, h)
                        set(Calendar.MINUTE, m)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    if (target.after(now)) {
                        val diffMillis = target.timeInMillis - now.timeInMillis
                        val hours = diffMillis / (1000 * 60 * 60)
                        val minutes = (diffMillis / (1000 * 60)) % 60
                        return name to String.format(Locale.US, "%02d:%02d", hours, minutes)
                    }
                }
            }
            return "الفجر" to "غداً"
        }
    }
}
