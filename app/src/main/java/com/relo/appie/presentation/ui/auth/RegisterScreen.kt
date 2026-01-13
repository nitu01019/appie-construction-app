package com.relo.appie.presentation.ui.auth

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.domain.model.UiState

// Dark theme colors
private val DarkBackground = Color(0xFF000000)
private val DarkFieldBg = Color(0xFF1A1A1A)
private val DarkFieldBorder = Color(0xFF333333)
private val BlueAccent = Color(0xFF0095F6)
private val TextWhite = Color.White
private val TextGray = Color(0xFF8E8E8E)
private val SuccessGreen = Color(0xFF4CAF50)
private val ErrorRed = Color(0xFFFF6B6B)

// Registration steps
private enum class RegistrationStep {
    EMAIL, NAME, PHONE, PASSWORD
}

// Registration method
private enum class RegistrationMethod {
    EMAIL, PHONE
}

/**
 * Register Screen - Step-by-step registration wizard with live validation
 */
@Composable
fun RegisterScreen(
    onNavigateToLogin: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val registerState by viewModel.registerState.collectAsStateWithLifecycle()
    val emailValidationState by viewModel.emailValidationState.collectAsStateWithLifecycle()
    val phoneValidationState by viewModel.phoneValidationState.collectAsStateWithLifecycle()
    
    // Registration method toggle
    var registrationMethod by remember { mutableStateOf(RegistrationMethod.EMAIL) }
    
    // Step states
    var currentStep by remember { mutableStateOf(RegistrationStep.EMAIL) }
    
    // Form data
    var email by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var isDetectingLocation by remember { mutableStateOf(false) }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    
    // Trigger validation on input change
    LaunchedEffect(email) {
        if (registrationMethod == RegistrationMethod.EMAIL && email.isNotBlank()) {
            viewModel.validateEmail(email)
        }
    }
    
    LaunchedEffect(phone) {
        if (registrationMethod == RegistrationMethod.PHONE && phone.length >= 10) {
            viewModel.validatePhone(phone)
        }
    }
    
    // Navigate on success
    LaunchedEffect(registerState) {
        when (registerState) {
            is UiState.Success -> {
                // Determine previous step to ensure clean navigation
                // Always redirect to login as per flow requirements
                onNavigateToLogin()
                
                // Show success message? (Ideally handled by Login screen or Toast)
            }
            else -> {}
        }
    }
    
    val isLoading = registerState is UiState.Loading
    val errorMessage = if (registerState is UiState.Error) {
        (registerState as UiState.Error).message
    } else null
    
    // Handle back navigation
    val onBack: () -> Unit = {
        when (currentStep) {
            RegistrationStep.EMAIL -> onNavigateToLogin()
            RegistrationStep.NAME -> currentStep = RegistrationStep.EMAIL
            RegistrationStep.PHONE -> currentStep = RegistrationStep.NAME
            RegistrationStep.PASSWORD -> {
                if (registrationMethod == RegistrationMethod.PHONE) {
                    currentStep = RegistrationStep.PHONE // Go back to Phone Step
                } else {
                    currentStep = RegistrationStep.NAME // Go back to Name Step 
                }
            }
        }
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .statusBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            
            // Back button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = TextWhite
                    )
                }
            }
            
            // Progress indicator
            val progressValue = when (currentStep) {
                RegistrationStep.EMAIL -> 0.25f
                RegistrationStep.NAME -> 0.5f
                RegistrationStep.PHONE -> 0.75f
                RegistrationStep.PASSWORD -> 1f
            }
            
            LinearProgressIndicator(
                progress = progressValue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .padding(horizontal = 16.dp),
                color = BlueAccent,
                trackColor = DarkFieldBorder
            )
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // Step Content with animation
            AnimatedContent(
                targetState = currentStep,
                transitionSpec = {
                    slideInHorizontally { width -> width } + fadeIn() togetherWith
                    slideOutHorizontally { width -> -width } + fadeOut()
                },
                label = "step_transition"
            ) { step ->
                when (step) {
                    RegistrationStep.EMAIL -> EmailStepWithValidation(
                        email = email,
                        onEmailChange = { email = it },
                        phone = phone,
                        onPhoneChange = { phone = it },
                        registrationMethod = registrationMethod,
                        onMethodChange = { 
                            registrationMethod = it
                            viewModel.resetEmailValidation()
                            viewModel.resetPhoneValidation()
                        },
                        emailValidationState = emailValidationState,
                        phoneValidationState = phoneValidationState,
                        onNext = { 
                            if (registrationMethod == RegistrationMethod.EMAIL && emailValidationState is ValidationState.AccountFound) {
                                onNavigateToLogin()
                            } else if (registrationMethod == RegistrationMethod.PHONE && phoneValidationState is ValidationState.AccountFound) {
                                onNavigateToLogin()
                            } else {
                                currentStep = RegistrationStep.NAME 
                            }
                        },
                        isLoading = isLoading
                    )
                    RegistrationStep.NAME -> NameStep(
                        name = name,
                        onNameChange = { name = it },
                        location = location,
                        onLocationChange = { location = it },
                        onDetectLocation = {
                            // No-op for now - user enters city manually
                        },
                        isDetectingLocation = isDetectingLocation,
                        onNext = { 
                            // Always go to Password step next (Phone/Email collected in Step 1)
                            currentStep = RegistrationStep.PASSWORD 
                        },
                        isLoading = isLoading
                    )
                    RegistrationStep.PHONE -> PhoneStepWithValidation(
                        phone = phone,
                        onPhoneChange = { phone = it },
                        registrationMethod = registrationMethod,
                        phoneValidationState = phoneValidationState,
                        onNext = {
                            if (phoneValidationState is ValidationState.AccountFound) {
                                onNavigateToLogin()
                            } else {
                                currentStep = RegistrationStep.PASSWORD
                            }
                        },
                        isLoading = isLoading
                    )
                    RegistrationStep.PASSWORD -> PasswordStep(
                        password = password,
                        confirmPassword = confirmPassword,
                        passwordVisible = passwordVisible,
                        onPasswordChange = { password = it },
                        onConfirmPasswordChange = { confirmPassword = it },
                        onPasswordToggle = { passwordVisible = !passwordVisible },
                        onSubmit = {
                            if (registrationMethod == RegistrationMethod.PHONE) {
                                viewModel.registerWithPhone(name, phone, password)
                            } else {
                                viewModel.registerWithEmail(email, password, name, phone = "", location = location)
                            }
                        },
                        isLoading = isLoading,
                        errorMessage = errorMessage
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(48.dp))
            
            // Login link at bottom
            TextButton(onClick = onNavigateToLogin) {
                Text(
                    "I already have an account",
                    color = BlueAccent,
                    fontWeight = FontWeight.Medium
                )
            }
            
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

// Step 1: Email with live validation
@Composable
private fun EmailStepWithValidation(
    email: String,
    onEmailChange: (String) -> Unit,
    phone: String,
    onPhoneChange: (String) -> Unit,
    registrationMethod: RegistrationMethod,
    onMethodChange: (RegistrationMethod) -> Unit,
    emailValidationState: ValidationState,
    phoneValidationState: ValidationState,
    onNext: () -> Unit,
    isLoading: Boolean
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = if (registrationMethod == RegistrationMethod.EMAIL) 
                "What's your email\naddress?" else "Register with phone",
            style = MaterialTheme.typography.headlineMedium,
            color = TextWhite,
            fontWeight = FontWeight.Bold,
            lineHeight = 36.sp
        )
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Text(
            text = if (registrationMethod == RegistrationMethod.EMAIL)
                "Enter the email address at which you\ncan be contacted."
            else "We'll send you an OTP to verify.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextGray
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        if (registrationMethod == RegistrationMethod.EMAIL) {
            // Email field with validation indicator
            StepTextFieldWithValidation(
                value = email,
                onValueChange = onEmailChange,
                label = "Email address",
                validationState = emailValidationState,
                enabled = !isLoading,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Done
                )
            )
        } else {
            // Phone field with validation indicator (for phone registration)
            StepTextFieldWithValidation(
                value = phone,
                onValueChange = onPhoneChange,
                label = "Phone number (with country code)",
                validationState = phoneValidationState,
                enabled = !isLoading,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Done
                )
            )
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Toggle registration method
        TextButton(
            onClick = {
                onMethodChange(
                    if (registrationMethod == RegistrationMethod.EMAIL) 
                        RegistrationMethod.PHONE else RegistrationMethod.EMAIL
                )
            }
        ) {
            Text(
                if (registrationMethod == RegistrationMethod.EMAIL)
                    "Register with phone instead?"
                else "Register with email instead?",
                color = BlueAccent
            )
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Next button - only enabled if validation passed or account found
        val canProceed = when (registrationMethod) {
            RegistrationMethod.EMAIL -> emailValidationState is ValidationState.Valid || emailValidationState is ValidationState.AccountFound
            RegistrationMethod.PHONE -> phoneValidationState is ValidationState.Valid || phoneValidationState is ValidationState.AccountFound
        }
        
        val buttonText = if ((registrationMethod == RegistrationMethod.EMAIL && emailValidationState is ValidationState.AccountFound) || 
                             (registrationMethod == RegistrationMethod.PHONE && phoneValidationState is ValidationState.AccountFound)) {
            "Login"
        } else {
            "Next"
        }
        
        StepButton(
            text = buttonText,
            onClick = onNext,
            enabled = canProceed && !isLoading,
            isLoading = isLoading
        )
    }
}

// Step 2: Name + Location
@Composable
private fun NameStep(
    name: String,
    onNameChange: (String) -> Unit,
    location: String,
    onLocationChange: (String) -> Unit,
    onDetectLocation: () -> Unit,
    isDetectingLocation: Boolean,
    onNext: () -> Unit,
    isLoading: Boolean
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = "What's your name?",
            style = MaterialTheme.typography.headlineMedium,
            color = TextWhite,
            fontWeight = FontWeight.Bold
        )
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Text(
            text = "Enter your full name as it appears\non official documents.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextGray
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        StepTextField(
            value = name,
            onValueChange = onNameChange,
            label = "Full name",
            enabled = !isLoading,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
        )
        
        Spacer(modifier = Modifier.height(20.dp))
        
        // Location Section
        Text(
            text = "Your City/Location",
            style = MaterialTheme.typography.titleMedium,
            color = TextWhite,
            fontWeight = FontWeight.SemiBold
        )
        
        Spacer(modifier = Modifier.height(4.dp))
        
        Text(
            text = "This helps people find work near you",
            style = MaterialTheme.typography.bodySmall,
            color = TextGray
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = location,
                onValueChange = onLocationChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("e.g. Mumbai, Delhi", color = TextGray) },
                singleLine = true,
                enabled = !isLoading && !isDetectingLocation,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextWhite,
                    unfocusedTextColor = TextWhite,
                    focusedContainerColor = DarkFieldBg,
                    unfocusedContainerColor = DarkFieldBg,
                    disabledContainerColor = DarkFieldBg,
                    focusedBorderColor = DarkFieldBorder,
                    unfocusedBorderColor = DarkFieldBorder,
                    cursorColor = TextWhite
                ),
                shape = RoundedCornerShape(12.dp)
            )
            
            Spacer(modifier = Modifier.width(8.dp))
            
            // Auto-detect location button
            IconButton(
                onClick = onDetectLocation,
                enabled = !isLoading && !isDetectingLocation,
                modifier = Modifier
                    .size(48.dp)
                    .background(BlueAccent.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
            ) {
                if (isDetectingLocation) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = BlueAccent,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = "Auto-detect location",
                        tint = BlueAccent
                    )
                }
            }
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        StepButton(
            text = "Next",
            onClick = onNext,
            enabled = name.isNotBlank() && location.isNotBlank() && !isLoading,
            isLoading = isLoading
        )
    }
}

// Step 3: Phone with validation
@Composable
private fun PhoneStepWithValidation(
    phone: String,
    onPhoneChange: (String) -> Unit,
    registrationMethod: RegistrationMethod,
    phoneValidationState: ValidationState,
    onNext: () -> Unit,
    isLoading: Boolean
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = "What's your phone\nnumber?",
            style = MaterialTheme.typography.headlineMedium,
            color = TextWhite,
            fontWeight = FontWeight.Bold,
            lineHeight = 36.sp
        )
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Text(
            text = if (registrationMethod == RegistrationMethod.PHONE)
                "We'll send an OTP to verify this number."
            else "We'll use this for verification and\nimportant notifications.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextGray
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        StepTextFieldWithValidation(
            value = phone,
            onValueChange = onPhoneChange,
            label = "Phone number (with country code)",
            validationState = if (registrationMethod == RegistrationMethod.PHONE) phoneValidationState else ValidationState.Idle,
            enabled = !isLoading,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Done
            )
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // For phone registration, need validation to pass or account found
        val canProceed = when {
            registrationMethod == RegistrationMethod.PHONE -> {
                phone.length >= 10 && (phoneValidationState is ValidationState.Valid || phoneValidationState is ValidationState.AccountFound)
            }
            else -> phone.length >= 10
        }
        
        val buttonText = if (registrationMethod == RegistrationMethod.PHONE && phoneValidationState is ValidationState.AccountFound) {
            "Login"
        } else {
            if (registrationMethod == RegistrationMethod.PHONE) "Get OTP" else "Next"
        }
        
        StepButton(
            text = buttonText,
            onClick = onNext,
            enabled = canProceed && !isLoading,
            isLoading = isLoading
        )
    }
}

// Step 4: Password
@Composable
private fun PasswordStep(
    password: String,
    confirmPassword: String,
    passwordVisible: Boolean,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onPasswordToggle: () -> Unit,
    onSubmit: () -> Unit,
    isLoading: Boolean,
    errorMessage: String?
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = "Create a password",
            style = MaterialTheme.typography.headlineMedium,
            color = TextWhite,
            fontWeight = FontWeight.Bold
        )
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Text(
            text = "Your password must be at least\n6 characters long.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextGray
        )
        
        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = errorMessage,
                color = ErrorRed,
                style = MaterialTheme.typography.bodySmall
            )
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        StepTextField(
            value = password,
            onValueChange = onPasswordChange,
            label = "Password",
            isPassword = true,
            passwordVisible = passwordVisible,
            onPasswordToggle = onPasswordToggle,
            enabled = !isLoading,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Next
            )
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        StepTextField(
            value = confirmPassword,
            onValueChange = onConfirmPasswordChange,
            label = "Confirm password",
            isPassword = true,
            passwordVisible = passwordVisible,
            onPasswordToggle = onPasswordToggle,
            enabled = !isLoading,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            )
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        StepButton(
            text = "Create account",
            onClick = onSubmit,
            enabled = password.length >= 6 && password == confirmPassword && !isLoading,
            isLoading = isLoading
        )
    }
}

// Text field with validation indicator
@Composable
private fun StepTextFieldWithValidation(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    validationState: ValidationState,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    Column {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(label, color = TextGray) },
            trailingIcon = {
                when (validationState) {
                    is ValidationState.Validating -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = BlueAccent
                        )
                    }
                    is ValidationState.Valid -> {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = "Valid",
                            tint = SuccessGreen
                        )
                    }
                    is ValidationState.Invalid -> {
                        Icon(
                            Icons.Default.Error,
                            contentDescription = "Invalid",
                            tint = ErrorRed
                        )
                    }
                    is ValidationState.AccountFound -> {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = "Account Found",
                            tint = BlueAccent
                        )
                    }
                    else -> {}
                }
            },
            singleLine = true,
            enabled = enabled,
            keyboardOptions = keyboardOptions,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = TextWhite,
                unfocusedTextColor = TextWhite,
                focusedContainerColor = DarkFieldBg,
                unfocusedContainerColor = DarkFieldBg,
                disabledContainerColor = DarkFieldBg,
                focusedBorderColor = when (validationState) {
                    is ValidationState.Valid -> SuccessGreen
                    is ValidationState.AccountFound -> BlueAccent
                    is ValidationState.Invalid -> ErrorRed
                    else -> DarkFieldBorder
                },
                unfocusedBorderColor = DarkFieldBorder,
                focusedLabelColor = TextGray,
                unfocusedLabelColor = TextGray,
                cursorColor = TextWhite
            ),
            shape = RoundedCornerShape(12.dp)
        )
        
        // Show validation message
        when (validationState) {
            is ValidationState.Invalid -> {
                Text(
                    text = validationState.message,
                    color = ErrorRed,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                )
            }
            is ValidationState.AccountFound -> {
                Text(
                    text = validationState.message,
                    color = BlueAccent,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                )
            }
            is ValidationState.Error -> {
                Text(
                    text = validationState.message,
                    color = ErrorRed,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                )
            }
            else -> {}
        }
    }
}

// Basic text field (unchanged)
@Composable
private fun StepTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onPasswordToggle: (() -> Unit)? = null,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label, color = TextGray) },
        trailingIcon = if (isPassword && onPasswordToggle != null) {
            {
                IconButton(onClick = onPasswordToggle) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = "Toggle password",
                        tint = TextGray
                    )
                }
            }
        } else null,
        visualTransformation = if (isPassword && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
        singleLine = true,
        enabled = enabled,
        keyboardOptions = keyboardOptions,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TextWhite,
            unfocusedTextColor = TextWhite,
            focusedContainerColor = DarkFieldBg,
            unfocusedContainerColor = DarkFieldBg,
            disabledContainerColor = DarkFieldBg,
            focusedBorderColor = DarkFieldBorder,
            unfocusedBorderColor = DarkFieldBorder,
            focusedLabelColor = TextGray,
            unfocusedLabelColor = TextGray,
            cursorColor = TextWhite
        ),
        shape = RoundedCornerShape(12.dp)
    )
}

@Composable
private fun StepButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean,
    isLoading: Boolean
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = BlueAccent,
            disabledContainerColor = BlueAccent.copy(alpha = 0.5f)
        )
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = TextWhite,
                strokeWidth = 2.dp
            )
        } else {
            Text(
                text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp
            )
        }
    }
}
