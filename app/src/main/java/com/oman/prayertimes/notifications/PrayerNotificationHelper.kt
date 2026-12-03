package com.oman.prayertimes.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.oman.prayertimes.MainActivity
import com.oman.prayertimes.data.local.PrayerStorage
import com.oman.prayertimes.data.model.DailyPrayerTimes
import com.oman.prayertimes.data.model.OmanWilayatsRepository
import com.oman.prayertimes.utils.TimeFormatHelper
import kotlinx.coroutines.flow.first
import java.util.Calendar

object PrayerNotificationHelper {

    private const val CHANNEL_DEFAULT = "adhan_channel_default"
    private const val CHANNEL_ALARM = "adhan_channel_alarm"
    private const val CHANNEL_SILENT = "adhan_channel_silent"

    private fun customChannelId(uriString: String): String {
        val hash = kotlin.math.abs(uriString.hashCode())
        return "adhan_channel_custom_$hash"
    }

    fun ensureChannels(context: Context, customSoundUri: Uri? = null) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val defaultAttr = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val chDefault = NotificationChannel(
                CHANNEL_DEFAULT,
                "تنبيهات الأذان (صوت الإشعارات)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                setSound(defaultUri, defaultAttr)
                enableVibration(true)
            }

            val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val alarmAttr = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val chAlarm = NotificationChannel(
                CHANNEL_ALARM,
                "تنبيهات الأذان (نغمة تنبيه عالية)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                setSound(alarmUri, alarmAttr)
                enableVibration(true)
            }

            val chSilent = NotificationChannel(
                CHANNEL_SILENT,
                "تنبيهات الأذان (صامت)",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                setSound(null, null)
                enableVibration(false)
            }

            nm.createNotificationChannels(listOf(chDefault, chAlarm, chSilent))

            if (customSoundUri != null) {
                val chCustom = NotificationChannel(
                    customChannelId(customSoundUri.toString()),
                    "تنبيهات الأذان (ملف صوتي مخصص)",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    setSound(customSoundUri, alarmAttr)
                    enableVibration(true)
                }
                nm.createNotificationChannel(chCustom)
            }
        }
    }

    suspend fun scheduleAllPrayers(context: Context, times: DailyPrayerTimes) {
        val storage = PrayerStorage(context)
        val customUriStr = storage.customSoundUri.first()
        val parsedCustomUri = customUriStr?.let { runCatching { Uri.parse(it) }.getOrNull() }
        ensureChannels(context, parsedCustomUri)

        val enabled = storage.notifEnabled.first()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val wilayatName = OmanWilayatsRepository.wilayats
            .find { it.id == times.wilayatId }?.nameAr ?: "مسقط"

        val prayerItems = listOf(
            Triple(101, "الفجر" to times.fajr, storage.notifFajr.first()),
            Triple(102, "الظهر" to times.dhuhr, storage.notifDhuhr.first()),
            Triple(103, "العصر" to times.asr, storage.notifAsr.first()),
            Triple(104, "المغرب" to times.maghrib, storage.notifMaghrib.first()),
            Triple(105, "العشاء" to times.isha, storage.notifIsha.first())
        )

        val now = Calendar.getInstance()

        for ((reqCode, prayerPair, isPrayerEnabled) in prayerItems) {
            val (prayerName, rawTime) = prayerPair
            val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
                putExtra("prayer_name", prayerName)
                putExtra("prayer_time", TimeFormatHelper.to12HourArabic(rawTime))
                putExtra("wilayat_name", wilayatName)
                putExtra("notif_id", reqCode)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            alarmManager.cancel(pendingIntent)

            if (!enabled || !isPrayerEnabled) continue

            val parts = rawTime.split(":")
            if (parts.size != 2) continue
            val h = parts[0].toIntOrNull() ?: continue
            val m = parts[1].toIntOrNull() ?: continue

            val target = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, h)
                set(Calendar.MINUTE, m)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (!after(now)) {
                    add(Calendar.DAY_OF_MONTH, 1)
                }
            }

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.timeInMillis, pendingIntent)
                } else {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.timeInMillis, pendingIntent)
                }
            } catch (_: SecurityException) {
                alarmManager.set(AlarmManager.RTC_WAKEUP, target.timeInMillis, pendingIntent)
            }
        }
    }

    suspend fun showAdhanNotification(
        context: Context,
        prayerName: String,
        prayerTimeFormatted: String,
        wilayatName: String,
        notifId: Int = 999
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val storage = PrayerStorage(context)
        val soundType = storage.notifSoundType.first()
        val customUriStr = storage.customSoundUri.first()
        val customUri = customUriStr?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val durationMin = storage.notifDurationMin.first()

        ensureChannels(context, if (soundType == "CUSTOM") customUri else null)

        val channelId = when {
            soundType == "CUSTOM" && customUri != null -> customChannelId(customUri.toString())
            soundType == "ALARM" -> CHANNEL_ALARM
            soundType == "SILENT" -> CHANNEL_SILENT
            else -> CHANNEL_DEFAULT
        }

        val openIntent = Intent(context, MainActivity::class.java)
        val contentPending = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("حان الآن موعد أذان $prayerName")
            .setContentText("ولاية $wilayatName • الوقت: $prayerTimeFormatted")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(contentPending)
            .setAutoCancel(true)

        if (soundType == "CUSTOM" && customUri != null) {
            builder.setSound(customUri)
        }

        if (durationMin > 0) {
            builder.setTimeoutAfter(durationMin * 60 * 1000L)
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(notifId, builder.build())
    }
}
