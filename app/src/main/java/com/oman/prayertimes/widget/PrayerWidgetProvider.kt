package com.oman.prayertimes.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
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
                android.content.ComponentName(context, PrayerWidgetProvider::class.java)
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
                    val nextName = findNextPrayerName(
                        listOf(
                            "الفجر" to saved.fajr,
                            "الظهر" to saved.dhuhr,
                            "العصر" to saved.asr,
                            "المغرب" to saved.maghrib,
                            "العشاء" to saved.isha
                        )
                    )
                    views.setTextViewText(R.id.widget_next_prayer, "القادمة: $nextName")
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

        private fun findNextPrayerName(prayers: List<Pair<String, String>>): String {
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
                    if (target.after(now)) return name
                }
            }
            return "الفجر"
        }
    }
}
