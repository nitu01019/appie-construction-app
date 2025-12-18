package com.relo.appie.presentation.ui.project

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.relo.appie.domain.model.UiState

/**
 * AddProjectScreen - Simplified Create Project
 * Only requires: Project Name, Estimated Cost, Notes (optional)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddProjectScreen(
    onNavigateBack: () -> Unit,
    onProjectCreated: (String) -> Unit,
    viewModel: ProjectViewModel = hiltViewModel()
) {
    val saveState by viewModel.saveProjectState.collectAsStateWithLifecycle()
    
    var projectName by remember { mutableStateOf("") }
    var estimatedCost by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    
    // Handle save success
    LaunchedEffect(saveState) {
        if (saveState is UiState.Success) {
            onNavigateBack()
        }
    }
    
    val isLoading = saveState is UiState.Loading
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Create Project") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Text(
                text = "New Project",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            
            Text(
                text = "Enter project details to get started",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Error Display
            if (saveState is UiState.Error) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Text(
                        text = (saveState as UiState.Error).message,
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
            
            // Project Name *
            OutlinedTextField(
                value = projectName,
                onValueChange = { projectName = it },
                label = { Text("Project Name *") },
                placeholder = { Text("e.g., House Construction - Client Name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !isLoading,
                leadingIcon = {
                    Icon(Icons.Default.Build, contentDescription = null)
                }
            )
            
            // Estimated Total Cost *
            OutlinedTextField(
                value = estimatedCost,
                onValueChange = { 
                    // Only allow numbers
                    if (it.isEmpty() || it.all { char -> char.isDigit() || char == '.' }) {
                        estimatedCost = it 
                    }
                },
                label = { Text("Estimated Total Cost *") },
                placeholder = { Text("e.g., 500000") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !isLoading,
                leadingIcon = {
                    Text("₹", style = MaterialTheme.typography.titleMedium)
                },
                supportingText = {
                    Text("Total budget for the project")
                }
            )
            
            // Notes (Optional)
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (Optional)") },
                placeholder = { Text("Any additional details...") },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading,
                minLines = 3,
                maxLines = 5,
                leadingIcon = {
                    Icon(Icons.Default.Edit, contentDescription = null)
                }
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Loading indicator
            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            
            // Create Project Button
            Button(
                onClick = {
                    val budgetValue = estimatedCost.toDoubleOrNull() ?: 0.0
                    
                    viewModel.createProject(
                        projectName = projectName,
                        location = "",
                        clientName = "",
                        clientContact = "",
                        projectType = com.relo.appie.domain.model.ProjectType.RESIDENTIAL,
                        estimatedBudget = budgetValue,
                        contractAmount = budgetValue,
                        description = notes,
                        photoUris = emptyList()
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                enabled = projectName.isNotBlank() && 
                         estimatedCost.isNotBlank() &&
                         (estimatedCost.toDoubleOrNull() ?: 0.0) > 0 &&
                         !isLoading
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Create Project", style = MaterialTheme.typography.titleMedium)
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
