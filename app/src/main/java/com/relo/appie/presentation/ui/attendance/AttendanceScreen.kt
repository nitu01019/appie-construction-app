package com.relo.appie.presentation.ui.attendance

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.domain.model.AttendanceStatus
import com.relo.appie.domain.model.Worker
import com.relo.appie.util.Resource
import java.text.SimpleDateFormat
import java.util.*

/**
 * Attendance Screen - Mark daily attendance with wage calculation
 * PRD Feature 4.3: Mark Attendance
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    onNavigateBack: () -> Unit,
    viewModel: AttendanceViewModel = hiltViewModel()
) {
    val workersState by viewModel.workersState.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val markAttendanceState by viewModel.markAttendanceState.collectAsStateWithLifecycle()
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
    
    var showDatePicker by remember { mutableStateOf(false) }
    var selectedWorker by remember { mutableStateOf<Worker?>(null) }
    var showMarkDialog by remember { mutableStateOf(false) }

    // Show success/error messages
    LaunchedEffect(markAttendanceState) {
        markAttendanceState?.let { state ->
            when (state) {
                is Resource.Success -> {
                    viewModel.resetMarkAttendanceState()
                }
                is Resource.Error -> {
                    // Error handled in UI
                }
                else -> {}
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mark Attendance") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showDatePicker = true }) {
                        Icon(Icons.Default.DateRange, "Select Date")
                    }
                    IconButton(onClick = { viewModel.loadAttendanceForDate(selectedDate) }) {
                        Icon(Icons.Default.Refresh, "Refresh")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Date Display
            DateHeader(
                selectedDate = selectedDate,
                onDateClick = { showDatePicker = true }
            )

            // Workers List
            when (workersState) {
                is Resource.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                is Resource.Success -> {
                    val workers = (workersState as Resource.Success<List<Worker>>).data ?: emptyList()
                    
                    if (workers.isEmpty()) {
                        EmptyState("No workers found. Add workers first.")
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(workers) { worker ->
                                WorkerAttendanceCard(
                                    worker = worker,
                                    attendance = viewModel.getWorkerAttendanceStatus(worker.workerId),
                                    onMarkAttendance = {
                                        selectedWorker = worker
                                        showMarkDialog = true
                                    }
                                )
                            }
                        }
                    }
                }
                is Resource.Error -> {
                    ErrorState((workersState as Resource.Error).message ?: "Failed to load workers")
                }
            }
        }

        // Mark Attendance Dialog
        if (showMarkDialog && selectedWorker != null) {
            MarkAttendanceDialog(
                worker = selectedWorker!!,
                onDismiss = { showMarkDialog = false },
                onConfirm = { projectId, status, regularHours, overtimeHours, notes ->
                    viewModel.markAttendance(
                        selectedWorker!!,
                        projectId,
                        status,
                        regularHours,
                        overtimeHours,
                        notes
                    )
                    showMarkDialog = false
                }
            )
        }

        // Date Picker (simplified - you can use Material3 DatePicker in production)
        if (showDatePicker) {
            DatePickerDialog(
                selectedDate = selectedDate,
                onDateSelected = { date ->
                    viewModel.loadAttendanceForDate(date)
                    showDatePicker = false
                },
                onDismiss = { showDatePicker = false }
            )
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
            .padding(16.dp)
            .clickable { onDateClick() },
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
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
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(selectedDate),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Icon(
                imageVector = Icons.Default.DateRange,
                contentDescription = "Change Date",
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
fun WorkerAttendanceCard(
    worker: Worker,
    attendance: com.relo.appie.domain.model.Attendance?,
    onMarkAttendance: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = worker.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = worker.specialization.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Daily Wage: ₹${String.format("%.2f", worker.dailyWage)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                
                if (attendance != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    AttendanceStatusChip(attendance.status)
                    Text(
                        text = "Wage: ₹${String.format("%.2f", attendance.wageForDay)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            if (attendance == null) {
                Button(onClick = onMarkAttendance) {
                    Text("Mark")
                }
            } else {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Marked",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun AttendanceStatusChip(status: AttendanceStatus) {
    val (color, text) = when (status) {
        AttendanceStatus.PRESENT -> Pair(Color(0xFF4CAF50), "Present")
        AttendanceStatus.ABSENT -> Pair(Color(0xFFF44336), "Absent")
        AttendanceStatus.HALF_DAY -> Pair(Color(0xFFFF9800), "Half Day")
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AttendanceStatus.values().forEach { status ->
                        FilterChip(
                            selected = selectedStatus == status,
                            onClick = { selectedStatus = status },
                            label = { Text(status.name.replace("_", " ")) }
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
                    color = MaterialTheme.colorScheme.primary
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
                }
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
    // Simplified date picker - in production use Material3 DatePicker
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Date") },
        text = {
            Column {
                Text("Current: ${SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(selectedDate)}")
                Spacer(modifier = Modifier.height(16.dp))
                
                Button(
                    onClick = { onDateSelected(Date()) },
                    modifier = Modifier.fillMaxWidth()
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
                    modifier = Modifier.fillMaxWidth()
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
        modifier = Modifier.fillMaxSize(),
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
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ErrorState(message: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error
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
    }
}
