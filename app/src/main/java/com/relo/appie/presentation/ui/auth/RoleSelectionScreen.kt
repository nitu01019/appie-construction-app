package com.relo.appie.presentation.ui.auth

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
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
private val ManagerColor = Color(0xFF00C6FF)    // Blue for Manager
private val CompanionColor = Color(0xFFF7971E)  // Orange for Companion

/**
 * Premium Role Selection Screen - Manager & Companion Only
 */
@Composable
fun RoleSelectionScreen(
    onContractorSelected: () -> Unit,
    onCompanionSelected: () -> Unit,
    // Legacy params - kept for backward compatibility
    @Suppress("UNUSED_PARAMETER") onFindWorkSelected: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onHirerSelected: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onDashboardSelected: () -> Unit = {}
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
                .padding(horizontal = 24.dp)
                .graphicsLayer { this.alpha = alpha },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(80.dp))
            
            // Header - Centered
            Text(
                text = "Welcome to Appiey",
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Select your role to continue",
                fontSize = 16.sp,
                color = Color.White.copy(alpha = 0.6f)
            )
            
            Spacer(modifier = Modifier.height(60.dp))
            
            // Only 2 Cards - Manager & Companion
            Column(
                verticalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                RoleCard(
                    title = "Manager",
                    subtitle = "Manage projects, workforce & track attendance",
                    icon = Icons.Default.Business,
                    accentColor = ManagerColor,
                    onClick = onContractorSelected
                )
                
                RoleCard(
                    title = "Companion",
                    subtitle = "Check-in, track attendance & view earnings",
                    icon = Icons.Default.Person,
                    accentColor = CompanionColor,
                    onClick = onCompanionSelected
                )
            }
            
            Spacer(modifier = Modifier.weight(1f))
            
            // Footer - Centered
            Row(
                modifier = Modifier.padding(bottom = 32.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.4f),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Secure & Reliable Platform",
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.4f)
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
