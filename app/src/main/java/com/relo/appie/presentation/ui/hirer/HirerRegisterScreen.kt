package com.relo.appie.presentation.ui.hirer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.relo.appie.domain.model.SkillCategory
import com.relo.appie.domain.model.UiState


// Modern Dark Theme Colors
private val BgDark = Color(0xFF0A0A0F)
private val CardDark = Color(0xFF14141A)
private val SurfaceDark = Color(0xFF1C1C24)
private val AccentGreen = Color(0xFF10B981)
private val AccentGreenLight = Color(0xFF34D399)
private val TextWhite = Color(0xFFF9FAFB)
private val TextGray = Color(0xFF9CA3AF)
private val TextMuted = Color(0xFF6B7280)
private val BorderDark = Color(0xFF374151)
private val ErrorRed = Color(0xFFEF4444)

/**
 * Modern Hirer Registration Screen
 * Premium dark theme with step-by-step flow
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HirerRegisterScreen(
    onNavigateBack: () -> Unit,
    onRegisterSuccess: () -> Unit,
    viewModel: HirerAuthViewModel = hiltViewModel()
) {
    val registerState by viewModel.registerState.collectAsStateWithLifecycle()
    
    // Form State
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var businessName by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    
    // Job Details
    var selectedJobType by remember { mutableStateOf(SkillCategory.HELPER) }
    var dailyWage by remember { mutableStateOf("") }
    var locationCity by remember { mutableStateOf("") }
    var locationArea by remember { mutableStateOf("") }
    var isImmediate by remember { mutableStateOf(true) }
    var jobTypeExpanded by remember { mutableStateOf(false) }
    
    // Validation
    val isNameValid = name.length >= 2
    val isPhoneValid = phone.length == 10
    val isPasswordValid = password.length >= 6
    val isPasswordMatch = password == confirmPassword && confirmPassword.isNotEmpty()
    val isBusinessValid = businessName.isNotEmpty()
    val isWageValid = dailyWage.isNotEmpty() && (dailyWage.toIntOrNull() ?: 0) > 0
    val isLocationValid = locationCity.isNotEmpty()
    
    val canSubmit = isNameValid && isPhoneValid && isPasswordValid && isPasswordMatch && 
                    isBusinessValid && isWageValid && isLocationValid
    
    // Handle register state
    LaunchedEffect(registerState) {
        when (registerState) {
            is UiState.Success -> onRegisterSuccess()
            is UiState.Error -> errorMessage = (registerState as UiState.Error).message
            else -> {}
        }
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .statusBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            // Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(AccentGreen, AccentGreen.copy(alpha = 0.3f), Color.Transparent)
                        )
                    )
                    .padding(20.dp)
            ) {
                Column {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .size(40.dp)
                            .background(Color.White.copy(alpha = 0.1f), CircleShape)
                    ) {
                        Icon(Icons.Default.ArrowBack, "Back", tint = TextWhite)
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Text(
                        "Start Hiring Today",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextWhite
                    )
                    Text(
                        "Register and post your first job",
                        fontSize = 14.sp,
                        color = TextWhite.copy(alpha = 0.7f)
                    )
                }
            }
            
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // Section 1: Your Details
                FormSection(
                    title = "Your Details",
                    icon = Icons.Default.Person
                ) {
                    // Name
                    ModernTextField(
                        value = name,
                        onValueChange = { name = it.filter { c -> c.isLetter() || c.isWhitespace() } },
                        label = "Full Name",
                        placeholder = "Enter your name",
                        leadingIcon = Icons.Default.Person,
                        isValid = isNameValid,
                        validationMessage = if (name.isNotEmpty() && !isNameValid) "At least 2 characters" else null
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Phone
                    ModernTextField(
                        value = phone,
                        onValueChange = { if (it.length <= 10) phone = it.filter { c -> c.isDigit() } },
                        label = "Phone Number",
                        placeholder = "10-digit mobile number",
                        leadingIcon = Icons.Default.Phone,
                        prefix = "+91 ",
                        keyboardType = KeyboardType.Number,
                        isValid = isPhoneValid,
                        validationMessage = if (phone.isNotEmpty() && !isPhoneValid) "Enter 10 digits" else null
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Business Name
                    ModernTextField(
                        value = businessName,
                        onValueChange = { businessName = it },
                        label = "Shop / Business Name",
                        placeholder = "e.g., Sharma General Store",
                        leadingIcon = Icons.Default.Store,
                        isValid = isBusinessValid
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Password
                    ModernTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = "Password",
                        placeholder = "Minimum 6 characters",
                        leadingIcon = Icons.Default.Lock,
                        isPassword = true,
                        passwordVisible = passwordVisible,
                        onPasswordToggle = { passwordVisible = !passwordVisible },
                        isValid = isPasswordValid,
                        validationMessage = if (password.isNotEmpty() && !isPasswordValid) "Min 6 characters required" else null
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Confirm Password
                    ModernTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = "Confirm Password",
                        placeholder = "Re-enter your password",
                        leadingIcon = Icons.Default.Lock,
                        isPassword = true,
                        passwordVisible = passwordVisible,
                        isValid = isPasswordMatch,
                        isError = confirmPassword.isNotEmpty() && !isPasswordMatch,
                        validationMessage = if (confirmPassword.isNotEmpty() && !isPasswordMatch) "Passwords don't match" else null
                    )
                }
                
                // Section 2: Job Details
                FormSection(
                    title = "First Job Posting",
                    icon = Icons.Default.Work,
                    subtitle = "Start getting applicants right away"
                ) {
                    // Job Type Dropdown
                    ExposedDropdownMenuBox(
                        expanded = jobTypeExpanded,
                        onExpandedChange = { jobTypeExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedJobType.displayName(),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Worker Type", color = TextGray) },
                            trailingIcon = { 
                                Icon(
                                    if (jobTypeExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    null,
                                    tint = TextGray
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = TextWhite,
                                unfocusedTextColor = TextWhite,
                                focusedContainerColor = SurfaceDark,
                                unfocusedContainerColor = SurfaceDark,
                                focusedBorderColor = AccentGreen,
                                unfocusedBorderColor = BorderDark
                            )
                        )
                        ExposedDropdownMenu(
                            expanded = jobTypeExpanded,
                            onDismissRequest = { jobTypeExpanded = false },
                            modifier = Modifier.background(CardDark)
                        ) {
                            listOf(
                                SkillCategory.HELPER,
                                SkillCategory.LOADER,
                                SkillCategory.SHOP_WORK,
                                SkillCategory.DRIVER,
                                SkillCategory.PAINTER,
                                SkillCategory.MASON,
                                SkillCategory.GENERAL
                            ).forEach { type ->
                                DropdownMenuItem(
                                    text = { Text(type.displayName(), color = TextWhite) },
                                    onClick = {
                                        selectedJobType = type
                                        jobTypeExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Daily Wage
                    ModernTextField(
                        value = dailyWage,
                        onValueChange = { dailyWage = it.filter { c -> c.isDigit() } },
                        label = "Daily Wage",
                        placeholder = "e.g., 500",
                        leadingIcon = Icons.Default.CurrencyRupee,
                        suffix = "/day",
                        keyboardType = KeyboardType.Number,
                        isValid = isWageValid
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Location
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(modifier = Modifier.weight(1f)) {
                            ModernTextField(
                                value = locationArea,
                                onValueChange = { locationArea = it },
                                label = "Area",
                                placeholder = "Locality"
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            ModernTextField(
                                value = locationCity,
                                onValueChange = { locationCity = it },
                                label = "City",
                                placeholder = "City name",
                                isValid = isLocationValid
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Walk-in Toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceDark, RoundedCornerShape(12.dp))
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Walk-In Available", color = TextWhite, fontWeight = FontWeight.Medium)
                            Text("Workers can join immediately", color = TextMuted, fontSize = 12.sp)
                        }
                        Switch(
                            checked = isImmediate,
                            onCheckedChange = { isImmediate = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = AccentGreen,
                                checkedTrackColor = AccentGreen.copy(alpha = 0.3f),
                                uncheckedThumbColor = TextGray,
                                uncheckedTrackColor = BorderDark
                            )
                        )
                    }
                }
                
                // Error message
                errorMessage?.let { message ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ErrorRed.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Error, null, tint = ErrorRed)
                        Text(message, color = ErrorRed, fontSize = 14.sp)
                    }
                }
                
                // Submit Button
                Button(
                    onClick = { 
                        errorMessage = null
                        viewModel.register(
                            name = name,
                            phone = phone,
                            password = password,
                            businessName = businessName,
                            skillCategory = selectedJobType,
                            wage = dailyWage.toDoubleOrNull() ?: 0.0,
                            locationCity = locationCity,
                            locationArea = locationArea,
                            isImmediate = isImmediate
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    enabled = canSubmit && registerState !is UiState.Loading,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentGreen,
                        disabledContainerColor = AccentGreen.copy(alpha = 0.3f)
                    )
                ) {
                    if (registerState is UiState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Default.Rocket, null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Register & Post Job", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
                
                // Login Link
                TextButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Already registered? Sign In", color = AccentGreen)
                }
                
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun FormSection(
    title: String,
    icon: ImageVector,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CardDark, RoundedCornerShape(16.dp))
            .padding(20.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(AccentGreen.copy(alpha = 0.15f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = AccentGreen, modifier = Modifier.size(18.dp))
            }
            Column {
                Text(title, color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                subtitle?.let {
                    Text(it, color = TextMuted, fontSize = 12.sp)
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        content()
    }
}

@Composable
private fun ModernTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    leadingIcon: ImageVector? = null,
    prefix: String? = null,
    suffix: String? = null,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onPasswordToggle: (() -> Unit)? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    isValid: Boolean = true,
    isError: Boolean = false,
    validationMessage: String? = null
) {
    Column {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label, color = TextGray) },
            placeholder = { Text(placeholder, color = TextMuted) },
            leadingIcon = leadingIcon?.let { { Icon(it, null, tint = TextGray) } },
            prefix = prefix?.let { { Text(it, color = TextGray) } },
            suffix = suffix?.let { { Text(it, color = TextMuted) } },
            trailingIcon = if (isPassword && onPasswordToggle != null) { {
                IconButton(onClick = onPasswordToggle) {
                    Icon(
                        if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        null,
                        tint = TextGray
                    )
                }
            } } else if (value.isNotEmpty() && isValid && !isError) { {
                Icon(Icons.Default.CheckCircle, null, tint = AccentGreen, modifier = Modifier.size(20.dp))
            } } else null,
            visualTransformation = if (isPassword && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            singleLine = true,
            isError = isError,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = TextWhite,
                unfocusedTextColor = TextWhite,
                focusedContainerColor = SurfaceDark,
                unfocusedContainerColor = SurfaceDark,
                focusedBorderColor = if (isError) ErrorRed else AccentGreen,
                unfocusedBorderColor = if (isError) ErrorRed else BorderDark,
                cursorColor = AccentGreen,
                errorBorderColor = ErrorRed
            )
        )
        validationMessage?.let {
            Text(
                it,
                color = ErrorRed,
                fontSize = 11.sp,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
            )
        }
    }
}
