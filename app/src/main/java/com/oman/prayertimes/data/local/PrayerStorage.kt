package com.oman.prayertimes.data.local

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.oman.prayertimes.data.model.DailyPrayerTimes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "oman_prayer_prefs")

class PrayerStorage(private val context: Context) {
    companion object {
        val KEY_WILAYAT_ID = stringPreferencesKey("wilayat_id")
        val KEY_GREGORIAN = stringPreferencesKey("date_gregorian")
        val KEY_HIJRI = stringPreferencesKey("date_hijri")
        val KEY_FAJR = stringPreferencesKey("fajr")
        val KEY_SUNRISE = stringPreferencesKey("sunrise")
        val KEY_DHUHR = stringPreferencesKey("dhuhr")
        val KEY_ASR = stringPreferencesKey("asr")
        val KEY_MAGHRIB = stringPreferencesKey("maghrib")
        val KEY_ISHA = stringPreferencesKey("isha")
        val KEY_LAST_UPDATED = longPreferencesKey("last_updated")
        val KEY_AUTO_SYNC = booleanPreferencesKey("auto_sync")
        val KEY_SOURCE_STATUS = stringPreferencesKey("source_status")
    }

    suspend fun savePrayerTimes(times: DailyPrayerTimes) {
        context.dataStore.edit { prefs ->
            prefs[KEY_WILAYAT_ID] = times.wilayatId
            prefs[KEY_GREGORIAN] = times.dateGregorian
            prefs[KEY_HIJRI] = times.dateHijri
            prefs[KEY_FAJR] = times.fajr
            prefs[KEY_SUNRISE] = times.sunrise
            prefs[KEY_DHUHR] = times.dhuhr
            prefs[KEY_ASR] = times.asr
            prefs[KEY_MAGHRIB] = times.maghrib
            prefs[KEY_ISHA] = times.isha
            prefs[KEY_LAST_UPDATED] = times.lastUpdated
            prefs[KEY_SOURCE_STATUS] = times.sourceStatus
        }
    }

    val savedPrayerTimes: Flow<DailyPrayerTimes?> = context.dataStore.data.map { prefs ->
        val fajr = prefs[KEY_FAJR] ?: return@map null
        DailyPrayerTimes(
            wilayatId = prefs[KEY_WILAYAT_ID] ?: "muscat",
            dateGregorian = prefs[KEY_GREGORIAN] ?: "",
            dateHijri = prefs[KEY_HIJRI] ?: "",
            fajr = fajr,
            sunrise = prefs[KEY_SUNRISE] ?: "06:34",
            dhuhr = prefs[KEY_DHUHR] ?: "12:02",
            asr = prefs[KEY_ASR] ?: "15:01",
            maghrib = prefs[KEY_MAGHRIB] ?: "17:21",
            isha = prefs[KEY_ISHA] ?: "18:38",
            lastUpdated = prefs[KEY_LAST_UPDATED] ?: 0L,
            sourceStatus = prefs[KEY_SOURCE_STATUS] ?: "غير معروف"
        )
    }

    suspend fun setAutoSync(enabled: Boolean) {
        context.dataStore.edit { it[KEY_AUTO_SYNC] = enabled }
    }

    val autoSyncEnabled: Flow<Boolean> = context.dataStore.data.map { it[KEY_AUTO_SYNC] ?: true }
}
