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
 * Worker Detailed View for Bottom Sheet
 */
@Composable
fun WorkerDetailSheet(
    worker: WorkerProfile,
    onRequestWork: (WorkerProfile) -> Unit,
    viewModel: WorkerNetworkViewModel = hiltViewModel()
) {
    val reviewsState by viewModel.reviewsState.collectAsStateWithLifecycle()
    
    // Load reviews when sheet opens
    LaunchedEffect(worker.workerId) {
        viewModel.loadWorkerReviews(worker.workerId)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.85f) // Take up significant height for detail view
    ) {
        // Drag Handle (Standard Bottom Sheet Handle)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .height(4.dp)
                    .background(Color.Gray.copy(alpha = 0.4f), RoundedCornerShape(2.dp))
            )
        }
        
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Header with Large Photo
            item {
                ProfileHeaderInternal(worker)
            }
            
            // Stats
            item {
                StatsSectionInternal(worker)
            }
            
            // Bio/Details
            item {
                DetailsSectionInternal(worker)
            }
            
            // Reviews
            item {
                Text(
                    "Reviews",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
            
            when (val state = reviewsState) {
                is UiState.Success -> {
                    val reviews = state.data
                    if (reviews.isEmpty()) {
                        item {
                            EmptyReviewsCard()
                        }
                    } else {
                        items(reviews) { review ->
                            ReviewCardInternal(review)
                        }
                    }
                }
                is UiState.Loading -> {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        }
                    }
                }
                else -> {}
            }
            
            // Bottom padding for button
            item {
                Spacer(modifier = Modifier.height(80.dp))
            }
        }
        
        // Fixed Bottom Button
        Surface(
            modifier = Modifier.fillMaxWidth(),
            tonalElevation = 8.dp
        ) {
            Button(
                onClick = { onRequestWork(worker) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                enabled = worker.availability == com.relo.appie.domain.model.worker.AvailabilityStatus.AVAILABLE,
                colors = ButtonDefaults.buttonColors(containerColor = WorkerPrimary)
            ) {
                Icon(Icons.Default.WorkOutline, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (worker.availability == com.relo.appie.domain.model.worker.AvailabilityStatus.AVAILABLE)
                        "Hire Me"
                    else
                        "Worker is ${worker.availability.displayText()}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ProfileHeaderInternal(worker: WorkerProfile) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Enlarged Profile Photo - Large circular with proper clipping
        Box(
            modifier = Modifier
                .size(140.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(WorkerPrimary.copy(alpha = 0.2f), WorkerPrimary.copy(alpha = 0.05f))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            if (worker.photo.isNotBlank()) {
                AsyncImage(
                    model = worker.photo,
                    contentDescription = "${worker.name} profile photo",
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            } else {
                // Default person icon when no photo
                Icon(
                    Icons.Default.Person,
                    contentDescription = "Default profile",
                    tint = WorkerPrimary,
                    modifier = Modifier.size(70.dp)
                )
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Name & Verification
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                worker.name,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp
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
        
        // Skill & Bio
        Text(
            worker.skill.displayName(),
            color = WorkerPrimary,
            fontWeight = FontWeight.Medium,
            fontSize = 18.sp
        )
        
        if (worker.bio.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                worker.bio,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.fillMaxWidth(0.9f)
            )
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Row(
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
    }
}

@Composable
private fun StatsSectionInternal(worker: WorkerProfile) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatCardInternal(
            Modifier.weight(1f),
            Icons.Default.Star,
            Color(0xFFFFC107),
            if (worker.totalReviews > 0) "%.1f".format(worker.rating) else "New",
            "Rating"
        )
        
        StatCardInternal(
            Modifier.weight(1f),
            Icons.Default.CheckCircle,
            Color(0xFF4CAF50),
            worker.totalJobsCompleted.toString(),
            "Jobs Done"
        )
        
        StatCardInternal(
            Modifier.weight(1f),
            Icons.Default.CurrencyRupee,
            Color(0xFF1976D2),
            if (worker.dailyWage > 0) "${worker.dailyWage.toInt()}" else "-",
            "Per Day"
        )
    }
}

@Composable
private fun StatCardInternal(
    modifier: Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    value: String,
    label: String
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, null, tint = color, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DetailsSectionInternal(worker: WorkerProfile) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            DetailRowInternal(Icons.Default.Work, "Skill", worker.skill.displayName())
            DetailRowInternal(Icons.Default.Timeline, "Experience", worker.experience.ifBlank { "Not specified" })
            DetailRowInternal(Icons.Default.Phone, "Verified Phone", "+91 ******${worker.phone.takeLast(4)}")
        }
    }
}

@Composable
private fun DetailRowInternal(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = WorkerPrimary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(label, fontSize = 12.sp, color = Color.Gray)
            Text(value, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun ReviewCardInternal(review: WorkerReview) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(review.hirerName, fontWeight = FontWeight.SemiBold)
                Row {
                    repeat(review.rating) {
                        Icon(Icons.Default.Star, null, tint = Color(0xFFFFC107), modifier = Modifier.size(14.dp))
                    }
                }
            }
            if (review.comment.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(review.comment, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun EmptyReviewsCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(24.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.RateReview, null, tint = Color.Gray)
            Spacer(modifier = Modifier.width(12.dp))
            Text("No reviews yet. Be the first to hire!", color = Color.Gray)
        }
    }
}
