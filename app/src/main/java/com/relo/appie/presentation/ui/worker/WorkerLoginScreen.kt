package com.relo.appie.presentation.ui.worker

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

// Colors
private val BgDark = Color(0xFF0F111A)
private val CardBg = Color(0xFF1A1D2E)
private val PrimaryBlue = Color(0xFF2196F3)
private val GreenSuccess = Color(0xFF4CAF50)
private val ErrorRed = Color(0xFFE53935)

/**
 * Worker Login Screen
 * Simple code-based login (no OTP required)
 * Workers enter their unique login code (e.g., "3210@K9M")
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkerLoginScreen(
    onLoginSuccess: (workerId: String) -> Unit,
    onBack: () -> Unit,
    onCreateProfile: () -> Unit,
    viewModel: WorkerAuthViewModel = hiltViewModel()
) {
    val loginState by viewModel.loginState.collectAsStateWithLifecycle()
    
    // State
    var loginCode by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    
    // Handle login success
    LaunchedEffect(loginState) {
        when (val state = loginState) {
            is WorkerAuthState.ProfileFound -> {
                isLoading = false
                onLoginSuccess(state.workerId)
            }
            is WorkerAuthState.ProfileNotFound -> {
                errorMessage = "Invalid code. Please check and try again."
                isLoading = false
            }
            is WorkerAuthState.Error -> {
                errorMessage = state.message
                isLoading = false
            }
            is WorkerAuthState.Loading -> {
                isLoading = true
            }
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
                .padding(24.dp)
        ) {
            // Back button
            IconButton(
                onClick = onBack,
                colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White)
            ) {
                Icon(Icons.Default.ArrowBack, "Back")
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // Title
            Text(
                text = "Worker Login",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            
            Text(
                text = "Enter your login code to access dashboard",
                fontSize = 16.sp,
                color = Color.White.copy(alpha = 0.6f)
            )
            
            Spacer(modifier = Modifier.height(48.dp))
            
            // Login Code Input
            OutlinedTextField(
                value = loginCode,
                onValueChange = { 
                    loginCode = it.uppercase().take(10)
                    errorMessage = null
                },
                label = { Text("Login Code", color = Color.Gray) },
                placeholder = { Text("e.g., 3210@K9M", color = Color.Gray) },
                leadingIcon = {
                    Icon(Icons.Default.Key, null, tint = PrimaryBlue)
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    capitalization = KeyboardCapitalization.Characters
                ),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = Color.Gray.copy(alpha = 0.3f),
                    focusedBorderColor = PrimaryBlue,
                    unfocusedContainerColor = CardBg,
                    focusedContainerColor = CardBg,
                    unfocusedTextColor = Color.White,
                    focusedTextColor = Color.White
                ),
                textStyle = LocalTextStyle.current.copy(
                    fontSize = 20.sp,
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Helper text
            Text(
                text = "Code format: 4 digits + @ + 3 letters",
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.4f),
                modifier = Modifier.padding(start = 16.dp)
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Error message
            errorMessage?.let { error ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = ErrorRed.copy(alpha = 0.1f)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Error,
                            null,
                            tint = ErrorRed,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(error, color = ErrorRed, fontSize = 14.sp)
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))
            }
            
            Spacer(modifier = Modifier.weight(1f))
            
            // Login Button
            Button(
                onClick = {
                    if (loginCode.length < 6) {
                        errorMessage = "Please enter your complete login code"
                        return@Button
                    }
                    errorMessage = null
                    viewModel.checkWorkerByCode(loginCode)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(12.dp),
                enabled = !isLoading && loginCode.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = GreenSuccess)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Login,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Login",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Create Profile Link
            TextButton(
                onClick = onCreateProfile,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Don't have a code? Create Profile",
                    color = PrimaryBlue,
                    fontSize = 14.sp
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
