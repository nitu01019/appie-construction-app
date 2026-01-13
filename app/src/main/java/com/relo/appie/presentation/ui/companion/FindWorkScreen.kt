package com.relo.appie.presentation.ui.companion

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.domain.model.JobListing
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.worker.AvailabilityStatus
import com.relo.appie.domain.model.worker.WorkerProfile
import com.relo.appie.presentation.ui.worker.WorkerNetworkViewModel


/**
 * MVP Find Work Screen - Simplified for early stage
 * 
 * Rules:
 * - Show ALL jobs (no filtering)
 * - Group by category
 * - Cache and lazy load
 * - Simple location dialog (non-blocking)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FindWorkScreen(
    onNavigateBack: () -> Unit,
    viewModel: FindWorkViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val dailyJobs by viewModel.dailyJobs.collectAsStateWithLifecycle()
    
    // Location permission dialog - using explicit state to avoid linter "value never read" warnings
    val showLocationDialog = remember { mutableStateOf(false) }
    
    // Permission launcher
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.requestLocationAndFetchJobs()
        } else {
            viewModel.fetchAllJobs() // Skip location, still fetch jobs
        }
    }
    
    // Worker Network ViewModel (for workers)
    val workerViewModel: WorkerNetworkViewModel = hiltViewModel()
    val workersState by workerViewModel.workersState.collectAsStateWithLifecycle()
    val selectedWorker by workerViewModel.selectedWorker.collectAsStateWithLifecycle()
    
    // On screen open - show location dialog once, then auto-fetch
    LaunchedEffect(Unit) {
        val hasPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        
        if (hasPermission) {
            viewModel.requestLocationAndFetchJobs()
        } else {
            showLocationDialog.value = true
        }
    }
    
    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { 
                        Column {
                            Text("Find Work", fontWeight = FontWeight.Bold)
                            Text(
                                "Discover opportunities & connect",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.refreshJobs() }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                        }
                    }
                )
            }
        }
    ) { paddingValues ->
        
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (isLoading) {
                // Skeleton Loading (Partial Pre-rendering)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    repeat(4) {
                        JobCardSkeleton()
                    }
                }
            } else {
                // LinkedIn-style Feed with Workers + Jobs
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    // ═══════════════════════════════════════════════════════
                    // SECTION 1: Nearby Workers (People You May Know)
                    // ═══════════════════════════════════════════════════════
                    NearbyWorkersSection(
                        viewModel = workerViewModel,
                        workersState = workersState,
                        onWorkerClick = { worker -> workerViewModel.selectWorker(worker) }
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // ═══════════════════════════════════════════════════════
                    // SECTION 2: Job Opportunities
                    // ═══════════════════════════════════════════════════════
                    if (dailyJobs.isEmpty()) {
                        EmptyJobState(onRefresh = { viewModel.refreshJobs() })
                    } else {
                        // Group daily jobs by category
                        val groupedDaily = remember(dailyJobs) {
                            dailyJobs.groupBy { it.requiredSkill.displayName() }
                        }
                        
                        // Section Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.WorkOutline,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "Job Opportunities",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        }
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        groupedDaily.forEach { (category, jobs) ->
                            JobCategorySection(
                                categoryName = category,
                                jobs = jobs,
                                onJobClick = { job -> viewModel.selectJob(job) }
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }
    
    LocationPermissionDialog(
        showDialog = showLocationDialog.value,
        onDismiss = {
            viewModel.fetchAllJobs()
            showLocationDialog.value = false
        },
        onAllow = {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            showLocationDialog.value = false
        }
    )
    
    // Job Detail
    val selectedJob by viewModel.selectedJob.collectAsStateWithLifecycle()
    val applyState by viewModel.applyState.collectAsStateWithLifecycle()
    
    selectedJob?.let { job ->
        // Bottom sheet for all jobs
        ModalBottomSheet(
            onDismissRequest = { viewModel.clearSelectedJob() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            JobDetailSheet(
                job = job,
                onDismiss = { viewModel.clearSelectedJob() },
                onApply = {
                    viewModel.applyForJob(
                        job = job,
                        workerName = "Worker", // TODO: Get from profile
                        workerPhone = ""       // TODO: Get from profile
                    )
                },
                isApplying = applyState is UiState.Loading
            )
        }
    }

    // Worker Detail Sheet
    selectedWorker?.let { worker ->
        ModalBottomSheet(
            onDismissRequest = { workerViewModel.clearSelectedWorker() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            com.relo.appie.presentation.ui.worker.WorkerDetailSheet(
                worker = worker,
                onRequestWork = { workWorker ->
                    // TODO: Implement actual work request logic
                    android.widget.Toast.makeText(
                        context,
                        "Work request feature coming soon for ${workWorker.name}",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                    workerViewModel.clearSelectedWorker()
                },
                viewModel = workerViewModel
            )
        }
    }
}

@Composable
fun EmptyJobState(
    message: String = "No jobs available right now",
    onRefresh: () -> Unit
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
                Icons.Default.WorkOff,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                message,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium
            )
            Button(onClick = onRefresh) {
                Text("Refresh")
            }
        }
    }
}

@Composable
fun JobCardSkeleton() {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        )
    ) {
        // Simple skeleton UI
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .background(Color.Gray.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .height(16.dp)
                        .background(Color.Gray.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                )
                Box(
                    modifier = Modifier
                        .width(80.dp)
                        .height(12.dp)
                        .background(Color.Gray.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                )
            }
        }
    }
}

/**
 * Job Category Section with horizontal scroll
 */
@Composable
private fun JobCategorySection(
    categoryName: String,
    jobs: List<JobListing>,
    onJobClick: (JobListing) -> Unit
) {
    Column {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = categoryName,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            // Removed View All for now as it's separate tab
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        // Horizontal scroll of job cards - Partial pre-rendering (no lazy loading)
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            jobs.take(10).forEach { job ->
                 MVPJobCard(
                     job = job,
                     onClick = { onJobClick(job) }
                 )
            }
        }
    }
}

/**
 * Detailed Job Card for Shop Owners
 * 
 * Design:
 * ┌────────────────────────────────────┐
 * │ [🏪]  Helper Needed     [⭐ BOOST] │
 * │       Sharma Grocery               │
 * │ 📍 Bangalore                       │
 * │ [Walk In]  Posted 2d ago           │
 * └────────────────────────────────────┘
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MVPJobCard(
    job: JobListing,
    onClick: () -> Unit
) {
    // Determine if job is boosted
    val isBoosted = job.boostPlan != "FREE" && job.boostExpiresAt > System.currentTimeMillis()
    val isUrgent = job.isUrgent && job.urgentExpiresAt > System.currentTimeMillis()
    
    // Card colors based on boost status
    val cardColor = when {
        isUrgent -> Color(0xFFFFF8E1)  // Warm amber background
        isBoosted -> Color(0xFFFFFDE7)  // Light gold background
        else -> MaterialTheme.colorScheme.surface
    }
    
    val borderColor = when {
        isUrgent -> Color(0xFFFF9800)   // Orange border
        isBoosted -> Color(0xFFFFC107)  // Gold border
        else -> Color.Transparent
    }
    
    Card(
        onClick = onClick,
        modifier = Modifier
            .width(260.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isBoosted || isUrgent) 4.dp else 2.dp),
        border = if (isBoosted || isUrgent) androidx.compose.foundation.BorderStroke(1.5.dp, borderColor) else null
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Row 1: Logo + Job Title + Company + Boost Badge
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Shop Logo Placeholder
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = job.postedByName.take(1).uppercase(),
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                
                Column(modifier = Modifier.weight(1f)) {
                    // Job Title with Boost Badge
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = job.title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        
                        // Boost Badges
                        if (isUrgent) {
                            Icon(
                                Icons.Default.LocalFireDepartment,
                                contentDescription = "Urgent",
                                tint = Color(0xFFFF5722),
                                modifier = Modifier.size(16.dp)
                            )
                        } else if (isBoosted) {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = "Boosted",
                                tint = Color(0xFFFFC107),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    // Company/Shop Name
                    Text(
                        text = job.postedByName.ifEmpty { "Local Business" },
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            
            // Row 2: Location
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    Icons.Default.LocationOn,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = buildString {
                        if (job.location.area.isNotEmpty()) {
                            append(job.location.area)
                            if (job.location.city.isNotEmpty()) append(", ")
                        }
                        append(job.location.city.ifEmpty { "Nearby" })
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            
            // Row 3: Pay
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "₹${job.formattedPay()}",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = Color(0xFF388E3C)
                )
            }
            
            // Row 4: Badges + Posted Time
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left side badges
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Walk In Badge
                    if (job.isImmediate) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = Color(0xFFE3F2FD)
                        ) {
                            Text(
                                text = "Walk In",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF1976D2)
                            )
                        }
                    }
                    
                    // Urgent Badge
                    if (isUrgent) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = Color(0xFFFFE0B2)
                        ) {
                            Text(
                                text = "URGENT",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE65100)
                            )
                        }
                    } else if (isBoosted) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = Color(0xFFFFF8E1)
                        ) {
                            Text(
                                text = "BOOSTED",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFF9A825)
                            )
                        }
                    }
                }
                
                // Posted Time
                Text(
                    text = "Posted ${job.timeAgo()}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Location Permission Dialog - extracted to avoid lint warnings
 */
@Composable
private fun LocationPermissionDialog(
    showDialog: Boolean,
    onDismiss: () -> Unit,
    onAllow: () -> Unit
) {
    if (showDialog) {
        AlertDialog(
            onDismissRequest = onDismiss,
            icon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
            title = { Text("Find Nearby Work") },
            text = { 
                Text("Allow location access to find work opportunities near you?") 
            },
            confirmButton = {
                Button(onClick = onAllow) {
                    Text("Allow")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Skip for now")
                }
            }
        )
    }
}

/**
 * Nearby Workers Section - LinkedIn-style "People You May Know"
 * Shows registered worker profiles in horizontal scroll
 * Limited to 10 by default, View All shows all in vertical list
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NearbyWorkersSection(
    viewModel: WorkerNetworkViewModel,
    workersState: UiState<List<WorkerProfile>>,
    onWorkerClick: (WorkerProfile) -> Unit
) {
    // State to toggle between limited view and full view
    var showAllWorkers by remember { mutableStateOf(false) }
    
    // Load workers on first composition
    LaunchedEffect(Unit) {
        viewModel.loadTopRatedWorkers()
    }
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
    ) {
        // Section Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Person,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Nearby Workers",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            TextButton(onClick = { showAllWorkers = !showAllWorkers }) {
                Text(if (showAllWorkers) "Show Less" else "See All")
            }
        }
        
        Spacer(modifier = Modifier.height(12.dp))
        
        when (workersState) {
            is UiState.Success -> {
                val workers = workersState.data
                if (workers.isEmpty()) {
                    // Empty state
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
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
                                Icons.Default.PersonSearch,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "No workers registered yet",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else if (showAllWorkers) {
                    // EXPANDED VIEW - Show ALL workers in vertical grid
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Show all workers in rows of 2
                        workers.chunked(2).forEach { rowWorkers ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                rowWorkers.forEach { worker ->
                                    Box(modifier = Modifier.weight(1f)) {
                                        WorkerProfileCard(
                                            worker = worker,
                                            onClick = { onWorkerClick(worker) }
                                        )
                                    }
                                }
                                // Fill empty space if odd number
                                if (rowWorkers.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    // DEFAULT VIEW - Horizontal scroll, limited to 10
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        workers.take(10).forEach { worker ->
                            WorkerProfileCard(
                                worker = worker,
                                onClick = { onWorkerClick(worker) }
                            )
                        }
                        
                        // "View More" card if there are more than 10 workers
                        if (workers.size > 10) {
                            Card(
                                onClick = { showAllWorkers = true },
                                modifier = Modifier.width(120.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        Icons.Default.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(32.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        "+${workers.size - 10}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        "View All",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
            is UiState.Loading -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    repeat(3) {
                        WorkerCardSkeleton()
                    }
                }
            }
            else -> {}
        }
    }
}

/**
 * Worker Profile Card - LinkedIn-style people card
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkerProfileCard(
    worker: WorkerProfile,
    onClick: () -> Unit
) {
    val PrimaryBlue = Color(0xFF1976D2)
    val GreenSuccess = Color(0xFF4CAF50)
    
    Card(
        onClick = onClick,
        modifier = Modifier
            .width(170.dp) // Slightly wider for location
            .height(210.dp), // Slightly taller
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Profile Photo - Large circular with proper clipping
            Box(
                modifier = Modifier
                    .size(70.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(PrimaryBlue.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                if (worker.photo.isNotBlank()) {
                    coil.compose.AsyncImage(
                        model = worker.photo,
                        contentDescription = "${worker.name} profile photo",
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(androidx.compose.foundation.shape.CircleShape),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                } else {
                    // Default person icon when no photo
                    Icon(
                        Icons.Default.Person,
                        contentDescription = "Default profile",
                        tint = PrimaryBlue,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Name + Verified
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    worker.name.take(12),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (worker.isVerified) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        Icons.Default.Verified,
                        contentDescription = "Verified",
                        tint = PrimaryBlue,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            
            // Skill
            Text(
                worker.skill.displayName(),
                fontSize = 12.sp,
                color = PrimaryBlue,
                fontWeight = FontWeight.Medium
            )
            
            Spacer(modifier = Modifier.height(4.dp))
            
            // Availability Badge
            Surface(
                color = when (worker.availability) {
                    com.relo.appie.domain.model.worker.AvailabilityStatus.AVAILABLE -> GreenSuccess.copy(alpha = 0.15f)
                    com.relo.appie.domain.model.worker.AvailabilityStatus.BUSY -> Color(0xFFFF9800).copy(alpha = 0.15f)
                    else -> Color.Gray.copy(alpha = 0.15f)
                },
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    when (worker.availability) {
                        com.relo.appie.domain.model.worker.AvailabilityStatus.AVAILABLE -> "Available"
                        com.relo.appie.domain.model.worker.AvailabilityStatus.BUSY -> "Busy"
                        else -> "Unavailable"
                    },
                    fontSize = 10.sp,
                    color = when (worker.availability) {
                        com.relo.appie.domain.model.worker.AvailabilityStatus.AVAILABLE -> GreenSuccess
                        com.relo.appie.domain.model.worker.AvailabilityStatus.BUSY -> Color(0xFFFF9800)
                        else -> Color.Gray
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    fontWeight = FontWeight.Medium
                )
            }
            
            Spacer(modifier = Modifier.weight(1f))

            // Location
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                Icon(
                    Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = Color.Gray,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    "${worker.location.area}, ${worker.location.city}",
                    fontSize = 11.sp,
                    color = Color.Gray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            
            // Rating + Wage
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Star,
                        contentDescription = null,
                        tint = Color(0xFFFFC107),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        if (worker.totalReviews > 0) "%.1f".format(worker.rating) else "New",
                        fontSize = 11.sp
                    )
                }
                if (worker.dailyWage > 0) {
                    Text(
                        "₹${worker.dailyWage.toInt()}/d",
                        fontSize = 11.sp,
                        color = GreenSuccess,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Worker Card Skeleton for loading state
 */
@Composable
private fun WorkerCardSkeleton() {
    Card(
        modifier = Modifier
            .width(160.dp)
            .height(200.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .background(Color.Gray.copy(alpha = 0.2f), androidx.compose.foundation.shape.CircleShape)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .width(80.dp)
                    .height(14.dp)
                    .background(Color.Gray.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .width(60.dp)
                    .height(12.dp)
                    .background(Color.Gray.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
            )
        }
    }
}
