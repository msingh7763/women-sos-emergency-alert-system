package com.example.myapplication

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class ProfileActivity : ComponentActivity() {

    private lateinit var auth: FirebaseAuth
    private val database = FirebaseDatabase.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        auth = FirebaseAuth.getInstance()

        setContent {
            MyApplicationTheme {
                var name by remember { mutableStateOf("") }
                var phone by remember { mutableStateOf("") }
                var bloodGroup by remember { mutableStateOf("") }
                var medicalInfo by remember { mutableStateOf("") }
                val email = remember { auth.currentUser?.email ?: "" }

                LaunchedEffect(Unit) {
                    loadProfileData { n, p, b, m ->
                        name = n
                        phone = p
                        bloodGroup = b
                        medicalInfo = m
                    }
                }

                ProfileScreen(
                    name = name,
                    email = email,
                    phone = phone,
                    bloodGroup = bloodGroup,
                    medicalInfo = medicalInfo,
                    onNameChange = { name = it },
                    onPhoneChange = { phone = it },
                    onBloodGroupChange = { bloodGroup = it },
                    onMedicalInfoChange = { medicalInfo = it },
                    onSave = {
                        saveProfile(name, phone, bloodGroup, medicalInfo)
                    },
                    onLogout = {
                        auth.signOut()
                        val intent = Intent(this, LoginActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        }
                        startActivity(intent)
                        finish()
                    },
                    onBack = { finish() },
                    onSettingsClick = {
                        startActivity(Intent(this, SettingsActivity::class.java))
                    }
                )
            }
        }
    }
    private fun loadProfileData(onDataLoaded: (String, String, String, String) -> Unit) {
        val user = auth.currentUser ?: return
        val uid = user.uid
        database.getReference("Users").child(uid)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val n = snapshot.child("name").getValue(String::class.java) ?: user.displayName ?: ""
                    val p = snapshot.child("phone").getValue(String::class.java) ?: ""
                    val b = snapshot.child("bloodGroup").getValue(String::class.java) ?: ""
                    val m = snapshot.child("medicalInfo").getValue(String::class.java) ?: ""
                    onDataLoaded(n, p, b, m)
                }
                override fun onCancelled(error: DatabaseError) {}
            })
    }

    private fun saveProfile(name: String, phone: String, bloodGroup: String, medicalInfo: String) {
        val user = auth.currentUser ?: return
        if (name.isEmpty()) {
            Toast.makeText(this, "Name cannot be empty", Toast.LENGTH_SHORT).show()
            return
        }

        user.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(name).build())

        val updates = mapOf(
            "name" to name,
            "phone" to phone,
            "bloodGroup" to bloodGroup,
            "medicalInfo" to medicalInfo
        )
        database.getReference("Users").child(user.uid)
            .updateChildren(updates)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    Toast.makeText(this, "Profile updated", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Failed to update profile", Toast.LENGTH_SHORT).show()
                }
            }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    name: String,
    email: String,
    phone: String,
    bloodGroup: String,
    medicalInfo: String,
    onNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onBloodGroupChange: (String) -> Unit,
    onMedicalInfoChange: (String) -> Unit,
    onSave: () -> Unit,
    onLogout: () -> Unit,
    onBack: () -> Unit,
    onSettingsClick: () -> Unit
) {
    var isEditing by remember { mutableStateOf(false) }
    var isEditingMedical by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isEditing || isEditingMedical) "Edit Info" else "Profile", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { 
                        if (isEditing) isEditing = false 
                        else if (isEditingMedical) isEditingMedical = false 
                        else onBack() 
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                actions = {
                    if (!isEditing && !isEditingMedical) {
                        IconButton(onClick = onSettingsClick) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, titleContentColor = Color.White)
            )
        },
        containerColor = Color(0xFF1A1A2E)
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp)
            ) {
                if (!isEditing && !isEditingMedical) {
                    Spacer(modifier = Modifier.height(20.dp))
                    
                    // Profile Header
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .background(Color(0xFFD32F2F).copy(alpha = 0.1f), CircleShape)
                            .border(2.dp, Color(0xFFD32F2F), CircleShape)
                            .align(Alignment.CenterHorizontally),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            modifier = Modifier.size(50.dp),
                            tint = Color(0xFFD32F2F)
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = name.ifEmpty { "Set Your Name" },
                        color = Color.White,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                    
                    Text(
                        text = email,
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 14.sp,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )

                    Spacer(modifier = Modifier.height(32.dp))
                    
                    // Profile Actions
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.05f)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            ProfileMenuItem(
                                icon = Icons.Default.Edit,
                                label = "Edit Profile Info",
                                onClick = { isEditing = true }
                            )
                            HorizontalDivider(color = Color.White.copy(alpha = 0.05f), modifier = Modifier.padding(horizontal = 16.dp))
                            ProfileMenuItem(
                                icon = Icons.Default.MedicalServices,
                                label = "Medical Details",
                                onClick = { isEditingMedical = true }
                            )
                            HorizontalDivider(color = Color.White.copy(alpha = 0.05f), modifier = Modifier.padding(horizontal = 16.dp))
                            ProfileMenuItem(
                                icon = Icons.Default.Call,
                                label = "Emergency Contacts",
                                onClick = onSettingsClick
                            )
                        }
                    }

                    // Medical Preview Card
                    Spacer(modifier = Modifier.height(24.dp))
                    Text("Medical Quick-Look", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(12.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFD32F2F).copy(alpha = 0.1f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFFD32F2F), modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Blood Group: ${bloodGroup.ifEmpty { "Not set" }}", color = Color.White, fontWeight = FontWeight.Medium)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = medicalInfo.ifEmpty { "No medical notes added yet." },
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 13.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    Button(
                        onClick = onLogout,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 32.dp)
                            .height(56.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F).copy(alpha = 0.1f)),
                        shape = RoundedCornerShape(28.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFD32F2F).copy(alpha = 0.5f))
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = Color(0xFFD32F2F))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sign Out", color = Color.White, fontWeight = FontWeight.Medium)
                    }
                } else if (isEditing) {
                    // General Edit Mode
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Spacer(modifier = Modifier.height(20.dp))
                        ProfileField(value = name, onValueChange = onNameChange, label = "Full Name", icon = Icons.Default.Person)
                        Spacer(modifier = Modifier.height(16.dp))
                        ProfileField(value = phone, onValueChange = onPhoneChange, label = "Phone Number", icon = Icons.Default.Phone)
                        
                        Spacer(modifier = Modifier.height(40.dp))
                        Button(
                            onClick = { 
                                onSave()
                                isEditing = false
                            },
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                        ) {
                            Text("SAVE CHANGES", fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = { isEditing = false }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                            Text("Cancel", color = Color.White.copy(alpha = 0.6f))
                        }
                    }
                } else {
                    // Medical Edit Mode
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Spacer(modifier = Modifier.height(20.dp))
                        Text("Medical Information", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text("This info can be vital in emergencies", color = Color.White.copy(alpha = 0.5f), fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(32.dp))
                        
                        ProfileField(value = bloodGroup, onValueChange = onBloodGroupChange, label = "Blood Group (e.g. O+, A-)", icon = Icons.Default.Bloodtype)
                        Spacer(modifier = Modifier.height(16.dp))
                        ProfileField(value = medicalInfo, onValueChange = onMedicalInfoChange, label = "Medical Notes (Allergies, Meds, etc.)", icon = Icons.Default.Notes, singleLine = false)
                        
                        Spacer(modifier = Modifier.height(40.dp))
                        Button(
                            onClick = { 
                                onSave()
                                isEditingMedical = false
                            },
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                        ) {
                            Text("SAVE MEDICAL INFO", fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = { isEditingMedical = false }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                            Text("Cancel", color = Color.White.copy(alpha = 0.6f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileMenuItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        Spacer(modifier = Modifier.width(16.dp))
        Text(text = label, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Color.White.copy(alpha = 0.3f))
    }
}

@Composable
fun ProfileField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    singleLine: Boolean = true
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        leadingIcon = { Icon(icon, contentDescription = null) },
        singleLine = singleLine,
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
