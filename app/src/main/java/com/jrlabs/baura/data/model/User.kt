package com.jrlabs.baura.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.PropertyName
import kotlinx.serialization.Serializable

/**
 * User model - equivalent to User.swift
 * User profile data from Firestore
 */
@Serializable
data class User(
    @DocumentId
    val id: String = "",
    val email: String = "",
    @get:PropertyName("displayName")
    @set:PropertyName("displayName")
    var displayName: String = "",
    @get:PropertyName("photoURL")
    @set:PropertyName("photoURL")
    var photoURL: String? = null,

    // Timestamps (handled separately for Firestore)
    @get:PropertyName("createdAt")
    @set:PropertyName("createdAt")
    @kotlinx.serialization.Transient
    var createdAt: Timestamp? = null,
    @get:PropertyName("updatedAt")
    @set:PropertyName("updatedAt")
    @kotlinx.serialization.Transient
    var updatedAt: Timestamp? = null
) {
    /**
     * Get user's first name from display name
     */
    val firstName: String
        get() = displayName.split(" ").firstOrNull() ?: displayName

    /**
     * Check if user has a profile photo
     */
    val hasPhoto: Boolean
        get() = !photoURL.isNullOrBlank()
}
