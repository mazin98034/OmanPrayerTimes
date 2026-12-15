package com.oman.prayertimes.notifications

import android.content.Context
import android.net.Uri

data class AdhanSound(val key: String, val label: String, val rawName: String)

object AdhanSounds {
    val all = listOf(
        AdhanSound("ADHAN_1", "أذان 1", "adhan_1"),
        AdhanSound("ADHAN_2", "أذان 2", "adhan_2"),
        AdhanSound("ADHAN_3", "أذان 3", "adhan_3"),
        AdhanSound("ADHAN_4", "أذان 4", "adhan_4"),
        AdhanSound("ADHAN_5", "أذان 5", "adhan_5")
    )

    fun find(key: String): AdhanSound? = all.find { it.key == key }

    fun uri(context: Context, sound: AdhanSound): Uri =
        Uri.parse("android.resource://${context.packageName}/raw/${sound.rawName}")
}
