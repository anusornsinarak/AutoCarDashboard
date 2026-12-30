package com.maru.autocardashboard.data

import androidx.annotation.DrawableRes
import com.maru.autocardashboard.R

enum class PlaceCategory(val key: String, val label: String, @DrawableRes val iconRes: Int) {
    HOME("home", "บ้าน", R.drawable.ic_home),
    WORK("work", "ที่ทำงาน", R.drawable.ic_work),
    FUEL("fuel", "ปั๊มน้ำมัน", R.drawable.ic_fuel),
    FOOD("food", "ร้านอาหาร", R.drawable.ic_food),
    PARKING("parking", "ที่จอดรถ", R.drawable.ic_parking),
    OTHER("other", "อื่นๆ", R.drawable.ic_place);

    companion object {
        fun fromKey(key: String?): PlaceCategory {
            return entries.firstOrNull { it.key == key } ?: OTHER
        }
    }
}

data class FavoritePlace(
    val id: String,
    val name: String,
    val address: String,
    val category: PlaceCategory
)
