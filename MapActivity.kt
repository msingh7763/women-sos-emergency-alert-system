package com.example.myapplication

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.myapplication.ui.theme.MyApplicationTheme
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import kotlin.math.cos
import kotlin.math.sin

class MapActivity : ComponentActivity() {

    private lateinit var locationHelper: LocationHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Use standard SharedPreferences instead of deprecated PreferenceManager
        val sharedPrefs = getSharedPreferences("${packageName}_preferences", Context.MODE_PRIVATE)
        Configuration.getInstance().load(applicationContext, sharedPrefs)
        Configuration.getInstance().userAgentValue = packageName
        
        locationHelper = LocationHelper(this)

        setContent {
            MyApplicationTheme {
                MapScreen(locationHelper = locationHelper)
            }
        }
    }
}

@Composable
fun MapScreen(locationHelper: LocationHelper) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val mapView = remember { MapView(context) }
    val activity = context as? ComponentActivity

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize()
        ) { mv ->
            mv.setTileSource(TileSourceFactory.MAPNIK)
            mv.setMultiTouchControls(true)
            val mapController = mv.controller
            mapController.setZoom(15.0)

            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
            ) {
                val locationOverlay = MyLocationNewOverlay(GpsMyLocationProvider(context), mv)
                locationOverlay.enableMyLocation()
                mv.overlays.add(locationOverlay)

                locationHelper.getLastLocation { location ->
                    if (location == null) return@getLastLocation
                    
                    val startPoint = GeoPoint(location.latitude, location.longitude)
                    mapController.setCenter(startPoint)

                    val startMarker = Marker(mv)
                    startMarker.position = startPoint
                    startMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    startMarker.title = "You are here"
                    mv.overlays.add(startMarker)

                    val circle = Polygon(mv)
                    val circlePoints = ArrayList<GeoPoint>()
                    val radiusInMeters = 500.0
                    for (i in 0..360 step 5) {
                        val angle = Math.toRadians(i.toDouble())
                        val lat = startPoint.latitude + (radiusInMeters / 111320.0) * cos(angle)
                        val lon = startPoint.longitude + (radiusInMeters / (111320.0 * cos(Math.toRadians(startPoint.latitude)))) * sin(angle)
                        circlePoints.add(GeoPoint(lat, lon))
                    }
                    circle.points = circlePoints
                    
                    // Use fillPaint and outlinePaint as direct color properties are deprecated in osmdroid 6.x
                    circle.fillPaint.color = android.graphics.Color.parseColor("#334CAF50")
                    circle.outlinePaint.color = android.graphics.Color.parseColor("#4CAF50")
                    circle.outlinePaint.strokeWidth = 3f
                    
                    mv.overlays.add(circle)
                    mv.invalidate()
                }
            } else {
                Toast.makeText(context, "Location permission not granted", Toast.LENGTH_SHORT).show()
            }
        }

        // Floating Back Button
        SmallFloatingActionButton(
            onClick = { activity?.finish() },
            modifier = Modifier
                .padding(16.dp)
                .align(Alignment.TopStart),
            containerColor = Color.White.copy(alpha = 0.8f),
            contentColor = Color.Black
        ) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
        }
    }

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_DESTROY -> mapView.onDetach()
                else -> {}
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }
}
