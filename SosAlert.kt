package com.example.myapplication

import com.google.firebase.database.IgnoreExtraProperties

/**
 * Data model for an SOS alert stored in Firebase.
 * All fields have default values to provide a no-arg constructor for Firebase deserialization.
 */
@IgnoreExtraProperties
data class SosAlert(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val timestamp: Long = 0L,
    val userId: String = "",
    val userName: String = "",
    val type: String = "Emergency"
)
