package com.relo.appie.presentation.ui.hirer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.domain.model.RequirementPosting
import com.relo.appie.domain.model.UiState
import com.relo.appie.presentation.components.PostingCardSkeleton

/**
 * Main dashboard for Hirers/Recruiters.
 * Shows stats, quick actions, and recent postings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HirerDashboardScreen(
    onNavigateToCreate: () -> Unit,
    onNavigateToMyPostings: () -> Unit,
    onNavigateToPostingDetail: (String) -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToFindWorker: () -> Unit,
    viewModel: HirerViewModel = hiltViewModel()
) {
    // OPTIMIZATION: Lifecycle-aware state collection
    val statsState by viewModel.stats.collectAsStateWithLifecycle()
    val postingsState by viewModel.myPostings.collectAsStateWithLifecycle()
    val profileState by viewModel.hirerProfile.collectAsStateWithLifecycle()

    // Refresh on entry
    LaunchedEffect(Unit) {
        viewModel.fetchHirerProfile()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Column {
                        Text(
                            "Hirer Dashboard",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                        if (profileState is UiState.Success) {
                            Text(
                                "Welcome, ${(profileState as UiState.Success).data.name}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateToProfile) {
                        // Profile Avatar or Icon
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            if (profileState is UiState.Success) {
                                Text(
                                    (profileState as UiState.Success).data.name.take(1).uppercase(),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(Icons.Default.Person, contentDescription = "Profile")
                            }
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNavigateToCreate,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Post Job") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Stats Section
            item {
                StatsSection(statsState)
            }

            // Quick Actions - Find Worker (NEW)
            item {
                Card(
                    onClick = onNavigateToFindWorker,
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF1976D2).copy(alpha = 0.1f)
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.PersonSearch,
                                contentDescription = null,
                                tint = Color(0xFF1976D2),
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    "Find Worker",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = Color(0xFF1976D2)
                                )
                                Text(
                                    "Hire trusted workers nearby",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(Icons.Default.ArrowForward, contentDescription = null, tint = Color(0xFF1976D2))
                    }
                }
            }
            
            // Quick Actions - Manage Postings
            item {
                Card(
                    onClick = onNavigateToMyPostings,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "Manage Postings",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                "View active jobs & applications",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Icon(Icons.Default.ArrowForward, contentDescription = null)
                    }
                }
            }

            // Recent Postings Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Recent Postings",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onNavigateToMyPostings) {
                        Text("View All")
                    }
                }
            }

            // Recent Postings List
            when (postingsState) {
                is UiState.Success -> {
                    val postings = (postingsState as UiState.Success).data.take(3) // Show top 3
                    if (postings.isEmpty()) {
                        item {
                            EmptyPostingsCard(onNavigateToCreate)
                        }
                    } else {
                        // OPTIMIZATION: Use key for efficient recomposition
                        items(
                            items = postings,
                            key = { it.requirementId }
                        ) { posting ->
                            DashboardPostingItem(
                                posting = posting,
                                onClick = { onNavigateToPostingDetail(posting.requirementId) }
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }
                }
                is UiState.Loading -> {
                    // Show skeleton loading instead of spinner
                    items(3) {
                        PostingCardSkeleton()
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
                is UiState.Error -> {
                    item {
                        Text("Failed to load postings", color = MaterialTheme.colorScheme.error)
                    }
                }
                else -> {}
            }
        }
    }
}

@Composable
fun StatsSection(state: UiState<Map<String, Int>>) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val stats = (state as? UiState.Success)?.data ?: mapOf(
            "activePosts" to 0,
            "totalViews" to 0,
            "applicants" to 0
        )

        StatCard(
            label = "Active Jobs",
            value = stats["activePosts"]?.toString() ?: "0",
            icon = Icons.Default.Work,
            modifier = Modifier.weight(1f)
        )
        StatCard(
            label = "Total Views",
            value = stats["totalViews"]?.toString() ?: "0",
            icon = Icons.Default.Visibility,
            modifier = Modifier.weight(1f)
        )
        StatCard(
            label = "Applicants",
            value = stats["applicants"]?.toString() ?: "0",
            icon = Icons.Default.People,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun StatCard(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                value,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
            Text(
                label,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardPostingItem(
    posting: RequirementPosting,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    posting.hireType.displayName(),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                // Status Badge
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = com.relo.appie.domain.model.RequirementStatus.OPEN.let { 
                        if (posting.status == it) Color(0xFFE8F5E9) else Color(0xFFFFEBEE)
                    }
                ) {
                    Text(
                        posting.status.name,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (posting.status == com.relo.appie.domain.model.RequirementStatus.OPEN) 
                            Color(0xFF2E7D32) else Color(0xFFC62828),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(4.dp))
            
            Text(
                "${posting.workAddress.take(30)}${if(posting.workAddress.length>30)"..." else ""}",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                InfoItem(Icons.Default.CurrencyRupee, "₹${posting.payAmount.toInt()}/day")
                InfoItem(Icons.Default.Group, "${posting.numberOfWorkers} needed")
            }
        }
    }
}

@Composable
fun InfoItem(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun EmptyPostingsCard(onPostClick: () -> Unit) {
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
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Default.WorkOutline,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                "No Job Postings Yet",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
            Text(
                "Create your first job posting to find workers",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            Button(onClick = onPostClick) {
                Text("Post a Job")
            }
        }
    }
}
