package com.oman.prayertimes.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oman.prayertimes.data.model.OmanWilayat
import kotlin.math.*

private const val KAABA_LAT = 21.422487
private const val KAABA_LON = 39.826206

fun calculateQiblaBearing(lat: Double, lon: Double): Float {
    val lat1 = Math.toRadians(lat)
    val lon1 = Math.toRadians(lon)
    val lat2 = Math.toRadians(KAABA_LAT)
    val lon2 = Math.toRadians(KAABA_LON)

    val dLon = lon2 - lon1
    val y = sin(dLon) * cos(lat2)
    val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
    val bearing = Math.toDegrees(atan2(y, x))
    return ((bearing % 360.0 + 360.0) % 360.0).toFloat()
}

@Composable
fun QiblaCompassTab(wilayat: OmanWilayat) {
    val context = LocalContext.current
    val qiblaBearing = remember(wilayat.id, wilayat.lat, wilayat.lon) {
        calculateQiblaBearing(wilayat.lat, wilayat.lon)
    }

    var rawAzimuth by remember { mutableFloatStateOf(0f) }
    var hasSensor by remember { mutableStateOf(true) }

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magnetSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        val rotationMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        var hasGravity = false
        var hasMagnet = false
        var smoothedAzimuth: Float? = null

        fun updateAzimuth(newDeg: Float) {
            val normalized = ((newDeg % 360f) + 360f) % 360f
            val prev = smoothedAzimuth
            if (prev == null) {
                smoothedAzimuth = normalized
            } else {
                var diff = normalized - prev
                if (diff > 180f) diff -= 360f
                if (diff < -180f) diff += 360f
                smoothedAzimuth = ((prev + 0.18f * diff) % 360f + 360f) % 360f
            }
            rawAzimuth = smoothedAzimuth ?: normalized
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        SensorManager.getOrientation(rotationMatrix, orientation)
                        val deg = Math.toDegrees(orientation[0].toDouble()).toFloat()
                        updateAzimuth(deg)
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, gravity, 0, 3)
                        hasGravity = true
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                        hasMagnet = true
                    }
                }
                if (event.sensor.type != Sensor.TYPE_ROTATION_VECTOR && hasGravity && hasMagnet) {
                    val ok = SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)
                    if (ok) {
                        SensorManager.getOrientation(rotationMatrix, orientation)
                        val deg = Math.toDegrees(orientation[0].toDouble()).toFloat()
                        updateAzimuth(deg)
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        when {
            rotationSensor != null -> {
                hasSensor = true
                sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
            }
            accelSensor != null && magnetSensor != null -> {
                hasSensor = true
                sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
                sensorManager.registerListener(listener, magnetSensor, SensorManager.SENSOR_DELAY_UI)
            }
            else -> {
                hasSensor = false
            }
        }

        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    val targetNeedleAngle = ((qiblaBearing - rawAzimuth) % 360f + 360f) % 360f
    val animatedAngle by animateFloatAsState(
        targetValue = targetNeedleAngle,
        animationSpec = tween(durationMillis = 120),
        label = "qibla_needle"
    )

    val tealPrimary = Color(0xFF0B5D51)
    val goldAccent = Color(0xFFC59B27)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .background(Brush.verticalGradient(listOf(tealPrimary, Color(0xFF073D35))))
                    .padding(18.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Explore, contentDescription = null, tint = goldAccent)
                        Text(
                            text = "اتجاه القبلة — ولاية ${wilayat.nameAr}",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "زاوية القبلة من الشمال: ${qiblaBearing.roundToInt()}°",
                        color = goldAccent,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (hasSensor) {
                            "اتجاه الهاتف الحالي: ${rawAzimuth.roundToInt()}°"
                        } else {
                            "حساس البوصلة غير متوفر؛ اعتمد على الزاوية الموضحة"
                        },
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 13.sp
                    )
                }
            }
        }

        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(260.dp)) {
                    val radius = size.minDimension / 2f - 12.dp.toPx()
                    val center = Offset(size.width / 2f, size.height / 2f)

                    drawCircle(
                        color = Color(0xFFE6EFEA),
                        radius = radius,
                        center = center
                    )
                    drawCircle(
                        color = tealPrimary,
                        radius = radius,
                        center = center,
                        style = Stroke(width = 4.dp.toPx())
                    )

                    for (deg in 0 until 360 step 30) {
                        val rad = Math.toRadians(deg.toDouble() - 90.0)
                        val innerR = if (deg % 90 == 0) radius - 18.dp.toPx() else radius - 10.dp.toPx()
                        val start = Offset(
                            center.x + (innerR * cos(rad)).toFloat(),
                            center.y + (innerR * sin(rad)).toFloat()
                        )
                        val end = Offset(
                            center.x + (radius * cos(rad)).toFloat(),
                            center.y + (radius * sin(rad)).toFloat()
                        )
                        drawLine(
                            color = if (deg % 90 == 0) tealPrimary else Color(0xFF9FB3AC),
                            start = start,
                            end = end,
                            strokeWidth = if (deg % 90 == 0) 3.dp.toPx() else 1.5.dp.toPx()
                        )
                    }

                    rotate(degrees = animatedAngle, pivot = center) {
                        val pointerLength = radius - 28.dp.toPx()
                        val arrowPath = Path().apply {
                            moveTo(center.x, center.y - pointerLength)
                            lineTo(center.x - 16.dp.toPx(), center.y + 18.dp.toPx())
                            lineTo(center.x, center.y + 6.dp.toPx())
                            lineTo(center.x + 16.dp.toPx(), center.y + 18.dp.toPx())
                            close()
                        }
                        drawPath(path = arrowPath, color = goldAccent)
                    }

                    drawCircle(
                        color = tealPrimary,
                        radius = 10.dp.toPx(),
                        center = center
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = Color(0xFFF4F7F6),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.Navigation,
                            contentDescription = null,
                            tint = goldAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "وجّه رأس السهم الذهبي نحو القبلة",
                            fontSize = 12.sp,
                            color = Color(0xFF2C3E38)
                        )
                    }
                }
            }
        }
    }
}
