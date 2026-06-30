package com.example.ui

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppUsage
import com.example.data.BlockedApp
import com.example.service.BlockService

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    onNavigateToLimitSetter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val blockedApps by viewModel.blockedApps.collectAsState()
    val todayUsages by viewModel.todayUsages.collectAsState()
    val isServiceActive by viewModel.isServiceActive.collectAsState()
    val isPaused by viewModel.isBlockingPaused.collectAsState()

    var showPermissionAlert by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshServiceState()
        viewModel.seedSampleDataIfEmpty()
        if (!viewModel.hasUsageAccessPermission()) {
            showPermissionAlert = true
        }
    }

    val totalUsageSeconds = todayUsages.sumOf { it.usageSeconds }
    val totalHours = totalUsageSeconds / 3600
    val totalMinutes = (totalUsageSeconds % 3600) / 60

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0B0F19)) // Very dark slate/zinc
    ) {
        // App Bar / Top Section
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = "Aegis Logo",
                    tint = Color(0xFF10B981), // Emerald 500
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Aegis",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = " Wellbeing",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color(0xFF94A3B8),
                    fontWeight = FontWeight.Light
                )
            }

            // Quick Status Pill
            Surface(
                color = if (isServiceActive && !isPaused) Color(0xFF10B981).copy(alpha = 0.15f) else Color(0xFFEF4444).copy(alpha = 0.15f),
                shape = RoundedCornerShape(100.dp),
                border = BorderStroke(1.dp, if (isServiceActive && !isPaused) Color(0xFF10B981) else Color(0xFFEF4444))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(if (isServiceActive && !isPaused) Color(0xFF10B981) else Color(0xFFEF4444), CircleShape)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isServiceActive && !isPaused) "Active" else if (isPaused) "Paused" else "Inactive",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isServiceActive && !isPaused) Color(0xFF34D399) else Color(0xFFF87171),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // Permission Alert Box
            if (showPermissionAlert) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF7F1D1D).copy(alpha = 0.4f)),
                        border = BorderStroke(1.dp, Color(0xFFEF4444)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = "Warning",
                                    tint = Color(0xFFF87171)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "Usage Access Needed",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Aegis needs system Usage Access permission to track app times and enforce block limits.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFCA5A5)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    context.startActivity(viewModel.getUsagePermissionIntent())
                                    showPermissionAlert = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Grant Permission", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Big Total Screen Time Dial card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF131A2A)), // Deep Slate card
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, Color(0xFF1E293B))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "TODAY'S SCREEN TIME",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFF64748B), // Slate 500
                            letterSpacing = 1.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = if (totalHours > 0) "$totalHours" else "$totalMinutes",
                                style = MaterialTheme.typography.displayLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = if (totalHours > 0) "h ${totalMinutes}m" else " min",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFF10B981), // Emerald 500
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 12.dp, start = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Across ${todayUsages.size} active applications",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF94A3B8)
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Pause / Resume Toggle Row
                        Divider(color = Color(0xFF1E293B))
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0B0F19))
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                    contentDescription = "Pause",
                                    tint = if (isPaused) Color(0xFF10B981) else Color(0xFFF59E0B)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isPaused) "Resume Blocker" else "Pause Blocker",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Switch(
                                checked = !isPaused,
                                onCheckedChange = { viewModel.togglePauseBlocking() },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF10B981),
                                    checkedTrackColor = Color(0xFF10B981).copy(alpha = 0.3f),
                                    uncheckedThumbColor = Color(0xFF94A3B8),
                                    uncheckedTrackColor = Color(0xFF334155)
                                )
                            )
                        }
                    }
                }
            }

            // Quick Service Control Button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            if (isServiceActive) {
                                BlockService.stopService(context)
                            } else {
                                BlockService.startService(context)
                            }
                            viewModel.refreshServiceState()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isServiceActive) Color(0xFF334155) else Color(0xFF10B981)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = if (isServiceActive) Icons.Default.PowerSettingsNew else Icons.Default.PowerSettingsNew,
                            contentDescription = "Toggle Service"
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isServiceActive) "Stop Service" else "Start Service",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = onNavigateToLimitSetter,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)), // Blue 600
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Add Limit")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Block Limit", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // List Header: Active Block Rules
            item {
                Text(
                    text = "ACTIVE BLOCK LIMITS",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFF64748B),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            if (blockedApps.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(16.dp))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.LockOpen,
                                contentDescription = "No Block Limits",
                                tint = Color(0xFF475569),
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "No limits configured yet",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF64748B),
                                fontWeight = FontWeight.Medium
                            )
                            TextButton(onClick = onNavigateToLimitSetter) {
                                Text("Configure first app", color = Color(0xFF38BDF8))
                            }
                        }
                    }
                }
            } else {
                items(blockedApps) { app ->
                    val usage = todayUsages.find { it.packageName == app.packageName }
                    val usageSec = usage?.usageSeconds ?: 0
                    val usageMin = usageSec / 60
                    val progressPercent = if (app.limitMinutes > 0) {
                        (usageMin * 100) / app.limitMinutes
                    } else 100

                    // Dynamic progress color scheme
                    val progressColor = when {
                        progressPercent >= 100 -> Color(0xFFF43F5E) // Rose (Blocked)
                        progressPercent >= 75 -> Color(0xFFF59E0B)  // Amber (Nearing limit)
                        else -> Color(0xFF10B981)                   // Emerald (Safe)
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF131A2A)),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color(0xFF1E293B))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF475569)
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    // Strict Lock Toggle Icon
                                    IconButton(
                                        onClick = { viewModel.toggleStrictBlock(app) }
                                    ) {
                                        Icon(
                                            imageVector = if (app.isStrict) Icons.Default.Lock else Icons.Default.LockOpen,
                                            contentDescription = "Toggle Strict Mode",
                                            tint = if (app.isStrict) Color(0xFFF59E0B) else Color(0xFF64748B)
                                        )
                                    }

                                    IconButton(
                                        onClick = { viewModel.removeBlockRule(app.packageName) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete Rule",
                                            tint = Color(0xFFEF4444)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Used: ${usageMin}m",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF94A3B8),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Limit: ${app.limitMinutes}m",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF64748B)
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            LinearProgressIndicator(
                                progress = (progressPercent / 100f).coerceIn(0f, 1f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(100.dp)),
                                color = progressColor,
                                trackColor = Color(0xFF1E293B)
                            )
                        }
                    }
                }
            }

            // List Header: Other app usage tracked
            item {
                Text(
                    text = "ALL TODAY'S USAGE",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFF64748B),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }

            if (todayUsages.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "No active usage registered today.",
                            color = Color(0xFF475569),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            } else {
                items(todayUsages) { usage ->
                    // Exclude showing a duplicate full layout if it is already represented in Block Rules above
                    val isBlocked = blockedApps.any { it.packageName == usage.packageName }
                    if (!isBlocked) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A).copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFF1E293B).copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = usage.appName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = usage.packageName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF475569)
                                    )
                                }
                                Text(
                                    text = "${usage.usageSeconds / 60}m ${usage.usageSeconds % 60}s",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF10B981),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
