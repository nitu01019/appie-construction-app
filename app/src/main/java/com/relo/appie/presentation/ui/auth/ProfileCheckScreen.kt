package com.relo.appie.presentation.ui.auth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.presentation.components.FullScreenLoading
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
    
    // Show Lottie loading while checking profile
    FullScreenLoading(message = "Fetching...")
}
