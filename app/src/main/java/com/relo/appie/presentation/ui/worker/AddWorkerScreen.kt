package com.relo.appie.presentation.ui.worker

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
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
import java.util.Locale
import com.relo.appie.presentation.components.VoiceTextField
import com.relo.appie.presentation.components.VoiceAmountField
import com.relo.appie.presentation.components.VoicePhoneField
import com.relo.appie.presentation.components.VoiceDescriptionField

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
    
    // Validation states
    val isNameValid = name.isNotBlank() && name.length >= 2 && name.length <= 100
    val isPhoneValid = phone.length == 10
    val isDailyWageValid = dailyWage.isNotBlank() && (dailyWage.toDoubleOrNull() ?: 0.0) > 0 && (dailyWage.toDoubleOrNull() ?: 0.0) <= 100000
    val isFormValid = isNameValid && isPhoneValid && isDailyWageValid
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Column {
                        Text(
                            "Add Companion",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Fill in companion details",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                )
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
            // Photo Section - Enhanced Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        "📸 Profile Photo",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    
                    // Photo Display with border
                    Box(
                        modifier = Modifier
                            .size(130.dp)
                            .clip(CircleShape)
                            .border(
                                width = 3.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.secondary
                                    )
                                ),
                                shape = CircleShape
                            )
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (photoUri != null) {
                            AsyncImage(
                                model = photoUri,
                                contentDescription = "Companion photo",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Surface(
                                modifier = Modifier.fillMaxSize(),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Outlined.PersonAdd,
                                        contentDescription = null,
                                        modifier = Modifier.size(56.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    
                    // Photo Buttons - Improved
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                if (cameraPermission.status.isGranted) {
                                    // Launch camera
                                } else {
                                    cameraPermission.launchPermissionRequest()
                                }
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Camera")
                        }
                        
                        FilledTonalButton(
                            onClick = { galleryLauncher.launch("image/*") },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Gallery")
                        }
                    }
                    
                    Text(
                        "Optional - helps identify companion",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            // Section Header - Basic Info
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Icon(
                    Icons.Default.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Basic Information",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            
            // Full Name * - Voice enabled (speaks Hindi, writes English)
            VoiceTextField(
                value = name,
                onValueChange = { newValue ->
                    if (newValue.length <= 100) {
                        name = newValue
                    }
                },
                label = "Full Name *",
                placeholder = "Say or type companion's name",
                leadingIcon = {
                    Icon(Icons.Outlined.Badge, contentDescription = null)
                },
                isError = name.isNotEmpty() && !isNameValid,
                supportingText = {
                    if (name.isNotEmpty() && name.length < 2) {
                        Text("Name must be at least 2 characters", color = MaterialTheme.colorScheme.error)
                    } else if (isNameValid) {
                        Text("✓ Valid name", color = MaterialTheme.colorScheme.primary)
                    }
                }
            )
            
            // Phone Number * - Voice enabled (say digits)
            VoicePhoneField(
                value = phone,
                onValueChange = { phone = it },
                label = "Phone Number *"
            )
            
            // Section Header - Work Details
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 16.dp)
            ) {
                Icon(
                    Icons.Default.Work,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Work Details",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            
            // Specialization *
            ExposedDropdownMenuBox(
                expanded = showSpecializationMenu,
                onExpandedChange = { showSpecializationMenu = it }
            ) {
                OutlinedTextField(
                    value = specialization.name.replace("_", " "),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Specialization *") },
                    leadingIcon = {
                        Icon(Icons.Outlined.Engineering, contentDescription = null)
                    },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = showSpecializationMenu)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(),
                    shape = RoundedCornerShape(12.dp)
                )
                
                ExposedDropdownMenu(
                    expanded = showSpecializationMenu,
                    onDismissRequest = { showSpecializationMenu = false }
                ) {
                    WorkerSpecialization.values().forEach { spec ->
                        DropdownMenuItem(
                            text = { 
                                Text(spec.name.replace("_", " "))
                            },
                            onClick = {
                                specialization = spec
                                showSpecializationMenu = false
                            },
                            leadingIcon = {
                                Icon(
                                    when(spec) {
                                        WorkerSpecialization.MASON -> Icons.Default.Foundation
                                        WorkerSpecialization.CARPENTER -> Icons.Default.Carpenter
                                        WorkerSpecialization.ELECTRICIAN -> Icons.Default.ElectricalServices
                                        WorkerSpecialization.PLUMBER -> Icons.Default.Plumbing
                                        WorkerSpecialization.PAINTER -> Icons.Default.FormatPaint
                                        WorkerSpecialization.HELPER -> Icons.Default.Person
                                        else -> Icons.Default.Build
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        )
                    }
                }
            }
            
            // Daily Wage & Payment Type in Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Daily Wage * - Voice enabled (say "800 rupees" or "आठ सौ")
                VoiceAmountField(
                    value = dailyWage,
                    onValueChange = { dailyWage = it },
                    label = "Daily Wage *",
                    modifier = Modifier.weight(1f)
                )
                
                // Payment Type
                ExposedDropdownMenuBox(
                    expanded = showPaymentTypeMenu,
                    onExpandedChange = { showPaymentTypeMenu = it },
                    modifier = Modifier.weight(1f)
                ) {
                    OutlinedTextField(
                        value = paymentType.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Pay Cycle") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = showPaymentTypeMenu)
                        },
                        modifier = Modifier.menuAnchor(),
                        shape = RoundedCornerShape(12.dp)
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
            }
            
            // Section Header - Additional Details (Collapsible)
            var showAdditionalDetails by remember { mutableStateOf(false) }
            
            Surface(
                onClick = { showAdditionalDetails = !showAdditionalDetails },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Icon(
                        Icons.Default.MoreHoriz,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Additional Details (Optional)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        if (showAdditionalDetails) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            AnimatedVisibility(
                visible = showAdditionalDetails,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    // Address - Voice enabled
                    VoiceDescriptionField(
                        value = address,
                        onValueChange = { address = it },
                        label = "Address",
                        placeholder = "Say or type residential address",
                        maxLength = 500
                    )
                    
                    // ID Proof Type & Number in Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // ID Proof Type
                        ExposedDropdownMenuBox(
                            expanded = showIdProofMenu,
                            onExpandedChange = { showIdProofMenu = it },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = idProofType.name,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("ID Type") },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = showIdProofMenu)
                                },
                                modifier = Modifier.menuAnchor(),
                                shape = RoundedCornerShape(12.dp)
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
                            onValueChange = { newValue ->
                                // Limit ID number to 20 characters
                                if (newValue.length <= 20) {
                                    idProofNumber = newValue
                                }
                            },
                            label = { Text("ID Number") },
                            placeholder = { Text("Enter ID") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    
                    // Emergency Contact - Voice enabled
                    VoicePhoneField(
                        value = emergencyContact,
                        onValueChange = { emergencyContact = it },
                        label = "Emergency Contact"
                    )
                }
            }
            
            // Error Display
            AnimatedVisibility(
                visible = saveState is UiState.Error,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Error,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = (saveState as? UiState.Error)?.message ?: "An error occurred",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            
            // Loading
            AnimatedVisibility(
                visible = saveState is UiState.Loading,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                )
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Form Validation Summary
            if (!isFormValid && (name.isNotEmpty() || phone.isNotEmpty() || dailyWage.isNotEmpty())) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "Please fix the following:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        if (!isNameValid && name.isNotEmpty()) {
                            Text("• Name must be 2-100 characters", style = MaterialTheme.typography.bodySmall)
                        }
                        if (!isPhoneValid && phone.isNotEmpty()) {
                            Text("• Phone must be exactly 10 digits", style = MaterialTheme.typography.bodySmall)
                        }
                        if (!isDailyWageValid && dailyWage.isNotEmpty()) {
                            Text("• Daily wage must be ₹1 - ₹1,00,000", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            
            // Submit Button - Enhanced
            Button(
                onClick = {
                    val dailyWageValue = dailyWage.toDoubleOrNull() ?: 0.0
                    
                    viewModel.createWorker(
                        name = name.trim(),
                        phone = phone.trim(),
                        address = address.trim(),
                        idProofType = idProofType,
                        idProofNumber = idProofNumber.trim(),
                        specialization = specialization,
                        dailyWage = dailyWageValue,
                        paymentType = paymentType,
                        emergencyContact = emergencyContact.trim(),
                        photoUri = photoUri
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                enabled = isFormValid && saveState !is UiState.Loading,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                if (saveState is UiState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Adding...", style = MaterialTheme.typography.titleMedium)
                } else {
                    Icon(Icons.Default.PersonAdd, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add Companion", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
            }
            
            // Help text
            Text(
                text = "Fields marked with * are required",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
            
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
