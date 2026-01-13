package com.relo.appie.presentation.ui.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.domain.model.UiState
import com.relo.appie.presentation.components.FullScreenLoading
import com.relo.appie.presentation.theme.DeepPurple
import com.relo.appie.presentation.theme.DeepNavy
import com.relo.appie.presentation.theme.Success

/**
 * OTP Login Screen - Pure OTP-based authentication
 * Supports Email OTP and Phone Number OTP
 * Replaces traditional password reset flow
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OtpLoginScreen(
    onNavigateBack: () -> Unit,
    onLoginSuccess: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val loginState by viewModel.loginState.collectAsStateWithLifecycle()
    
    var selectedMethod by remember { mutableStateOf(OtpMethod.EMAIL) }
    var emailOrPhone by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var otpSent by remember { mutableStateOf(false) }
    var countdown by remember { mutableStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    
    // Handle login success
    LaunchedEffect(loginState) {
        if (loginState is UiState.Success) {
            onLoginSuccess()
        }
        if (loginState is UiState.Error) {
            errorMessage = (loginState as UiState.Error).message
        }
    }
    
    // OTP countdown timer
    LaunchedEffect(otpSent, countdown) {
        if (otpSent && countdown > 0) {
            kotlinx.coroutines.delay(1000)
            countdown--
        }
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Login with OTP", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        containerColor = Color.White
    ) { paddingValues ->
        
        if (loginState is UiState.Loading) {
            FullScreenLoading(message = "Fetching...")
            return@Scaffold
        }
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(24.dp))
            
            // Icon
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = DeepPurple
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = "Secure OTP Login",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = DeepNavy
            )
            
            Text(
                text = "Enter your email or phone to receive OTP",
                style = MaterialTheme.typography.bodyMedium,
                color = DeepNavy.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // OTP Method Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FilterChip(
                    selected = selectedMethod == OtpMethod.EMAIL,
                    onClick = { 
                        selectedMethod = OtpMethod.EMAIL
                        otpSent = false
                        emailOrPhone = ""
                        otpCode = ""
                    },
                    label = { Text("Email OTP") },
                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = selectedMethod == OtpMethod.PHONE,
                    onClick = { 
                        selectedMethod = OtpMethod.PHONE
                        otpSent = false
                        emailOrPhone = ""
                        otpCode = ""
                    },
                    label = { Text("Phone OTP") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.weight(1f)
                )
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Email/Phone Input
            OutlinedTextField(
                value = emailOrPhone,
                onValueChange = { emailOrPhone = it },
                label = { 
                    Text(if (selectedMethod == OtpMethod.EMAIL) "Email Address" else "Phone Number")
                },
                leadingIcon = {
                    Icon(
                        if (selectedMethod == OtpMethod.EMAIL) Icons.Default.Email else Icons.Default.Phone,
                        contentDescription = null
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (selectedMethod == OtpMethod.EMAIL) 
                        KeyboardType.Email else KeyboardType.Phone
                ),
                singleLine = true,
                enabled = !otpSent
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // OTP Input (visible after OTP sent)
            if (otpSent) {
                OutlinedTextField(
                    value = otpCode,
                    onValueChange = { if (it.length <= 6) otpCode = it },
                    label = { Text("Enter 6-digit OTP") },
                    leadingIcon = {
                        Icon(Icons.Default.Pin, contentDescription = null)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // Resend OTP
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (countdown > 0) "Resend in ${countdown}s" else "Didn't receive?",
                        style = MaterialTheme.typography.bodySmall,
                        color = DeepNavy.copy(alpha = 0.7f)
                    )
                    if (countdown == 0) {
                        TextButton(
                            onClick = {
                                // Resend OTP
                                countdown = 60
                                errorMessage = null
                            }
                        ) {
                            Text("Resend OTP")
                        }
                    }
                }
            }
            
            // Error message
            errorMessage?.let { error ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = error,
                    color = Color.Red,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Action Button
            Button(
                onClick = {
                    errorMessage = null
                    if (!otpSent) {
                        // Validate and send OTP
                        if (emailOrPhone.isBlank()) {
                            errorMessage = "Please enter your ${if (selectedMethod == OtpMethod.EMAIL) "email" else "phone number"}"
                            return@Button
                        }
                        // TODO: Call ViewModel to send OTP
                        otpSent = true
                        countdown = 60
                    } else {
                        // Verify OTP
                        if (otpCode.length != 6) {
                            errorMessage = "Please enter valid 6-digit OTP"
                            return@Button
                        }
                        // TODO: Integrate with Firebase OTP verification
                        // viewModel.verifyOtp(emailOrPhone, otpCode, selectedMethod)
                        // For now, simulate OTP verification (remove in production)
                        onLoginSuccess()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(containerColor = DeepPurple)
            ) {
                Text(
                    text = if (!otpSent) "Send OTP" else "Verify & Login",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Security note
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Success.copy(alpha = 0.1f))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.Security,
                        contentDescription = null,
                        tint = Success,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "OTP expires in 5 minutes. Max 3 attempts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DeepNavy.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

enum class OtpMethod {
    EMAIL, PHONE
}
