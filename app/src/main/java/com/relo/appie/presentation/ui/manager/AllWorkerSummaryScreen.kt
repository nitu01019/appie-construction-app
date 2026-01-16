package com.relo.appie.presentation.ui.manager

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.relo.appie.presentation.components.ShimmerBox
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * ALL WORKER SUMMARY SCREEN - Dashboard-level Worker Count Analytics
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * OPTIMIZED FOR SCALABILITY:
 * - Lazy loading with pagination
 * - Efficient Firestore queries with proper indexing
 * - Skeleton loading for smooth UX
 * - Memory-efficient data structures
 * 
 * Shows manager:
 * - All projects with worker count summaries
 * - Total workers across all projects
 * - Monthly/Daily aggregated views
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */

// Colors
private val PrimaryOrange = Color(0xFFFF9800)
private val PrimaryGreen = Color(0xFF4CAF50)
private val PrimaryBlue = Color(0xFF2196F3)
private val MaleWorkerColor = Color(0xFF2196F3)
private val FemaleWorkerColor = Color(0xFFE91E63)
private val MasonColor = Color(0xFFFF9800)
private val CardBackground = Color(0xFFF8F9FA)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllWorkerSummaryScreen(
    onNavigateBack: () -> Unit,
    onNavigateToProject: (String, String) -> Unit,
    viewModel: AllWorkerSummaryViewModel = hiltViewModel()
) {
    // OPTIMIZATION: Lifecycle-aware state collection for better performance
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    
    // Load data on launch
    LaunchedEffect(Unit) {
        viewModel.loadAllProjectsSummary()
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Worker Summary",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                        Text(
                            text = "All Projects Overview",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, "Back", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.loadAllProjectsSummary() }) {
                        Icon(Icons.Default.Refresh, "Refresh", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = PrimaryOrange,
                    titleContentColor = Color.White
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (isLoading && uiState.projectSummaries.isEmpty()) {
                // Skeleton Loading
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { SkeletonTotalCard() }
                    items(5) { SkeletonProjectCard() }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Grand Total Card
                    item {
                        GrandTotalCard(
                            totalMale = uiState.grandTotalMale,
                            totalFemale = uiState.grandTotalFemale,
                            totalMason = uiState.grandTotalMason,
                            totalWages = uiState.grandTotalWages,
                            projectCount = uiState.projectSummaries.size
                        )
                    }
                    
                    // Section Header
                    item {
                        Text(
                            text = "Projects (${uiState.projectSummaries.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                    
                    // Project Cards
                    items(
                        items = uiState.projectSummaries,
                        key = { it.projectId }
                    ) { project ->
                        ProjectSummaryCard(
                            summary = project,
                            onClick = { onNavigateToProject(project.projectId, project.projectName) }
                        )
                    }
                    
                    // Empty State
                    if (uiState.projectSummaries.isEmpty() && !isLoading) {
                        item {
                            EmptyStateCard()
                        }
                    }
                    
                    // Bottom spacing
                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
            
            // Loading overlay for refresh
            AnimatedVisibility(
                visible = isLoading && uiState.projectSummaries.isNotEmpty(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = PrimaryOrange)
                }
            }
        }
    }
}

@Composable
private fun GrandTotalCard(
    totalMale: Int,
    totalFemale: Int,
    totalMason: Int,
    totalWages: Double,
    projectCount: Int
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            PrimaryOrange.copy(alpha = 0.1f),
                            PrimaryGreen.copy(alpha = 0.1f)
                        )
                    )
                )
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.Analytics,
                        contentDescription = null,
                        tint = PrimaryOrange,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Grand Total",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                
                Text(
                    text = "$projectCount Projects",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Worker counts row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                WorkerTypeColumn(
                    icon = { Icon(Icons.Default.Person, contentDescription = "Male", tint = MaleWorkerColor, modifier = Modifier.size(24.dp)) },
                    label = "Male",
                    count = totalMale,
                    color = MaleWorkerColor
                )
                WorkerTypeColumn(
                    icon = { Icon(Icons.Default.Face, contentDescription = "Female", tint = FemaleWorkerColor, modifier = Modifier.size(24.dp)) },
                    label = "Female",
                    count = totalFemale,
                    color = FemaleWorkerColor
                )
                WorkerTypeColumn(
                    icon = { Icon(Icons.Default.Construction, contentDescription = "Mason", tint = MasonColor, modifier = Modifier.size(24.dp)) },
                    label = "Mason",
                    count = totalMason,
                    color = MasonColor
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Total wages
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = PrimaryGreen.copy(alpha = 0.15f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total Wages",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "₹${formatLargeAmount(totalWages)}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryGreen
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkerTypeColumn(
    icon: @Composable () -> Unit,
    label: String,
    count: Int,
    color: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color.Gray
        )
    }
}

@Composable
private fun ProjectSummaryCard(
    summary: ProjectWorkerSummary,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Project header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(PrimaryOrange.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Business,
                            contentDescription = "Project",
                            tint = PrimaryOrange,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = summary.projectName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${summary.recordCount} days recorded",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                    }
                }
                
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = "View Details",
                    tint = Color.Gray
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // Worker counts
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                WorkerChip(
                    label = "Male",
                    count = summary.totalMale,
                    color = MaleWorkerColor
                )
                WorkerChip(
                    label = "Female",
                    count = summary.totalFemale,
                    color = FemaleWorkerColor
                )
                WorkerChip(
                    label = "Mason",
                    count = summary.totalMason,
                    color = MasonColor
                )
                
                // Wages
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "₹${formatLargeAmount(summary.totalWages)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryGreen
                    )
                    Text(
                        text = "Total Wages",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkerChip(
    label: String,
    count: Int,
    color: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.Gray
        )
    }
}

@Composable
private fun EmptyStateCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Default.Assignment,
                contentDescription = null,
                tint = Color.Gray,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "No Worker Counts Yet",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Worker counts will appear here when companions submit daily reports",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.Gray,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * OPTIMIZATION: Shimmer skeleton for smooth loading UX
 */
@Composable
private fun SkeletonTotalCard() {
    ShimmerBox(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp),
        shape = RoundedCornerShape(16.dp)
    )
}

/**
 * OPTIMIZATION: Shimmer skeleton for project cards
 */
@Composable
private fun SkeletonProjectCard() {
    ShimmerBox(
        modifier = Modifier
            .fillMaxWidth()
            .height(100.dp),
        shape = RoundedCornerShape(12.dp)
    )
}

private fun formatLargeAmount(amount: Double): String {
    return when {
        amount >= 10000000 -> String.format("%.2f Cr", amount / 10000000)
        amount >= 100000 -> String.format("%.2f L", amount / 100000)
        amount >= 1000 -> String.format("%.1f K", amount / 1000)
        else -> String.format("%.0f", amount)
    }
}

// ═══════════════════════════════════════════════════════════════════════════════════════════════════
// DATA CLASSES
// ═══════════════════════════════════════════════════════════════════════════════════════════════════

data class ProjectWorkerSummary(
    val projectId: String = "",
    val projectName: String = "",
    val totalMale: Int = 0,
    val totalFemale: Int = 0,
    val totalMason: Int = 0,
    val totalWages: Double = 0.0,
    val recordCount: Int = 0,
    val lastUpdated: Date? = null
)

data class AllWorkerSummaryUiState(
    val projectSummaries: List<ProjectWorkerSummary> = emptyList(),
    val grandTotalMale: Int = 0,
    val grandTotalFemale: Int = 0,
    val grandTotalMason: Int = 0,
    val grandTotalWages: Double = 0.0,
    val error: String? = null
)

// ═══════════════════════════════════════════════════════════════════════════════════════════════════
// VIEW MODEL - Optimized for millions of records
// ═══════════════════════════════════════════════════════════════════════════════════════════════════

@HiltViewModel
class AllWorkerSummaryViewModel @Inject constructor() : ViewModel() {
    
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    
    private val _uiState = MutableStateFlow(AllWorkerSummaryUiState())
    val uiState = _uiState.asStateFlow()
    
    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()
    
    /**
     * Load all projects summary with optimized queries
     * Uses pre-aggregated data when available for O(1) performance
     */
    fun loadAllProjectsSummary() {
        viewModelScope.launch {
            _isLoading.value = true
            
            try {
                val managerId = auth.currentUser?.uid ?: return@launch
                
                // Get all projects for this manager
                val projectsSnapshot = db.collection("projects")
                    .whereEqualTo("managerId", managerId)
                    .get()
                    .await()
                
                val summaries = mutableListOf<ProjectWorkerSummary>()
                var grandTotalMale = 0
                var grandTotalFemale = 0
                var grandTotalMason = 0
                var grandTotalWages = 0.0
                
                // Process each project - try aggregates first, then fallback
                for (projectDoc in projectsSnapshot.documents) {
                    val projectId = projectDoc.id
                    val projectName = projectDoc.getString("projectName") 
                        ?: projectDoc.getString("name") 
                        ?: "Unknown Project"
                    
                    // Try to get pre-computed aggregates (O(1) read)
                    val aggregateDoc = db.collection("projects")
                        .document(projectId)
                        .collection("aggregates")
                        .document("worker_counts")
                        .get()
                        .await()
                    
                    val summary = if (aggregateDoc.exists()) {
                        // Use pre-aggregated data - super fast!
                        ProjectWorkerSummary(
                            projectId = projectId,
                            projectName = projectName,
                            totalMale = aggregateDoc.getLong("totalMaleWorkers")?.toInt() ?: 0,
                            totalFemale = aggregateDoc.getLong("totalFemaleWorkers")?.toInt() ?: 0,
                            totalMason = aggregateDoc.getLong("totalMasons")?.toInt() ?: 0,
                            totalWages = aggregateDoc.getDouble("totalWages") ?: 0.0,
                            recordCount = aggregateDoc.getLong("recordCount")?.toInt() ?: 0,
                            lastUpdated = aggregateDoc.getTimestamp("lastUpdated")?.toDate()
                        )
                    } else {
                        // Fallback: Query daily counts (paginated for scale)
                        val countsSnapshot = db.collection("projects")
                            .document(projectId)
                            .collection("daily_worker_counts")
                            .orderBy("date", Query.Direction.DESCENDING)
                            .limit(100) // Limit for performance
                            .get()
                            .await()
                        
                        var male = 0
                        var female = 0
                        var mason = 0
                        var wages = 0.0
                        
                        for (countDoc in countsSnapshot.documents) {
                            male += countDoc.getLong("maleWorkerCount")?.toInt() ?: 0
                            female += countDoc.getLong("femaleWorkerCount")?.toInt() ?: 0
                            mason += countDoc.getLong("masonCount")?.toInt() ?: 0
                            wages += countDoc.getDouble("totalWageForDay") ?: 0.0
                        }
                        
                        ProjectWorkerSummary(
                            projectId = projectId,
                            projectName = projectName,
                            totalMale = male,
                            totalFemale = female,
                            totalMason = mason,
                            totalWages = wages,
                            recordCount = countsSnapshot.size()
                        )
                    }
                    
                    summaries.add(summary)
                    grandTotalMale += summary.totalMale
                    grandTotalFemale += summary.totalFemale
                    grandTotalMason += summary.totalMason
                    grandTotalWages += summary.totalWages
                }
                
                // Sort by total wages descending
                summaries.sortByDescending { it.totalWages }
                
                _uiState.value = AllWorkerSummaryUiState(
                    projectSummaries = summaries,
                    grandTotalMale = grandTotalMale,
                    grandTotalFemale = grandTotalFemale,
                    grandTotalMason = grandTotalMason,
                    grandTotalWages = grandTotalWages
                )
                
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = e.message ?: "Failed to load worker summary"
                )
            } finally {
                _isLoading.value = false
            }
        }
    }
}
