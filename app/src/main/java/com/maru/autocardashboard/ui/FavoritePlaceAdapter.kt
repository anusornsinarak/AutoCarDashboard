package com.maru.autocardashboard.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.maru.autocardashboard.data.FavoritePlace
import com.maru.autocardashboard.databinding.ItemFavoritePlaceBinding

class FavoritePlaceAdapter(
    private val onPlaceClick: (FavoritePlace) -> Unit,
    private val onDeleteClick: (FavoritePlace) -> Unit
) : ListAdapter<FavoritePlace, FavoritePlaceAdapter.PlaceViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PlaceViewHolder {
        val binding = ItemFavoritePlaceBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return PlaceViewHolder(binding)
    }

    override fun onBindViewHolder(holder: PlaceViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class PlaceViewHolder(
        private val binding: ItemFavoritePlaceBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(place: FavoritePlace) {
            binding.ivPlaceIcon.setImageResource(place.category.iconRes)
            binding.tvPlaceName.text = place.name
            binding.tvPlaceAddress.text = place.address
            binding.root.setOnClickListener { onPlaceClick(place) }
            binding.btnDeletePlace.setOnClickListener { onDeleteClick(place) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<FavoritePlace>() {
        override fun areItemsTheSame(oldItem: FavoritePlace, newItem: FavoritePlace): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: FavoritePlace, newItem: FavoritePlace): Boolean {
            return oldItem == newItem
        }
    }
}
