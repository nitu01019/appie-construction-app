package com.relo.appie.presentation.ui.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.relo.appie.presentation.components.StandardScreenScaffold
import com.relo.appie.presentation.components.ScrollableForm
import com.relo.appie.presentation.components.SubmitButton

import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.domain.model.UiState

@Composable
fun ForgotPasswordScreen(
    onNavigateBack: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel()
) {
    var email by remember { mutableStateOf("") }
    val resetState by viewModel.resetPasswordState.collectAsStateWithLifecycle()
    
    // Handle state changes
    LaunchedEffect(resetState) {
        if (resetState is UiState.Success && (resetState as UiState.Success<Boolean>).data) {
            // Success handled by UI below
        }
    }
    
    StandardScreenScaffold(
        title = "Reset Password",
        onNavigateBack = onNavigateBack
    ) { paddingValues ->
        ScrollableForm(
            modifier = Modifier
                .padding(paddingValues)
                .imePadding()
        ) {
            Text(
                text = "Forgot your password?",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
            
            Text(
                text = "Enter your email and we'll send you a reset link",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Success Message
            if (resetState is UiState.Success) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Reset link sent! Check your email.",
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            
            // Error Message
            if (resetState is UiState.Error) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = (resetState as UiState.Error).message,
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                leadingIcon = { Icon(Icons.Default.Email, null) },
                modifier = Modifier.fillMaxWidth(),
                enabled = resetState !is UiState.Loading,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Done
                )
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            SubmitButton(
                text = "Send Reset Link",
                onClick = {
                    viewModel.resetPasswordResetState()
                    viewModel.sendPasswordResetEmail(email)
                },
                enabled = email.isNotBlank() && resetState !is UiState.Loading,
                isLoading = resetState is UiState.Loading
            )
            
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
