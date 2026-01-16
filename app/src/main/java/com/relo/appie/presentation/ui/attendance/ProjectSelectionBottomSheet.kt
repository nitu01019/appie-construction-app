package com.relo.appie.presentation.ui.attendance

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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * PROJECT SELECTION BOTTOM SHEET
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Shows when companion has multiple projects assigned.
 * Used for:
 * - Check-In: "Which project are you checking in for?"
 * - Check-Out: "Which project are you checking out from?" (might be different location)
 * 
 * FLOW:
 * 1. Companion taps Check-In or Check-Out
 * 2. If multiple projects → Show this bottom sheet
 * 3. Companion selects a project
 * 4. Proceed with attendance action for selected project
 * 
 * SCALABILITY:
 * - Lazy loading for large project lists
 * - Efficient data structure (list of pairs)
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */

// Colors
private val PrimaryGreen = Color(0xFF075E54)
private val LightGreen = Color(0xFF25D366)
private val CardBackground = Color(0xFFF5F5F5)

/**
 * Data class representing a project for selection
 */
data class SelectableProject(
    val projectId: String,
    val projectName: String,
    val address: String = "",
    val isCurrentProject: Boolean = false // True if companion is currently checked into this project
)

/**
 * Bottom sheet for selecting which project to check-in/check-out from
 * 
 * @param projects List of assigned projects
 * @param actionType Either "CHECK_IN" or "CHECK_OUT"
 * @param currentProjectId Currently checked-in project ID (for highlighting)
 * @param onProjectSelected Callback when a project is selected
 * @param onDismiss Callback when sheet is dismissed
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectSelectionBottomSheet(
    projects: List<SelectableProject>,
    actionType: ProjectSelectionAction,
    currentProjectId: String? = null,
    onProjectSelected: (SelectableProject) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true
    )
    
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 32.dp)
        ) {
            // Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                // Icon based on action type
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (actionType == ProjectSelectionAction.CHECK_IN) 
                            LightGreen.copy(alpha = 0.1f) 
                        else 
                            Color(0xFFFFEBEE),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (actionType == ProjectSelectionAction.CHECK_IN) 
                                    Icons.Default.Login 
                                else 
                                    Icons.Default.Logout,
                                contentDescription = null,
                                tint = if (actionType == ProjectSelectionAction.CHECK_IN) 
                                    LightGreen 
                                else 
                                    Color(0xFFE53935),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    
                    Column {
                        Text(
                            text = if (actionType == ProjectSelectionAction.CHECK_IN) 
                                "Select Project for Check-In" 
                            else 
                                "Select Project for Check-Out",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color.Black
                        )
                        Text(
                            text = if (actionType == ProjectSelectionAction.CHECK_IN)
                                "Which project are you working on today?"
                            else
                                "Which project are you completing work at?",
                            fontSize = 13.sp,
                            color = Color.Gray
                        )
                    }
                }
            }
            
            Divider(color = Color.LightGray.copy(alpha = 0.5f))
            
            // Project list
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(
                    items = projects,
                    key = { it.projectId }
                ) { project ->
                    ProjectItem(
                        project = project,
                        isCurrentProject = project.projectId == currentProjectId,
                        onClick = {
                            onProjectSelected(project)
                        }
                    )
                }
                
                // Empty state
                if (projects.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = Color.Gray,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "No projects assigned",
                                    color = Color.Gray,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Individual project item in the selection list
 */
@Composable
private fun ProjectItem(
    project: SelectableProject,
    isCurrentProject: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = if (isCurrentProject) LightGreen.copy(alpha = 0.1f) else Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Project icon
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = PrimaryGreen.copy(alpha = 0.1f),
                modifier = Modifier.size(48.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Construction,
                        contentDescription = null,
                        tint = PrimaryGreen,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            
            // Project details
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = project.projectName,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    
                    // Current project badge
                    if (isCurrentProject) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = LightGreen
                        ) {
                            Text(
                                text = "Current",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                
                if (project.address.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = Color.Gray,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = project.address,
                            fontSize = 12.sp,
                            color = Color.Gray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            
            // Selection arrow
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = "Select",
                tint = Color.Gray,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

/**
 * Action type for project selection
 */
enum class ProjectSelectionAction {
    CHECK_IN,
    CHECK_OUT
}

/**
 * Simplified bottom sheet for quick project selection
 * Use this when you just need a simple list
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimpleProjectSelectionSheet(
    projects: List<Pair<String, String>>, // List of (projectId, projectName)
    title: String = "Select Project",
    onProjectSelected: (projectId: String, projectName: String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState()
    
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            
            projects.forEach { (projectId, projectName) ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            onProjectSelected(projectId, projectName)
                        },
                    color = CardBackground
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Default.Construction,
                            contentDescription = null,
                            tint = PrimaryGreen
                        )
                        Text(
                            text = projectName,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = Color.Gray
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
