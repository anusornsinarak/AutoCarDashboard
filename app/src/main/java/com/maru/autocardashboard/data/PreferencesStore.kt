package com.maru.autocardashboard.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class PreferencesStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var useMph: Boolean
        get() = prefs.getBoolean(KEY_USE_MPH, false)
        set(value) = prefs.edit().putBoolean(KEY_USE_MPH, value).apply()

    var keepScreenOn: Boolean
        get() = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true)
        set(value) = prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, value).apply()

    fun getFavoritePlaces(): List<FavoritePlace> {
        val raw = prefs.getString(KEY_PLACES, null)
        if (raw == null) {
            val defaults = defaultPlaces()
            saveFavoritePlaces(defaults)
            return defaults
        }

        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        FavoritePlace(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            name = obj.optString("name", ""),
                            address = obj.optString("address", ""),
                            category = PlaceCategory.fromKey(obj.optString("category", "other"))
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveFavoritePlaces(places: List<FavoritePlace>) {
        val array = JSONArray()
        places.forEach { place ->
            val obj = JSONObject().apply {
                put("id", place.id)
                put("name", place.name)
                put("address", place.address)
                put("category", place.category.key)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_PLACES, array.toString()).apply()
    }

    fun addFavoritePlace(name: String, address: String, category: PlaceCategory): List<FavoritePlace> {
        val updated = getFavoritePlaces().toMutableList()
        updated.add(
            FavoritePlace(
                id = UUID.randomUUID().toString(),
                name = name.trim(),
                address = address.trim(),
                category = category
            )
        )
        saveFavoritePlaces(updated)
        return updated
    }

    fun removeFavoritePlace(id: String): List<FavoritePlace> {
        val updated = getFavoritePlaces().filterNot { it.id == id }
        saveFavoritePlaces(updated)
        return updated
    }

    private fun defaultPlaces(): List<FavoritePlace> = listOf(
        FavoritePlace(
            id = "default_home",
            name = "บ้าน",
            address = "Bangkok",
            category = PlaceCategory.HOME
        ),
        FavoritePlace(
            id = "default_work",
            name = "ที่ทำงาน",
            address = "Siam Paragon Bangkok",
            category = PlaceCategory.WORK
        ),
        FavoritePlace(
            id = "default_fuel",
            name = "ปั๊มน้ำมันใกล้ฉัน",
            address = "gas station near me",
            category = PlaceCategory.FUEL
        ),
        FavoritePlace(
            id = "default_food",
            name = "ร้านอาหารใกล้ฉัน",
            address = "restaurant near me",
            category = PlaceCategory.FOOD
        )
    )

    companion object {
        private const val PREFS_NAME = "auto_car_dashboard_prefs"
        private const val KEY_PLACES = "favorite_places_json"
        private const val KEY_USE_MPH = "use_mph"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
    }
}
