package com.relo.appie.presentation.ui.project

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.relo.appie.domain.model.Project
import com.relo.appie.domain.model.ProjectStatus
import com.relo.appie.domain.model.UiState
import com.relo.appie.presentation.components.ProjectListSkeleton
import com.relo.appie.presentation.components.rememberSmoothFlingBehavior
import com.relo.appie.util.rememberHapticFeedback

// 🚀 Premium easing for smooth animations
private val SmoothEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

/**
 * ProjectListScreen - Display all projects
 * As per PRD Feature 3.2: View All Projects
 * 
 * OPTIMIZATION: Uses pre-rendered data from ManagerDataCache for instant UI
 * - First render: Shows cached projects immediately (no loading spinner)
 * - Background refresh: Updates silently without UI flicker
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectListScreen(
    onNavigateToDetail: (String) -> Unit,
    onNavigateToAdd: () -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToVoiceProject: () -> Unit = {},
    viewModel: ProjectViewModel = hiltViewModel()
) {
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    
    // PRE-RENDERING: Use cached projects for instant display while real data loads
    val preRenderedProjects by viewModel.preRenderedProjects.collectAsStateWithLifecycle()
    
    // Animation for FABs
    val infiniteTransition = rememberInfiniteTransition(label = "fab_glow")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )
    
    Scaffold(
            containerColor = Color.White,
            topBar = {
                TopAppBar(
                    title = { 
                        Text(
                            "Projects",
                            color = Color(0xFF292e1e),
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp
                        ) 
                    },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                Icons.Default.ArrowBack,
                                contentDescription = "Back",
                                tint = Color(0xFF292e1e)
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.loadProjects() }) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "Refresh",
                                tint = Color(0xFF7f0799)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.White
                    )
                )
            },
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Voice Project FAB with FIRE SPARKLE animation
                Box(contentAlignment = Alignment.Center) {
                    // Outer animated ring 1
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .scale(scale)
                            .border(
                                width = 3.dp,
                                brush = Brush.sweepGradient(
                                    colors = listOf(
                                        Color(0xFF7f0799),
                                        Color(0xFF9649cb),
                                        Color(0xFFafbbf2),
                                        Color(0xFF7f0799)
                                    )
                                ),
                                shape = CircleShape
                            )
                    )
                    
                    // Actual FAB
                    FloatingActionButton(
                        onClick = onNavigateToVoiceProject,
                        containerColor = Color(0xFF7f0799),
                        modifier = Modifier
                            .size(64.dp)
                            .shadow(16.dp, CircleShape)
                    ) {
                        Icon(
                            Icons.Default.Mic,
                            contentDescription = "Voice Project",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                
                // Add Project FAB with FIRE SPARKLE animation
                Box(contentAlignment = Alignment.Center) {
                    // Outer animated ring 2
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .scale(scale)
                            .border(
                                width = 3.dp,
                                brush = Brush.sweepGradient(
                                    colors = listOf(
                                        Color(0xFF9649cb),
                                        Color(0xFFafbbf2),
                                        Color(0xFFd3fff3),
                                        Color(0xFF9649cb)
                                    )
                                ),
                                shape = CircleShape
                            )
                    )
                    
                    // Actual FAB
                    FloatingActionButton(
                        onClick = onNavigateToAdd,
                        containerColor = Color(0xFF9649cb),
                        modifier = Modifier
                            .size(64.dp)
                            .shadow(16.dp, CircleShape)
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = "Add Project",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Disclaimer
            Text(
                text = "If your project is not visible, try refreshing using the button above.",
                fontSize = 13.sp,
                color = Color(0xFF292e1e).copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )

            // OPTIMIZATION: Show pre-rendered data during loading for instant UI
            val displayProjects = when (projectsState) {
                is UiState.Success -> (projectsState as UiState.Success).data
                is UiState.Loading -> preRenderedProjects // Show cached data while loading
                else -> emptyList()
            }
            
            when {
                // Show skeleton loading only if no cached data available
                projectsState is UiState.Loading && displayProjects.isEmpty() -> {
                    ProjectListSkeleton(
                        modifier = Modifier.fillMaxSize(),
                        itemCount = 4
                    )
                }
                // Error state
                projectsState is UiState.Error -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = (projectsState as UiState.Error).message,
                                color = MaterialTheme.colorScheme.error
                            )
                            Button(onClick = { viewModel.loadProjects() }) {
                                Text("Retry")
                            }
                        }
                    }
                }
                
                // Empty state - no projects found
                projectsState is UiState.Empty || (projectsState is UiState.Success && displayProjects.isEmpty()) -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Icon(
                                Icons.Default.Build,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = Color(0xFF9649cb)
                            )
                            Text(
                                "No projects yet",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF292e1e)
                            )
                            Button(onClick = onNavigateToAdd) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Add First Project")
                            }
                        }
                    }
                }
                
                // Success state OR loading with cached data - show the list
                displayProjects.isNotEmpty() -> {
                    // 🚀 Smooth scroll state for butter-smooth scrolling
                    val listState = rememberLazyListState()
                    val haptic = rememberHapticFeedback()
                    
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { clip = true }, // GPU acceleration
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                        flingBehavior = rememberSmoothFlingBehavior()
                    ) {
                        // 🚀 STAGGERED ANIMATIONS: Each card animates in sequence
                        itemsIndexed(
                            items = displayProjects,
                            key = { _, project -> project.projectId }
                        ) { index, project ->
                            // Staggered entry animation
                            var isVisible by remember { mutableStateOf(false) }
                            LaunchedEffect(Unit) {
                                kotlinx.coroutines.delay(index * 50L) // 50ms stagger
                                isVisible = true
                            }
                            
                            AnimatedVisibility(
                                visible = isVisible,
                                enter = fadeIn(
                                    animationSpec = tween(
                                        durationMillis = 300,
                                        easing = FastOutSlowInEasing
                                    )
                                ) + slideInVertically(
                                    initialOffsetY = { 60 },
                                    animationSpec = tween(
                                        durationMillis = 350,
                                        easing = SmoothEasing
                                    )
                                )
                            ) {
                                ProjectCard(
                                    project = project,
                                    onClick = { 
                                        haptic.light() // 📳 Haptic feedback
                                        onNavigateToDetail(project.projectId) 
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProjectCard(
    project: Project,
    onClick: () -> Unit
) {
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(24.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        border = BorderStroke(2.dp, Color(0xFF9649cb).copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Project Photo
            if (project.photos.isNotEmpty()) {
                Card(
                    modifier = Modifier.size(80.dp),
                    shape = MaterialTheme.shapes.medium
                ) {
                    AsyncImage(
                        model = project.photos.first().url,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            } else {
                // Animated icon container
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF7f0799).copy(alpha = 0.2f),
                                    Color(0xFF9649cb).copy(alpha = 0.2f)
                                )
                            ),
                            shape = RoundedCornerShape(20.dp)
                        )
                        .border(
                            width = 2.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF7f0799),
                                    Color(0xFF9649cb)
                                )
                            ),
                            shape = RoundedCornerShape(20.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Construction,
                        contentDescription = null,
                        modifier = Modifier.size(44.dp),
                        tint = Color(0xFF7f0799)
                    )
                }
            }
            
            // Project Details
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = project.projectName.replaceFirstChar { it.uppercase() },
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF292e1e),
                    lineHeight = 26.sp
                )
                
                if (project.location.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = project.location,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                
                if (project.clientName.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = project.clientName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                
                // Status Badge
                Surface(
                    color = getStatusColor(project.status),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = project.status.name,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
                
                // Budget Info
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Budget: ₹${formatAmount(project.estimatedBudget)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                    
                    if (project.progress > 0) {
                        Text(
                            text = "${project.progress}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                
                // Progress Bar
                if (project.progress > 0) {
                    LinearProgressIndicator(
                        progress = project.progress / 100f,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

private fun getStatusColor(status: ProjectStatus): Color {
    return when (status) {
        ProjectStatus.PLANNING -> Color(0xFF9C27B0)
        ProjectStatus.ONGOING -> Color(0xFF2196F3)
        ProjectStatus.COMPLETED -> Color(0xFF4CAF50)
        ProjectStatus.ON_HOLD -> Color(0xFFFF9800)
        ProjectStatus.CANCELLED -> Color(0xFFF44336)
    }
}

private fun formatAmount(amount: Double): String {
    return when {
        amount >= 10000000 -> "%.2fCr".format(amount / 10000000)
        amount >= 100000 -> "%.2fL".format(amount / 100000)
        amount >= 1000 -> "%.2fK".format(amount / 1000)
        else -> "%.0f".format(amount)
    }
}
