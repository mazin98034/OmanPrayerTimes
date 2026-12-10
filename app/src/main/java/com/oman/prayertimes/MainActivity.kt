package com.oman.prayertimes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.oman.prayertimes.data.hijri.HijriOccasionsRepository
import com.oman.prayertimes.ui.screens.PrayerAppScreen
import com.oman.prayertimes.widget.PrayerWidgetProvider
import com.oman.prayertimes.worker.DailyPrayerSyncWorker

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        HijriOccasionsRepository.init(this)
        DailyPrayerSyncWorker.scheduleDailySync(this)
        setContent {
            PrayerAppScreen()
        }
    }

    override fun onResume() {
        super.onResume()
        PrayerWidgetProvider.updateAllWidgets(this)
    }
}
