package com.relo.appie.presentation.ui.hirer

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.relo.appie.domain.model.ApplicationStatus
import com.relo.appie.domain.model.JobApplication
import com.relo.appie.domain.model.RequirementPosting
import com.relo.appie.domain.model.RequirementStatus
import com.relo.appie.domain.model.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostingDetailScreen(
    postingId: String,
    onNavigateBack: () -> Unit,
    viewModel: HirerViewModel = hiltViewModel()
) {
    // OPTIMIZATION: Lifecycle-aware state collection
    val postingsState by viewModel.myPostings.collectAsStateWithLifecycle()
    val applicationsState by viewModel.applications.collectAsStateWithLifecycle()
    
    // Find the current posting from the list
    val posting = (postingsState as? UiState.Success)?.data?.find { it.requirementId == postingId }
    
    LaunchedEffect(postingId) {
        viewModel.fetchApplications(postingId)
        if (postingsState !is UiState.Success) {
            viewModel.fetchMyPostings()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Job Details", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (posting != null) {
                        Switch(
                            checked = posting.status == RequirementStatus.OPEN,
                            onCheckedChange = { isActive ->
                                viewModel.updatePostingStatus(postingId, isActive)
                            }
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        if (posting == null) {
             Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                 if (postingsState is UiState.Loading) {
                     CircularProgressIndicator()
                 } else {
                     Text("Job posting not found")
                 }
             }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Job Header
                item {
                    DashboardPostingItem(posting = posting, onClick = {})
                }
                
                // Applicants Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Applicants",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (applicationsState is UiState.Success) {
                            Text(
                                "${(applicationsState as UiState.Success).data.size} applied",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                
                // Applicants List
                when (applicationsState) {
                    is UiState.Success -> {
                        val applications = (applicationsState as UiState.Success).data
                        if (applications.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(40.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "No applicants yet", 
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(applications) { application ->
                                ApplicantCard(
                                    application = application,
                                    onAccept = { 
                                        viewModel.updateApplicationStatus(application.applicationId, ApplicationStatus.ACCEPTED)
                                    },
                                    onReject = {
                                        viewModel.updateApplicationStatus(application.applicationId, ApplicationStatus.REJECTED)
                                    }
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                            }
                        }
                    }
                    is UiState.Loading -> {
                        item {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            Text("Failed to load applicants", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    else -> {}
                }
            }
        }
    }
}

@Composable
fun ApplicantCard(
    application: JobApplication,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    Card(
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Avatar
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        application.workerName.take(1).uppercase(),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        application.workerName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        "${application.workerSkill.displayName()} • ${application.workerExperience}",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    
 
                    // For now displaying applied time.
                    val timeAgo = android.text.format.DateUtils.getRelativeTimeSpanString(application.appliedAt)
                    Text(
                        "Applied $timeAgo",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                
                // Status Badge if not PENDING
                if (application.status != ApplicationStatus.PENDING) {
                     Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (application.status == ApplicationStatus.ACCEPTED) 
                            Color(0xFFE8F5E9) else Color(0xFFFFEBEE)
                    ) {
                        Text(
                            application.status.name,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (application.status == ApplicationStatus.ACCEPTED) 
                                Color(0xFF2E7D32) else Color(0xFFC62828),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            
            if (application.status == ApplicationStatus.PENDING) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onReject,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color.Red
                        )
                    ) {
                        Text("Reject")
                    }
                    Button(
                        onClick = onAccept,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                         colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF4CAF50)
                        )
                    ) {
                        Text("Accept")
                    }
                }
            }
        }
    }
}
