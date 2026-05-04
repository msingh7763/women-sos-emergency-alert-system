package com.example.myapplication

import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.google.firebase.auth.FirebaseAuth

class MainActivity : ComponentActivity(), ShakeDetector.OnShakeListener {

    private lateinit var sensorManager: SensorManager
    private lateinit var shakeDetector: ShakeDetector
    private lateinit var locationHelper: LocationHelper
    private lateinit var sosHelper: SOSHelper
    private lateinit var firebaseHelper: FirebaseHelper
    private lateinit var auth: FirebaseAuth

    private var statusTextState = mutableStateOf("Status: Secure")
    private var isCountingDownState = mutableStateOf(false)
    private var countdownValueState = mutableIntStateOf(5)
    private var userNameState = mutableStateOf("User")

    private var countdownHandler = Handler(Looper.getMainLooper())
    private var countdownRunnable: Runnable? = null
    private var customEmergencyMessage: String? = null
    private var currentAlertType: String = "Emergency"

    private val PERMISSIONS_REQUEST_CODE = 101
    private val REQUIRED_PERMISSIONS by lazy {
        val permissions = mutableListOf(
            Manifest.permission.SEND_SMS,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissions.toTypedArray()
    }

    private val sosBroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == SosService.ACTION_SOS_TRIGGERED) {
                statusTextState.value = "Shake detected in background! Sending SOS…"
                triggerSOS()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize helpers
        locationHelper = LocationHelper(this)
        sosHelper = SOSHelper(this)
        firebaseHelper = FirebaseHelper()
        auth = FirebaseAuth.getInstance()

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        shakeDetector = ShakeDetector(this)

        if (checkAllPermissions()) {
            onPermissionsGranted()
        } else {
            requestPermissionsIfNeeded()
        }

        setContent {
            MyApplicationTheme {
                MainScreen(
                    statusText = statusTextState.value,
                    isCountingDown = isCountingDownState.value,
                    countdownValue = countdownValueState.value,
                    userName = userNameState.value,
                    onSosClick = { 
                        customEmergencyMessage = null // Uses default message from settings
                        currentAlertType = "Emergency"
                        triggerSOS() 
                    },
                    onHealthSosClick = {
                        val name = userNameState.value
                        customEmergencyMessage = "Health Emergency! This is $name. I need medical assistance immediately."
                        currentAlertType = "Health"
                        triggerSOS()
                    },
                    onCancelSos = { cancelSOSCountdown() },
                    onSettingsClick = { startActivity(Intent(this, SettingsActivity::class.java)) },
                    onMapClick = { startActivity(Intent(this, MapActivity::class.java)) },
                    onProfileClick = { startActivity(Intent(this, ProfileActivity::class.java)) },
                    onHistoryClick = { startActivity(Intent(this, SosHistoryActivity::class.java)) },
                    onFakeCallClick = { startActivity(Intent(this, FakeCallActivity::class.java)) }
                )
            }
        }

        handleShakeIntent(intent)
    }

    private fun checkAllPermissions(): Boolean {
        return REQUIRED_PERMISSIONS.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun onPermissionsGranted() {
        startSosService()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShakeIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        updateUserProfileDisplay()
        
        val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        sensorManager.registerListener(shakeDetector, accelerometer, SensorManager.SENSOR_DELAY_UI)

        val filter = IntentFilter(SosService.ACTION_SOS_TRIGGERED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(sosBroadcastReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(sosBroadcastReceiver, filter)
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(shakeDetector)
        try { unregisterReceiver(sosBroadcastReceiver) } catch (e: Exception) {}
    }

    override fun onShake() {
        runOnUiThread {
            statusTextState.value = "Shake detected! Sending SOS…"
            triggerSOS()
        }
    }

    private fun triggerSOS() {
        if (isCountingDownState.value) return
        isCountingDownState.value = true
        countdownValueState.intValue = 5

        countdownRunnable = object : Runnable {
            override fun run() {
                countdownValueState.intValue--
                if (countdownValueState.intValue > 0) {
                    countdownHandler.postDelayed(this, 1000)
                } else {
                    executeSOSAction()
                    cancelSOSCountdown()
                }
            }
        }
        countdownHandler.postDelayed(countdownRunnable!!, 1000)
    }

    private fun cancelSOSCountdown() {
        countdownRunnable?.let { countdownHandler.removeCallbacks(it) }
        isCountingDownState.value = false
        statusTextState.value = "Status: Idle"
    }

    private fun executeSOSAction() {
        val prefs = getSharedPreferences("UserPrefs", Context.MODE_PRIVATE)
        val contact1 = prefs.getString("contact1", "") ?: ""
        val contact2 = prefs.getString("contact2", "") ?: ""
        val baseMessage = customEmergencyMessage ?: (prefs.getString("message", "Emergency! I need help.") ?: "Emergency! I need help.")
        val autoCall = prefs.getBoolean("autoCall", false)

        if (contact1.isEmpty()) {
            Toast.makeText(this, "Please set an emergency contact first", Toast.LENGTH_LONG).show()
            return
        }

        statusTextState.value = "Locating..."

        locationHelper.getLastLocation { location ->
            val lat = location?.latitude ?: 0.0
            val lng = location?.longitude ?: 0.0
            
            // Use OpenStreetMap link as requested
            val mapsLink = "https://www.openstreetmap.org/?mlat=$lat&mlon=$lng#map=16/$lat/$lng"
            val fullMessage = "$baseMessage\nMy Location: $mapsLink"
            
            val contacts = arrayListOf(contact1).apply { if (contact2.isNotEmpty()) add(contact2) }

            sosHelper.sendEmergencySMS(contacts, fullMessage)
            if (autoCall) sosHelper.makeEmergencyCall(contact1)

            firebaseHelper.pushSOSAlert(lat, lng, currentAlertType) { success ->
                runOnUiThread {
                    if (success) {
                        statusTextState.value = "SOS Sent Successfully!"
                    } else {
                        statusTextState.value = "SOS Sent (Local), but Cloud Sync Failed."
                        Toast.makeText(this@MainActivity, "Could not save to history. Check connection or Firebase rules.", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun updateUserProfileDisplay() {
        val user = auth.currentUser
        if (user != null) {
            userNameState.value = user.displayName ?: "User"
        }
    }

    private fun handleShakeIntent(intent: Intent?) {
        if (intent?.getBooleanExtra("SHAKE_TRIGGERED", false) == true) {
            triggerSOS()
            intent.removeExtra("SHAKE_TRIGGERED")
        }
    }

    private fun startSosService() {
        val intent = Intent(this, SosService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun requestPermissionsIfNeeded() {
        val missing = REQUIRED_PERMISSIONS.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), PERMISSIONS_REQUEST_CODE)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSIONS_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
                onPermissionsGranted()
            } else {
                Toast.makeText(this, "Some permissions were denied. SOS features may not work correctly.", Toast.LENGTH_LONG).show()
            }
        }
    }
}

@Composable
fun MainScreen(
    statusText: String,
    isCountingDown: Boolean,
    countdownValue: Int,
    userName: String,
    onSosClick: () -> Unit,
    onHealthSosClick: () -> Unit,
    onCancelSos: () -> Unit,
    onSettingsClick: () -> Unit,
    onMapClick: () -> Unit,
    onProfileClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onFakeCallClick: () -> Unit
) {
    val scrollState = rememberScrollState()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF1A1A2E), Color(0xFF16213E), Color(0xFF0F3460))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 32.dp, start = 16.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onProfileClick,
                    modifier = Modifier.background(Color.White.copy(alpha = 0.1f), CircleShape)
                ) {
                    Icon(Icons.Default.Person, contentDescription = "Profile", tint = Color.White)
                }
                
                Text(
                    text = "SHE-SECURE",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp
                )

                IconButton(
                    onClick = onSettingsClick,
                    modifier = Modifier.background(Color.White.copy(alpha = 0.1f), CircleShape)
                ) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Header Section
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Safe & Protected",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Hello, $userName",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(60.dp))
            
            // SOS Button with Pulse
            SOSButton(onClick = onSosClick)

            Spacer(modifier = Modifier.height(60.dp))

            // Health Emergency Button
            Button(
                onClick = onHealthSosClick,
                modifier = Modifier
                    .padding(horizontal = 32.dp)
                    .fillMaxWidth()
                    .height(64.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                shape = RoundedCornerShape(16.dp),
                elevation = ButtonDefaults.buttonElevation(8.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(12.dp))
                Text("HEALTH EMERGENCY", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Status Card
            Card(
                modifier = Modifier
                    .padding(horizontal = 32.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.05f)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(if (statusText.contains("Secure") || statusText.contains("Idle")) Color(0xFF4CAF50) else Color(0xFFD32F2F), CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = statusText,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Shake phone 3× for emergency",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Dashboard Grid
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                DashboardItem(
                    icon = Icons.Default.History,
                    label = "History",
                    onClick = onHistoryClick,
                    modifier = Modifier.weight(1f)
                )
                DashboardItem(
                    icon = Icons.Default.Phone,
                    label = "Fake Call",
                    onClick = onFakeCallClick,
                    modifier = Modifier.weight(1f)
                )
                DashboardItem(
                    icon = Icons.Default.LocationOn,
                    label = "Map",
                    onClick = onMapClick,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Countdown Overlay
        if (isCountingDown) {
            CountdownOverlay(value = countdownValue, onCancel = onCancelSos)
        }
    }
}

@Composable
fun DashboardItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .height(100.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.08f)),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun SOSButton(onClick: () -> Unit) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scale"
    )
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "alpha"
    )

    Box(contentAlignment = Alignment.Center) {
        // Pulsing Ring
        Box(
            modifier = Modifier
                .size(280.dp)
                .scale(scale)
                .alpha(alpha)
                .background(Color(0xFFFFCDD2), CircleShape)
        )

        // Main Button
        Surface(
            modifier = Modifier
                .size(200.dp)
                .clickable { onClick() },
            shape = CircleShape,
            color = Color(0xFFD32F2F),
            shadowElevation = 16.dp
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "SOS",
                    color = Color.White,
                    fontSize = 52.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "TAP TO ACTIVATE",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 11.sp,
                    letterSpacing = 0.1.sp
                )
            }
        }
    }
}

@Composable
fun BottomActionButton(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(56.dp),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(text, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
fun CountdownOverlay(value: Int, onCancel: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.9f))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Emergency Triggered",
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = value.toString(),
                color = Color(0xFFD32F2F),
                fontSize = 100.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(vertical = 24.dp)
            )
            Button(
                onClick = onCancel,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF424242)),
                modifier = Modifier.padding(top = 40.dp),
                shape = RoundedCornerShape(28.dp),
                contentPadding = PaddingValues(horizontal = 32.dp, vertical = 12.dp)
            ) {
                Text("STOP ALARM", color = Color.White)
            }
        }
    }
}
