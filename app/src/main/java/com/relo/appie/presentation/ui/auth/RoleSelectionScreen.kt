package com.relo.appie.presentation.ui.auth

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Premium Colors
private val BgDark = Color(0xFF0F111A)
private val CardBg = Color(0xFF22283A)
private val ContractorColor = Color(0xFF00C6FF)
private val CompanionColor = Color(0xFFF7971E)
private val FindWorkColor = Color(0xFF8E2DE2)
private val HirerColor = Color(0xFF4CAF50)
private val DashboardColor = Color(0xFFE91E63) // Pink for Dashboard

/**
 * Premium Role Selection Screen - Simplified & Stable
 */
@Composable
fun RoleSelectionScreen(
    onContractorSelected: () -> Unit,
    onCompanionSelected: () -> Unit,
    onFindWorkSelected: () -> Unit,
    onHirerSelected: () -> Unit,
    onDashboardSelected: () -> Unit = {}
) {
    var animationTriggered by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        targetValue = if (animationTriggered) 1f else 0f,
        animationSpec = tween(400),
        label = ""
    )
    
    LaunchedEffect(Unit) {
        animationTriggered = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .graphicsLayer { this.alpha = alpha }
        ) {
            Spacer(modifier = Modifier.height(48.dp))
            
            // Header
            Text(
                text = "Welcome to Appiey",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Select your role to continue.",
                fontSize = 16.sp,
                color = Color.White.copy(alpha = 0.6f)
            )
            
            Spacer(modifier = Modifier.height(40.dp))
            
            // Cards
            Column(
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                RoleCard(
                    title = "Manager",
                    subtitle = "Manage projects & workforce",
                    icon = Icons.Default.Business,
                    accentColor = ContractorColor,
                    onClick = onContractorSelected
                )
                
                RoleCard(
                    title = "Companion",
                    subtitle = "Track attendance & earnings",
                    icon = Icons.Default.Person,
                    accentColor = CompanionColor,
                    onClick = onCompanionSelected
                )
                
                RoleCard(
                    title = "Find Work",
                    subtitle = "Discover opportunities nearby",
                    icon = Icons.Default.Search,
                    accentColor = FindWorkColor,
                    onClick = onFindWorkSelected
                )
                
                RoleCard(
                    title = "Hire People",
                    subtitle = "Post jobs & find workers",
                    icon = Icons.Default.BusinessCenter,
                    accentColor = HirerColor,
                    onClick = onHirerSelected
                )
                
                RoleCard(
                    title = "My Dashboard",
                    subtitle = "Manage bookings & earnings",
                    icon = Icons.Default.Dashboard,
                    accentColor = DashboardColor,
                    onClick = onDashboardSelected
                )
            }
            
            Spacer(modifier = Modifier.weight(1f))
            
            // Footer
            Row(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.3f),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Secure & Reliable Platform",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.3f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoleCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon with accent background
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(accentColor, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.6f),
                    maxLines = 2,
                    lineHeight = 18.sp
                )
            }
            
            Icon(
                imageVector = Icons.Default.KeyboardArrowRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.3f),
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
