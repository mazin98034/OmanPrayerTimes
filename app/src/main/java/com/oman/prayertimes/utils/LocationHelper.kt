package com.oman.prayertimes.utils

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import com.google.android.gms.location.LocationServices
import com.oman.prayertimes.data.model.OmanWilayat
import com.oman.prayertimes.data.model.OmanWilayatsRepository
import kotlin.math.*

object LocationHelper {
    @SuppressLint("MissingPermission")
    fun detectNearestWilayat(
        context: Context,
        onResult: (OmanWilayat?) -> Unit
    ) {
        val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
        fusedLocationClient.lastLocation
            .addOnSuccessListener { location: Location? ->
                if (location != null) {
                    val nearest = findClosestWilayat(location.latitude, location.longitude)
                    onResult(nearest)
                } else {
                    onResult(null)
                }
            }
            .addOnFailureListener {
                onResult(null)
            }
    }

    private fun findClosestWilayat(userLat: Double, userLon: Double): OmanWilayat {
        return OmanWilayatsRepository.wilayats.minByOrNull { wilayat ->
            haversineDistance(userLat, userLon, wilayat.lat, wilayat.lon)
        } ?: OmanWilayatsRepository.wilayats.first()
    }

    private fun haversineDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }
}
