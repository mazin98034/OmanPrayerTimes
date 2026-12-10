package com.oman.prayertimes.worker

import android.content.Context
import androidx.work.*
import com.oman.prayertimes.data.hijri.HijriOccasionsRepository
import com.oman.prayertimes.data.local.PrayerStorage
import com.oman.prayertimes.data.model.OmanWilayatsRepository
import com.oman.prayertimes.data.remote.MaraPrayerScraper
import com.oman.prayertimes.notifications.PrayerNotificationHelper
import com.oman.prayertimes.widget.PrayerWidgetProvider
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class DailyPrayerSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        HijriOccasionsRepository.init(applicationContext)
        val storage = PrayerStorage(applicationContext)
        val scraper = MaraPrayerScraper()

        val currentSaved = storage.savedPrayerTimes.first()
        val wilayatId = currentSaved?.wilayatId ?: "muscat"
        val wilayat = OmanWilayatsRepository.wilayats.find { it.id == wilayatId }
            ?: OmanWilayatsRepository.wilayats.first()

        val result = scraper.fetchPrayerTimes(wilayat)
        return if (result.isSuccess) {
            result.getOrNull()?.let {
                val updated = it.copy(wilayatId = wilayat.id)
                storage.savePrayerTimes(updated)
                PrayerWidgetProvider.updateAllWidgets(applicationContext)
                PrayerNotificationHelper.scheduleAllPrayers(applicationContext, updated)
            }
            Result.success()
        } else {
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "OmanDailyPrayerSync"

        fun scheduleDailySync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val syncRequest = PeriodicWorkRequestBuilder<DailyPrayerSyncWorker>(
                24, TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                syncRequest
            )
        }
    }
}
