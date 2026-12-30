package com.maru.autocardashboard.car

import android.content.Intent
import android.net.Uri
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.HostException
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.CarIcon
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.ItemList
import androidx.car.app.model.Template
import androidx.core.graphics.drawable.IconCompat
import com.maru.autocardashboard.R
import com.maru.autocardashboard.data.PreferencesStore
import com.maru.autocardashboard.data.TripTelemetryStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DashboardCarScreen(carContext: CarContext) : Screen(carContext) {

    private val prefs = PreferencesStore(carContext)
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    override fun onGetTemplate(): Template {
        val nowTime = timeFormat.format(Date())
        val isMph = prefs.useMph
        val factor = if (isMph) 0.621371f else 1f
        val speedUnit = carContext.getString(if (isMph) R.string.unit_mph else R.string.unit_kmh)
        val currentSpeed = String.format(
            Locale.getDefault(),
            "%.0f %s",
            TripTelemetryStore.currentSpeedKmh * factor,
            speedUnit
        )

        val gridBuilder = ItemList.Builder()

        // 1. Speed & Trip details screen
        gridBuilder.addItem(
            GridItem.Builder()
                .setTitle(currentSpeed)
                .setText("ความเร็ว & ทริป")
                .setImage(carIcon(R.drawable.ic_speed), GridItem.IMAGE_TYPE_ICON)
                .setOnClickListener {
                    screenManager.push(TripCarScreen(carContext))
                }
                .build()
        )

        // 2. Favorite Places screen
        gridBuilder.addItem(
            GridItem.Builder()
                .setTitle("สถานที่ใช้บ่อย")
                .setText("${prefs.getFavoritePlaces().size} รายการ")
                .setImage(carIcon(R.drawable.ic_place), GridItem.IMAGE_TYPE_ICON)
                .setOnClickListener {
                    screenManager.push(PlacesCarScreen(carContext))
                }
                .build()
        )

        // 3. Quick Navigation (Maps)
        gridBuilder.addItem(
            GridItem.Builder()
                .setTitle("นำทาง")
                .setText("เปิด Google Maps")
                .setImage(carIcon(R.drawable.ic_navigation), GridItem.IMAGE_TYPE_ICON)
                .setOnClickListener {
                    launchCarIntent(
                        Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0")),
                        "ไม่พบแอปนำทางที่รองรับ"
                    )
                }
                .build()
        )

        // 4. Nearby Gas Stations
        gridBuilder.addItem(
            GridItem.Builder()
                .setTitle("ปั๊มน้ำมัน")
                .setText("ค้นหาใกล้ฉัน")
                .setImage(carIcon(R.drawable.ic_fuel), GridItem.IMAGE_TYPE_ICON)
                .setOnClickListener {
                    launchCarIntent(
                        Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=gas+station")),
                        "ไม่สามารถค้นหาปั๊มน้ำมันได้"
                    )
                }
                .build()
        )

        // 5. Nearby Food
        gridBuilder.addItem(
            GridItem.Builder()
                .setTitle("ร้านอาหาร")
                .setText("ค้นหาใกล้ฉัน")
                .setImage(carIcon(R.drawable.ic_food), GridItem.IMAGE_TYPE_ICON)
                .setOnClickListener {
                    launchCarIntent(
                        Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=restaurant")),
                        "ไม่สามารถค้นหาร้านอาหารได้"
                    )
                }
                .build()
        )

        // 6. Nearby Parking
        gridBuilder.addItem(
            GridItem.Builder()
                .setTitle("ที่จอดรถ")
                .setText("ค้นหาใกล้ฉัน")
                .setImage(carIcon(R.drawable.ic_parking), GridItem.IMAGE_TYPE_ICON)
                .setOnClickListener {
                    launchCarIntent(
                        Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=parking")),
                        "ไม่สามารถค้นหาที่จอดรถได้"
                    )
                }
                .build()
        )

        return GridTemplate.Builder()
            .setTitle("${carContext.getString(R.string.car_title_dashboard)} • $nowTime")
            .setHeaderAction(Action.APP_ICON)
            .setSingleList(gridBuilder.build())
            .build()
    }

    private fun carIcon(resId: Int): CarIcon {
        return CarIcon.Builder(IconCompat.createWithResource(carContext, resId)).build()
    }

    private fun launchCarIntent(intent: Intent, errorMessage: String) {
        try {
            carContext.startCarApp(intent)
        } catch (_: HostException) {
            CarToast.makeText(carContext, errorMessage, CarToast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            CarToast.makeText(carContext, errorMessage, CarToast.LENGTH_SHORT).show()
        }
    }
}
