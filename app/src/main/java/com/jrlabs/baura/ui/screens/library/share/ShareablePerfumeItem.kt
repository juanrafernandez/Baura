package com.jrlabs.baura.ui.screens.library.share

import android.graphics.Bitmap
import com.jrlabs.baura.data.model.Perfume

/**
 * ShareablePerfumeItem - Data class for perfumes to be shared
 * Equivalent to ShareablePerfumeItem.swift
 */
data class ShareablePerfumeItem(
    val id: String,
    val perfume: Perfume,
    val displayRating: Double?,
    val ratingType: RatingType,
    val preloadedImage: Bitmap? = null
) {
    enum class RatingType {
        NONE,
        PERSONAL,  // Heart red
        INTEREST   // Star yellow
    }
}

/**
 * ShareListType - Type of list being shared
 * Equivalent to TopPerfumesShareView.ListType
 */
enum class ShareListType(
    val title: String,
    val subtitle: String
) {
    WISHLIST(
        title = "Mi Wishlist",
        subtitle = "Perfumes que deseo probar"
    ),
    TRIED_PERFUMES(
        title = "Mis Favoritos",
        subtitle = "Los perfumes que m\u00e1s me gustan"
    )
}
