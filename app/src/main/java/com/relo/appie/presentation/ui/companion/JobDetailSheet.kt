package com.relo.appie.presentation.ui.companion

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.relo.appie.domain.model.JobListing

/**
 * Job Detail Bottom Sheet (Naukri-style)
 * 
 * Shown when user taps on a job card.
 * Contains tabs for Details, Location, Contact.
 * Sticky "I am interested" button at bottom.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Suppress("UNUSED_PARAMETER")
@Composable
fun JobDetailSheet(
    job: JobListing,
    onDismiss: () -> Unit,  // Kept for API consistency, dismiss handled by ModalBottomSheet
    onApply: () -> Unit,
    isApplying: Boolean = false
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Details", "Location", "Contact")
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp)
    ) {
        // ════════════════════════════════════════════════════════════════
        // HEADER: Job Title + Company
        // ════════════════════════════════════════════════════════════════
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Job Title
            Text(
                text = job.title,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            
            // Company Name
            Text(
                text = job.postedByName.ifEmpty { "Local Business" },
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Stats Row: Badges + Posted time
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Walk-In Badge
                if (job.isImmediate) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = Color(0xFFE8F5E9)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = Color(0xFF4CAF50)
                            )
                            Text(
                                text = "Walk In",
                                fontSize = 12.sp,
                                color = Color(0xFF388E3C),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                
                // Posted time
                Text(
                    text = "Posted ${job.timeAgo()}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        
        Divider()
        
        // ════════════════════════════════════════════════════════════════
        // TABS: Details | Location | Contact
        // ════════════════════════════════════════════════════════════════
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title) }
                )
            }
        }
        
        // Tab Content
        when (selectedTab) {
            0 -> DetailsTab(job)
            1 -> LocationTab(job)
            2 -> ContactTab(job)
        }
        
        Spacer(modifier = Modifier.weight(1f, fill = false))
        Spacer(modifier = Modifier.height(16.dp))
        
        // ════════════════════════════════════════════════════════════════
        // APPLY BUTTON (Sticky bottom)
        // ════════════════════════════════════════════════════════════════
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Button(
                onClick = onApply,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                enabled = !isApplying,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF1976D2)
                )
            ) {
                if (isApplying) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        "I am interested",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            
            // Follow checkbox
            Row(
                modifier = Modifier.padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                var isFollowing by remember { mutableStateOf(true) }
                Checkbox(
                    checked = isFollowing,
                    onCheckedChange = { isFollowing = it }
                )
                Text(
                    text = "Get updates from ${job.postedByName.ifEmpty { "this employer" }}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Details Tab Content
 */
@Composable
private fun DetailsTab(job: JobListing) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Pay Card
        DetailCard(
            icon = Icons.Default.CurrencyRupee,
            label = "Daily Wage",
            value = "₹${job.formattedPay()}",
            valueColor = Color(0xFF388E3C)
        )
        
        // Skill Required
        DetailCard(
            icon = Icons.Default.Work,
            label = "Role",
            value = job.requiredSkill.displayName()
        )
        
        // Working Hours
        if (job.workingHours.isNotEmpty()) {
            DetailCard(
                icon = Icons.Default.Schedule,
                label = "Working Hours",
                value = job.workingHours
            )
        }
        
        // Experience
        DetailCard(
            icon = Icons.Default.Star,
            label = "Experience",
            value = "No experience required"
        )
        
        // Description
        if (job.description.isNotEmpty()) {
            Text(
                text = "Job Description",
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
            Text(
                text = job.description,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Location Tab Content
 */
@Composable
private fun LocationTab(job: JobListing) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Address
        DetailCard(
            icon = Icons.Default.LocationOn,
            label = "Work Location",
            value = buildString {
                if (job.location.area.isNotEmpty()) {
                    append(job.location.area)
                    append(", ")
                }
                append(job.location.city.ifEmpty { "Not specified" })
            }
        )
        
        // Map placeholder
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Box(contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Map,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Map coming soon",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Contact Tab Content
 */
@Composable
private fun ContactTab(job: JobListing) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Company Name
        DetailCard(
            icon = Icons.Default.Business,
            label = "Employer",
            value = job.postedByName.ifEmpty { "Not specified" }
        )
        
        // Note about contact
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFFFF8E1)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    Icons.Default.Info,
                    contentDescription = null,
                    tint = Color(0xFFF57C00)
                )
                Text(
                    text = "Click 'I am interested' to share your contact with the employer. They will reach out to you.",
                    fontSize = 13.sp,
                    color = Color(0xFFE65100)
                )
            }
        }
    }
}

/**
 * Reusable Detail Card
 */
@Composable
private fun DetailCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        Column {
            Text(
                text = label,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = valueColor
            )
        }
    }
}
