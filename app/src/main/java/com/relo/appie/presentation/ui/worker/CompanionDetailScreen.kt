package com.relo.appie.presentation.ui.worker

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.domain.model.Attendance
import com.relo.appie.domain.model.AttendanceStatus
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.Worker
import com.relo.appie.presentation.theme.*
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompanionDetailScreen(
    companionId: String,
    onNavigateBack: () -> Unit,
    viewModel: WorkerViewModel = hiltViewModel()
) {
    // Safety check for empty companionId
    if (companionId.isBlank()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Error") },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Error,
                        contentDescription = null,
                        tint = Color.Red,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Invalid companion ID", color = Color.Red)
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = onNavigateBack) {
                        Text("Go Back")
                    }
                }
            }
        }
        return
    }
    
    val companionState by viewModel.workerDetailState.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val summaryState by viewModel.summaryState.collectAsStateWithLifecycle()
    
    LaunchedEffect(companionId) {
        viewModel.loadWorkerDetail(companionId)
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Companion Details") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.loadWorkerDetail(companionId) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        }
    ) { paddingValues ->
        when (companionState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    com.relo.appie.presentation.components.InlineLoading()
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text((companionState as UiState.Error).message)
                }
            }
            is UiState.Success -> {
                val companion = (companionState as UiState.Success).data
                
                // Safety: check if companion data is null
                // companion is guaranteed non-null by UiState.Success type
                
                val summary = (summaryState as? UiState.Success)?.data ?: emptyMap()
                val attendanceList = (attendanceState as? UiState.Success)?.data ?: emptyList()
                
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // Profile Header
                    item {
                        CompanionProfileHeader(companion)
                    }
                    
                    // Stats Grid
                    item {
                        CompanionStatsGrid(summary)
                    }
                    
                    // Contact Info
                    item {
                        ContactInfoSection(companion)
                    }
                    
                    // Attendance History Header
                    item {
                        Text(
                            text = "Recent Attendance",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    
                    // Attendance List
                    if (attendanceList.isEmpty()) {
                        item {
                            Text(
                                "No attendance records found",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    } else {
                        items(attendanceList.take(10)) { attendance ->
                            AttendanceRecordCard(attendance)
                        }
                    }
                    
                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
            else -> {
                // Empty or other state - show placeholder
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Loading companion details...", color = Color.Gray)
                }
            }
        }
    }
}

@Composable
fun CompanionProfileHeader(companion: Worker) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = DeepNavy)
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Placeholder Avatar
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(Lavender),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = companion.name.firstOrNull()?.uppercase() ?: "?",
                    style = MaterialTheme.typography.headlineLarge,
                    color = DeepPurple,
                    fontWeight = FontWeight.Bold
                )
            }
            
            Column {
                Text(
                    text = companion.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = companion.specialization.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = Parchment
                )
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = PetalFrost.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = "Wage: ₹${companion.dailyWage}/day",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        color = PetalFrost,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun CompanionStatsGrid(summary: Map<String, Any>) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatBox(
            label = "Days Worked",
            value = summary["totalDays"]?.toString() ?: "0",
            icon = Icons.Default.Event,
            modifier = Modifier.weight(1f),
            color = DeepPurple
        )
        StatBox(
            label = "Total Earned",
            value = "₹${(summary["totalWages"] as? Double)?.toInt() ?: 0}",
            icon = Icons.Default.Payments,
            modifier = Modifier.weight(1f),
            color = Success
        )
    }
}

@Composable
fun StatBox(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    color: Color
) {
    Card(
        modifier = modifier,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ContactInfoSection(companion: Worker) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ContactItem(Icons.Default.Phone, "Phone", companion.phone)
            ContactItem(Icons.Default.LocationOn, "Address", companion.address)
            ContactItem(Icons.Default.Badge, "ID Proof", "${companion.idProofType.name}: ${companion.idProofNumber}")
            ContactItem(Icons.Default.Warning, "Emergency", companion.emergencyContact)
        }
    }
}

@Composable
fun ContactItem(icon: ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        Column {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = value.ifBlank { "Not provided" }, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun AttendanceRecordCard(attendance: Attendance) {
    val dateStr = attendance.date?.toDate()?.let { 
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(it) 
    } ?: "Unknown Date"
    
    val checkInTimeStr = attendance.checkInTime?.toDate()?.let {
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(it)
    } ?: ""
    
    val checkOutTimeStr = attendance.checkOutTime?.toDate()?.let {
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(it)
    } ?: ""
    
    val photoUrl = attendance.checkInPhotoUrl.ifEmpty { attendance.checkOutPhotoUrl }
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Photo Preview (if available)
            if (photoUrl.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Gray.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.foundation.Image(
                        painter = coil.compose.rememberAsyncImagePainter(
                            model = photoUrl,
                            error = coil.compose.rememberAsyncImagePainter(model = android.R.drawable.ic_menu_camera)
                        ),
                        contentDescription = "Attendance Photo",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                }
            }
            
            // Details Column
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Date and Status
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = dateStr, 
                        style = MaterialTheme.typography.bodyMedium, 
                        fontWeight = FontWeight.Bold
                    )
                    StatusBadge(attendance.status)
                }
                
                // Check-in/out times
                if (checkInTimeStr.isNotEmpty() || checkOutTimeStr.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (checkInTimeStr.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Login,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = Color(0xFF2E7D32)
                                )
                                Text(
                                    text = checkInTimeStr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF2E7D32)
                                )
                            }
                        }
                        if (checkOutTimeStr.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Logout,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = Color(0xFFE65100)
                                )
                                Text(
                                    text = checkOutTimeStr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFE65100)
                                )
                            }
                        }
                    }
                }
                
                // Address (if available)
                val address = attendance.checkInAddress.ifEmpty { attendance.checkOutAddress }
                if (address.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = address,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                
                // Earnings
                if (attendance.wageForDay > 0) {
                    Text(
                        text = "₹${attendance.wageForDay.toInt()}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2E7D32)
                    )
                }
            }
        }
    }
}

@Composable
fun StatusBadge(status: AttendanceStatus) {
    val color = when (status) {
        AttendanceStatus.PRESENT -> Success
        AttendanceStatus.ABSENT -> Error
        AttendanceStatus.HALF_DAY -> Warning
        AttendanceStatus.CHECKED_IN -> Success
        AttendanceStatus.CHECKED_OUT -> Warning
    }
    
    Surface(
        color = color.copy(alpha = 0.1f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = status.name,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
