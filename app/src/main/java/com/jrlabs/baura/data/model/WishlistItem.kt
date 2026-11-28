package com.jrlabs.baura.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.PropertyName
import kotlinx.serialization.Serializable

/**
 * WishlistItem model - equivalent to WishlistItem.swift
 * Perfume added to user's wishlist
 */
@Serializable
data class WishlistItem(
    @DocumentId
    val id: String = "",

    @get:PropertyName("perfumeId")
    @set:PropertyName("perfumeId")
    var perfumeId: String = "",

    val notes: String? = null,
    val priority: Int = 0,

    @get:PropertyName("addedAt")
    @set:PropertyName("addedAt")
    @kotlinx.serialization.Transient
    var addedAt: Timestamp? = null,

    @get:PropertyName("updatedAt")
    @set:PropertyName("updatedAt")
    @kotlinx.serialization.Transient
    var updatedAt: Timestamp? = null,

    // Cached perfume data for quick display
    @get:PropertyName("perfumeName")
    @set:PropertyName("perfumeName")
    var perfumeName: String? = null,
    @get:PropertyName("perfumeBrand")
    @set:PropertyName("perfumeBrand")
    var perfumeBrand: String? = null,
    @get:PropertyName("perfumeImageURL")
    @set:PropertyName("perfumeImageURL")
    var perfumeImageURL: String? = null
)
