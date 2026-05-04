package com.example.myapplication

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*

class FirebaseHelper {
    // CORRECT REGIONAL URL for Singapore (asia-southeast1)
    private val DB_URL = "https://androidproject-339c7-default-rtdb.asia-southeast1.firebasedatabase.app/"

    private val database = FirebaseDatabase.getInstance(DB_URL).getReference("SOS_Alerts")

    init {
        // Monitor connection status to help debug "stuck" writes
        FirebaseDatabase.getInstance(DB_URL).getReference(".info/connected")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val connected = snapshot.getValue(Boolean::class.java) ?: false
                    if (connected) {
                        Log.i("SOS_DEBUG", "DATABASE STATUS: ONLINE")
                    } else {
                        Log.w("SOS_DEBUG", "DATABASE STATUS: DISCONNECTED (Check internet/URL)")
                    }
                }
                override fun onCancelled(error: DatabaseError) {
                    Log.e("SOS_DEBUG", "Connection listener cancelled: ${error.message}")
                }
            })
    }

    /**
     * Main function to push SOS alert to Firebase.
     * Accessible from Kotlin with default lambda.
     */
    fun pushSOSAlert(latitude: Double, longitude: Double, alertType: String, onComplete: (Boolean) -> Unit) {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            Log.e("SOS_DEBUG", "WRITE FAILED: No authenticated user found!")
            onComplete(false)
            return
        }

        val alertId = database.push().key ?: run {
            Log.e("SOS_DEBUG", "WRITE FAILED: Could not generate push key")
            onComplete(false)
            return
        }

        val data = mapOf(
            "latitude" to latitude,
            "longitude" to longitude,
            "timestamp" to ServerValue.TIMESTAMP, // Use Server Timestamp for consistency
            "userId" to user.uid,
            "userName" to (user.displayName ?: "Unknown User"),
            "type" to alertType
        )

        Log.d("SOS_DEBUG", "Pushing to: SOS_Alerts/$alertId for UID: ${user.uid}")

        database.child(alertId).setValue(data)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    Log.i("SOS_DEBUG", "SUCCESS: SOS history saved to Singapore server")
                    onComplete(true)
                } else {
                    Log.e("SOS_DEBUG", "FAILED: ${task.exception?.message}")
                    onComplete(false)
                }
            }
    }

    // Java-friendly overloads (required for SOSHelper.java)
    fun pushSOSAlert(latitude: Double, longitude: Double, alertType: String) {
        pushSOSAlert(latitude, longitude, alertType) { }
    }

    fun pushSOSAlert(latitude: Double, longitude: Double) {
        pushSOSAlert(latitude, longitude, "Emergency") { }
    }
}
