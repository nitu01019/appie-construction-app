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
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.compose.rememberNavController
import com.relo.appie.presentation.navigation.NavGraph
import com.relo.appie.presentation.theme.ConstructionManagerTheme
import com.relo.appie.presentation.ui.splash.SplashScreen
import dagger.hilt.android.AndroidEntryPoint

/**
 * MainActivity - Entry point for Appiey
 * "App for every handler"
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    
    override fun onCreate(savedInstanceState: Bundle?) {
        // System splash screen (API 31+)
        installSplashScreen()
        
        super.onCreate(savedInstanceState)
        
        enableEdgeToEdge()
        
        setContent {
            ConstructionManagerTheme {
                var showSplash by remember { mutableStateOf(true) }
                
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (showSplash) {
                        // Custom animated splash screen
                        SplashScreen(
                            onSplashComplete = { showSplash = false }
                        )
                    } else {
                        // Main app navigation
                        val navController = rememberNavController()
                        NavGraph(navController = navController)
                    }
                }
            }
        }
    }
}
