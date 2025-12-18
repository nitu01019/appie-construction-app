package com.relo.appie.presentation.ui.auth

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.presentation.ui.profile.ProfileViewModel

/**
 * Intermediate screen that checks if user profile is complete
 * Routes to Dashboard if complete, Profile setup if not
 */
@Composable
fun ProfileCheckScreen(
    onNavigateToProfile: () -> Unit,
    onNavigateToDashboard: () -> Unit,
    profileViewModel: ProfileViewModel = hiltViewModel()
) {
    val isProfileComplete by profileViewModel.isProfileComplete.collectAsStateWithLifecycle()
    
    LaunchedEffect(isProfileComplete) {
        when (isProfileComplete) {
            true -> onNavigateToDashboard()
            false -> onNavigateToProfile()
            null -> { /* Still loading, wait */ }
        }
    }
    
    // Show loading while checking profile
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator()
    }
}
