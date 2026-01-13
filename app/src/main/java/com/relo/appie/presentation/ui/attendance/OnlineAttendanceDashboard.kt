package com.relo.appie.presentation.ui.attendance

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.domain.model.UiState
import java.text.SimpleDateFormat
import java.util.*
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale

// Online Attendance Colors
private val StatusGreen = Color(0xFF22C55E)
private val StatusAmber = Color(0xFFF59E0B)
private val StatusRed = Color(0xFFEF4444)
private val StatusGray = Color(0xFF9CA3AF)
private val CardWhite = Color.White
private val BackgroundGray = Color(0xFFF8FAFC)

/**
 * Online Attendance Dashboard for Contractor
 * Displays real-time attendance status from Companions
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnlineAttendanceDashboard(
    onNavigateBack: () -> Unit,
    onCompanionClick: (String) -> Unit = {},
    viewModel: OnlineAttendanceViewModel = hiltViewModel()
) {
    val companionsState by viewModel.companionsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    
    val today = remember {
        SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()).format(Date())
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Column {
                        Text("Attendance", fontWeight = FontWeight.Bold)
                        Text(today, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(Icons.Default.Refresh, "Refresh")
                    }
                }
            )
        },
        containerColor = BackgroundGray
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Summary Header
            item {
            AttendanceSummaryCard(
                    totalCompanions = (companionsState as? UiState.Success)?.data?.size ?: 0,
                    checkedIn = (companionsState as? UiState.Success)?.data?.count { 
                        it.attendanceStatus == "CHECKED_IN" 
                    } ?: 0,
                    checkedOut = (companionsState as? UiState.Success)?.data?.count { 
                        it.attendanceStatus == "CHECKED_OUT" || it.attendanceStatus == "FULL_DAY" || it.attendanceStatus == "HALF_DAY"
                    } ?: 0,
                    absent = (companionsState as? UiState.Success)?.data?.count {
                        it.attendanceStatus == "ABSENT"
                    } ?: 0
                )
            }
            
            // Section Header
            item {
                Text(
                    "Companions",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            
            // Companions List
            when (val state = companionsState) {
                is UiState.Loading -> {
                    item {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Success -> {
                    val companions = state.data
                    if (companions.isEmpty()) {
                        item {
                            EmptyStateCard("No companions added yet")
                        }
                    } else {
                        items(companions) { companion ->
                            CompanionAttendanceCard(
                                name = companion.name,
                                status = companion.attendanceStatus,
                                checkInTime = companion.checkInTime,
                                checkOutTime = companion.checkOutTime,
                                photoUrl = companion.photoUrl,
                                onClick = { onCompanionClick(companion.companionId) }
                            )
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        EmptyStateCard("Error loading companions: ${state.message}")
                    }
                }
                else -> {
                    item {
                        EmptyStateCard("No companions found")
                    }
                }
            }
            
            // Recent Activity Section
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    "Recent Activity",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            
            when (val state = notificationsState) {
                is UiState.Success -> {
                    val notifications = state.data
                    if (notifications.isEmpty()) {
                        item {
                            EmptyStateCard("No attendance activity yet")
                        }
                    } else {
                        items(notifications.take(5)) { notification ->
                            ActivityNotificationCard(
                                companionName = notification.companionName,
                                action = notification.action,
                                time = notification.time,
                                photoUrl = notification.photoUrl
                            )
                        }
                    }
                }
                else -> {
                    item {
                        EmptyStateCard("No attendance activity yet")
                    }
                }
            }
        }
    }
}

@Composable
fun AttendanceSummaryCard(
    totalCompanions: Int,
    checkedIn: Int,
    checkedOut: Int,
    absent: Int = 0
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            SummaryItem("Total", totalCompanions.toString(), StatusGray)
            SummaryItem("Checked In", checkedIn.toString(), StatusGreen)
            SummaryItem("Completed", checkedOut.toString(), StatusAmber)
            if (absent > 0) {
                SummaryItem("Absent", absent.toString(), StatusRed)
            }
        }
    }
}

@Composable
fun SummaryItem(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = Color.Gray
        )
    }
}

@Composable
fun CompanionAttendanceCard(
    name: String,
    status: String,
    checkInTime: String?,
    checkOutTime: String?,
    photoUrl: String?,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Avatar
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE5E7EB)),
                contentAlignment = Alignment.Center
            ) {
                if (!photoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = photoUrl,
                        contentDescription = "Profile Photo",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Text(
                        name.firstOrNull()?.uppercase() ?: "?",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }
            }
            
            Spacer(modifier = Modifier.width(12.dp))
            
            // Name and Time
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    name,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                )
                
                val timeText = when (status) {
                    "CHECKED_IN" -> "In: $checkInTime"
                    "CHECKED_OUT" -> "Out: $checkOutTime"
                    else -> "No activity"
                }
                
                Text(
                    timeText,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )
            }
            
            // Status Badge
            AttendanceStatusBadge(status)
        }
    }
}

@Composable
fun AttendanceStatusBadge(status: String) {
    val (text, bgColor, textColor) = when (status) {
        "CHECKED_IN" -> Triple("CHECKED IN", StatusGreen.copy(alpha = 0.15f), StatusGreen)
        "CHECKED_OUT" -> Triple("COMPLETED", StatusAmber.copy(alpha = 0.15f), StatusAmber)
        "FULL_DAY" -> Triple("🟢 FULL DAY", StatusGreen.copy(alpha = 0.15f), StatusGreen)
        "HALF_DAY" -> Triple("🟠 HALF DAY", StatusAmber.copy(alpha = 0.15f), StatusAmber)
        "ABSENT" -> Triple("🔴 ABSENT", StatusRed.copy(alpha = 0.15f), StatusRed)
        else -> Triple("NOT MARKED", StatusGray.copy(alpha = 0.15f), StatusGray)
    }
    
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(16.dp)
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
    }
}

@Composable
fun ActivityNotificationCard(
    companionName: String,
    action: String,
    time: String,
    @Suppress("UNUSED_PARAMETER") photoUrl: String?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon
            val (icon, iconColor) = when {
                action.contains("in", ignoreCase = true) -> 
                    Pair(Icons.Default.Login, StatusGreen)
                else -> 
                    Pair(Icons.Default.Logout, StatusAmber)
            }
            
            Icon(
                icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(24.dp)
            )
            
            Spacer(modifier = Modifier.width(12.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "$companionName $action",
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp
                )
                Text(
                    time,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )
            }
        }
    }
}

@Composable
fun EmptyStateCard(message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CardWhite)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                message,
                color = Color.Gray,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
