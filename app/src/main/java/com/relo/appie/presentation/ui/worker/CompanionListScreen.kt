package com.relo.appie.presentation.ui.worker

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.Worker
import com.relo.appie.presentation.theme.DeepPurple
import com.relo.appie.presentation.theme.Lavender
import com.relo.appie.presentation.components.rememberSmoothFlingBehavior
import com.relo.appie.util.rememberHapticFeedback

// 🚀 Premium easing for smooth animations
private val SmoothEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * COMPANION LIST SCREEN
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Shows list of all companions (workers) linked to the manager.
 * Allows navigation to companion details and adding new companions.
 * 
 * FEATURES:
 * - List all companions with their status (online/offline)
 * - Search companions by name
 * - Add new companion via OTP linking
 * - Navigate to companion detail
 * 
 * ═══════════════════════════════════════════════════════════════════════════════
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompanionListScreen(
    onNavigateBack: () -> Unit,
    onNavigateToCompanionDetail: (String) -> Unit,
    onNavigateToAddCompanion: () -> Unit,
    viewModel: WorkerViewModel = hiltViewModel()
) {
    val companionsState by viewModel.workersState.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    
    // Load companions on screen entry
    LaunchedEffect(Unit) {
        viewModel.loadWorkers()
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Companions") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.loadWorkers() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNavigateToAddCompanion,
                containerColor = DeepPurple,
                contentColor = Color.White,
                icon = { Icon(Icons.Default.PersonAdd, contentDescription = null) },
                text = { Text("Add Companion") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("Search companions...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )
            
            when (companionsState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = DeepPurple)
                    }
                }
                
                is UiState.Error -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.ErrorOutline,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = Color.Red.copy(alpha = 0.6f)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = (companionsState as UiState.Error).message,
                                color = Color.Gray
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(onClick = { viewModel.loadWorkers() }) {
                                Text("Retry")
                            }
                        }
                    }
                }
                
                is UiState.Empty -> {
                    EmptyCompanionsView(onAddCompanion = onNavigateToAddCompanion)
                }
                
                is UiState.Success -> {
                    val companions = (companionsState as UiState.Success<List<Worker>>).data
                    val filteredCompanions = if (searchQuery.isBlank()) {
                        companions
                    } else {
                        companions.filter { 
                            it.name.contains(searchQuery, ignoreCase = true) ||
                            it.phone.contains(searchQuery)
                        }
                    }
                    
                    if (filteredCompanions.isEmpty()) {
                        if (searchQuery.isNotBlank()) {
                            // No search results
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        Icons.Default.SearchOff,
                                        contentDescription = null,
                                        modifier = Modifier.size(64.dp),
                                        tint = Color.Gray.copy(alpha = 0.5f)
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = "No companions found for \"$searchQuery\"",
                                        color = Color.Gray
                                    )
                                }
                            }
                        } else {
                            EmptyCompanionsView(onAddCompanion = onNavigateToAddCompanion)
                        }
                    } else {
                        // 🚀 Smooth scroll state & haptic feedback
                        val listState = rememberLazyListState()
                        val haptic = rememberHapticFeedback()
                        
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { clip = true }, // 🚀 GPU acceleration
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            flingBehavior = rememberSmoothFlingBehavior() // 🚀 Butter-smooth scrolling
                        ) {
                            // Summary header with animation
                            item(key = "summary_header") {
                                var headerVisible by remember { mutableStateOf(false) }
                                LaunchedEffect(Unit) { headerVisible = true }
                                
                                AnimatedVisibility(
                                    visible = headerVisible,
                                    enter = fadeIn(tween(300)) + slideInVertically(
                                        initialOffsetY = { -40 },
                                        animationSpec = tween(350, easing = SmoothEasing)
                                    )
                                ) {
                                    CompanionsSummaryHeader(
                                        total = companions.size,
                                        active = companions.count { it.status == com.relo.appie.domain.model.WorkerStatus.ACTIVE }
                                    )
                                }
                            }
                            
                            // 🚀 STAGGERED ANIMATIONS for companion cards
                            itemsIndexed(
                                items = filteredCompanions,
                                key = { _, companion -> companion.workerId }
                            ) { index, companion ->
                                var isVisible by remember { mutableStateOf(false) }
                                LaunchedEffect(Unit) {
                                    kotlinx.coroutines.delay(index * 50L) // 50ms stagger
                                    isVisible = true
                                }
                                
                                AnimatedVisibility(
                                    visible = isVisible,
                                    enter = fadeIn(
                                        animationSpec = tween(300, easing = FastOutSlowInEasing)
                                    ) + slideInHorizontally(
                                        initialOffsetX = { 100 }, // Slide from right
                                        animationSpec = tween(350, easing = SmoothEasing)
                                    )
                                ) {
                                    CompanionListItem(
                                        companion = companion,
                                        onClick = { 
                                            haptic.light() // 📳 Haptic feedback
                                            onNavigateToCompanionDetail(companion.workerId) 
                                        }
                                    )
                                }
                            }
                            
                            // Bottom spacing for FAB
                            item(key = "bottom_spacer") {
                                Spacer(modifier = Modifier.height(80.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompanionsSummaryHeader(total: Int, active: Int) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Lavender.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = total.toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = DeepPurple
                )
                Text(
                    text = "Total",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )
            }
            
            Spacer(modifier = Modifier.width(1.dp))
            
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = active.toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF4CAF50)
                )
                Text(
                    text = "Active",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )
            }
            
            Spacer(modifier = Modifier.width(1.dp))
            
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = (total - active).toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.Gray
                )
                Text(
                    text = "Inactive",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )
            }
        }
    }
}

@Composable
private fun CompanionListItem(
    companion: Worker,
    onClick: () -> Unit
) {
    val isActive = companion.status == com.relo.appie.domain.model.WorkerStatus.ACTIVE
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Profile photo with status indicator
            Box {
                if (companion.photo.isNotBlank()) {
                    AsyncImage(
                        model = companion.photo,
                        contentDescription = "Profile",
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(DeepPurple.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = companion.name.take(1).uppercase(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = DeepPurple
                        )
                    }
                }
                
                // Status indicator (active/inactive)
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(if (isActive) Color(0xFF4CAF50) else Color.Gray)
                        .align(Alignment.BottomEnd)
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            // Name and details
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = companion.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Phone,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = Color.Gray
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = companion.phone,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                }
                
                // Show specialization instead of skillCategories
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = companion.specialization.name.lowercase().replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.bodySmall,
                    color = DeepPurple,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            
            // Arrow indicator
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = Color.Gray
            )
        }
    }
}

@Composable
private fun EmptyCompanionsView(onAddCompanion: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            Icon(
                Icons.Default.GroupAdd,
                contentDescription = null,
                modifier = Modifier.size(96.dp),
                tint = DeepPurple.copy(alpha = 0.3f)
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            Text(
                text = "No Companions Yet",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.DarkGray
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = "Add your first companion to start\ntracking attendance and location",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.Gray,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(32.dp))
            
            Button(
                onClick = onAddCompanion,
                colors = ButtonDefaults.buttonColors(containerColor = DeepPurple),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.PersonAdd, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Add Your First Companion")
            }
        }
    }
}
