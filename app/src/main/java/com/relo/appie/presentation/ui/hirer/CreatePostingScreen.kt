package com.relo.appie.presentation.ui.hirer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.domain.model.Location
import com.relo.appie.domain.model.SkillCategory
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.hire.JobVisibility
import com.relo.appie.presentation.ui.common.LoadingOverlay
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePostingScreen(
    onNavigateBack: () -> Unit,
    viewModel: HirerViewModel = hiltViewModel()
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedSkill by remember { mutableStateOf(SkillCategory.GENERAL) }
    var dailyWage by remember { mutableStateOf("") }
    var numberOfWorkers by remember { mutableStateOf("1") }
    var address by remember { mutableStateOf("") }
    var isImmediate by remember { mutableStateOf(true) }
    var durationDays by remember { mutableStateOf("") }
    var selectedVisibility by remember { mutableStateOf(JobVisibility.FREE) }
    
    // For simplicity, we'll auto-detect location or use a mock location if permission not granted
    // Ideally this should use the LocationService
    // Using a default location for Delhi for now if not available
    val location by remember { mutableStateOf(Location(28.6139, 77.2090, "Delhi", "Connaught Place")) }

    // OPTIMIZATION: Lifecycle-aware state collection
    val operationStatus by viewModel.operationStatus.collectAsStateWithLifecycle()
    
    LaunchedEffect(operationStatus) {
        if (operationStatus is UiState.Success) {
            viewModel.resetOperationStatus()
            onNavigateBack()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Post Requirement", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Job Title
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Job Title (e.g. Truck Driver Needed)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                
                // Job Skill Type
                Text("Work Type", fontWeight = FontWeight.SemiBold)
                SkillSelector(
                    selected = selectedSkill,
                    onSelect = { selectedSkill = it }
                )
                
                // Description
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 5
                )
                
                // Pay & Workers
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    OutlinedTextField(
                        value = dailyWage,
                        onValueChange = { if(it.all { char -> char.isDigit() }) dailyWage = it },
                        label = { Text("Daily Wage (₹)") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = numberOfWorkers,
                        onValueChange = { if(it.all { char -> char.isDigit() }) numberOfWorkers = it },
                        label = { Text("No. of Workers") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
                
                // Address
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Work Address / Landmark") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) }
                )
                
                // Timing
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = isImmediate,
                                onCheckedChange = { isImmediate = it }
                            )
                            Text("I need workers immediately")
                        }
                        
                        OutlinedTextField(
                            value = durationDays,
                            onValueChange = { if(it.all { char -> char.isDigit() }) durationDays = it },
                            label = { Text("Duration (Days)") },
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )
                    }
                }
                
                // Visibility Mode (FREE/PAID)
                Text("Job Visibility", fontWeight = FontWeight.SemiBold)
                VisibilitySelector(
                    selected = selectedVisibility,
                    onSelect = { selectedVisibility = it }
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Button(
                    onClick = {
                        viewModel.createPosting(
                            title = title,
                            description = description,
                            skillsCount = mapOf(selectedSkill to (numberOfWorkers.toIntOrNull() ?: 1)),
                            dailyWage = dailyWage.toDoubleOrNull() ?: 0.0,
                            location = location,
                            address = address,
                            startDate = System.currentTimeMillis(), // Currently assumes start now
                            isImmediate = isImmediate,
                            durationDays = durationDays.toIntOrNull()
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    enabled = title.isNotBlank() && dailyWage.isNotBlank(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Post Requirement", fontSize = 16.sp)
                }
            }
            
            if (operationStatus is UiState.Loading) {
                LoadingOverlay()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkillSelector(
    selected: SkillCategory,
    onSelect: (SkillCategory) -> Unit
) {
    // Show a few common ones as chips, and a generic 'Other'
    val commonSkills = listOf(
        SkillCategory.DRIVER,
        SkillCategory.HELPER,
        SkillCategory.MASON,
        SkillCategory.ELECTRICIAN
    )
    
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            commonSkills.forEach { skill ->
                FilterChip(
                    selected = selected == skill,
                    onClick = { onSelect(skill) },
                    label = { Text(skill.displayName()) }
                )
            }
        }
        // Second row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
             (SkillCategory.entries.filter { it !in commonSkills && it != SkillCategory.GENERAL }).take(3).forEach { skill ->
                 FilterChip(
                    selected = selected == skill,
                    onClick = { onSelect(skill) },
                    label = { Text(skill.displayName()) }
                )
             }
        }
    }
}

/**
 * Visibility Mode Selector
 * Allows users to choose FREE or PAID job visibility
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VisibilitySelector(
    selected: JobVisibility,
    onSelect: (JobVisibility) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Only show FREE and PAID for now (URGENT is future feature)
        JobVisibility.entries.filter { it != JobVisibility.URGENT }.forEach { visibility ->
            val isSelected = selected == visibility
            Card(
                onClick = { onSelect(visibility) },
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) 
                        MaterialTheme.colorScheme.primaryContainer 
                    else 
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                shape = RoundedCornerShape(12.dp),
                border = if (isSelected) 
                    androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                else null
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = isSelected,
                        onClick = { onSelect(visibility) }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (visibility == JobVisibility.FREE) "🆓 Free" else "⭐ Boosted",
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = visibility.description(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (visibility == JobVisibility.PAID) {
                        Text(
                            text = "₹49",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
