package com.oman.prayertimes.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.AlarmClock
import android.text.SpannableString
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.widget.RemoteViews
import com.oman.prayertimes.MainActivity
import com.oman.prayertimes.R
import com.oman.prayertimes.data.hijri.HijriOccasionsRepository
import com.oman.prayertimes.data.local.PrayerStorage
import com.oman.prayertimes.data.model.DailyPrayerTimes
import com.oman.prayertimes.data.model.OmanWilayatsRepository
import com.oman.prayertimes.data.remote.MaraPrayerScraper
import com.oman.prayertimes.utils.TimeFormatHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class PrayerWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        schedulePeriodicWidgetRefresh(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        schedulePeriodicWidgetRefresh(context)
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val storage = PrayerStorage(context)
                val saved = storage.savedPrayerTimes.first()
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
        when (intent.action) {
            ACTION_MANUAL_REFRESH -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        refreshFromSourceAndUpdate(context)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
                ACTION_AUTO_TICK -> {
                    schedulePeriodicWidgetRefresh(context)
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val storage = PrayerStorage(context)
                            val saved = storage.savedPrayerTimes.first()
                            pushViewsToAllWidgets(context, saved)
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            ACTION_OPEN_CLOCK -> {
                openDeviceClockApp(context)
            }
        }
    }

    companion object {
        const val ACTION_MANUAL_REFRESH = "com.oman.prayertimes.widget.ACTION_MANUAL_REFRESH"
        const val ACTION_AUTO_TICK = "com.oman.prayertimes.widget.ACTION_AUTO_TICK"
        const val ACTION_OPEN_CLOCK = "com.oman.prayertimes.widget.ACTION_OPEN_CLOCK"
        private const val AUTO_TICK_REQ_CODE = 7777
        private const val INTERVAL_MILLIS = 60L * 1000L

        fun schedulePeriodicWidgetRefresh(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, PrayerWidgetProvider::class.java).apply {
                action = ACTION_AUTO_TICK
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val pending = PendingIntent.getBroadcast(context, AUTO_TICK_REQ_CODE, intent, flags)
            val now = System.currentTimeMillis()
            val nextMinute = ((now / INTERVAL_MILLIS) + 1) * INTERVAL_MILLIS + 500L
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (alarmManager.canScheduleExactAlarms()) {
                        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMinute, pending)
                    } else {
                        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMinute, pending)
                    }
                } else {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMinute, pending)
                }
            } catch (_: SecurityException) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMinute, pending)
            }
        }

        suspend fun refreshFromSourceAndUpdate(context: Context) {
            HijriOccasionsRepository.init(context)
            val storage = PrayerStorage(context)
            val saved = storage.savedPrayerTimes.first()
            val wilayat = OmanWilayatsRepository.wilayats
                .find { it.id == saved?.wilayatId }
                ?: OmanWilayatsRepository.wilayats.first()
            val result = MaraPrayerScraper().fetchPrayerTimes(wilayat)
            val updated = result.getOrNull()?.copy(wilayatId = wilayat.id) ?: saved
            if (result.isSuccess && updated != null) {
                storage.savePrayerTimes(updated)
            }
            pushViewsToAllWidgets(context, updated)
        }

        fun updateAllWidgets(context: Context, latestTimes: DailyPrayerTimes? = null) {
            schedulePeriodicWidgetRefresh(context)
            CoroutineScope(Dispatchers.IO).launch {
                val times = latestTimes ?: PrayerStorage(context).savedPrayerTimes.first()
                pushViewsToAllWidgets(context, times)
            }
        }

        private fun pushViewsToAllWidgets(context: Context, times: DailyPrayerTimes?) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, PrayerWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            for (id in ids) {
                manager.updateAppWidget(id, buildWidgetViews(context, times, id))
            }
        }

        private fun formatCurrentDigitalClock12h(): String {
            val now = Date()
            val hm = SimpleDateFormat("hh:mm", Locale.US).format(now)
            val cal = Calendar.getInstance().apply { time = now }
            val period = if (cal.get(Calendar.AM_PM) == Calendar.AM) "صباحاً" else "مساءً"
            return "$hm $period"
        }

        private fun openDeviceClockApp(context: Context) {
            val intents = listOf(
                Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
                Intent().apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    component = ComponentName("com.sec.android.app.clockpackage", "com.sec.android.app.clockpackage.ClockPackage")
                },
                Intent().apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    component = ComponentName("com.google.android.deskclock", "com.android.deskclock.DeskClock")
                },
                Intent().apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    component = ComponentName("com.android.deskclock", "com.android.deskclock.DeskClock")
                }
            )

            for (target in intents) {
                val resolved = target.resolveActivity(context.packageManager)
                if (resolved != null) {
                    runCatching {
                        context.startActivity(target)
                        return
                    }
                }
            }

            runCatching {
                val fallback = Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                context.startActivity(fallback)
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
            views.setTextViewText(R.id.widget_digital_clock, formatCurrentDigitalClock12h())

            if (saved != null) {
                val hijriText = saved.dateHijri.ifBlank { "-- هـ" }
                val gregText = saved.dateGregorian.ifBlank { "-- م" }
                views.setTextViewText(R.id.widget_dates, "$hijriText  |  $gregText")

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
                bindPrayerTiles(views, saved, nextName)
            } else {
                views.setTextViewText(R.id.widget_dates, "بانتظار التحديث...")
                views.setTextViewText(R.id.widget_next_prayer, "القادمة: --")
                bindPrayerTiles(views, null, "")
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

            val clockIntent = Intent(context, PrayerWidgetProvider::class.java).apply {
                action = ACTION_OPEN_CLOCK
            }
            val clockPending = PendingIntent.getBroadcast(
                context,
                widgetId + 9000,
                clockIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_digital_clock, clockPending)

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

        private fun timeSpan(raw: String?, kind: Int): CharSequence {
            val p = raw?.split(":")
            val h0 = p?.getOrNull(0)?.trim()?.toIntOrNull()
            val m = p?.getOrNull(1)?.trim()?.toIntOrNull()
            if (h0 == null || m == null) return "--:--"
            var h = h0
            if (kind == 0 && h == 12) h = 0
            if (kind == 1 && h in 1..10) h += 12
            if (kind >= 2 && h in 1..11) h += 12
            val h12 = if (h % 12 == 0) 12 else h % 12
            val t = String.format(Locale.US, "%d:%02d", h12, m)
            val period = if (h < 12) "ص" else "م"
            return SpannableString("$t $period").apply {
                setSpan(RelativeSizeSpan(0.62f), t.length + 1, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }

        private fun bindPrayerTiles(views: RemoteViews, saved: DailyPrayerTimes?, nextName: String) {
            val items = listOf(
                Triple("الفجر", saved?.fajr, 0),
                Triple("الظهر", saved?.dhuhr, 1),
                Triple("العصر", saved?.asr, 2),
                Triple("المغرب", saved?.maghrib, 3),
                Triple("العشاء", saved?.isha, 4)
            )
            val boxes = intArrayOf(R.id.p1_box, R.id.p2_box, R.id.p3_box, R.id.p4_box, R.id.p5_box)
            val names = intArrayOf(R.id.p1_name, R.id.p2_name, R.id.p3_name, R.id.p4_name, R.id.p5_name)
            val times = intArrayOf(R.id.p1_time, R.id.p2_time, R.id.p3_time, R.id.p4_time, R.id.p5_time)
            items.forEachIndexed { i, (name, raw, kind) ->
                val isNext = saved != null && name == nextName
                views.setTextViewText(names[i], name)
                views.setTextViewText(times[i], timeSpan(raw, kind))
                views.setInt(
                    boxes[i], "setBackgroundResource",
                    if (isNext) R.drawable.widget_tile_next else R.drawable.widget_tile
                )
                views.setTextColor(names[i], if (isNext) 0xFF073D35.toInt() else 0xFFD9EFEA.toInt())
                views.setTextColor(times[i], if (isNext) 0xFF073D35.toInt() else 0xFFFFFFFF.toInt())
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
                        set(Calendar.MILLISECOND, 0)
                    }
                    if (target.after(now)) return name
                }
            }
            return "الفجر"
        }
    }
}
