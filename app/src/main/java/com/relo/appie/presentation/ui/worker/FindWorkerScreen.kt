package com.relo.appie.presentation.ui.worker

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.relo.appie.domain.model.SkillCategory
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.worker.AvailabilityStatus
import com.relo.appie.domain.model.worker.WorkerProfile
import com.relo.appie.presentation.components.WorkerListSkeleton

private val WorkerPrimary = Color(0xFF1976D2)

/**
 * Find Worker Screen - For Hirers to discover workers
 * Browse workers by skill, location, and rating
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FindWorkerScreen(
    onNavigateBack: () -> Unit,
    onWorkerClick: (WorkerProfile) -> Unit,
    viewModel: WorkerNetworkViewModel = hiltViewModel()
) {
    val workersState by viewModel.workersState.collectAsStateWithLifecycle()
    val selectedSkill by viewModel.selectedSkillFilter.collectAsStateWithLifecycle()
    
    // Load workers on first launch
    LaunchedEffect(Unit) {
        viewModel.loadTopRatedWorkers()
    }
    
    // Available skills for filtering
    val skills = listOf(
        null to "All",
        SkillCategory.MASON to "Mason",
        SkillCategory.CARPENTER to "Carpenter",
        SkillCategory.ELECTRICIAN to "Electrician",
        SkillCategory.PLUMBER to "Plumber",
        SkillCategory.PAINTER to "Painter",
        SkillCategory.HELPER to "Helper",
        SkillCategory.DRIVER to "Driver",
        SkillCategory.LOADER to "Loader"
    )
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Column {
                        Text("Find Worker", fontWeight = FontWeight.Bold)
                        Text(
                            "Hire trusted workers nearby",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.loadTopRatedWorkers() }) {
                        Icon(Icons.Default.Refresh, "Refresh")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Skill Filter Chips
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(skills) { (skill, label) ->
                    FilterChip(
                        selected = selectedSkill == skill,
                        onClick = { viewModel.findWorkers(skill) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = WorkerPrimary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
            
            // Workers List
            when (val state = workersState) {
                is UiState.Loading -> {
                    // Show skeleton loading instead of spinner
                    WorkerListSkeleton(
                        modifier = Modifier.fillMaxSize(),
                        itemCount = 5
                    )
                }
                is UiState.Success -> {
                    val workers = state.data
                    if (workers.isEmpty()) {
                        EmptyWorkersState(
                            message = if (selectedSkill != null) 
                                "No ${selectedSkill!!.displayName()}s available" 
                            else 
                                "No workers available",
                            onClearFilter = { viewModel.findWorkers(null) }
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // OPTIMIZATION: Use key for efficient recomposition
                            items(
                                items = workers,
                                key = { it.workerId }
                            ) { worker ->
                                WorkerCard(
                                    worker = worker,
                                    onClick = { onWorkerClick(worker) }
                                )
                            }
                        }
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
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(state.message)
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(onClick = { viewModel.loadTopRatedWorkers() }) {
                                Text("Retry")
                            }
                        }
                    }
                }
                else -> {}
            }
        }
    }
}

/**
 * Worker Card - Shows worker profile summary
 */
@Composable
fun WorkerCard(
    worker: WorkerProfile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Profile Photo
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(WorkerPrimary.copy(alpha = 0.3f), WorkerPrimary.copy(alpha = 0.1f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (worker.photo.isNotBlank()) {
                    AsyncImage(
                        model = worker.photo,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Text(
                        worker.name.take(1).uppercase(),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = WorkerPrimary
                    )
                }
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            // Worker Info
            Column(modifier = Modifier.weight(1f)) {
                // Name and Verified Badge
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        worker.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (worker.isVerified) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            Icons.Default.Verified,
                            contentDescription = "Verified",
                            tint = WorkerPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                
                // Skill
                Text(
                    worker.skill.displayName(),
                    color = WorkerPrimary,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                // Location
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = Color.Gray,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        "${worker.location.area}, ${worker.location.city}".take(25),
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }
                
                // Rating and Experience
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Rating
                    Surface(
                        color = if (worker.totalReviews > 0) Color(0xFFFFF8E1) else Color(0xFFF5F5F5),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = null,
                                tint = if (worker.totalReviews > 0) Color(0xFFFFC107) else Color.Gray,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                if (worker.totalReviews > 0) "%.1f".format(worker.rating) else "New",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    
                    if (worker.experience.isNotBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            worker.experience,
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                    }
                }
            }
            
            // Availability Badge and Wage
            Column(
                horizontalAlignment = Alignment.End
            ) {
                AvailabilityBadge(status = worker.availability)
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // Daily Wage
                if (worker.dailyWage > 0) {
                    Text(
                        "₹${worker.dailyWage.toInt()}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = Color(0xFF388E3C)
                    )
                    Text(
                        "/day",
                        fontSize = 10.sp,
                        color = Color.Gray
                    )
                }
            }
        }
    }
}

/**
 * Availability status badge
 */
@Composable
fun AvailabilityBadge(status: AvailabilityStatus) {
    val (color, text) = when (status) {
        AvailabilityStatus.AVAILABLE -> Color(0xFF4CAF50) to "Available"
        AvailabilityStatus.BUSY -> Color(0xFFFF9800) to "Busy"
        AvailabilityStatus.NOT_AVAILABLE -> Color(0xFF9E9E9E) to "Unavailable"
    }
    
    Surface(
        color = color.copy(alpha = 0.15f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = color
            )
        }
    }
}

@Composable
fun EmptyWorkersState(
    message: String,
    onClearFilter: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                Icons.Default.PersonSearch,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                message,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium
            )
            TextButton(onClick = onClearFilter) {
                Text("Show All Workers")
            }
        }
    }
}
