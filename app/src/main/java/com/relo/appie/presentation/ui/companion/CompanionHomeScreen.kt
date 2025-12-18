package com.relo.appie.presentation.ui.companion

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.domain.model.UiState
import com.relo.appie.presentation.theme.*

/**
 * Companion Home Screen - Minimal screen for workers
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompanionHomeScreen(
    onLogout: () -> Unit,
    viewModel: CompanionViewModel = hiltViewModel()
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    
    Scaffold(
        containerColor = Color.White,
        topBar = {
            TopAppBar(
                title = { 
                    Text(
                        "Appiey",
                        color = DeepNavy,
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.White
                ),
                actions = {
                    IconButton(onClick = onLogout) {
                        Icon(
                            Icons.Default.Logout,
                            contentDescription = "Logout",
                            tint = DeepPurple
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            when (profileState) {
                is UiState.Success -> {
                    val companion = (profileState as UiState.Success).data
                    
                    if (companion != null) {
                        // Welcome Card
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Lavender.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Default.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(64.dp),
                                    tint = DeepPurple
                                )
                                
                                Spacer(modifier = Modifier.height(16.dp))
                                
                                Text(
                                    "Welcome, ${companion.name}!",
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DeepNavy
                                )
                                
                                Spacer(modifier = Modifier.height(8.dp))
                                
                                // Status badge
                                Surface(
                                    color = if (companion.status.name == "ACTIVE") 
                                        Color(0xFF4CAF50) else Color.Gray,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = companion.status.name,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(32.dp))
                        
                        // Info Card
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = PetalFrost.copy(alpha = 0.3f)),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp),
                                    tint = DeepPurple
                                )
                                
                                Spacer(modifier = Modifier.height(12.dp))
                                
                                Text(
                                    "You're all set!",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DeepNavy
                                )
                                
                                Spacer(modifier = Modifier.height(8.dp))
                                
                                Text(
                                    "Your contractor can now see you in their worker list and track your attendance.",
                                    fontSize = 14.sp,
                                    color = DeepNavy.copy(alpha = 0.7f),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(32.dp))
                        
                        // Coming Soon Card
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Parchment),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Default.Construction,
                                    contentDescription = null,
                                    tint = DeepNavy.copy(alpha = 0.5f)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    "More features coming soon!",
                                    fontSize = 14.sp,
                                    color = DeepNavy.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }
                }
                is UiState.Loading -> {
                    CircularProgressIndicator(color = DeepPurple)
                }
                else -> {
                    Text("Unable to load profile", color = DeepNavy)
                }
            }
        }
    }
}
