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
import com.relo.appie.domain.repository.OtpStatus

/**
 * Companion Login Screen
 * 
 * OTP Flow (Contractor-Controlled):
 * 1. Companion enters their phone number
 * 2. System finds the contractor who added this companion
 * 3. OTP is sent to the CONTRACTOR (not companion)
 * 4. Contractor gives OTP to companion
 * 5. Companion enters OTP and logs in
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompanionLoginScreen(
    onNavigateBack: () -> Unit,
    onLoginSuccess: () -> Unit,
    viewModel: CompanionAuthViewModel = hiltViewModel()
) {
    val otpSendState by viewModel.otpSendState.collectAsStateWithLifecycle()
    val loginState by viewModel.loginState.collectAsStateWithLifecycle()
    
    var phoneNumber by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var isOtpSent by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isSuccess by remember { mutableStateOf(false) }
    var countdown by remember { mutableStateOf(0) }
    
    // Countdown timer for resend
    LaunchedEffect(countdown) {
        if (countdown > 0) {
            kotlinx.coroutines.delay(1000)
            countdown--
        }
    }
    
    // Handle OTP send state
    LaunchedEffect(otpSendState) {
        when (otpSendState) {
            is UiState.Success -> {
                val result = (otpSendState as UiState.Success).data
                statusMessage = result.message
                isSuccess = result.status == OtpStatus.OTP_SENT
                if (isSuccess) {
                    isOtpSent = true
                    countdown = 60
                }
            }
            is UiState.Error -> {
                statusMessage = (otpSendState as UiState.Error).message
                isSuccess = false
            }
            else -> {}
        }
    }
    
    // Handle login state
    LaunchedEffect(loginState) {
        when (loginState) {
            is UiState.Success -> {
                onLoginSuccess()
            }
            is UiState.Error -> {
                statusMessage = (loginState as UiState.Error).message
                isSuccess = false
            }
            else -> {}
        }
    }
    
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
                        onClick = onNavigateBack,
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
                        if (!isOtpSent) {
                            // Stage 1: Enter Phone Number
                            Text(
                                text = "Enter Your Phone Number",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            
                            // Info card about OTP flow
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = Color(0xFFE3F2FD)
                                ),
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
                                        text = "OTP will be sent to your contractor for verification",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF1565C0)
                                    )
                                }
                            }
                            
                            OutlinedTextField(
                                value = phoneNumber,
                                onValueChange = { 
                                    if (it.length <= 10) phoneNumber = it.filter { char -> char.isDigit() } 
                                },
                                label = { Text("Phone Number") },
                                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                                prefix = { Text("+91 ") },
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            
                            // Status message
                            statusMessage?.let { message ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        if (isSuccess) Icons.Default.CheckCircle else Icons.Default.Error,
                                        contentDescription = null,
                                        tint = if (isSuccess) Color(0xFF4CAF50) else MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = message,
                                        color = if (isSuccess) Color(0xFF4CAF50) else MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            
                            Button(
                                onClick = { 
                                    statusMessage = null
                                    viewModel.sendOtp(phoneNumber)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp),
                                shape = RoundedCornerShape(12.dp),
                                enabled = phoneNumber.length == 10 && otpSendState !is UiState.Loading,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A237E))
                            ) {
                                if (otpSendState is UiState.Loading) {
                                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                                } else {
                                    Text("Request OTP", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        } else {
                            // Stage 2: Enter OTP
                            Text(
                                text = "Enter OTP",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            
                            // Success info
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = Color(0xFFE8F5E9)
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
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
                                        text = statusMessage ?: "OTP sent to your contractor",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF2E7D32)
                                    )
                                }
                            }
                            
                            OutlinedTextField(
                                value = otp,
                                onValueChange = { 
                                    if (it.length <= 6) otp = it.filter { char -> char.isDigit() } 
                                },
                                label = { Text("6-Digit OTP") },
                                leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            
                            // Countdown timer
                            if (countdown > 0) {
                                Text(
                                    text = "Resend OTP in ${countdown}s",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            
                            // Error message
                            if (loginState is UiState.Error) {
                                Text(
                                    text = (loginState as UiState.Error).message,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            
                            Button(
                                onClick = { 
                                    viewModel.verifyOtp(phoneNumber, otp)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp),
                                shape = RoundedCornerShape(12.dp),
                                enabled = otp.length == 6 && loginState !is UiState.Loading,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A237E))
                            ) {
                                if (loginState is UiState.Loading) {
                                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                                } else {
                                    Text("Verify & Login", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            
                            // Resend OTP
                            TextButton(
                                onClick = { 
                                    if (countdown == 0) {
                                        statusMessage = null
                                        viewModel.sendOtp(phoneNumber)
                                    }
                                },
                                modifier = Modifier.align(Alignment.CenterHorizontally),
                                enabled = countdown == 0 && otpSendState !is UiState.Loading
                            ) {
                                Text(if (countdown > 0) "Resend OTP in ${countdown}s" else "Resend OTP")
                            }
                            
                            TextButton(
                                onClick = { 
                                    isOtpSent = false 
                                    otp = ""
                                    statusMessage = null
                                    viewModel.resetState()
                                },
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text("Change Phone Number")
                            }
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
