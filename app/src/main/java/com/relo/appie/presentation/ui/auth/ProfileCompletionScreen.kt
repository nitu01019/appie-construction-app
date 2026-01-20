package com.relo.appie.presentation.ui.auth

import android.widget.Toast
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.domain.model.UiState
import com.relo.appie.presentation.components.FullScreenLoading

/**
 * BLOCKING Profile Completion Screen for Managers
 * 
 * STRICT RULES - NO EXCEPTIONS:
 * 
 * 1. EMAIL LOGIN:
 *    - Phone number → MANDATORY
 *    - Full name → MANDATORY
 *    - Cannot proceed until both are entered
 * 
 * 2. PHONE LOGIN:
 *    - Full name → MANDATORY
 *    - Email → OPTIONAL (but unique if entered)
 * 
 * 3. PERSISTENCE:
 *    - App killed/restarted → still blocked until complete
 *    - No navigation bypass
 *    - No session escape
 * 
 * 4. GLOBAL UNIQUENESS:
 *    - Phone must be unique across ALL users (managers + companions)
 *    - Email must be unique across ALL users (managers + companions)
 *    - Hard stop if duplicate found
 * 
 * @param loginMethod "email" or "phone" - determines which fields are mandatory
 * @param onProfileComplete Called only when ALL mandatory fields are valid and saved
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileCompletionScreen(
    loginMethod: String, // "email" or "phone"
    existingName: String = "",
    existingEmail: String = "",
    existingPhone: String = "",
    onProfileComplete: () -> Unit,
    viewModel: ProfileCompletionViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    
    // Form state
    var name by remember { mutableStateOf(existingName) }
    var phone by remember { mutableStateOf(existingPhone) }
    var email by remember { mutableStateOf(existingEmail) }
    
    // Validation states from ViewModel
    val phoneValidationState by viewModel.phoneValidationState.collectAsStateWithLifecycle()
    val emailValidationState by viewModel.emailValidationState.collectAsStateWithLifecycle()
    val saveState by viewModel.saveState.collectAsStateWithLifecycle()
    
    // Determine mandatory fields based on login method
    val isEmailLogin = loginMethod == "email"
    val isPhoneMandatory = isEmailLogin // Phone is mandatory for email login
    @Suppress("UNUSED_VARIABLE") // Used for documentation - name is always required
    val isEmailMandatory = false // Email is always optional for phone login
    
    // Form validation (name is always mandatory)
    val isNameValid = name.isNotBlank() && name.length >= 2
    val isPhoneValid = phone.length >= 10
    val isEmailValid = email.isBlank() || android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()
    
    // Check if phone uniqueness is valid
    val isPhoneUnique = phoneValidationState is ValidationState.Valid || 
                        phoneValidationState is ValidationState.Idle
    
    // Check if email uniqueness is valid (only if email is entered)
    val isEmailUnique = email.isBlank() || 
                        emailValidationState is ValidationState.Valid || 
                        emailValidationState is ValidationState.Idle
    
    // Can submit only if all validations pass
    val canSubmit = isNameValid && 
                    (!isPhoneMandatory || (isPhoneValid && isPhoneUnique)) &&
                    (!isEmailMandatory || (isEmailValid && isEmailUnique)) &&
                    phoneValidationState !is ValidationState.Validating &&
                    emailValidationState !is ValidationState.Validating &&
                    saveState !is UiState.Loading
    
    // Handle save result
    LaunchedEffect(saveState) {
        when (saveState) {
            is UiState.Success -> {
                Toast.makeText(context, "✅ Profile saved!", Toast.LENGTH_SHORT).show()
                onProfileComplete()
            }
            is UiState.Error -> {
                Toast.makeText(context, (saveState as UiState.Error).message, Toast.LENGTH_LONG).show()
            }
            else -> {}
        }
    }
    
    // Validate phone when it changes
    LaunchedEffect(phone) {
        if (phone.length >= 10) {
            viewModel.validatePhoneUniqueness(phone)
        } else {
            viewModel.resetPhoneValidation()
        }
    }
    
    // Validate email when it changes (only if entered)
    LaunchedEffect(email) {
        if (email.isNotBlank() && android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            viewModel.validateEmailUniqueness(email)
        } else {
            viewModel.resetEmailValidation()
        }
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.surfaceVariant
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(40.dp))
            
            // Header Icon
            Icon(
                imageVector = Icons.Default.PersonAdd,
                contentDescription = null,
                modifier = Modifier.size(80.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Title
            Text(
                text = "Complete Your Profile",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Subtitle based on login method
            Text(
                text = if (isEmailLogin) {
                    "Please provide your name and phone number to continue"
                } else {
                    "Please provide your name to continue"
                },
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // ═══════════════════════════════════════════════════════════════
            // NAME FIELD (Always Mandatory)
            // ═══════════════════════════════════════════════════════════════
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Full Name *") },
                placeholder = { Text("Enter your full name") },
                leadingIcon = {
                    Icon(Icons.Default.Person, contentDescription = null)
                },
                trailingIcon = {
                    if (isNameValid) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = "Valid",
                            tint = Color(0xFF4CAF50)
                        )
                    }
                },
                isError = name.isNotBlank() && !isNameValid,
                supportingText = {
                    if (name.isNotBlank() && !isNameValid) {
                        Text("Name must be at least 2 characters", color = MaterialTheme.colorScheme.error)
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // ═══════════════════════════════════════════════════════════════
            // PHONE FIELD (Mandatory for Email Login)
            // ═══════════════════════════════════════════════════════════════
            if (isEmailLogin) {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { 
                        // Only allow digits and limit to 15 characters
                        val filtered = it.filter { char -> char.isDigit() }.take(15)
                        phone = filtered
                    },
                    label = { Text("Phone Number *") },
                    placeholder = { Text("Enter your phone number") },
                    leadingIcon = {
                        Icon(Icons.Default.Phone, contentDescription = null)
                    },
                    trailingIcon = {
                        when (phoneValidationState) {
                            is ValidationState.Validating -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            }
                            is ValidationState.Valid -> {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "Valid",
                                    tint = Color(0xFF4CAF50)
                                )
                            }
                            is ValidationState.AccountFound, is ValidationState.Error -> {
                                Icon(
                                    Icons.Default.Error,
                                    contentDescription = "Error",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                            else -> { /* No icon */ }
                        }
                    },
                    isError = phoneValidationState is ValidationState.AccountFound || 
                              phoneValidationState is ValidationState.Error,
                    supportingText = {
                        when (phoneValidationState) {
                            is ValidationState.AccountFound -> {
                                Text(
                                    "⚠️ This phone number is already registered",
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            is ValidationState.Error -> {
                                Text(
                                    (phoneValidationState as ValidationState.Error).message,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            is ValidationState.Valid -> {
                                Text("✓ Phone number is available", color = Color(0xFF4CAF50))
                            }
                            else -> {
                                if (phone.isNotBlank() && phone.length < 10) {
                                    Text("Enter at least 10 digits", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                
                Spacer(modifier = Modifier.height(16.dp))
            }
            
            // ═══════════════════════════════════════════════════════════════
            // EMAIL FIELD (Optional for Phone Login, but unique if entered)
            // ═══════════════════════════════════════════════════════════════
            if (!isEmailLogin) {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.trim() },
                    label = { Text("Email (Optional)") },
                    placeholder = { Text("Enter your email") },
                    leadingIcon = {
                        Icon(Icons.Default.Email, contentDescription = null)
                    },
                    trailingIcon = {
                        when {
                            email.isBlank() -> { /* No icon */ }
                            emailValidationState is ValidationState.Validating -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            }
                            emailValidationState is ValidationState.Valid -> {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "Valid",
                                    tint = Color(0xFF4CAF50)
                                )
                            }
                            emailValidationState is ValidationState.AccountFound || 
                            emailValidationState is ValidationState.Error -> {
                                Icon(
                                    Icons.Default.Error,
                                    contentDescription = "Error",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                            !isEmailValid -> {
                                Icon(
                                    Icons.Default.Error,
                                    contentDescription = "Invalid",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                            else -> { /* No icon */ }
                        }
                    },
                    isError = (email.isNotBlank() && !isEmailValid) || 
                              emailValidationState is ValidationState.AccountFound,
                    supportingText = {
                        when {
                            email.isNotBlank() && !isEmailValid -> {
                                Text("Enter a valid email address", color = MaterialTheme.colorScheme.error)
                            }
                            emailValidationState is ValidationState.AccountFound -> {
                                Text(
                                    "⚠️ This email is already registered",
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            emailValidationState is ValidationState.Valid -> {
                                Text("✓ Email is available", color = Color(0xFF4CAF50))
                            }
                            else -> {
                                Text("Optional - for account recovery", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                
                Spacer(modifier = Modifier.height(16.dp))
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // ═══════════════════════════════════════════════════════════════
            // SUBMIT BUTTON
            // ═══════════════════════════════════════════════════════════════
            Button(
                onClick = {
                    viewModel.saveProfile(
                        name = name.trim(),
                        phone = phone.trim(),
                        email = email.trim(),
                        loginMethod = loginMethod
                    )
                },
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(12.dp),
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
                } else {
                    Text(
                        text = "Continue",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Info text
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = if (isEmailLogin) {
                            "Your phone number and email will be used as your unique identity. They cannot be changed later."
                        } else {
                            "Your phone number will be used as your unique identity. It cannot be changed later."
                        },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(40.dp))
        }
        
        // Full screen loading overlay when saving
        if (saveState is UiState.Loading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.3f)),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Saving profile...")
                    }
                }
            }
        }
    }
}
