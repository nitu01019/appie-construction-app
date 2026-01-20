package com.relo.appie.presentation.ui.attendance

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.relo.appie.domain.model.AttendanceStatus
import com.relo.appie.domain.model.Worker
import com.relo.appie.presentation.components.rememberSmoothFlingBehavior
import com.relo.appie.util.Resource
import com.relo.appie.util.rememberHapticFeedback
import java.text.SimpleDateFormat
import java.util.*

// 🚀 Premium easing for smooth animations
private val SmoothEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

// Theme colors - consistent with app
private val DeepNavy = Color(0xFF1A1B4B)
private val AccentGreen = Color(0xFF4CAF50)
private val AccentOrange = Color(0xFFFF9800)
private val AccentRed = Color(0xFFF44336)
private val CardBg = Color(0xFFF8F9FA)
private val TextGray = Color(0xFF6B7280)

/**
 * Attendance Screen - Redesigned with live stats and companion cards
 * Shows: Companion count, Check-in count, Check-out count, Live companion cards
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    onNavigateBack: () -> Unit,
    viewModel: AttendanceViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    
    // Camera & Location simulation state
    var showCamera by remember { mutableStateOf(false) }
    var actingForCheckIn by remember { mutableStateOf(true) } // true = checkin, false = checkout
    
    // In a real implementation, we would use accompanist-permissions and LocationServices
    // For now, we will Mock the capture call
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Daily Attendance") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, "Back")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center
        ) {
            when (val state = uiState) {
                is AttendanceUiState.Loading -> {
                    CircularProgressIndicator()
                }
                is AttendanceUiState.Error -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.Error, null, tint = MaterialTheme.colorScheme.error)
                        Text(state.message)
                        Button(onClick = { viewModel.loadTodayStatus() }) {
                            Text("Retry")
                        }
                    }
                }
                is AttendanceUiState.NotMarked -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        Text(
                            "Good Morning!",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Button(
                            onClick = {
                                actingForCheckIn = true
                                showCamera = true
                            },
                            modifier = Modifier
                                .size(200.dp)
                                .clip(CircleShape),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Filled.Login, null, modifier = Modifier.size(48.dp))
                                Text("CHECK IN", style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }
                is AttendanceUiState.CheckedIn -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        val checkInTime = state.attendance.checkInTime?.toDate()
                        Text(
                            "You are Checked In",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (checkInTime != null) {
                            Text(
                                "Since ${SimpleDateFormat("hh:mm a", Locale.getDefault()).format(checkInTime)}",
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        
                        Divider(modifier = Modifier.width(100.dp))
                        
                        Button(
                            onClick = {
                                actingForCheckIn = false
                                showCamera = true
                            },
                            modifier = Modifier
                                .size(160.dp)
                                .clip(CircleShape),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Filled.Logout, null, modifier = Modifier.size(32.dp))
                                Text("CHECK OUT", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
                is AttendanceUiState.CheckedOut -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(
                            Icons.Filled.CheckCircle, 
                            null, 
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(80.dp)
                        )
                        Text(
                            "Day Completed",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text("See you tomorrow!")
                        
                        // Summary card
                        Card(
                            modifier = Modifier.fillMaxWidth(0.8f)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Hours Worked: ${String.format("%.1f", state.attendance.regularHours)}")
                                Text("Status: ${state.attendance.status}")
                            }
                        }
                    }
                }
            }
        }
        
        // Mock Camera/Location Overlay
        if (showCamera) {
            AlertDialog(
                onDismissRequest = { showCamera = false },
                title = { Text(if (actingForCheckIn) "Selfie Check-In" else "Selfie Check-Out") },
                text = {
                    Text("In a real device, this would open CameraX view.\n\nSimulating capture...")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showCamera = false
                            if (actingForCheckIn) {
                                viewModel.performCheckIn("/mock/path/photo.jpg", 0.0, 0.0, "Mock Address")
                            } else {
                                viewModel.performCheckOut("/mock/path/photo.jpg", 0.0, 0.0, "Mock Address")
                            }
                        }
                    ) {
                        Text("Capture & Submit")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCamera = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

/**
 * Stats Row - Shows companion count, check-in, check-out counts
 */
@Suppress("UNUSED_PARAMETER")
@Composable
private fun AttendanceStatsRow(
    totalCompanions: Int,
    checkedIn: Int,
    checkedOut: Int,
    notMarked: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Outlined.People,
            label = "Total",
            count = totalCompanions,
            color = DeepNavy
        )
        StatCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Outlined.Login,
            label = "Checked In",
            count = checkedIn,
            color = AccentGreen
        )
        StatCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Outlined.Logout,
            label = "Checked Out",
            count = checkedOut,
            color = AccentOrange
        )
    }
}

@Composable
private fun StatCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    count: Int,
    color: Color
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextGray
            )
        }
    }
}

/**
 * Recent Activity Notification - Shows check-in/check-out notifications
 */
@Composable
private fun RecentActivityNotification(
    workerName: String,
    status: AttendanceStatus,
    time: com.google.firebase.Timestamp?,
    regularHours: Double,
    overtimeHours: Double,
    @Suppress("UNUSED_PARAMETER") photoUrl: String = "",
    address: String = ""
) {
    val timeString = time?.let { 
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(it.toDate()) 
    } ?: "Unknown time"
    
    val totalHours = regularHours + overtimeHours
    val durationText = when {
        status == AttendanceStatus.ABSENT -> "Absent"
        totalHours >= 8 -> "Full Day"
        totalHours >= 4 -> "Half Day"
        else -> "${String.format("%.1f", totalHours)}h"
    }
    
    val (statusIcon, statusColor, actionText) = when (status) {
        AttendanceStatus.PRESENT -> Triple(Icons.Default.CheckCircle, AccentGreen, "checked in")
        AttendanceStatus.HALF_DAY -> Triple(Icons.Outlined.Timelapse, AccentOrange, "half day")
        AttendanceStatus.ABSENT -> Triple(Icons.Outlined.Cancel, AccentRed, "marked absent")
        AttendanceStatus.CHECKED_IN -> Triple(Icons.Default.CheckCircle, AccentGreen, "checked in")
        AttendanceStatus.CHECKED_OUT -> Triple(Icons.Outlined.Logout, AccentOrange, "checked out")
    }
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = statusColor.copy(alpha = 0.1f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Status Icon
            Icon(
                imageVector = statusIcon,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(24.dp)
            )
            
            // Notification Text
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$workerName $actionText",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = DeepNavy
                )
                Text(
                    text = "at $timeString • $durationText",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextGray
                )
                if (address.isNotBlank()) {
                    Text(
                        text = address,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextGray,
                        maxLines = 1
                    )
                }
            }
            
            // Duration Badge
            Surface(
                color = statusColor.copy(alpha = 0.2f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = durationText,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = statusColor
                )
            }
        }
    }
}

/**
 * Companion Detail Dialog - Shows full details with photo, time, location
 */
@Composable
fun CompanionDetailDialog(
    worker: Worker,
    attendance: com.relo.appie.domain.model.Attendance,
    onDismiss: () -> Unit,
    onEditAttendance: () -> Unit
) {
    val timeString = attendance.markedAt?.let { 
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(it.toDate()) 
    } ?: "Unknown time"
    val dateString = attendance.date?.let { 
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(it.toDate()) 
    } ?: "Unknown date"
    
    val totalHours = attendance.regularHours + attendance.overtimeHours
    val statusColor = when (attendance.status) {
        AttendanceStatus.PRESENT -> AccentGreen
        AttendanceStatus.HALF_DAY -> AccentOrange
        AttendanceStatus.ABSENT -> AccentRed
        AttendanceStatus.CHECKED_IN -> AccentGreen
        AttendanceStatus.CHECKED_OUT -> AccentOrange
    }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { 
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Photo
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.LightGray),
                    contentAlignment = Alignment.Center
                ) {
                    val displayPhoto = if (attendance.checkInPhotoUrl.isNotBlank()) attendance.checkInPhotoUrl else worker.photo
                    if (displayPhoto.isNotBlank()) {
                        AsyncImage(
                            model = displayPhoto,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Column {
                    Text(worker.name, fontWeight = FontWeight.Bold)
                    Text(
                        worker.specialization.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextGray
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Status Badge
                Surface(
                    color = statusColor.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (attendance.status) {
                                AttendanceStatus.PRESENT -> "Full Day Present ✓"
                                AttendanceStatus.HALF_DAY -> "Half Day"
                                AttendanceStatus.ABSENT -> "Absent"
                                AttendanceStatus.CHECKED_IN -> "Checked In"
                                AttendanceStatus.CHECKED_OUT -> "Checked Out"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        )
                    }
                }
                
                // Details Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    DetailItem(
                        icon = Icons.Outlined.AccessTime,
                        label = "Check-in Time",
                        value = timeString
                    )
                    DetailItem(
                        icon = Icons.Outlined.CalendarToday,
                        label = "Date",
                        value = dateString
                    )
                }
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    DetailItem(
                        icon = Icons.Outlined.Timer,
                        label = "Hours Worked",
                        value = "${String.format("%.1f", totalHours)}h"
                    )
                    DetailItem(
                        icon = Icons.Outlined.AttachMoney,
                        label = "Wage",
                        value = "₹${String.format("%.0f", attendance.wageForDay)}"
                    )
                }
                
                // Address
                if (attendance.checkInAddress.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = TextGray,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = attendance.checkInAddress,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextGray
                        )
                    }
                }
                
                // Notes
                if (attendance.notes.isNotBlank()) {
                    Text(
                        text = "Notes: ${attendance.notes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextGray
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onEditAttendance,
                colors = ButtonDefaults.buttonColors(containerColor = DeepNavy)
            ) {
                Text("Edit Attendance")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun DetailItem(
    icon: ImageVector,
    label: String,
    value: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TextGray,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = DeepNavy
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextGray
        )
    }
}

/**
 * Companion Live Card - Shows photo, status, time, location
 */
@Composable
private fun CompanionLiveCard(
    companion: Worker,
    attendance: com.relo.appie.domain.model.Attendance?,
    onClick: () -> Unit
) {
    @Suppress("UNUSED_VARIABLE")
    val isCheckedIn = attendance?.status == AttendanceStatus.PRESENT || attendance?.status == AttendanceStatus.HALF_DAY
    val statusColor = when (attendance?.status) {
        AttendanceStatus.PRESENT -> AccentGreen
        AttendanceStatus.HALF_DAY -> AccentOrange
        AttendanceStatus.ABSENT -> AccentRed
        AttendanceStatus.CHECKED_IN -> AccentGreen
        AttendanceStatus.CHECKED_OUT -> AccentOrange
        null -> TextGray
    }
    val statusText = when (attendance?.status) {
        AttendanceStatus.PRESENT -> "Full Day ✓"
        AttendanceStatus.HALF_DAY -> "Half Day"
        AttendanceStatus.ABSENT -> "Absent"
        AttendanceStatus.CHECKED_IN -> "Checked In"
        AttendanceStatus.CHECKED_OUT -> "Checked Out"
        null -> "Not Marked"
    }
    
    // Calculate hours worked (if present)
    val hoursWorked = if (attendance != null) {
        attendance.regularHours + attendance.overtimeHours
    } else 0.0
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Profile Photo
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color.LightGray),
                contentAlignment = Alignment.Center
            ) {
                if (companion.photo.isNotBlank()) {
                    AsyncImage(
                        model = companion.photo,
                        contentDescription = "Profile",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
                
                // Status indicator dot
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(16.dp)
                        .background(statusColor, CircleShape)
                )
            }
            
            // Info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = companion.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = DeepNavy
                )
                Text(
                    text = companion.specialization.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextGray
                )
                if (attendance != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.AccessTime,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = TextGray
                        )
                        Text(
                            text = "${hoursWorked}h worked",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextGray
                        )
                    }
                }
            }
            
            // Status Badge
            Column(horizontalAlignment = Alignment.End) {
                Surface(
                    color = statusColor.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = statusText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                }
                if (attendance != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "₹${String.format("%.0f", attendance.wageForDay)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = DeepNavy
                    )
                }
            }
        }
    }
}

@Composable
fun DateHeader(
    selectedDate: Date,
    onDateClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onDateClick() },
        colors = CardDefaults.cardColors(containerColor = DeepNavy.copy(alpha = 0.1f)),
        shape = RoundedCornerShape(12.dp)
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
                    text = SimpleDateFormat("EEEE", Locale.getDefault()).format(selectedDate),
                    style = MaterialTheme.typography.bodyMedium,
                    color = DeepNavy
                )
                Text(
                    text = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(selectedDate),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = DeepNavy
                )
            }
            Icon(
                imageVector = Icons.Default.DateRange,
                contentDescription = "Change Date",
                tint = DeepNavy
            )
        }
    }
}

@Composable
fun CompanionAttendanceCard(
    companion: Worker,
    attendance: com.relo.appie.domain.model.Attendance?,
    onMarkAttendance: () -> Unit
) {
    // Redirect to new card
    CompanionLiveCard(
        companion = companion,
        attendance = attendance,
        onClick = onMarkAttendance
    )
}

@Composable
fun AttendanceStatusChip(status: AttendanceStatus) {
    val (color, text) = when (status) {
        AttendanceStatus.PRESENT -> Pair(AccentGreen, "Present")
        AttendanceStatus.ABSENT -> Pair(AccentRed, "Absent")
        AttendanceStatus.HALF_DAY -> Pair(AccentOrange, "Half Day")
        AttendanceStatus.CHECKED_IN -> Pair(AccentGreen, "Checked In")
        AttendanceStatus.CHECKED_OUT -> Pair(AccentOrange, "Checked Out")
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = color.copy(alpha = 0.2f)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = color,
            fontWeight = FontWeight.Bold
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarkAttendanceDialog(
    worker: Worker,
    onDismiss: () -> Unit,
    onConfirm: (String, AttendanceStatus, Double, Double, String) -> Unit
) {
    var projectId by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf(AttendanceStatus.PRESENT) }
    var regularHours by remember { mutableStateOf("8.0") }
    var overtimeHours by remember { mutableStateOf("0.0") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mark Attendance: ${worker.name}") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Project ID
                OutlinedTextField(
                    value = projectId,
                    onValueChange = { projectId = it },
                    label = { Text("Project ID") },
                    modifier = Modifier.fillMaxWidth()
                )

                // Status Selection
                Text("Status:", style = MaterialTheme.typography.bodyMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AttendanceStatus.entries.forEach { status ->
                        FilterChip(
                            selected = selectedStatus == status,
                            onClick = { selectedStatus = status },
                            label = { 
                                Text(
                                    text = when(status) {
                                        AttendanceStatus.PRESENT -> "Present"
                                        AttendanceStatus.HALF_DAY -> "Half"
                                        AttendanceStatus.ABSENT -> "Absent"
                                        AttendanceStatus.CHECKED_IN -> "In"
                                        AttendanceStatus.CHECKED_OUT -> "Out"
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                ) 
                            }
                        )
                    }
                }

                // Hours
                if (selectedStatus == AttendanceStatus.PRESENT) {
                    OutlinedTextField(
                        value = regularHours,
                        onValueChange = { regularHours = it },
                        label = { Text("Regular Hours") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    
                    OutlinedTextField(
                        value = overtimeHours,
                        onValueChange = { overtimeHours = it },
                        label = { Text("Overtime Hours") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Notes
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )

                // Wage Preview
                val wage = calculateWagePreview(
                    worker.dailyWage,
                    selectedStatus,
                    overtimeHours.toDoubleOrNull() ?: 0.0
                )
                Text(
                    text = "Wage for day: ₹${String.format("%.2f", wage)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = DeepNavy
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        projectId,
                        selectedStatus,
                        regularHours.toDoubleOrNull() ?: 8.0,
                        overtimeHours.toDoubleOrNull() ?: 0.0,
                        notes
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = DeepNavy)
            ) {
                Text("Mark Attendance")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun DatePickerDialog(
    selectedDate: Date,
    onDateSelected: (Date) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Date") },
        text = {
            Column {
                Text("Current: ${SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(selectedDate)}")
                Spacer(modifier = Modifier.height(16.dp))
                
                Button(
                    onClick = { onDateSelected(Date()) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = DeepNavy)
                ) {
                    Text("Today")
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Button(
                    onClick = {
                        val calendar = Calendar.getInstance()
                        calendar.time = selectedDate
                        calendar.add(Calendar.DAY_OF_MONTH, -1)
                        onDateSelected(calendar.time)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = DeepNavy)
                ) {
                    Text("Previous Day")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
fun EmptyState(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = TextGray
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = TextGray
            )
        }
    }
}

@Composable
fun ErrorState(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = AccentRed
        )
    }
}

private fun calculateWagePreview(
    dailyWage: Double,
    status: AttendanceStatus,
    overtimeHours: Double
): Double {
    return when (status) {
        AttendanceStatus.PRESENT -> {
            val hourlyRate = dailyWage / 8.0
            val overtimePay = overtimeHours * hourlyRate * 1.5
            dailyWage + overtimePay
        }
        AttendanceStatus.HALF_DAY -> dailyWage * 0.5
        AttendanceStatus.ABSENT -> 0.0
        AttendanceStatus.CHECKED_IN -> 0.0
        AttendanceStatus.CHECKED_OUT -> 0.0
    }
}
