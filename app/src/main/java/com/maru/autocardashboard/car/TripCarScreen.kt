package com.maru.autocardashboard.car

import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.core.graphics.drawable.IconCompat
import com.maru.autocardashboard.R
import com.maru.autocardashboard.data.PreferencesStore
import com.maru.autocardashboard.data.TripTelemetryStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TripCarScreen(carContext: CarContext) : Screen(carContext) {

    private val prefs = PreferencesStore(carContext)
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    override fun onGetTemplate(): Template {
        val isMph = prefs.useMph
        val factor = if (isMph) 0.621371f else 1f
        val speedUnit = carContext.getString(if (isMph) R.string.unit_mph else R.string.unit_kmh)
        val distUnit = carContext.getString(if (isMph) R.string.unit_mi else R.string.unit_km)

        val currentSpeed = TripTelemetryStore.currentSpeedKmh * factor
        val maxSpeed = TripTelemetryStore.maxSpeedKmh * factor
        val avgSpeed = TripTelemetryStore.avgSpeedKmh * factor
        val distance = (TripTelemetryStore.totalDistanceMeters / 1000.0) * factor
        val gpsText = if (TripTelemetryStore.gpsReady) {
            carContext.getString(R.string.gps_ready)
        } else {
            carContext.getString(R.string.gps_waiting)
        }

        val speedIcon = CarIcon.Builder(
            IconCompat.createWithResource(carContext, R.drawable.ic_speed)
        ).build()

        val pane = Pane.Builder()
            .addRow(
                Row.Builder()
                    .setTitle(String.format(Locale.getDefault(), "ความเร็วปัจจุบัน: %.0f %s", currentSpeed, speedUnit))
                    .addText("เวลา ${timeFormat.format(Date())} • $gpsText")
                    .setImage(speedIcon, Row.IMAGE_TYPE_ICON)
                    .build()
            )
            .addRow(
                Row.Builder()
                    .setTitle(String.format(Locale.getDefault(), "สูงสุด: %.0f %s  |  เฉลี่ย: %.0f %s", maxSpeed, speedUnit, avgSpeed, speedUnit))
                    .addText(String.format(Locale.getDefault(), "ระยะทางทริป: %.2f %s", distance, distUnit))
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("อัปเดตข้อมูล")
                    .setOnClickListener { invalidate() }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle(carContext.getString(R.string.action_reset_trip))
                    .setOnClickListener {
                        TripTelemetryStore.reset()
                        CarToast.makeText(carContext, "รีเซ็ตข้อมูลทริปแล้ว", CarToast.LENGTH_SHORT).show()
                        invalidate()
                    }
                    .build()
            )
            .build()

        return PaneTemplate.Builder(pane)
            .setTitle(carContext.getString(R.string.car_title_trip))
            .setHeaderAction(Action.BACK)
            .build()
    }
}
