package com.relo.appie.presentation.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.relo.appie.domain.model.UserType
import com.relo.appie.presentation.theme.*

/**
 * Role Selection Screen - First screen at app launch
 * User chooses from THREE explicit options:
 * 1. Contractor - Manage projects, workers, expenses
 * 2. Companion - Already assigned to a contractor
 * 3. Find Work - Unassigned companion looking for contractors
 */
@Composable
fun RoleSelectionScreen(
    onContractorSelected: () -> Unit,
    onCompanionSelected: () -> Unit,
    onFindWorkSelected: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White, Lavender.copy(alpha = 0.3f))
                )
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // App Logo & Name
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Appiey",
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepPurple
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "App for every handler",
                    fontSize = 16.sp,
                    color = DeepNavy.copy(alpha = 0.7f)
                )
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            Text(
                "I am a...",
                fontSize = 24.sp,
                fontWeight = FontWeight.Medium,
                color = DeepNavy
            )
            
            // 1. Contractor Card
            RoleCard(
                title = "Contractor",
                description = "Manage projects, workers, expenses and track everything",
                icon = Icons.Default.Business,
                backgroundColor = DeepPurple,
                onClick = onContractorSelected
            )
            
            // 2. Companion Card (Already Assigned)
            RoleCard(
                title = "Companion",
                description = "Already assigned to a contractor's team",
                icon = Icons.Default.Person,
                backgroundColor = DeepNavy,
                onClick = onCompanionSelected
            )
            
            // 3. Find Work Card (NEW - Unassigned Companion)
            RoleCard(
                title = "Find Work",
                description = "Looking for contractors nearby to join their team",
                icon = Icons.Default.Search,
                backgroundColor = Color(0xFF4CAF50), // Green color for action
                onClick = onFindWorkSelected
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoleCard(
    title: String,
    description: String,
    icon: ImageVector,
    backgroundColor: Color,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = Color.White
            )
            Column {
                Text(
                    text = title,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.85f),
                    lineHeight = 16.sp
                )
            }
        }
    }
}
