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
        for (appWidgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, PrayerWidgetProvider::class.java)
            )
            for (id in ids) {
                updateSingleWidget(context, manager, id)
            }
        }

        private fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            CoroutineScope(Dispatchers.Main).launch {
                val storage = PrayerStorage(context)
                val saved = storage.savedPrayerTimes.first()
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
                }

                val openAppIntent = Intent(context, MainActivity::class.java)
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    0,
                    openAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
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
