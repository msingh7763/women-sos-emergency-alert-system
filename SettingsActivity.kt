package com.example.myapplication

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.ui.theme.MyApplicationTheme

/**
 * Settings screen for managing emergency contacts, message, and behaviour preferences.
 */
class SettingsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sharedPref = getSharedPreferences("UserPrefs", Context.MODE_PRIVATE)
        val defaultMessage = getString(R.string.default_message)

        setContent {
            MyApplicationTheme {
                var contact1 by remember { mutableStateOf(sharedPref.getString("contact1", "") ?: "") }
                var contact2 by remember { mutableStateOf(sharedPref.getString("contact2", "") ?: "") }
                var message by remember { mutableStateOf(sharedPref.getString("message", defaultMessage) ?: defaultMessage) }
                var autoCall by remember { mutableStateOf(sharedPref.getBoolean("autoCall", false)) }

                SettingsScreen(
                    contact1 = contact1,
                    contact2 = contact2,
                    message = message,
                    autoCall = autoCall,
                    onContact1Change = { contact1 = it },
                    onContact2Change = { contact2 = it },
                    onMessageChange = { message = it },
                    onAutoCallChange = { autoCall = it },
                    onSave = {
                        if (contact1.isEmpty()) {
                            Toast.makeText(this, getString(R.string.error_no_contact), Toast.LENGTH_SHORT).show()
                        } else {
                            with(sharedPref.edit()) {
                                putString("contact1", contact1)
                                putString("contact2", contact2)
                                putString("message", message.ifEmpty { defaultMessage })
                                putBoolean("autoCall", autoCall)
                                apply()
                            }
                            Toast.makeText(this, getString(R.string.toast_settings_saved), Toast.LENGTH_SHORT).show()
                            finish()
                        }
                    },
                    onBack = { finish() }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    contact1: String,
    contact2: String,
    message: String,
    autoCall: Boolean,
    onContact1Change: (String) -> Unit,
    onContact2Change: (String) -> Unit,
    onMessageChange: (String) -> Unit,
    onAutoCallChange: (Boolean) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit
) {
    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .padding(24.dp)
        ) {
            // Emergency Contacts
            Text(
                text = "Emergency Contacts",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            
            Spacer(modifier = Modifier.height(16.dp))

            SettingsField(
                value = contact1,
                onValueChange = onContact1Change,
                label = "Primary Contact",
                icon = Icons.Default.Call
            )

            Spacer(modifier = Modifier.height(16.dp))

            SettingsField(
                value = contact2,
                onValueChange = onContact2Change,
                label = "Secondary Contact",
                icon = Icons.Default.Call
            )

            Spacer(modifier = Modifier.height(28.dp))
            Divider(modifier = Modifier.width(60.dp).height(4.dp), color = Color(0xFFD32F2F).copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(28.dp))

            // Emergency Message
            Text(
                text = "Emergency Message",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = message,
                onValueChange = onMessageChange,
                label = { Text("SMS Content") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFFD32F2F),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                    focusedLabelColor = Color(0xFFD32F2F),
                    unfocusedLabelColor = Color.White.copy(alpha = 0.6f),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(28.dp))
            Divider(modifier = Modifier.width(60.dp).height(4.dp), color = Color(0xFFD32F2F).copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(28.dp))

            // Preferences
            Text(
                text = "Preferences",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "Auto-call primary contact", color = Color.White, fontSize = 16.sp)
                Switch(
                    checked = autoCall,
                    onCheckedChange = onAutoCallChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFFD32F2F),
                        checkedTrackColor = Color(0xFFD32F2F).copy(alpha = 0.5f)
                    )
                )
            }

            Spacer(modifier = Modifier.height(40.dp))

            Button(
                onClick = onSave,
                modifier = Modifier.fillMaxWidth().height(60.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
            ) {
                Text("SAVE SETTINGS", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun SettingsField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        leadingIcon = { Icon(icon, contentDescription = null) },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color(0xFFD32F2F),
            unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
            focusedLabelColor = Color(0xFFD32F2F),
            unfocusedLabelColor = Color.White.copy(alpha = 0.6f),
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White
        ),
        shape = RoundedCornerShape(12.dp)
    )
}
