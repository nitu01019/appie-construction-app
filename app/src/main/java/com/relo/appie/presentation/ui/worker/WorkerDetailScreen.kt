package com.relo.appie.presentation.ui.worker

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.worker.WorkerProfile
import com.relo.appie.domain.model.worker.WorkerReview

private val WorkerPrimary = Color(0xFF1976D2)

/**
 * Worker Detail Screen - Full profile view with reviews
 * Hirers can view worker details and request work
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkerDetailScreen(
    worker: WorkerProfile,
    onNavigateBack: () -> Unit,
    onRequestWork: (WorkerProfile) -> Unit,
    viewModel: WorkerNetworkViewModel = hiltViewModel()
) {
    val reviewsState by viewModel.reviewsState.collectAsStateWithLifecycle()
    
    // Load reviews
    LaunchedEffect(worker.workerId) {
        viewModel.loadWorkerReviews(worker.workerId)
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Worker Profile") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, "Back")
                    }
                }
            )
        },
        bottomBar = {
            // Request Work Button
            Surface(
                modifier = Modifier.fillMaxWidth(),
                tonalElevation = 8.dp
            ) {
                Button(
                    onClick = { onRequestWork(worker) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .height(56.dp),
                    shape = RoundedCornerShape(12.dp),
                    enabled = worker.availability == com.relo.appie.domain.model.worker.AvailabilityStatus.AVAILABLE,
                    colors = ButtonDefaults.buttonColors(containerColor = WorkerPrimary)
                ) {
                    Icon(Icons.Default.WorkOutline, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (worker.availability == com.relo.appie.domain.model.worker.AvailabilityStatus.AVAILABLE)
                            "Request Work"
                        else
                            "Worker is ${worker.availability.displayText()}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Profile Header
            item {
                ProfileHeader(worker = worker)
            }
            
            // Stats Section
            item {
                StatsSection(worker = worker)
            }
            
            // Details Section
            item {
                DetailsSection(worker = worker)
            }
            
            // Reviews Section
            item {
                Text(
                    "Reviews",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            
            when (val state = reviewsState) {
                is UiState.Success -> {
                    val reviews = state.data
                    if (reviews.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.RateReview,
                                        contentDescription = null,
                                        tint = Color.Gray
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        "No reviews yet",
                                        color = Color.Gray
                                    )
                                }
                            }
                        }
                    } else {
                        items(reviews) { review ->
                            ReviewCard(review = review)
                        }
                    }
                }
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        }
                    }
                }
                else -> {}
            }
            
            // Bottom spacer for FAB
            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ProfileHeader(worker: WorkerProfile) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Photo
            Box(
                modifier = Modifier
                    .size(100.dp)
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
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold,
                        color = WorkerPrimary
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // Name and Verified
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    worker.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp
                )
                if (worker.isVerified) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        Icons.Default.Verified,
                        contentDescription = "Verified",
                        tint = WorkerPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            
            // Skill
            Text(
                worker.skill.displayName(),
                color = WorkerPrimary,
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp
            )
            
            // Location
            Row(
                modifier = Modifier.padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = Color.Gray,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    "${worker.location.area}, ${worker.location.city}",
                    fontSize = 14.sp,
                    color = Color.Gray
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // Availability Badge
            AvailabilityBadge(status = worker.availability)
        }
    }
}

@Composable
private fun StatsSection(worker: WorkerProfile) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Rating
        StatCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Default.Star,
            iconTint = Color(0xFFFFC107),
            value = if (worker.totalReviews > 0) "%.1f".format(worker.rating) else "New",
            label = "Rating"
        )
        
        // Jobs Completed
        StatCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Default.CheckCircle,
            iconTint = Color(0xFF4CAF50),
            value = worker.totalJobsCompleted.toString(),
            label = "Jobs Done"
        )
        
        // Daily Wage
        StatCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Default.CurrencyRupee,
            iconTint = Color(0xFF1976D2),
            value = if (worker.dailyWage > 0) "₹${worker.dailyWage.toInt()}" else "-",
            label = "Per Day"
        )
    }
}

@Composable
private fun StatCard(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    value: String,
    label: String
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(label, fontSize = 12.sp, color = Color.Gray)
        }
    }
}

@Composable
private fun DetailsSection(worker: WorkerProfile) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Details", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Divider()
            
            DetailRow(Icons.Default.Work, "Skill", worker.skill.displayName())
            DetailRow(Icons.Default.Timeline, "Experience", worker.experience.ifBlank { "Not specified" })
            DetailRow(Icons.Default.Phone, "Phone", "+91 ${worker.phone}")
        }
    }
}

@Composable
private fun DetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = WorkerPrimary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(label, fontSize = 12.sp, color = Color.Gray)
            Text(value, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun ReviewCard(review: WorkerReview) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    review.hirerName,
                    fontWeight = FontWeight.Medium
                )
                Row {
                    repeat(review.rating) {
                        Icon(
                            Icons.Default.Star,
                            contentDescription = null,
                            tint = Color(0xFFFFC107),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    repeat(5 - review.rating) {
                        Icon(
                            Icons.Default.StarBorder,
                            contentDescription = null,
                            tint = Color.Gray,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            
            if (review.comment.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    review.comment,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
