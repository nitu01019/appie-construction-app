package com.relo.appie.presentation.ui.worker

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.relo.appie.domain.model.IdProofType
import com.relo.appie.domain.model.PaymentType
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.WorkerSpecialization

/**
 * AddWorkerScreen - Add new worker
 * As per PRD Feature 4.1: Add Worker
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@Composable
fun AddWorkerScreen(
    onNavigateBack: () -> Unit,
    onCompanionCreated: () -> Unit,
    viewModel: WorkerViewModel = hiltViewModel()
) {
    val saveState by viewModel.saveWorkerState.collectAsStateWithLifecycle()
    
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var idProofType by remember { mutableStateOf(IdProofType.AADHAR) }
    var idProofNumber by remember { mutableStateOf("") }
    var specialization by remember { mutableStateOf(WorkerSpecialization.HELPER) }
    var dailyWage by remember { mutableStateOf("") }
    var paymentType by remember { mutableStateOf(PaymentType.DAILY) }
    var emergencyContact by remember { mutableStateOf("") }
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    
    var showSpecializationMenu by remember { mutableStateOf(false) }
    var showPaymentTypeMenu by remember { mutableStateOf(false) }
    var showIdProofMenu by remember { mutableStateOf(false) }
    
    // Camera permission
    val cameraPermission = rememberPermissionState(Manifest.permission.CAMERA)
    
    // Gallery picker
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { photoUri = it }
    }
    
    // Handle save success
    LaunchedEffect(saveState) {
        if (saveState is UiState.Success) {
            onCompanionCreated()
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
                },
                actions = {
                    TextButton(
                        onClick = {
                            viewModel.createWorker(
                                name = name,
                                phone = phone,
                                address = address,
                                idProofType = idProofType,
                                idProofNumber = idProofNumber,
                                specialization = specialization,
                                dailyWage = dailyWage.toDoubleOrNull() ?: 0.0,
                                paymentType = paymentType,
                                emergencyContact = emergencyContact,
                                photoUri = photoUri
                            )
                        },
                        enabled = name.isNotBlank() && 
                                 phone.isNotBlank() && 
                                 dailyWage.isNotBlank() &&
                                 saveState !is UiState.Loading
                    ) {
                        Text("SAVE")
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
            // Photo Section
            Card {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Photo Display
                    if (photoUri != null) {
                        AsyncImage(
                            model = photoUri,
                            contentDescription = "Companion photo",
                            modifier = Modifier
                                .size(120.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Card(
                            modifier = Modifier.size(120.dp),
                            shape = CircleShape,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(64.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    
                    // Photo Buttons
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (cameraPermission.status.isGranted) {
                                    // Launch camera
                                } else {
                                    cameraPermission.launchPermissionRequest()
                                }
                            }
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Camera")
                        }
                        
                        OutlinedButton(onClick = { galleryLauncher.launch("image/*") }) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Gallery")
                        }
                    }
                }
            }
            
            // Full Name *
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Full Name *") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = {
                    Icon(Icons.Default.Person, contentDescription = null)
                }
            )
            
            // Phone Number *
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Phone Number *") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = {
                    Icon(Icons.Default.Phone, contentDescription = null)
                }
            )
            
            // Specialization *
            ExposedDropdownMenuBox(
                expanded = showSpecializationMenu,
                onExpandedChange = { showSpecializationMenu = it }
            ) {
                OutlinedTextField(
                    value = specialization.name,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Specialization *") },
                    trailingIcon = {
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor()
                )
                
                ExposedDropdownMenu(
                    expanded = showSpecializationMenu,
                    onDismissRequest = { showSpecializationMenu = false }
                ) {
                    WorkerSpecialization.values().forEach { spec ->
                        DropdownMenuItem(
                            text = { Text(spec.name) },
                            onClick = {
                                specialization = spec
                                showSpecializationMenu = false
                            }
                        )
                    }
                }
            }
            
            // Daily Wage *
            OutlinedTextField(
                value = dailyWage,
                onValueChange = { dailyWage = it },
                label = { Text("Daily Wage (₹) *") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = {
                    Text("₹", style = MaterialTheme.typography.titleMedium)
                }
            )
            
            // Payment Type
            ExposedDropdownMenuBox(
                expanded = showPaymentTypeMenu,
                onExpandedChange = { showPaymentTypeMenu = it }
            ) {
                OutlinedTextField(
                    value = paymentType.name,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Payment Type") },
                    trailingIcon = {
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor()
                )
                
                ExposedDropdownMenu(
                    expanded = showPaymentTypeMenu,
                    onDismissRequest = { showPaymentTypeMenu = false }
                ) {
                    PaymentType.values().forEach { type ->
                        DropdownMenuItem(
                            text = { Text(type.name) },
                            onClick = {
                                paymentType = type
                                showPaymentTypeMenu = false
                            }
                        )
                    }
                }
            }
            
            // Address
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Address") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 3,
                leadingIcon = {
                    Icon(Icons.Default.Home, contentDescription = null)
                }
            )
            
            // ID Proof Type
            ExposedDropdownMenuBox(
                expanded = showIdProofMenu,
                onExpandedChange = { showIdProofMenu = it }
            ) {
                OutlinedTextField(
                    value = idProofType.name,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("ID Proof Type") },
                    trailingIcon = {
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor()
                )
                
                ExposedDropdownMenu(
                    expanded = showIdProofMenu,
                    onDismissRequest = { showIdProofMenu = false }
                ) {
                    IdProofType.values().forEach { type ->
                        DropdownMenuItem(
                            text = { Text(type.name) },
                            onClick = {
                                idProofType = type
                                showIdProofMenu = false
                            }
                        )
                    }
                }
            }
            
            // ID Proof Number
            OutlinedTextField(
                value = idProofNumber,
                onValueChange = { idProofNumber = it },
                label = { Text("ID Proof Number") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            
            // Emergency Contact
            OutlinedTextField(
                value = emergencyContact,
                onValueChange = { emergencyContact = it },
                label = { Text("Emergency Contact") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = {
                    Icon(Icons.Default.Phone, contentDescription = null)
                }
            )
            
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
            
            // Loading
            if (saveState is UiState.Loading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Submit Button
            Button(
                onClick = {
                    val dailyWageValue = dailyWage.toDoubleOrNull() ?: 0.0
                    
                    viewModel.createWorker(
                        name = name,
                        phone = phone,
                        address = address,
                        idProofType = idProofType,
                        idProofNumber = idProofNumber,
                        specialization = specialization,
                        dailyWage = dailyWageValue,
                        paymentType = paymentType,
                        emergencyContact = emergencyContact,
                        photoUri = null
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                enabled = name.isNotBlank() && 
                         phone.isNotBlank() && 
                         specialization.name.isNotBlank() &&
                         saveState !is UiState.Loading
            ) {
                if (saveState is UiState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add Companion", style = MaterialTheme.typography.titleMedium)
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
