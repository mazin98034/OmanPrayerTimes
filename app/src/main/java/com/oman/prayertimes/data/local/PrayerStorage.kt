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
        val KEY_DATE_GREG = stringPreferencesKey("date_greg")
        val KEY_DATE_HIJRI = stringPreferencesKey("date_hijri")
        val KEY_FAJR = stringPreferencesKey("fajr")
        val KEY_SUNRISE = stringPreferencesKey("sunrise")
        val KEY_DHUHR = stringPreferencesKey("dhuhr")
        val KEY_ASR = stringPreferencesKey("asr")
        val KEY_MAGHRIB = stringPreferencesKey("maghrib")
        val KEY_ISHA = stringPreferencesKey("isha")
        val KEY_LAST_UPDATED = longPreferencesKey("last_updated")
        val KEY_AUTO_SYNC = booleanPreferencesKey("auto_sync")
        val KEY_SOURCE_STATUS = stringPreferencesKey("source_status")

        // إعدادات تنبيهات الأذان
        val KEY_NOTIF_ENABLED = booleanPreferencesKey("notif_enabled")
        val KEY_NOTIF_SOUND_TYPE = stringPreferencesKey("notif_sound_type") // DEFAULT, ALARM, CUSTOM, SILENT
        val KEY_CUSTOM_SOUND_URI = stringPreferencesKey("custom_sound_uri")
        val KEY_CUSTOM_SOUND_NAME = stringPreferencesKey("custom_sound_name")
        val KEY_NOTIF_DURATION_MIN = intPreferencesKey("notif_duration_min") // 0 = يدوي، 1، 5، 15، 30
        val KEY_NOTIF_FAJR = booleanPreferencesKey("notif_fajr")
        val KEY_NOTIF_DHUHR = booleanPreferencesKey("notif_dhuhr")
        val KEY_NOTIF_ASR = booleanPreferencesKey("notif_asr")
        val KEY_NOTIF_MAGHRIB = booleanPreferencesKey("notif_maghrib")
        val KEY_NOTIF_ISHA = booleanPreferencesKey("notif_isha")
    }

    val savedPrayerTimes: Flow<DailyPrayerTimes?> = context.dataStore.data.map { prefs ->
        val fajr = prefs[KEY_FAJR] ?: return@map null
        DailyPrayerTimes(
            wilayatId = prefs[KEY_WILAYAT_ID] ?: "muscat",
            dateGregorian = prefs[KEY_DATE_GREG] ?: "",
            dateHijri = prefs[KEY_DATE_HIJRI] ?: "",
            fajr = fajr,
            sunrise = prefs[KEY_SUNRISE] ?: "",
            dhuhr = prefs[KEY_DHUHR] ?: "",
            asr = prefs[KEY_ASR] ?: "",
            maghrib = prefs[KEY_MAGHRIB] ?: "",
            isha = prefs[KEY_ISHA] ?: "",
            lastUpdated = prefs[KEY_LAST_UPDATED] ?: 0L,
            sourceStatus = prefs[KEY_SOURCE_STATUS] ?: "غير معروف"
        )
    }

    val autoSyncEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_AUTO_SYNC] ?: true
    }

    val notifEnabled: Flow<Boolean> = context.dataStore.data.map { it[KEY_NOTIF_ENABLED] ?: true }
    val notifSoundType: Flow<String> = context.dataStore.data.map { it[KEY_NOTIF_SOUND_TYPE] ?: "DEFAULT" }
    val customSoundUri: Flow<String?> = context.dataStore.data.map { it[KEY_CUSTOM_SOUND_URI] }
    val customSoundName: Flow<String?> = context.dataStore.data.map { it[KEY_CUSTOM_SOUND_NAME] }
    val notifDurationMin: Flow<Int> = context.dataStore.data.map { it[KEY_NOTIF_DURATION_MIN] ?: 5 }
    val notifFajr: Flow<Boolean> = context.dataStore.data.map { it[KEY_NOTIF_FAJR] ?: true }
    val notifDhuhr: Flow<Boolean> = context.dataStore.data.map { it[KEY_NOTIF_DHUHR] ?: true }
    val notifAsr: Flow<Boolean> = context.dataStore.data.map { it[KEY_NOTIF_ASR] ?: true }
    val notifMaghrib: Flow<Boolean> = context.dataStore.data.map { it[KEY_NOTIF_MAGHRIB] ?: true }
    val notifIsha: Flow<Boolean> = context.dataStore.data.map { it[KEY_NOTIF_ISHA] ?: true }

    suspend fun savePrayerTimes(times: DailyPrayerTimes) {
        context.dataStore.edit { prefs ->
            prefs[KEY_WILAYAT_ID] = times.wilayatId
            prefs[KEY_DATE_GREG] = times.dateGregorian
            prefs[KEY_DATE_HIJRI] = times.dateHijri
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

    suspend fun setAutoSync(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_AUTO_SYNC] = enabled }
    }

    suspend fun setNotifEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_NOTIF_ENABLED] = enabled }
    }

    suspend fun setNotifSoundType(type: String) {
        context.dataStore.edit { it[KEY_NOTIF_SOUND_TYPE] = type }
    }

    suspend fun setCustomSound(uriString: String?, displayName: String?) {
        context.dataStore.edit { prefs ->
            if (uriString != null) {
                prefs[KEY_CUSTOM_SOUND_URI] = uriString
                prefs[KEY_CUSTOM_SOUND_NAME] = displayName ?: "ملف صوتي مخصص"
                prefs[KEY_NOTIF_SOUND_TYPE] = "CUSTOM"
            } else {
                prefs.remove(KEY_CUSTOM_SOUND_URI)
                prefs.remove(KEY_CUSTOM_SOUND_NAME)
            }
        }
    }

    suspend fun setNotifDurationMin(minutes: Int) {
        context.dataStore.edit { it[KEY_NOTIF_DURATION_MIN] = minutes }
    }

    suspend fun setPrayerNotifToggle(prayerKey: String, enabled: Boolean) {
        context.dataStore.edit { prefs ->
            when (prayerKey) {
                "fajr" -> prefs[KEY_NOTIF_FAJR] = enabled
                "dhuhr" -> prefs[KEY_NOTIF_DHUHR] = enabled
                "asr" -> prefs[KEY_NOTIF_ASR] = enabled
                "maghrib" -> prefs[KEY_NOTIF_MAGHRIB] = enabled
                "isha" -> prefs[KEY_NOTIF_ISHA] = enabled
            }
        }
    }
}
