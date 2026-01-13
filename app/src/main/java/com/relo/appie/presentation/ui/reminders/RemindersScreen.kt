package com.relo.appie.presentation.ui.reminders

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.data.local.entity.VoiceReminderEntity
import com.relo.appie.domain.model.ReminderAction
import com.relo.appie.presentation.theme.*
import java.text.SimpleDateFormat
import java.util.*

/**
 * Reminders Screen - View and manage all voice reminders
 * 
 * Shows pending and completed reminders with actions to mark complete or delete
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersScreen(
    onNavigateBack: () -> Unit,
    viewModel: RemindersViewModel = hiltViewModel()
) {
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val pendingReminders = reminders.filter { !it.isCompleted }
    val completedReminders = reminders.filter { it.isCompleted }
    
    Scaffold(
        containerColor = BackgroundDark,
        topBar = {
            TopAppBar(
                title = { 
                    Column {
                        Text(
                            "याद / Reminders",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "${pendingReminders.size} pending",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BackgroundDark
                )
            )
        }
    ) { paddingValues ->
        if (reminders.isEmpty()) {
            // Empty state
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Icon(
                        Icons.Default.NotificationsNone,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = Color.White.copy(alpha = 0.3f)
                    )
                    Text(
                        "No reminders yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.5f)
                    )
                    Text(
                        "Say: \"Raju ko 500 dene hain\"\nto create a reminder",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.4f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Pending Reminders Section
                if (pendingReminders.isNotEmpty()) {
                    item {
                        Text(
                            "Pending / बाकी है",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                    
                    items(pendingReminders, key = { it.id }) { reminder ->
                        ReminderCard(
                            reminder = reminder,
                            onMarkComplete = { viewModel.markComplete(reminder.id) },
                            onDelete = { viewModel.delete(reminder.id) }
                        )
                    }
                }
                
                // Completed Reminders Section
                if (completedReminders.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "Completed / पूरा हो गया",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White.copy(alpha = 0.5f),
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                    
                    items(completedReminders, key = { it.id }) { reminder ->
                        ReminderCard(
                            reminder = reminder,
                            isCompleted = true,
                            onMarkComplete = { },
                            onDelete = { viewModel.delete(reminder.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReminderCard(
    reminder: VoiceReminderEntity,
    isCompleted: Boolean = false,
    onMarkComplete: () -> Unit,
    onDelete: () -> Unit
) {
    val isGive = reminder.action == ReminderAction.GIVE.name
    val actionColor = if (isGive) Error else Success
    val actionIcon = if (isGive) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward
    
    val dateFormat = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
    val reminderTime = dateFormat.format(Date(reminder.reminderTimeMillis))
    
    val isPast = reminder.reminderTimeMillis < System.currentTimeMillis()
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCompleted) CardDark.copy(alpha = 0.5f) else CardDark
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Action Icon
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        actionColor.copy(alpha = if (isCompleted) 0.1f else 0.2f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    actionIcon,
                    contentDescription = null,
                    tint = if (isCompleted) actionColor.copy(alpha = 0.5f) else actionColor
                )
            }
            
            Spacer(modifier = Modifier.width(12.dp))
            
            // Content
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = reminder.personName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isCompleted) Color.White.copy(alpha = 0.5f) else Color.White
                )
                
                Text(
                    text = "₹${reminder.amount.toInt()}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isCompleted) actionColor.copy(alpha = 0.5f) else actionColor
                )
                
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Default.AccessTime,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = if (isPast && !isCompleted) Warning else Color.White.copy(alpha = 0.5f)
                    )
                    Text(
                        text = reminderTime,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isPast && !isCompleted) Warning else Color.White.copy(alpha = 0.5f)
                    )
                    
                    if (isPast && !isCompleted) {
                        Text(
                            text = " • Overdue",
                            style = MaterialTheme.typography.bodySmall,
                            color = Warning
                        )
                    }
                }
            }
            
            // Actions
            if (!isCompleted) {
                IconButton(onClick = onMarkComplete) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = "Mark Complete",
                        tint = Success
                    )
                }
            }
            
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Delete",
                    tint = Error.copy(alpha = 0.7f)
                )
            }
        }
    }
}
