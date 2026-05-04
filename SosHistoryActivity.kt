package com.example.myapplication

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import java.text.SimpleDateFormat
import java.util.*

class SosHistoryActivity : ComponentActivity() {

    // Correct Regional URL for Singapore
    private val DB_URL = "https://androidproject-339c7-default-rtdb.asia-southeast1.firebasedatabase.app/"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MyApplicationTheme {
                var alerts by remember { mutableStateOf<List<SosAlert>>(emptyList()) }
                var isLoading by remember { mutableStateOf(true) }
                var errorMsg by remember { mutableStateOf<String?>(null) }

                LaunchedEffect(Unit) {
                    loadHistory { result ->
                        result.onSuccess {
                            alerts = it
                            isLoading = false
                        }.onFailure {
                            errorMsg = it.message
                            isLoading = false
                        }
                    }
                }

                SosHistoryScreen(
                    alerts = alerts,
                    isLoading = isLoading,
                    errorMsg = errorMsg,
                    onBack = { finish() },
                    onMapClick = { lat, lng ->
                        val uri = "https://www.openstreetmap.org/?mlat=$lat&mlon=$lng#map=15/$lat/$lng".toUri()
                        startActivity(Intent(Intent.ACTION_VIEW, uri))
                    }
                )
            }
        }
    }

    private fun loadHistory(callback: (Result<List<SosAlert>>) -> Unit) {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            callback(Result.failure(Exception("You must be logged in to view history.")))
            return
        }
        val uid = user.uid
        
        // Use the explicit regional URL to ensure we fetch from Singapore
        val ref = FirebaseDatabase.getInstance(DB_URL).getReference("SOS_Alerts")

        Log.d("SOS_DEBUG", "Fetching history from Singapore for UID: $uid")

        ref.orderByChild("userId").equalTo(uid)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val list = mutableListOf<SosAlert>()
                    try {
                        Log.d("SOS_DEBUG", "Fetched ${snapshot.childrenCount} raw records")
                        for (child in snapshot.children) {
                            val alert = child.getValue(SosAlert::class.java)
                            if (alert != null) {
                                list.add(alert)
                            }
                        }
                        list.sortByDescending { it.timestamp }
                        callback(Result.success(list))
                    } catch (e: Exception) {
                        Log.e("SosHistory", "Data mapping error", e)
                        callback(Result.failure(Exception("Failed to load history data.")))
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.e("SosHistory", "Database error: ${error.message}")
                    callback(Result.failure(Exception(error.message)))
                }
            })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SosHistoryScreen(
    alerts: List<SosAlert>,
    isLoading: Boolean,
    errorMsg: String?,
    onBack: () -> Unit,
    onMapClick: (Double, Double) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("SOS History", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        },
        containerColor = Color(0xFF121212)
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF1A1A2E), Color(0xFF16213E))
                    )
                )
                .padding(padding)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = Color(0xFFD32F2F)
                )
            } else if (errorMsg != null) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = Color.White.copy(alpha = 0.3f), modifier = Modifier.size(64.dp))
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(text = errorMsg, color = Color.White.copy(alpha = 0.6f))
                }
            } else if (alerts.isEmpty()) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = Color.White.copy(alpha = 0.3f), modifier = Modifier.size(64.dp))
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(text = "No SOS alerts recorded", color = Color.White.copy(alpha = 0.6f))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(alerts) { alert ->
                        SosHistoryItem(alert = alert, onMapClick = onMapClick)
                    }
                }
            }
        }
    }
}

@Composable
fun SosHistoryItem(
    alert: SosAlert,
    onMapClick: (Double, Double) -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()) }
    val timeFormat = remember { SimpleDateFormat("hh:mm:ss a", Locale.getDefault()) }
    val date = Date(alert.timestamp)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.05f)),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        if (alert.type == "Health") Color(0xFF2196F3).copy(alpha = 0.2f) 
                        else Color(0xFFD32F2F).copy(alpha = 0.2f), 
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (alert.type == "Health") Icons.Default.Info else Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (alert.type == "Health") Color(0xFF2196F3) else Color(0xFFD32F2F),
                    modifier = Modifier.size(24.dp)
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dateFormat.format(date),
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${timeFormat.format(date)} • ${alert.type}",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "%.5f, %.5f".format(alert.latitude, alert.longitude),
                    color = Color(0xFF4CAF50),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            
            IconButton(
                onClick = { onMapClick(alert.latitude, alert.longitude) },
                modifier = Modifier
                    .background(Color.White.copy(alpha = 0.1f), CircleShape)
                    .size(40.dp)
            ) {
                Icon(Icons.Default.LocationOn, contentDescription = "View Map", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }
}
