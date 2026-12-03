package com.oman.prayertimes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import com.oman.prayertimes.ui.screens.PrayerAppScreen
import com.oman.prayertimes.worker.DailyPrayerSyncWorker

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DailyPrayerSyncWorker.scheduleDailySync(this)
        setContent {
            MaterialTheme {
                PrayerAppScreen()
            }
        }
    }
}
