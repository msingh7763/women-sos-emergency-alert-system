package com.example.myapplication;

import android.annotation.SuppressLint;
import android.content.Context;
import android.location.Location;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.android.gms.location.CurrentLocationRequest;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;

/**
 * Helper class to manage location services using FusedLocationProviderClient.
 * Provides a robust way to get the most accurate current location for emergency
 * services.
 */
public class LocationHelper {
    private final FusedLocationProviderClient fusedLocationClient;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public interface LocationResultListener {
        void onLocationReceived(Location location);
    }

    public LocationHelper(Context context) {
        this.fusedLocationClient = LocationServices.getFusedLocationProviderClient(context);
    }

    /**
     * Attempts to get the best possible location.
     * 1. Checks if a recent (last 1 min) location is already available.
     * 2. If not, requests a fresh, high-accuracy current location.
     * 3. Uses a safety timeout to ensure the listener is called even in poor
     * signal.
     */
    @SuppressLint("MissingPermission")
    public void getLastLocation(LocationResultListener listener) {
        fusedLocationClient.getLastLocation().addOnSuccessListener(location -> {
            if (location != null && (System.currentTimeMillis() - location.getTime() < 60000)) {
                Log.d("LocationHelper", "Using recent last known location");
                listener.onLocationReceived(location);
            } else {
                requestFreshLocation(listener);
            }
        }).addOnFailureListener(e -> {
            requestFreshLocation(listener);
        });
    }

    @SuppressLint("MissingPermission")
    private void requestFreshLocation(LocationResultListener listener) {
        Log.d("LocationHelper", "Requesting fresh location...");

        CancellationTokenSource cts = new CancellationTokenSource();
        CurrentLocationRequest request = new CurrentLocationRequest.Builder()
                .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                .setMaxUpdateAgeMillis(10000)
                .build();

        // Safety timeout: 15 seconds
        Runnable timeoutRunnable = () -> {
            Log.w("LocationHelper", "Location request timed out. Falling back.");
            cts.cancel();
            fusedLocationClient.getLastLocation().addOnSuccessListener(loc -> {
                if (loc != null) {
                    listener.onLocationReceived(loc);
                }
            });
        };
        mainHandler.postDelayed(timeoutRunnable, 15000);

        fusedLocationClient.getCurrentLocation(request, cts.getToken())
                .addOnSuccessListener(location -> {
                    mainHandler.removeCallbacks(timeoutRunnable);
                    if (location != null) {
                        Log.d("LocationHelper", "Fresh location received");
                        listener.onLocationReceived(location);
                    } else {
                        Log.w("LocationHelper", "Fresh location was null, trying last known fallback");
                        fusedLocationClient.getLastLocation().addOnSuccessListener(lastLoc -> {
                            if (lastLoc != null)
                                listener.onLocationReceived(lastLoc);
                        });
                    }
                })
                .addOnFailureListener(e -> {
                    mainHandler.removeCallbacks(timeoutRunnable);
                    Log.e("LocationHelper", "Location request failed: " + e.getMessage());
                    fusedLocationClient.getLastLocation().addOnSuccessListener(lastLoc -> {
                        if (lastLoc != null)
                            listener.onLocationReceived(lastLoc);
                    });
                });
    }
}
