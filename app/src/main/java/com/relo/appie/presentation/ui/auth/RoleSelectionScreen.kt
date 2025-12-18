package com.relo.appie.presentation.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Person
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
 * User chooses Contractor or Companion before logging in
 */
@Composable
fun RoleSelectionScreen(
    onContractorSelected: () -> Unit,
    onCompanionSelected: () -> Unit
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
            verticalArrangement = Arrangement.spacedBy(32.dp)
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
            
            Spacer(modifier = Modifier.height(32.dp))
            
            Text(
                "I am a...",
                fontSize = 24.sp,
                fontWeight = FontWeight.Medium,
                color = DeepNavy
            )
            
            // Contractor Card
            RoleCard(
                title = "Contractor",
                description = "Manage projects, workers, expenses and track everything",
                icon = Icons.Default.Business,
                backgroundColor = DeepPurple,
                onClick = onContractorSelected
            )
            
            // Companion/Worker Card
            RoleCard(
                title = "Worker",
                description = "Join a contractor's team and get connected",
                icon = Icons.Default.Person,
                backgroundColor = DeepNavy,
                onClick = onCompanionSelected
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
            .height(130.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = Color.White
            )
            Column {
                Text(
                    text = title,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.85f),
                    lineHeight = 18.sp
                )
            }
        }
    }
}
