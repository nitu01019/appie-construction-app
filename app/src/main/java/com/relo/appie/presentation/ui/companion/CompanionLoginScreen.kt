package com.relo.appie.presentation.ui.companion

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.relo.appie.domain.model.UiState

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * COMPANION LOGIN SCREEN - FIRESTORE-ONLY OTP FLOW
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * FLOW:
 * 1. Companion enters phone number
 * 2. Clicks "Get OTP" → OTP appears on Manager's app screen
 * 3. Manager tells OTP verbally to Companion
 * 4. Companion enters OTP → Verified → Login
 * 
 * NO SMS, NO Firebase Phone Auth - Simple and fast!
 * 
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompanionLoginScreen(
    onNavigateBack: () -> Unit,
    onLoginSuccess: () -> Unit,
    viewModel: CompanionAuthViewModel = hiltViewModel()
) {
    // UI States
    val otpState by viewModel.otpState.collectAsStateWithLifecycle()
    val loginState by viewModel.loginState.collectAsStateWithLifecycle()
    
    var phoneNumber by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var countdown by remember { mutableStateOf(0) }
    var managerName by remember { mutableStateOf<String?>(null) }
    
    // Countdown timer for OTP expiry
    LaunchedEffect(countdown) {
        if (countdown > 0) {
            kotlinx.coroutines.delay(1000)
            countdown--
        }
    }
    
    // Handle OTP state changes
    LaunchedEffect(otpState) {
        when (val state = otpState) {
            is CompanionOtpUiState.OtpSent -> {
                managerName = state.managerName
                countdown = state.expiresInSeconds
            }
            is CompanionOtpUiState.Success -> {
                onLoginSuccess()
            }
            is CompanionOtpUiState.Expired -> {
                countdown = 0
            }
            else -> {}
        }
    }
    
    // Handle login success
    LaunchedEffect(loginState) {
        if (loginState is UiState.Success) {
            onLoginSuccess()
        }
    }
    
    // Determine current screen
    val showOtpInput = otpState is CompanionOtpUiState.OtpSent ||
                       otpState is CompanionOtpUiState.Verifying ||
                       otpState is CompanionOtpUiState.WrongOtp ||
                       otpState is CompanionOtpUiState.Expired ||
                       otpState is CompanionOtpUiState.MaxAttempts
    
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Header Background
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF1A237E),
                                Color(0xFF3949AB)
                            )
                        )
                    )
            )
            
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Back Button
                Row(modifier = Modifier.fillMaxWidth()) {
                    IconButton(
                        onClick = {
                            if (showOtpInput) {
                                viewModel.goBackToPhoneEntry()
                                otp = ""
                            } else {
                                onNavigateBack()
                            }
                        },
                        colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White)
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
                
                Spacer(modifier = Modifier.height(20.dp))
                
                // Title
                Text(
                    text = "Companion Login",
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                
                Text(
                    text = "Access your work profile",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.8f)
                )
                
                Spacer(modifier = Modifier.height(60.dp))
                
                // Auth Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (!showOtpInput) {
                            // ═══════════════════════════════════════════════════════════
                            // STAGE 1: ENTER PHONE NUMBER
                            // ═══════════════════════════════════════════════════════════
                            PhoneInputSection(
                                phoneNumber = phoneNumber,
                                onPhoneChange = { 
                                    if (it.length <= 10) phoneNumber = it.filter { char -> char.isDigit() } 
                                },
                                isLoading = otpState is CompanionOtpUiState.Loading,
                                errorMessage = (otpState as? CompanionOtpUiState.Error)?.message,
                                onRequestOtp = {
                                    viewModel.requestOtp(phoneNumber)
                                }
                            )
                        } else {
                            // ═══════════════════════════════════════════════════════════
                            // STAGE 2: ENTER OTP
                            // ═══════════════════════════════════════════════════════════
                            OtpInputSection(
                                otp = otp,
                                onOtpChange = { 
                                    if (it.length <= 6) otp = it.filter { char -> char.isDigit() }
                                },
                                managerName = managerName,
                                countdown = countdown,
                                isVerifying = otpState is CompanionOtpUiState.Verifying,
                                errorMessage = when (val state = otpState) {
                                    is CompanionOtpUiState.WrongOtp -> state.message
                                    is CompanionOtpUiState.Expired -> state.message
                                    is CompanionOtpUiState.MaxAttempts -> state.message
                                    is CompanionOtpUiState.Error -> state.message
                                    else -> null
                                },
                                onVerifyOtp = {
                                    viewModel.verifyOtp(otp)
                                },
                                onResendOtp = {
                                    otp = ""
                                    viewModel.requestOtp(phoneNumber)
                                }
                            )
                        }
                    }
                }
                
                Spacer(modifier = Modifier.weight(1f))
                
                // Help text
                Text(
                    text = "Ask your manager for the OTP code",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Phone Input Section - Stage 1
 */
@Composable
private fun PhoneInputSection(
    phoneNumber: String,
    onPhoneChange: (String) -> Unit,
    isLoading: Boolean,
    errorMessage: String?,
    onRequestOtp: () -> Unit
) {
    Text(
        text = "Enter Your Phone Number",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold
    )
    
    // Info card
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFE3F2FD)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Default.Info,
                contentDescription = null,
                tint = Color(0xFF1565C0),
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "OTP will appear on your manager's phone. Ask them for the code.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF1565C0)
            )
        }
    }
    
    OutlinedTextField(
        value = phoneNumber,
        onValueChange = onPhoneChange,
        label = { Text("Phone Number") },
        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
        prefix = { Text("+91 ") },
        modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        isError = errorMessage != null
    )
    
    // Error message
    errorMessage?.let { message ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Default.Error,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
    
    Button(
        onClick = onRequestOtp,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = RoundedCornerShape(12.dp),
        enabled = phoneNumber.length == 10 && !isLoading,
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A237E))
    ) {
        if (isLoading) {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
        } else {
            Text("Get OTP", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * OTP Input Section - Stage 2
 */
@Composable
private fun OtpInputSection(
    otp: String,
    onOtpChange: (String) -> Unit,
    managerName: String?,
    countdown: Int,
    isVerifying: Boolean,
    errorMessage: String?,
    onVerifyOtp: () -> Unit,
    onResendOtp: () -> Unit
) {
    Text(
        text = "Enter OTP",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold
    )
    
    // Success info
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF2E7D32),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "OTP sent to ${managerName ?: "your manager"}'s app",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF2E7D32),
                    fontWeight = FontWeight.Medium
                )
            }
            
            // Countdown timer
            if (countdown > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.Timer,
                        contentDescription = null,
                        tint = Color(0xFF1565C0),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Expires in ${countdown / 60}:${(countdown % 60).toString().padStart(2, '0')}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF1565C0)
                    )
                }
            }
        }
    }
    
    OutlinedTextField(
        value = otp,
        onValueChange = onOtpChange,
        label = { Text("6-Digit OTP") },
        leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
        modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        isError = errorMessage != null
    )
    
    // Error message
    errorMessage?.let { message ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Default.Error,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
    
    Button(
        onClick = onVerifyOtp,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = RoundedCornerShape(12.dp),
        enabled = otp.length == 6 && !isVerifying && countdown > 0,
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A237E))
    ) {
        if (isVerifying) {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
        } else {
            Text("Verify & Login", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
    
    // Resend button
    if (countdown == 0) {
        OutlinedButton(
            onClick = onResendOtp,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Request New OTP")
        }
    }
}
