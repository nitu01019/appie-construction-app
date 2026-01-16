package com.relo.appie.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import com.relo.appie.presentation.navigation.NavGraph
import com.relo.appie.presentation.ui.auth.AuthViewModel
import com.relo.appie.domain.model.UiState
import com.relo.appie.presentation.theme.ConstructionManagerTheme
import dagger.hilt.android.AndroidEntryPoint
import com.relo.appie.presentation.theme.ThemeViewModel
import android.Manifest
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import kotlinx.coroutines.delay
import com.relo.appie.data.remote.google.GoogleAuthClient
import com.relo.appie.util.PermissionManager
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    
    // Inject GoogleAuthClient for pre-warming
    @Inject lateinit var googleAuthClient: GoogleAuthClient
    
    // Track if app is ready - set to true immediately for instant launch
    @Volatile
    private var isAppReady = false
    
    override fun onCreate(savedInstanceState: Bundle?) {
        // Install splash screen BEFORE super.onCreate() - this is critical for instant splash
        val splashScreen = installSplashScreen()
        
        super.onCreate(savedInstanceState)
        
        // PRE-WARM Google Sign-In in background for instant response when user clicks
        CoroutineScope(Dispatchers.IO).launch {
            googleAuthClient.preWarm()
        }
        
        // INSTANT DISMISS: Remove native splash immediately - Compose splash handles the design
        // Native splash is just white background, Compose splash shows the beautiful UI
        splashScreen.setKeepOnScreenCondition { false } // Dismiss immediately
        isAppReady = true
        
        enableEdgeToEdge()
        
        setContent {
            val themeViewModel: ThemeViewModel = androidx.hilt.navigation.compose.hiltViewModel()
            val authViewModel: AuthViewModel = androidx.hilt.navigation.compose.hiltViewModel()
            
            val isDarkMode by themeViewModel.isDarkMode.collectAsState()
            
            // App is already ready - Compose splash handles the display
            // No delay needed here
            
            ConstructionManagerTheme(
                darkTheme = isDarkMode
            ) {
                // ═══════════════════════════════════════════════════════════════════
                // UNIFIED PERMISSION REQUEST - ALL PERMISSIONS AT APP STARTUP
                // Camera, Microphone, Location - requested ONCE, never again
                // ═══════════════════════════════════════════════════════════════════
                val context = LocalContext.current
                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) { permissions ->
                    // Mark that we've requested permissions (even if denied)
                    PermissionManager.markPermissionsRequested(context)
                    
                    val allGranted = permissions.values.all { it }
                    if (!allGranted) {
                        @Suppress("UNUSED_VARIABLE")
                        val deniedCount = permissions.values.count { !it }
                        Toast.makeText(
                            context,
                            "Some features may be limited. You can enable permissions in Settings.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }

                // Request ALL permissions ONCE at first app launch
                LaunchedEffect(Unit) {
                    // Only request if we haven't requested before
                    if (!PermissionManager.werePermissionsRequested(context)) {
                        // Request ALL app permissions at once
                        permissionLauncher.launch(PermissionManager.getAllAppPermissions())
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // Main app navigation - shown immediately after native splash
                    // NavGraph determines start destination synchronously using cached sessions
                    val navController = rememberNavController()
                    NavGraph(
                        navController = navController,
                        authViewModel = authViewModel
                    )
                }
            }
        }
    }
}
