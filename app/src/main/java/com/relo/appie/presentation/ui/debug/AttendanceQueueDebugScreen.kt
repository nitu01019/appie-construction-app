package com.relo.appie.presentation.ui.debug

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.relo.appie.data.local.entity.AttendanceQueueEntity
import com.relo.appie.data.local.entity.AttendanceType
import com.relo.appie.data.local.entity.QueueStatus
import com.relo.appie.data.network.NetworkType
import com.relo.appie.presentation.viewmodel.AttendanceQueueDebugViewModel
import java.text.SimpleDateFormat
import java.util.*

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * ATTENDANCE QUEUE DEBUG SCREEN
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Debug UI for monitoring and managing the attendance queue system.
 * 
 * Features:
 * - Real-time queue statistics with visual indicators
 * - Network connectivity status
 * - Live list of all queue items
 * - Filter by status (Pending, Processing, Synced, Failed)
 * - Manual sync trigger
 * - Queue cleanup controls
 * 
 * Access: Settings → Debug → Attendance Queue
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceQueueDebugScreen(
    onNavigateBack: () -> Unit,
    viewModel: AttendanceQueueDebugViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val isConnected by viewModel.isConnected.collectAsState()
    val networkType by viewModel.networkType.collectAsState()
    val isProcessing by viewModel.isProcessing.collectAsState()
    
    var showClearAllDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🔧 Queue Debug")
                        Spacer(modifier = Modifier.width(8.dp))
                        // Live indicator
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isProcessing) Color(0xFFFF9800)
                                    else if (isConnected) Color(0xFF4CAF50)
                                    else Color(0xFFF44336)
                                )
                        )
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
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF1A1A2E)
                )
            )
        },
        containerColor = Color(0xFF0F0F1A)
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Network Status Card
            item {
                NetworkStatusCard(
                    isConnected = isConnected,
                    networkType = networkType,
                    isProcessing = isProcessing
                )
            }
            
            // Statistics Cards
            item {
                StatisticsSection(
                    pending = uiState.stats.pending,
                    processing = uiState.stats.processing,
                    synced = uiState.stats.synced,
                    failed = uiState.stats.failed,
                    selectedFilter = uiState.selectedFilter,
                    onFilterSelect = { viewModel.filterByStatus(it) }
                )
            }
            
            // Action Buttons
            item {
                val context = androidx.compose.ui.platform.LocalContext.current
                ActionButtonsSection(
                    isSyncing = uiState.isSyncing,
                    isConnected = isConnected,
                    pendingCount = uiState.stats.pending,
                    failedCount = uiState.stats.failed,
                    syncedCount = uiState.stats.synced,
                    totalCount = uiState.queueItems.size,
                    onForceSyncClick = { viewModel.forceSyncNow() },
                    onRetryFailedClick = { viewModel.retryFailedItems() },
                    onClearSyncedClick = { viewModel.clearSyncedItems() },
                    onClearAllClick = { showClearAllDialog = true },
                    onExportClick = {
                        val filePath = viewModel.exportQueueData()
                        if (filePath != null) {
                            android.widget.Toast.makeText(
                                context,
                                "Exported to: $filePath",
                                android.widget.Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    onSimulateClick = { viewModel.simulateQueueEntries(10, true) }
                )
            }
            
            // Queue Items Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Queue Items (${uiState.queueItems.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    
                    if (uiState.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF6C63FF)
                        )
                    }
                }
            }
            
            // Queue Items List
            if (uiState.queueItems.isEmpty() && !uiState.isLoading) {
                item {
                    EmptyQueueCard()
                }
            } else {
                items(uiState.queueItems, key = { it.queueId }) { item ->
                    QueueItemCard(item = item)
                }
            }
            
            // Error Message
            if (uiState.error != null) {
                item {
                    ErrorCard(error = uiState.error!!)
                }
            }
            
            // Bottom spacing
            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
    }
    
    // Clear All Confirmation Dialog
    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = { Text("⚠️ Clear All Items?") },
            text = { 
                Text(
                    "This will delete ALL queue items including pending ones. " +
                    "Unsent attendance records will be lost!\n\n" +
                    "This action cannot be undone."
                ) 
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAllItems()
                        showClearAllDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.Red)
                ) {
                    Text("DELETE ALL")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllDialog = false }) {
                    Text("Cancel")
                }
            },
            containerColor = Color(0xFF1A1A2E)
        )
    }
}

/**
 * Network connectivity status card
 */
@Composable
private fun NetworkStatusCard(
    isConnected: Boolean,
    networkType: NetworkType,
    isProcessing: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isConnected) Color(0xFF1B3B2F) else Color(0xFF3B1B1B)
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isConnected) Icons.Default.Wifi else Icons.Default.WifiOff,
                    contentDescription = null,
                    tint = if (isConnected) Color(0xFF4CAF50) else Color(0xFFF44336),
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (isConnected) "Connected" else "Offline",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when (networkType) {
                            NetworkType.WIFI -> "WiFi Network"
                            NetworkType.CELLULAR -> "Mobile Data"
                            NetworkType.NONE -> "No Connection"
                            else -> "Unknown"
                        },
                        color = Color.Gray,
                        fontSize = 12.sp
                    )
                }
            }
            
            if (isProcessing) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFFFF9800)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Syncing...",
                        color = Color(0xFFFF9800),
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

/**
 * Statistics section with filter chips
 */
@Composable
private fun StatisticsSection(
    pending: Int,
    processing: Int,
    synced: Int,
    failed: Int,
    selectedFilter: QueueStatus?,
    onFilterSelect: (QueueStatus?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Queue Statistics",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatCard(
                modifier = Modifier.weight(1f),
                label = "Pending",
                count = pending,
                color = Color(0xFFFF9800),
                emoji = "🕐",
                isSelected = selectedFilter == QueueStatus.PENDING,
                onClick = { 
                    onFilterSelect(if (selectedFilter == QueueStatus.PENDING) null else QueueStatus.PENDING) 
                }
            )
            StatCard(
                modifier = Modifier.weight(1f),
                label = "Processing",
                count = processing,
                color = Color(0xFF2196F3),
                emoji = "⏳",
                isSelected = selectedFilter == QueueStatus.PROCESSING,
                onClick = { 
                    onFilterSelect(if (selectedFilter == QueueStatus.PROCESSING) null else QueueStatus.PROCESSING) 
                }
            )
        }
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatCard(
                modifier = Modifier.weight(1f),
                label = "Synced",
                count = synced,
                color = Color(0xFF4CAF50),
                emoji = "✓",
                isSelected = selectedFilter == QueueStatus.SYNCED,
                onClick = { 
                    onFilterSelect(if (selectedFilter == QueueStatus.SYNCED) null else QueueStatus.SYNCED) 
                }
            )
            StatCard(
                modifier = Modifier.weight(1f),
                label = "Failed",
                count = failed,
                color = Color(0xFFF44336),
                emoji = "❌",
                isSelected = selectedFilter == QueueStatus.FAILED,
                onClick = { 
                    onFilterSelect(if (selectedFilter == QueueStatus.FAILED) null else QueueStatus.FAILED) 
                }
            )
        }
    }
}

/**
 * Individual statistic card (clickable for filtering)
 */
@Composable
private fun StatCard(
    modifier: Modifier = Modifier,
    label: String,
    count: Int,
    color: Color,
    emoji: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) color.copy(alpha = 0.3f) else Color(0xFF1A1A2E),
        label = "bgColor"
    )
    
    Card(
        modifier = modifier
            .clickable(onClick = onClick)
            .then(
                if (isSelected) Modifier.border(2.dp, color, RoundedCornerShape(12.dp))
                else Modifier
            ),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = emoji, fontSize = 24.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = count.toString(),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Text(
                text = label,
                fontSize = 12.sp,
                color = Color.Gray
            )
        }
    }
}

/**
 * Action buttons section
 */
@Composable
private fun ActionButtonsSection(
    isSyncing: Boolean,
    isConnected: Boolean,
    pendingCount: Int,
    failedCount: Int,
    syncedCount: Int,
    totalCount: Int = 0,
    onForceSyncClick: () -> Unit,
    onRetryFailedClick: () -> Unit,
    onClearSyncedClick: () -> Unit,
    onClearAllClick: () -> Unit,
    onExportClick: () -> Unit = {},
    onSimulateClick: () -> Unit = {}
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Actions",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Force Sync Button
            Button(
                onClick = onForceSyncClick,
                enabled = isConnected && pendingCount > 0 && !isSyncing,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF6C63FF),
                    disabledContainerColor = Color(0xFF2A2A3E)
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                } else {
                    Icon(Icons.Default.Sync, null, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text("Force Sync", fontSize = 12.sp)
            }
            
            // Retry Failed Button
            Button(
                onClick = onRetryFailedClick,
                enabled = failedCount > 0 && !isSyncing,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFF9800),
                    disabledContainerColor = Color(0xFF2A2A3E)
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(Icons.Default.Replay, null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Retry Failed", fontSize = 12.sp)
            }
        }
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Clear Synced Button
            OutlinedButton(
                onClick = onClearSyncedClick,
                enabled = syncedCount > 0,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = Color(0xFF4CAF50),
                    disabledContentColor = Color.Gray
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(Icons.Default.CleaningServices, null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Clear Synced", fontSize = 12.sp)
            }
            
            // Clear All Button (Danger)
            OutlinedButton(
                onClick = onClearAllClick,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = Color(0xFFF44336)
                ),
                border = ButtonDefaults.outlinedButtonBorder.copy(
                    brush = androidx.compose.ui.graphics.SolidColor(Color(0xFFF44336))
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(Icons.Default.DeleteForever, null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Clear All", fontSize = 12.sp)
            }
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        // Debug Tools Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Export Button
            Button(
                onClick = onExportClick,
                enabled = totalCount > 0,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF9C27B0),
                    disabledContainerColor = Color(0xFF2A2A3E)
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Export JSON", fontSize = 12.sp)
            }
            
            // Simulate Button
            Button(
                onClick = onSimulateClick,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF00BCD4)
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(Icons.Default.Science, null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Simulate", fontSize = 12.sp)
            }
        }
    }
}

/**
 * Individual queue item card
 */
@Composable
private fun QueueItemCard(item: AttendanceQueueEntity) {
    var isExpanded by remember { mutableStateOf(false) }
    val dateFormat = remember { SimpleDateFormat("MMM dd, HH:mm:ss", Locale.getDefault()) }
    
    val statusColor = when (item.status) {
        QueueStatus.PENDING -> Color(0xFFFF9800)
        QueueStatus.PROCESSING -> Color(0xFF2196F3)
        QueueStatus.SYNCED -> Color(0xFF4CAF50)
        QueueStatus.FAILED -> Color(0xFFF44336)
    }
    
    val typeEmoji = if (item.type == AttendanceType.CHECK_IN) "📥" else "📤"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { isExpanded = !isExpanded },
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A2E)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = typeEmoji, fontSize = 20.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = item.companionName.ifEmpty { "Unknown" },
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.type.name.replace("_", " "),
                            color = Color.Gray,
                            fontSize = 12.sp
                        )
                    }
                }
                
                // Status Badge
                Surface(
                    color = statusColor.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = item.status.name,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Basic Info
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "📅 ${item.dateString}",
                    color = Color.Gray,
                    fontSize = 12.sp
                )
                Text(
                    text = "🕐 ${item.formattedTime.ifEmpty { dateFormat.format(Date(item.timestamp)) }}",
                    color = Color.Gray,
                    fontSize = 12.sp
                )
            }
            
            // Expanded Details
            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    Divider(color = Color(0xFF2A2A3E))
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Queue ID
                    DebugInfoRow(
                        label = "Queue ID",
                        value = item.queueId,
                        isMono = true
                    )
                    
                    // Companion ID
                    DebugInfoRow(
                        label = "Companion ID",
                        value = item.companionId,
                        isMono = true
                    )
                    
                    // Contractor ID
                    DebugInfoRow(
                        label = "Contractor ID",
                        value = item.contractorId,
                        isMono = true
                    )
                    
                    // Location
                    if (item.latitude != 0.0 || item.longitude != 0.0) {
                        DebugInfoRow(
                            label = "Location",
                            value = "${item.latitude.format(6)}, ${item.longitude.format(6)}"
                        )
                    }
                    
                    // Address
                    if (item.address.isNotEmpty()) {
                        DebugInfoRow(
                            label = "Address",
                            value = item.address
                        )
                    }
                    
                    // Retry Count (if failed)
                    if (item.status == QueueStatus.FAILED) {
                        DebugInfoRow(
                            label = "Retry Count",
                            value = "${item.retryCount}/5",
                            valueColor = Color(0xFFFF9800)
                        )
                        
                        // Error Message
                        if (item.lastError != null) {
                            DebugInfoRow(
                                label = "Last Error",
                                value = item.lastError,
                                valueColor = Color(0xFFF44336)
                            )
                        }
                    }
                    
                    // Check-out specific fields
                    if (item.type == AttendanceType.CHECK_OUT) {
                        DebugInfoRow(
                            label = "Hours Worked",
                            value = "${item.hoursWorked.format(2)} hrs"
                        )
                        DebugInfoRow(
                            label = "Classification",
                            value = item.classification.ifEmpty { "N/A" }
                        )
                        DebugInfoRow(
                            label = "Earnings",
                            value = "₹${item.todayEarnings.format(0)}"
                        )
                    }
                    
                    // Photo URLs
                    if (item.localPhotoUri.isNotEmpty()) {
                        DebugInfoRow(
                            label = "Local Photo",
                            value = item.localPhotoUri,
                            isMono = true
                        )
                    }
                    if (item.uploadedPhotoUrl.isNotEmpty()) {
                        DebugInfoRow(
                            label = "Uploaded URL",
                            value = item.uploadedPhotoUrl.take(50) + "...",
                            isMono = true
                        )
                    }
                    
                    // Firestore IDs (if synced)
                    if (item.firestoreAttendanceId != null) {
                        DebugInfoRow(
                            label = "Firestore ID",
                            value = item.firestoreAttendanceId,
                            isMono = true,
                            valueColor = Color(0xFF4CAF50)
                        )
                    }
                    
                    // Timestamps
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Created: ${dateFormat.format(Date(item.createdAt))}",
                        color = Color.Gray,
                        fontSize = 10.sp
                    )
                    if (item.processedAt != null) {
                        Text(
                            text = "Processed: ${dateFormat.format(Date(item.processedAt))}",
                            color = Color.Gray,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
    }
}

/**
 * Debug info row for expanded details
 */
@Composable
private fun DebugInfoRow(
    label: String,
    value: String,
    isMono: Boolean = false,
    valueColor: Color = Color.White
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = Color.Gray,
            fontSize = 12.sp,
            modifier = Modifier.weight(0.4f)
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 12.sp,
            fontFamily = if (isMono) FontFamily.Monospace else FontFamily.Default,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.6f)
        )
    }
}

/**
 * Empty queue placeholder
 */
@Composable
private fun EmptyQueueCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A2E)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = "📭", fontSize = 48.sp)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Queue is Empty",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            Text(
                text = "No attendance records in the queue",
                color = Color.Gray,
                fontSize = 14.sp
            )
        }
    }
}

/**
 * Error message card
 */
@Composable
private fun ErrorCard(error: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF3B1B1B)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Error,
                contentDescription = null,
                tint = Color(0xFFF44336)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = error,
                color = Color(0xFFF44336),
                fontSize = 14.sp
            )
        }
    }
}

// Extension function for formatting doubles
private fun Double.format(digits: Int) = "%.${digits}f".format(this)
