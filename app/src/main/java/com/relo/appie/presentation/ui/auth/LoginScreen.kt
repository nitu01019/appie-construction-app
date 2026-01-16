package com.relo.appie.presentation.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.relo.appie.R
import com.relo.appie.domain.model.UiState
import kotlinx.coroutines.launch

// Dark theme colors
private val DarkBackground = Color(0xFF000000)
private val DarkSurface = Color(0xFF121212)
private val DarkFieldBg = Color(0xFF1A1A1A)
private val DarkFieldBorder = Color(0xFF333333)
private val BlueAccent = Color(0xFF0095F6)
private val TextWhite = Color.White
private val TextGray = Color(0xFF8E8E8E)

/**
 * ViewModel holder for GoogleAuthClient to enable proper Hilt injection
 * This ensures the GoogleAuthClient singleton is shared and pre-warmed
 */
@dagger.hilt.android.lifecycle.HiltViewModel
class GoogleAuthClientHolder @javax.inject.Inject constructor(
    val googleAuthClient: com.relo.appie.data.remote.google.GoogleAuthClient
) : androidx.lifecycle.ViewModel()

/**
 * Login Screen - Dark theme with photo header
 */
@Suppress("UNUSED_PARAMETER") // Reserved for future OTP login feature
@Composable
fun LoginScreen(
    onNavigateToRegister: () -> Unit,
    onNavigateToDashboard: () -> Unit,
    onNavigateToForgotPassword: () -> Unit,
    onNavigateToPhoneLogin: (() -> Unit)? = null,  // Optional: for OTP login
    viewModel: AuthViewModel = hiltViewModel()
) {
    val uiState by viewModel.loginState.collectAsStateWithLifecycle()
    
    var loginInput by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    
    // Handle navigation on success
    LaunchedEffect(uiState) {
        if (uiState is UiState.Success) {
            // Capture and save location before navigating
            viewModel.captureAndSaveContractorLocation()
            onNavigateToDashboard()
        }
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Photo Header with App Name
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                contentAlignment = Alignment.Center
            ) {
                // Background photo (same as button backgrounds)
                Image(
                    painter = painterResource(id = R.drawable.bg_role_selection),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                
                // Dark overlay for text readability
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.4f))
                )
                
                // App Logo/Name in stylish font
                Text(
                    text = "Appiey",
                    style = MaterialTheme.typography.displayMedium,
                    color = TextWhite,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
            }
            
            // Dark content area with rounded top corners
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .offset(y = (-24).dp)
                    .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                    .background(DarkBackground)
                    .padding(horizontal = 24.dp)
                    .padding(top = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Email/Phone Field
                DarkTextField(
                    value = loginInput,
                    onValueChange = { loginInput = it },
                    placeholder = "Email or phone number",
                    enabled = uiState !is UiState.Loading,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    )
                )
                
                Spacer(modifier = Modifier.height(12.dp))
                
                // Password Field
                DarkTextField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = "Password",
                    isPassword = true,
                    passwordVisible = passwordVisible,
                    onPasswordToggle = { passwordVisible = !passwordVisible },
                    enabled = uiState !is UiState.Loading,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (loginInput.isNotBlank() && password.isNotBlank()) {
                                viewModel.login(loginInput, password)
                            }
                        }
                    )
                )
                
                Spacer(modifier = Modifier.height(24.dp))
                
                // Login Button
                Button(
                    onClick = { viewModel.login(loginInput, password) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    enabled = loginInput.isNotBlank() && password.isNotBlank() && uiState !is UiState.Loading,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BlueAccent,
                        disabledContainerColor = BlueAccent.copy(alpha = 0.5f)
                    )
                ) {
                    if (uiState is UiState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = TextWhite,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            "Log in",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Create Account Button (Outline)
                OutlinedButton(
                    onClick = onNavigateToRegister,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BlueAccent)
                ) {
                    Text(
                        "Create new account",
                        color = BlueAccent,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp
                    )
                }
                

                
                // Error Message
                if (uiState is UiState.Error) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = (uiState as UiState.Error).message,
                        color = Color(0xFFFF6B6B),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                }
                
                Spacer(modifier = Modifier.weight(1f))
                
                // Google Sign-In - Pre-warmed for instant response
                // IMPORTANT: Credential Manager requires Activity context, not ContextWrapper
                val context = androidx.compose.ui.platform.LocalContext.current
                val activityContext = remember(context) {
                    var ctx = context
                    while (ctx is android.content.ContextWrapper && ctx !is android.app.Activity) {
                        ctx = ctx.baseContext
                    }
                    ctx as android.app.Activity
                }
                val scope = rememberCoroutineScope()
                
                // Get Hilt-injected GoogleAuthClient and pre-warm on first composition
                val googleAuthClient: com.relo.appie.data.remote.google.GoogleAuthClient = 
                    androidx.hilt.navigation.compose.hiltViewModel<GoogleAuthClientHolder>().googleAuthClient
                
                // Pre-warm CredentialManager when screen loads (runs once)
                LaunchedEffect(Unit) {
                    kotlinx.coroutines.Dispatchers.IO.let { dispatcher ->
                        kotlinx.coroutines.withContext(dispatcher) {
                            googleAuthClient.preWarm()
                        }
                    }
                }
                
                TextButton(
                    onClick = {
                        isGoogleLoading = true
                        android.util.Log.d("LoginScreen", "Google Sign-In button clicked")
                        scope.launch {
                            android.util.Log.d("LoginScreen", "Calling googleSignIn with Activity context...")
                            val result = googleAuthClient.googleSignIn(activityContext)
                            android.util.Log.d("LoginScreen", "googleSignIn returned: ${result.javaClass.simpleName}")
                            isGoogleLoading = false
                            when (result) {
                                is com.relo.appie.util.Resource.Success -> {
                                    android.util.Log.d("LoginScreen", "SUCCESS - Got token, calling signInWithGoogleCredential")
                                    result.data?.idToken?.let { token ->
                                        android.util.Log.d("LoginScreen", "Token length: ${token.length}")
                                        viewModel.signInWithGoogleCredential(token)
                                    } ?: android.util.Log.e("LoginScreen", "ERROR - idToken is null!")
                                }
                                is com.relo.appie.util.Resource.Error -> {
                                    android.util.Log.e("LoginScreen", "ERROR - ${result.message}")
                                    // Don't show toast for user cancellation
                                    if (result.message != "Sign-in cancelled") {
                                        android.widget.Toast.makeText(context, result.message, android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }
                                else -> { 
                                    android.util.Log.d("LoginScreen", "OTHER result: $result")
                                }
                            }
                        }
                    },
                    enabled = !isGoogleLoading
                ) {
                    if (isGoogleLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = BlueAccent,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        if (isGoogleLoading) "Signing in..." else "Continue with Google",
                        color = if (isGoogleLoading) BlueAccent else TextGray
                    )
                }
                
                Spacer(modifier = Modifier.height(12.dp))
                
                // Forgot Password
                TextButton(onClick = onNavigateToForgotPassword) {
                    Text(
                        "Forgotten password?",
                        color = TextWhite,
                        fontWeight = FontWeight.Medium
                    )
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                // Footer
                Text(
                    "Narsang Technologies",
                    color = TextGray.copy(alpha = 0.5f),
                    fontSize = 12.sp
                )
                
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

/**
 * Dark themed text field
 */
@Composable
fun DarkTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onPasswordToggle: (() -> Unit)? = null,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp)),
        placeholder = {
            Text(placeholder, color = TextGray)
        },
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
        keyboardActions = keyboardActions,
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
}
