package com.relo.appie.presentation.ui.worker

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.domain.model.UiState
import com.relo.appie.presentation.theme.DeepPurple
import com.relo.appie.presentation.theme.Lavender

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * ADD COMPANION SCREEN
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Allows managers to add new companions (workers) to their team.
 * 
 * FLOW:
 * 1. Manager enters companion's phone number
 * 2. Manager enters companion's name and basic details
 * 3. System creates a companion record linked to the manager
 * 4. Companion can later login using their phone number via OTP
 * 
 * NOTE: Companions don't need to pre-register. When they login with OTP,
 * they are automatically linked to this manager.
 * 
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddCompanionScreen(
    onNavigateBack: () -> Unit,
    onCompanionAdded: () -> Unit,
    viewModel: WorkerViewModel = hiltViewModel()
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var skills by remember { mutableStateOf("") }
    var dailyWage by remember { mutableStateOf("") }
    
    val addCompanionState by viewModel.addWorkerState.collectAsStateWithLifecycle()
    
    // Handle success
    LaunchedEffect(addCompanionState) {
        if (addCompanionState is UiState.Success) {
            onCompanionAdded()
        }
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add Companion") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header card with info
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Lavender.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        tint = DeepPurple,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Add companion details. They can login using their phone number with OTP verification.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.DarkGray
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Name field
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Full Name *") },
                placeholder = { Text("Enter companion's name") },
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )
            
            // Phone field
            OutlinedTextField(
                value = phone,
                onValueChange = { 
                    // Only allow digits, max 10 characters
                    if (it.length <= 10 && it.all { char -> char.isDigit() }) {
                        phone = it
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Phone Number *") },
                placeholder = { Text("10 digit mobile number") },
                leadingIcon = { 
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("+91", color = Color.Gray)
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(12.dp),
                supportingText = {
                    Text("Companion will use this number to login")
                }
            )
            
            // Skills field (optional)
            OutlinedTextField(
                value = skills,
                onValueChange = { skills = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Skills (Optional)") },
                placeholder = { Text("e.g., Mason, Carpenter, Electrician") },
                leadingIcon = { Icon(Icons.Default.Build, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                supportingText = {
                    Text("Separate multiple skills with commas")
                }
            )
            
            // Daily wage field (optional)
            OutlinedTextField(
                value = dailyWage,
                onValueChange = { 
                    if (it.isEmpty() || it.all { char -> char.isDigit() }) {
                        dailyWage = it
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Daily Wage (Optional)") },
                placeholder = { Text("e.g., 500") },
                leadingIcon = { 
                    Text("₹", modifier = Modifier.padding(start = 12.dp), color = Color.Gray)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(12.dp)
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Error message
            if (addCompanionState is UiState.Error) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Red.copy(alpha = 0.1f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Error,
                            contentDescription = null,
                            tint = Color.Red,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = (addCompanionState as UiState.Error).message,
                            color = Color.Red,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            
            // Add button
            Button(
                onClick = {
                    if (name.isNotBlank() && phone.length == 10) {
                        val skillsList = if (skills.isBlank()) {
                            emptyList()
                        } else {
                            skills.split(",").map { it.trim() }.filter { it.isNotBlank() }
                        }
                        val wage = dailyWage.toDoubleOrNull() ?: 0.0
                        
                        viewModel.addWorker(
                            name = name.trim(),
                            phone = phone,
                            skills = skillsList,
                            dailyWage = wage
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                enabled = name.isNotBlank() && phone.length == 10 && addCompanionState !is UiState.Loading,
                colors = ButtonDefaults.buttonColors(containerColor = DeepPurple),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (addCompanionState is UiState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.Default.PersonAdd, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add Companion", fontWeight = FontWeight.SemiBold)
                }
            }
            
            // Info text
            Spacer(modifier = Modifier.height(16.dp))
            
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "How it works:",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.DarkGray
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    StepItem(number = "1", text = "Add your companion's details above")
                    StepItem(number = "2", text = "Share the app with your companion")
                    StepItem(number = "3", text = "They login using 'I am a Companion' option")
                    StepItem(number = "4", text = "They enter their phone number & verify OTP")
                    StepItem(number = "5", text = "They're automatically linked to your account!")
                }
            }
            
            // Bottom spacing
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun StepItem(number: String, text: String) {
    Row(
        modifier = Modifier.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .background(DeepPurple.copy(alpha = 0.1f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = DeepPurple
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = Color.Gray
        )
    }
}
