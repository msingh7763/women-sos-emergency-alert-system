package com.example.myapplication;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.telephony.SmsManager;
import android.util.Log;
import android.widget.Toast;

import java.util.ArrayList;

/**
 * Helper class for SOS actions like sending SMS and making calls.
 */
public class SOSHelper {
    private static final String TAG = "SOSHelper";
    private final Context context;
    private final FirebaseHelper firebaseHelper;

    public SOSHelper(Context context) {
        this.context = context;
        this.firebaseHelper = new FirebaseHelper();
    }

    /**
     * Sends an SMS to a list of contacts.
     */
    public void sendEmergencySMS(ArrayList<String> phoneNumbers, String message) {
        try {
            SmsManager smsManager;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                smsManager = context.getSystemService(SmsManager.class);
            } else {
                smsManager = SmsManager.getDefault();
            }

            if (smsManager != null) {
                for (String number : phoneNumbers) {
                    if (number != null && !number.trim().isEmpty()) {
                        smsManager.sendTextMessage(number, null, message, null, null);
                    }
                }
                Toast.makeText(context, "Emergency SMS Sent", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to send SMS", e);
            Toast.makeText(context, "Failed to send SMS: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    /**
     * Initiates a phone call to the primary contact.
     */
    public void makeEmergencyCall(String phoneNumber) {
        if (phoneNumber == null || phoneNumber.isEmpty())
            return;

        Intent intent = new Intent(Intent.ACTION_CALL);
        intent.setData(Uri.parse("tel:" + phoneNumber));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        try {
            context.startActivity(intent);
        } catch (SecurityException e) {
            Log.e(TAG, "Call permission not granted", e);
            Toast.makeText(context, "Call permission not granted", Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Pushes SOS location alert to Firebase.
     */
    public void pushSOSAlert(double latitude, double longitude) {
        // Fixed: Providing 3 arguments as required by the Kotlin function when called from Java
        firebaseHelper.pushSOSAlert(latitude, longitude, "Emergency");
    }
}
