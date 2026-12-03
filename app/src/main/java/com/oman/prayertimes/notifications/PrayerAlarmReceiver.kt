package com.oman.prayertimes.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.oman.prayertimes.data.local.PrayerStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PrayerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
                    val saved = PrayerStorage(context).savedPrayerTimes.first()
                    if (saved != null) {
                        PrayerNotificationHelper.scheduleAllPrayers(context, saved)
                    }
                } else {
                    val prayerName = intent.getStringExtra("prayer_name") ?: "الصلاة"
                    val prayerTime = intent.getStringExtra("prayer_time") ?: ""
                    val wilayatName = intent.getStringExtra("wilayat_name") ?: "مسقط"
                    val notifId = intent.getIntExtra("notif_id", 101)

                    PrayerNotificationHelper.showAdhanNotification(
                        context = context,
                        prayerName = prayerName,
                        prayerTimeFormatted = prayerTime,
                        wilayatName = wilayatName,
                        notifId = notifId
                    )

                    val saved = PrayerStorage(context).savedPrayerTimes.first()
                    if (saved != null) {
                        PrayerNotificationHelper.scheduleAllPrayers(context, saved)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
