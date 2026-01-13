package com.relo.appie.presentation.ui.profile

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.relo.appie.domain.model.UiState
import com.relo.appie.presentation.components.AppButton
import com.relo.appie.presentation.components.ButtonVariant
import com.relo.appie.presentation.components.FullScreenLoading
import com.relo.appie.presentation.components.InlineLoading
import com.relo.appie.presentation.components.StandardScreenScaffold
import com.relo.appie.presentation.theme.*

/**
 * Profile Screen - View and edit user profile
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onNavigateBack: () -> Unit,
    onNavigateToAccountDeletion: () -> Unit = {},
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val pendingPhotoUri by viewModel.pendingPhotoUri.collectAsStateWithLifecycle()
    
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var isEditing by remember { mutableStateOf(false) }
    
    val context = LocalContext.current
    
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        selectedImageUri = uri
    }
    
    // Load profile data initially
    LaunchedEffect(profileState) {
        if (profileState is UiState.Success) {
            val profile = (profileState as UiState.Success).data
            name = profile.name
            email = profile.email
            phone = profile.phone
        }
    }
    
    LaunchedEffect(updateState) {
        when (updateState) {
            is UiState.Success -> {
                Toast.makeText(context, "✓ Profile updated!", Toast.LENGTH_SHORT).show()
                isEditing = false
                viewModel.resetUpdateState()
            }
            is UiState.Error -> {
                Toast.makeText(context, (updateState as UiState.Error).message, Toast.LENGTH_LONG).show()
            }
            else -> {}
        }
    }
    
    StandardScreenScaffold(
        title = "Profile",
        onNavigateBack = onNavigateBack,
        actions = {
            if (!isEditing) {
                IconButton(onClick = { isEditing = true }) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    ) { paddingValues ->
        when (profileState) {
            is UiState.Loading -> {
                // Skeleton pre-rendering - shows instantly
                com.relo.appie.presentation.components.ProfileSkeleton()
            }
            is UiState.Success -> {
                val profile = (profileState as UiState.Success).data
                
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Profile Photo
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .clickable(enabled = isEditing) { imagePicker.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            // 1. Currently selected (editing mode)
                            selectedImageUri != null -> {
                                AsyncImage(
                                    model = selectedImageUri,
                                    contentDescription = "Selected Photo",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            // 2. Background upload in progress (saved but not finished uploading)
                            pendingPhotoUri != null -> {
                                AsyncImage(
                                    model = pendingPhotoUri,
                                    contentDescription = "Uploading Photo",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            // 3. Already uploaded photo URL from Firebase
                            profile.profilePhoto.isNotBlank() -> {
                                AsyncImage(
                                    model = profile.profilePhoto,
                                    contentDescription = "Profile Photo",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            // 4. No photo - show placeholder
                            else -> {
                                Icon(
                                    Icons.Default.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(60.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        
                        if (isEditing) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.3f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.CameraAlt,
                                    contentDescription = "Change Photo",
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    // Role Badge
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = profile.roleType.name,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(32.dp))
                    
                    // Form Fields
                    if (isEditing) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Name") },
                            leadingIcon = { Icon(Icons.Default.Person, null) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        // Email - editable if originally empty (phone number login)
                        val isEmailEditable = profile.email.isBlank()
                        OutlinedTextField(
                            value = email,
                            onValueChange = { if (isEmailEditable) email = it },
                            label = { Text(if (isEmailEditable) "Email (required)" else "Email") },
                            leadingIcon = { Icon(Icons.Default.Email, null) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = isEmailEditable,
                            shape = RoundedCornerShape(12.dp)
                        )
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        // Phone - editable if originally empty (email login)
                        val isPhoneEditable = profile.phone.isBlank()
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { if (isPhoneEditable) phone = it },
                            label = { Text(if (isPhoneEditable) "Phone (required)" else "Phone") },
                            leadingIcon = { Icon(Icons.Default.Phone, null) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = isPhoneEditable,
                            shape = RoundedCornerShape(12.dp)
                        )
                        
                        Spacer(modifier = Modifier.weight(1f))
                        
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AppButton(
                                text = "Cancel",
                                onClick = { 
                                    isEditing = false
                                    name = profile.name
                                    email = profile.email
                                    phone = profile.phone
                                    selectedImageUri = null
                                },
                                modifier = Modifier.weight(1f),
                                variant = ButtonVariant.Outline
                            )
                            
                            AppButton(
                                text = "Save",
                                onClick = {
                                    viewModel.updateProfile(
                                        name = name,
                                        email = email,
                                        phone = phone,
                                        photoUri = selectedImageUri
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                variant = ButtonVariant.Primary,
                                isLoading = updateState is UiState.Loading
                            )
                        }
                        
                        Spacer(modifier = Modifier.height(24.dp))
                        
                        // Delete Account Button - Navigate to full deletion flow (Play Store compliant)
                        Button(
                            onClick = onNavigateToAccountDeletion,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Delete Account")
                        }
                        
                        Spacer(modifier = Modifier.height(4.dp))
                        
                        Text(
                            text = "Permanently delete your account and all data",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                        )
                    } else {
                        // View Mode
                        ProfileInfoCard(
                            icon = Icons.Default.Person,
                            label = "Name",
                            value = profile.name.ifBlank { "Not set" }
                        )
                        
                        ProfileInfoCard(
                            icon = Icons.Default.Email,
                            label = "Email",
                            value = profile.email
                        )
                        
                        ProfileInfoCard(
                            icon = Icons.Default.Phone,
                            label = "Phone",
                            value = profile.phone.ifBlank { "Not set" }
                        )
                    }
                }
            }
            is UiState.Error -> {
                val errorMsg = (profileState as UiState.Error).message
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Error: $errorMsg", 
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(16.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = { viewModel.loadProfile() }) {
                        Text("Retry")
                    }
                }
            }
            else -> {}
        }
    }
}

@Composable
private fun ProfileInfoCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
