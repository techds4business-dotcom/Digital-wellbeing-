package com.example.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HourglassDisabled
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.MainActivity
import com.example.data.AppDatabase
import com.example.data.AppRepository
import com.example.data.BlockedApp
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BlockActivity : ComponentActivity() {

    // Overriding back button to disable standard bypasses
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Do nothing to prevent easily bypassing the app blocker
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val packageName = intent.getStringExtra("EXTRA_PACKAGE_NAME") ?: ""
        val appName = intent.getStringExtra("EXTRA_APP_NAME") ?: "Protected App"
        val timeSpentSeconds = intent.getIntExtra("EXTRA_TIME_SPENT_SECONDS", 0)

        setContent {
            MyApplicationTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    BlockScreen(
                        packageName = packageName,
                        appName = appName,
                        timeSpentSeconds = timeSpentSeconds,
                        modifier = Modifier.padding(innerPadding),
                        onExit = {
                            // Close overlay and send to home screen safely
                            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                                addCategory(Intent.CATEGORY_HOME)
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                            startActivity(homeIntent)
                            finish()
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlockScreen(
    packageName: String,
    appName: String,
    timeSpentSeconds: Int,
    modifier: Modifier = Modifier,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val database = remember { AppDatabase.getDatabase(context) }
    val repository = remember { AppRepository(database.appDao()) }

    var showExtensionDialog by remember { mutableStateOf(false) }
    var passcode by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf("") }

    val quotes = remember {
        listOf(
            "Focus is a muscle, and you are building it right now.",
            "You will never find time for anything. If you want time you must make it.",
            "Put down your screen and look at the real world.",
            "Only you can control your attention. Stay strong!",
            "The best way to predict your future is to create it.",
            "Disconnect to reconnect."
        )
    }

    val selectedQuote = remember { quotes.random() }

    val totalTimeText = remember(timeSpentSeconds) {
        val hrs = timeSpentSeconds / 3600
        val mins = (timeSpentSeconds % 3600) / 60
        val secs = timeSpentSeconds % 60
        if (hrs > 0) "${hrs}h ${mins}m ${secs}s" else "${mins}m ${secs}s"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0F172A), // Slate 900
                        Color(0xFF020617)  // Slate 950
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Large Shield/Hourglass Glow Icon
            Icon(
                imageVector = Icons.Default.HourglassDisabled,
                contentDescription = "Limit Reached",
                tint = Color(0xFFF43F5E), // Rose 500
                modifier = Modifier
                    .size(96.dp)
                    .padding(bottom = 16.dp)
            )

            // Header text
            Text(
                text = "Time's Up!",
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            // App Name with high-contrast pill
            Surface(
                color = Color(0xFFE11D48).copy(alpha = 0.15f), // Rose 600 tint
                shape = RoundedCornerShape(100.dp),
                border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = Color(0xFFE11D48)),
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                Text(
                    text = appName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFFDA4AF), // Rose 300
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Usage card
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)), // Slate 800
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Today's Usage",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF94A3B8) // Slate 400
                    )
                    Text(
                        text = totalTimeText,
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    Text(
                        text = "Daily limit reached for this application",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFF87171), // Rose 400
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Quote Box with subtle accent border on the left
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF1E293B).copy(alpha = 0.5f))
                    .padding(16.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "\"$selectedQuote\"",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color(0xFFE2E8F0), // Slate 200
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(48.dp))

            // Bottom action buttons
            Button(
                onClick = onExit,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155)), // Slate 700
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.SettingsBackupRestore,
                    contentDescription = "Home",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Return to Home Screen", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(12.dp))

            TextButton(
                onClick = { showExtensionDialog = true },
                colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF10B981)) // Emerald 500
            ) {
                Icon(
                    imageVector = Icons.Default.LockOpen,
                    contentDescription = "Unlock",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Emergency Extension (Passcode)", fontWeight = FontWeight.SemiBold)
            }
        }
    }

    // Emergency extension Passcode Dialog
    if (showExtensionDialog) {
        AlertDialog(
            onDismissRequest = {
                showExtensionDialog = false
                passcode = ""
                errorMessage = ""
            },
            title = {
                Text(
                    "Emergency Extension",
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            },
            text = {
                Column {
                    Text(
                        "Enter your Aegis passcode to request a 15-minute emergency extension.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF94A3B8),
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                    OutlinedTextField(
                        value = passcode,
                        onValueChange = { passcode = it },
                        label = { Text("Enter Passcode") },
                        placeholder = { Text("Default: 1234") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFF1E293B),
                            unfocusedContainerColor = Color(0xFF1E293B),
                            focusedLabelColor = Color(0xFF10B981),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (errorMessage.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = errorMessage,
                            color = Color(0xFFF43F5E), // Rose 500
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (passcode == "1234") {
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    // Fetch current block rule
                                    val currentRule = repository.getBlockedApp(packageName)
                                    if (currentRule != null) {
                                        // Extend limit by 15 mins
                                        val updatedRule = currentRule.copy(
                                            limitMinutes = currentRule.limitMinutes + 15
                                        )
                                        repository.insertBlockedApp(updatedRule)
                                    } else {
                                        // Create a temporary rule of 15 mins if it doesn't exist
                                        repository.insertBlockedApp(
                                            BlockedApp(
                                                packageName = packageName,
                                                appName = appName,
                                                limitMinutes = 15,
                                                isStrict = true
                                            )
                                        )
                                    }
                                }
                                // Force close activity and allow the app to be open
                                showExtensionDialog = false
                                context.startActivity(
                                    Intent(context, MainActivity::class.java).apply {
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                                    }
                                )
                            }
                        } else {
                            errorMessage = "Invalid passcode. Please try again."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                ) {
                    Text("Grant 15 Mins")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showExtensionDialog = false
                        passcode = ""
                        errorMessage = ""
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF94A3B8))
                ) {
                    Text("Cancel")
                }
            },
            containerColor = Color(0xFF1E293B),
            shape = RoundedCornerShape(24.dp)
        )
    }
}
