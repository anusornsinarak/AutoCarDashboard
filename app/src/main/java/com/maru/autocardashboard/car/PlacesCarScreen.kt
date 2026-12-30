package com.maru.autocardashboard.car

import android.content.Intent
import android.net.Uri
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.HostException
import androidx.car.app.Screen
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.CarIcon
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.core.graphics.drawable.IconCompat
import com.maru.autocardashboard.R
import com.maru.autocardashboard.data.PreferencesStore

class PlacesCarScreen(carContext: CarContext) : Screen(carContext) {

    private val prefs = PreferencesStore(carContext)

    override fun onGetTemplate(): Template {
        val listLimit = if (carContext.carAppApiLevel >= 2) {
            carContext.getCarService(ConstraintManager::class.java)
                .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)
                .coerceAtLeast(1)
        } else {
            6
        }

        val places = prefs.getFavoritePlaces().take(listLimit)
        val itemListBuilder = ItemList.Builder()
            .setNoItemsMessage(carContext.getString(R.string.empty_places))

        places.forEach { place ->
            val icon = CarIcon.Builder(
                IconCompat.createWithResource(carContext, place.category.iconRes)
            ).build()

            itemListBuilder.addItem(
                Row.Builder()
                    .setTitle(place.name)
                    .addText(place.address)
                    .setImage(icon, Row.IMAGE_TYPE_ICON)
                    .setOnClickListener {
                        navigateTo(place.address, place.name)
                    }
                    .build()
            )
        }

        return ListTemplate.Builder()
            .setTitle(carContext.getString(R.string.car_title_places))
            .setHeaderAction(Action.BACK)
            .setSingleList(itemListBuilder.build())
            .build()
    }

    private fun navigateTo(query: String, label: String) {
        val encoded = Uri.encode(query)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded"))
        try {
            carContext.startCarApp(intent)
        } catch (_: HostException) {
            CarToast.makeText(carContext, "ไม่สามารถเปิดนำทางไปยัง $label ได้", CarToast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            CarToast.makeText(carContext, "ไม่สามารถเปิดนำทางไปยัง $label ได้", CarToast.LENGTH_SHORT).show()
        }
    }
}
