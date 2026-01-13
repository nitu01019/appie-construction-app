package com.relo.appie.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.relo.appie.presentation.theme.DeepPurple
import com.relo.appie.presentation.theme.Success
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import androidx.datastore.preferences.preferencesDataStore

private val android.content.Context.tourDataStore by preferencesDataStore(name = "guided_tour")

/**
 * First-launch quick guided tour for app features
 * Shows step-by-step explanation with Skip option
 */
@Composable
fun GuidedTourOverlay(
    onTourComplete: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var currentStep by remember { mutableStateOf(0) }
    var showTour by remember { mutableStateOf(false) }
    
    val tourCompletedKey = booleanPreferencesKey("tour_completed")
    
    // Check if tour has been completed before
    LaunchedEffect(Unit) {
        val tourCompleted = context.tourDataStore.data.map { prefs ->
            prefs[tourCompletedKey] ?: false
        }.first()
        
        if (!tourCompleted) {
            showTour = true
        }
    }
    
    val steps = listOf(
        TourStep(
            icon = Icons.Default.Business,
            title = "Projects",
            description = "Create and manage your construction projects here. Track budgets, expenses, and progress.",
            color = Color(0xFF6366F1)
        ),
        TourStep(
            icon = Icons.Default.People,
            title = "Companions",
            description = "Add and manage workers who work with you. Assign them to projects and track their wages.",
            color = Color(0xFF10B981)
        ),
        TourStep(
            icon = Icons.Default.CheckCircle,
            title = "Attendance",
            description = "Mark daily attendance of your workers. Keep track of working days for accurate wage calculations.",
            color = Color(0xFFF59E0B)
        ),
        TourStep(
            icon = Icons.Default.BarChart,
            title = "Reports",
            description = "View detailed expense and profit/loss reports. Analyze your project performance.",
            color = Color(0xFFEC4899)
        ),
        TourStep(
            icon = Icons.Default.Mic,
            title = "Voice Commands 🎤",
            description = "Tap the mic button to add expenses, notes, or actions using your voice. Say things like \"Add 5000 cement expense\" for quick entry!",
            color = Color(0xFF8B5CF6)
        )
    )
    
    fun completeTour() {
        scope.launch {
            context.tourDataStore.edit { prefs ->
                prefs[tourCompletedKey] = true
            }
        }
        showTour = false
        onTourComplete()
    }
    
    if (showTour) {
        Dialog(
            onDismissRequest = { completeTour() },
            properties = DialogProperties(
                dismissOnBackPress = true,
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.85f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Progress indicator
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            steps.forEachIndexed { index, _ ->
                                Box(
                                    modifier = Modifier
                                        .size(if (index == currentStep) 12.dp else 8.dp)
                                        .background(
                                            color = if (index <= currentStep) 
                                                steps[currentStep].color 
                                            else 
                                                Color.LightGray,
                                            shape = RoundedCornerShape(50)
                                        )
                                )
                                if (index < steps.lastIndex) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(32.dp))
                        
                        // Icon with gradient background
                        Box(
                            modifier = Modifier
                                .size(80.dp)
                                .background(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            steps[currentStep].color.copy(alpha = 0.2f),
                                            steps[currentStep].color.copy(alpha = 0.05f)
                                        )
                                    ),
                                    shape = RoundedCornerShape(20.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = steps[currentStep].icon,
                                contentDescription = null,
                                modifier = Modifier.size(40.dp),
                                tint = steps[currentStep].color
                            )
                        }
                        
                        Spacer(modifier = Modifier.height(24.dp))
                        
                        // Title
                        Text(
                            text = steps[currentStep].title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        // Description
                        Text(
                            text = steps[currentStep].description,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            color = Color.Gray,
                            lineHeight = 24.sp
                        )
                        
                        Spacer(modifier = Modifier.height(32.dp))
                        
                        // Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Skip button
                            TextButton(onClick = { completeTour() }) {
                                Text(
                                    "Skip",
                                    color = Color.Gray
                                )
                            }
                            
                            // Next / Done button
                            Button(
                                onClick = {
                                    if (currentStep < steps.lastIndex) {
                                        currentStep++
                                    } else {
                                        completeTour()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = steps[currentStep].color
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    if (currentStep < steps.lastIndex) "Next" else "Get Started!",
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class TourStep(
    val icon: ImageVector,
    val title: String,
    val description: String,
    val color: Color
)
