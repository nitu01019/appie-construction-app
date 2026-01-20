@file:OptIn(ExperimentalMaterial3Api::class)

package com.relo.appie.presentation.ui.notifications

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.relo.appie.data.notification.NotificationSoundManager
import com.relo.appie.domain.model.notification.NotificationCategory
import com.relo.appie.domain.model.notification.NotificationGroupType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * NOTIFICATION SETTINGS SCREEN - Sound & Vibration Preferences
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Industry-level settings screen with:
 * - Global sound/vibration toggles
 * - Per-category mute options
 * - Quiet hours configuration
 * - Custom sound selection
 * - Bilingual support (English/Hindi)
 * ═══════════════════════════════════════════════════════════════════════════════
 */

private val PrimaryGreen = Color(0xFF075E54)
private val AccentGreen = Color(0xFF25D366)
private val BackgroundColor = Color(0xFFF0F2F5)
private val SurfaceColor = Color.White
private val TextPrimary = Color(0xFF202124)
private val TextSecondary = Color(0xFF5F6368)

@HiltViewModel
class NotificationSettingsViewModel @Inject constructor(
    private val soundManager: NotificationSoundManager
) : ViewModel() {
    
    val soundPreferences: StateFlow<NotificationSoundManager.SoundPreferences> = 
        soundManager.soundPreferences.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = NotificationSoundManager.SoundPreferences()
        )
    
    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            soundManager.setSoundEnabled(enabled)
        }
    }
    
    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            soundManager.setVibrationEnabled(enabled)
        }
    }
    
    fun toggleCategoryMute(category: NotificationCategory, isMuted: Boolean) {
        viewModelScope.launch {
            if (isMuted) {
                soundManager.muteCategory(category)
            } else {
                soundManager.unmuteCategory(category)
            }
        }
    }
    
    fun setQuietHours(enabled: Boolean, startHour: Int, endHour: Int) {
        viewModelScope.launch {
            soundManager.setQuietHours(enabled, startHour, endHour)
        }
    }
}

@Composable
fun NotificationSettingsScreen(
    onNavigateBack: () -> Unit,
    viewModel: NotificationSettingsViewModel = hiltViewModel()
) {
    val preferences by viewModel.soundPreferences.collectAsStateWithLifecycle()
    
    var showQuietHoursDialog by remember { mutableStateOf(false) }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Notification Settings",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "सूचना सेटिंग्स",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.8f)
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
                    containerColor = PrimaryGreen,
                    titleContentColor = Color.White
                )
            )
        },
        containerColor = BackgroundColor
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Global Settings Section
            item {
                SettingsSection(title = "General / सामान्य") {
                    SettingsToggleItem(
                        icon = Icons.Default.VolumeUp,
                        title = "Sound",
                        titleHindi = "ध्वनि",
                        subtitle = "Play sound for notifications",
                        isChecked = preferences.soundEnabled,
                        onCheckedChange = { viewModel.setSoundEnabled(it) }
                    )
                    
                    Divider(modifier = Modifier.padding(start = 56.dp))
                    
                    SettingsToggleItem(
                        icon = Icons.Default.Vibration,
                        title = "Vibration",
                        titleHindi = "कंपन",
                        subtitle = "Vibrate for notifications",
                        isChecked = preferences.vibrationEnabled,
                        onCheckedChange = { viewModel.setVibrationEnabled(it) }
                    )
                }
            }
            
            // Quiet Hours Section
            item {
                SettingsSection(title = "Quiet Hours / शांत समय") {
                    SettingsToggleItem(
                        icon = Icons.Default.DoNotDisturb,
                        title = "Enable Quiet Hours",
                        titleHindi = "शांत समय सक्षम करें",
                        subtitle = if (preferences.quietHoursEnabled) {
                            "${formatHour(preferences.quietHoursStart)} - ${formatHour(preferences.quietHoursEnd)}"
                        } else {
                            "Silence notifications during set hours"
                        },
                        isChecked = preferences.quietHoursEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                showQuietHoursDialog = true
                            } else {
                                viewModel.setQuietHours(false, 22, 7)
                            }
                        }
                    )
                    
                    if (preferences.quietHoursEnabled) {
                        Divider(modifier = Modifier.padding(start = 56.dp))
                        
                        SettingsClickItem(
                            icon = Icons.Default.Schedule,
                            title = "Set Hours",
                            titleHindi = "समय सेट करें",
                            subtitle = "${formatHour(preferences.quietHoursStart)} to ${formatHour(preferences.quietHoursEnd)}",
                            onClick = { showQuietHoursDialog = true }
                        )
                    }
                }
            }
            
            // Category Mute Section
            item {
                SettingsSection(title = "Mute by Category / श्रेणी द्वारा म्यूट") {
                    NotificationGroupType.entries.forEachIndexed { index, groupType ->
                        val categoriesToMute = getCategoriesForGroup(groupType)
                        val isMuted = categoriesToMute.all { preferences.mutedCategories.contains(it) }
                        
                        CategoryMuteItem(
                            groupType = groupType,
                            isMuted = isMuted,
                            onMuteChange = { muted ->
                                categoriesToMute.forEach { category ->
                                    viewModel.toggleCategoryMute(category, muted)
                                }
                            }
                        )
                        
                        if (index < NotificationGroupType.entries.size - 1) {
                            Divider(modifier = Modifier.padding(start = 56.dp))
                        }
                    }
                }
            }
            
            // Info Section
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = AccentGreen.copy(alpha = 0.1f))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            tint = AccentGreen,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "About Notification Settings",
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Muted categories won't play sounds or vibrate, but notifications will still appear. Use quiet hours to automatically silence all notifications during specific times.",
                                fontSize = 13.sp,
                                color = TextSecondary,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }
            
            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }
    
    // Quiet Hours Dialog
    if (showQuietHoursDialog) {
        QuietHoursDialog(
            currentStart = preferences.quietHoursStart,
            currentEnd = preferences.quietHoursEnd,
            onDismiss = { showQuietHoursDialog = false },
            onConfirm = { start, end ->
                viewModel.setQuietHours(true, start, end)
                showQuietHoursDialog = false
            }
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = PrimaryGreen,
            modifier = Modifier.padding(bottom = 8.dp, start = 4.dp)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceColor)
        ) {
            Column(
                modifier = Modifier.padding(vertical = 8.dp),
                content = content
            )
        }
    }
}

@Composable
private fun SettingsToggleItem(
    icon: ImageVector,
    title: String,
    titleHindi: String,
    subtitle: String,
    isChecked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!isChecked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (isChecked) AccentGreen.copy(alpha = 0.1f) else Color.Gray.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isChecked) AccentGreen else TextSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
        
        Spacer(modifier = Modifier.width(16.dp))
        
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = TextPrimary
            )
            Text(
                text = titleHindi,
                fontSize = 12.sp,
                color = TextSecondary
            )
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = TextSecondary.copy(alpha = 0.8f)
            )
        }
        
        Switch(
            checked = isChecked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AccentGreen,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color.Gray.copy(alpha = 0.3f)
            )
        )
    }
}

@Composable
private fun SettingsClickItem(
    icon: ImageVector,
    title: String,
    titleHindi: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(AccentGreen.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AccentGreen,
                modifier = Modifier.size(22.dp)
            )
        }
        
        Spacer(modifier = Modifier.width(16.dp))
        
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = TextPrimary
            )
            Text(
                text = titleHindi,
                fontSize = 12.sp,
                color = TextSecondary
            )
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = AccentGreen
            )
        }
        
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = TextSecondary.copy(alpha = 0.5f)
        )
    }
}

@Composable
private fun CategoryMuteItem(
    groupType: NotificationGroupType,
    isMuted: Boolean,
    onMuteChange: (Boolean) -> Unit
) {
    val (icon, color) = remember(groupType) {
        when (groupType) {
            NotificationGroupType.ATTENDANCE -> Icons.Default.Login to Color(0xFF1E8E3E)
            NotificationGroupType.CHAT -> Icons.Default.Chat to Color(0xFF25D366)
            NotificationGroupType.OTP -> Icons.Default.Key to Color(0xFFF57C00)
            NotificationGroupType.PROJECT -> Icons.Default.Business to Color(0xFF7B1FA2)
            NotificationGroupType.WORKER -> Icons.Default.People to Color(0xFF1E88E5)
            NotificationGroupType.SYSTEM -> Icons.Default.Notifications to Color(0xFF5F6368)
        }
    }
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onMuteChange(!isMuted) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = if (isMuted) 0.05f else 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isMuted) TextSecondary else color,
                modifier = Modifier.size(22.dp)
            )
        }
        
        Spacer(modifier = Modifier.width(16.dp))
        
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = groupType.displayName,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = if (isMuted) TextSecondary else TextPrimary
            )
            Text(
                text = groupType.displayNameHindi,
                fontSize = 12.sp,
                color = TextSecondary
            )
            Text(
                text = if (isMuted) "Muted / म्यूट" else "Active / सक्रिय",
                fontSize = 13.sp,
                color = if (isMuted) Color(0xFFEF4444) else AccentGreen
            )
        }
        
        Switch(
            checked = !isMuted,
            onCheckedChange = { onMuteChange(!it) },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = color,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color.Gray.copy(alpha = 0.3f)
            )
        )
    }
}

@Composable
private fun QuietHoursDialog(
    currentStart: Int,
    currentEnd: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    var startHour by remember { mutableIntStateOf(currentStart) }
    var endHour by remember { mutableIntStateOf(currentEnd) }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.DoNotDisturb, null, tint = PrimaryGreen) },
        title = { Text("Set Quiet Hours") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Notifications will be silenced between:",
                    color = TextSecondary
                )
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Start time picker
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Start", fontWeight = FontWeight.Medium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { startHour = (startHour - 1 + 24) % 24 }) {
                                Icon(Icons.Default.Remove, "Decrease")
                            }
                            Text(
                                text = formatHour(startHour),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { startHour = (startHour + 1) % 24 }) {
                                Icon(Icons.Default.Add, "Increase")
                            }
                        }
                    }
                    
                    Text("to", color = TextSecondary)
                    
                    // End time picker
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("End", fontWeight = FontWeight.Medium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { endHour = (endHour - 1 + 24) % 24 }) {
                                Icon(Icons.Default.Remove, "Decrease")
                            }
                            Text(
                                text = formatHour(endHour),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { endHour = (endHour + 1) % 24 }) {
                                Icon(Icons.Default.Add, "Increase")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(startHour, endHour) },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun formatHour(hour: Int): String {
    return when {
        hour == 0 -> "12 AM"
        hour < 12 -> "$hour AM"
        hour == 12 -> "12 PM"
        else -> "${hour - 12} PM"
    }
}

private fun getCategoriesForGroup(groupType: NotificationGroupType): List<NotificationCategory> {
    return when (groupType) {
        NotificationGroupType.ATTENDANCE -> listOf(
            NotificationCategory.ATTENDANCE_CHECK_IN,
            NotificationCategory.ATTENDANCE_CHECK_OUT,
            NotificationCategory.ATTENDANCE_ABSENT
        )
        NotificationGroupType.CHAT -> listOf(
            NotificationCategory.CHAT_GLOBAL,
            NotificationCategory.CHAT_PROJECT,
            NotificationCategory.CHAT_DIRECT
        )
        NotificationGroupType.OTP -> listOf(
            NotificationCategory.OTP_REQUEST,
            NotificationCategory.OTP_VERIFIED
        )
        NotificationGroupType.PROJECT -> listOf(
            NotificationCategory.PROJECT_UPDATE,
            NotificationCategory.PROJECT_DEADLINE,
            NotificationCategory.PROJECT_MILESTONE
        )
        NotificationGroupType.WORKER -> listOf(
            NotificationCategory.WORKER_COUNT,
            NotificationCategory.WORKER_REQUEST,
            NotificationCategory.WORKER_ASSIGNMENT
        )
        NotificationGroupType.SYSTEM -> listOf(
            NotificationCategory.SYSTEM_ALERT,
            NotificationCategory.SYSTEM_INFO,
            NotificationCategory.SYSTEM_REMINDER
        )
    }
}
