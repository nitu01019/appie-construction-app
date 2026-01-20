package com.relo.appie.presentation.components.notification

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.relo.appie.domain.model.notification.SnoozeDuration
import java.text.SimpleDateFormat
import java.util.*

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * SNOOZE BOTTOM SHEET - Snooze Duration Selection
 * ═══════════════════════════════════════════════════════════════════════════════
 */

// Colors
private val SheetBackground = Color(0xFFF8F9FA)
private val PrimaryGreen = Color(0xFF075E54)
private val AccentGreen = Color(0xFF25D366)
private val TextPrimary = Color(0xFF202124)
private val TextSecondary = Color(0xFF5F6368)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SnoozeBottomSheet(
    onDismiss: () -> Unit,
    onSnoozeSelected: (SnoozeDuration) -> Unit,
    onCustomTimeSelected: (Long) -> Unit = {},
    notificationTitle: String = ""
) {
    var showTimePicker by remember { mutableStateOf(false) }
    
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SheetBackground,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.Gray.copy(alpha = 0.3f))
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Snooze,
                    contentDescription = null,
                    tint = PrimaryGreen,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Snooze Notification",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "सूचना स्नूज़ करें",
                        fontSize = 14.sp,
                        color = TextSecondary
                    )
                }
            }
            
            if (notificationTitle.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "\"$notificationTitle\"",
                    fontSize = 14.sp,
                    color = TextSecondary,
                    maxLines = 2
                )
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Snooze options
            SnoozeOptionItem(
                icon = Icons.Default.Schedule,
                title = "1 Hour",
                titleHindi = "1 घंटा",
                subtitle = getTimeAfter(1),
                onClick = { onSnoozeSelected(SnoozeDuration.ONE_HOUR) }
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            SnoozeOptionItem(
                icon = Icons.Default.AccessTime,
                title = "4 Hours",
                titleHindi = "4 घंटे",
                subtitle = getTimeAfter(4),
                onClick = { onSnoozeSelected(SnoozeDuration.FOUR_HOURS) }
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            SnoozeOptionItem(
                icon = Icons.Default.WbSunny,
                title = "Tomorrow 9 AM",
                titleHindi = "कल सुबह 9 बजे",
                subtitle = getTomorrowDate(),
                onClick = { onSnoozeSelected(SnoozeDuration.TOMORROW_MORNING) }
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            SnoozeOptionItem(
                icon = Icons.Default.EditCalendar,
                title = "Custom Time",
                titleHindi = "कस्टम समय",
                subtitle = "Pick a specific time",
                onClick = { showTimePicker = true }
            )
            
            Spacer(modifier = Modifier.height(20.dp))
            
            // Cancel button
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(
                    text = "Cancel / रद्द करें",
                    color = TextSecondary
                )
            }
        }
    }
    
    // Custom time picker dialog
    if (showTimePicker) {
        CustomTimePickerDialog(
            onDismiss = { showTimePicker = false },
            onTimeSelected = { timestamp ->
                showTimePicker = false
                onCustomTimeSelected(timestamp)
            }
        )
    }
}

@Composable
private fun SnoozeOptionItem(
    icon: ImageVector,
    title: String,
    titleHindi: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(AccentGreen.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = PrimaryGreen,
                    modifier = Modifier.size(24.dp)
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Text(
                    text = titleHindi,
                    fontSize = 12.sp,
                    color = TextSecondary
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = AccentGreen,
                    fontWeight = FontWeight.Medium
                )
            }
            
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = TextSecondary.copy(alpha = 0.5f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomTimePickerDialog(
    onDismiss: () -> Unit,
    onTimeSelected: (Long) -> Unit
) {
    val timePickerState = rememberTimePickerState(
        initialHour = 9,
        initialMinute = 0
    )
    var selectedDate by remember { mutableStateOf(Date()) }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Select Time",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TimePicker(state = timePickerState)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val calendar = Calendar.getInstance().apply {
                        time = selectedDate
                        set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                        set(Calendar.MINUTE, timePickerState.minute)
                        set(Calendar.SECOND, 0)
                        // If time is in past, add a day
                        if (timeInMillis <= System.currentTimeMillis()) {
                            add(Calendar.DAY_OF_MONTH, 1)
                        }
                    }
                    onTimeSelected(calendar.timeInMillis)
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
            ) {
                Text("Set")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun getTimeAfter(hours: Int): String {
    val calendar = Calendar.getInstance().apply {
        add(Calendar.HOUR_OF_DAY, hours)
    }
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(calendar.time)
}

private fun getTomorrowDate(): String {
    val calendar = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 9)
        set(Calendar.MINUTE, 0)
    }
    return SimpleDateFormat("EEE, MMM d 'at' h:mm a", Locale.getDefault()).format(calendar.time)
}
