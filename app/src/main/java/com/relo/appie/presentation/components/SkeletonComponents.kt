package com.relo.appie.presentation.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Skeleton loading components for partial pre-rendering.
 * Shows placeholders while data loads asynchronously.
 */

private val SkeletonBaseColor = Color(0xFFE0E0E0)
private val SkeletonHighlightColor = Color(0xFFF5F5F5)

/**
 * Animated shimmer brush for skeleton loading effect
 */
@Composable
fun shimmerBrush(): Brush {
    val shimmerColors = listOf(
        SkeletonBaseColor,
        SkeletonHighlightColor,
        SkeletonBaseColor
    )
    
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer"
    )
    
    return Brush.linearGradient(
        colors = shimmerColors,
        start = Offset(translateAnim - 500f, 0f),
        end = Offset(translateAnim, 0f)
    )
}

/**
 * Basic skeleton box with shimmer animation
 */
@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    height: Dp = 20.dp,
    width: Dp? = null,
    cornerRadius: Dp = 8.dp
) {
    Box(
        modifier = modifier
            .then(if (width != null) Modifier.width(width) else Modifier.fillMaxWidth())
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .background(shimmerBrush())
    )
}

/**
 * Card skeleton with shimmer effect
 */
@Composable
fun CardSkeleton(
    modifier: Modifier = Modifier,
    height: Dp = 180.dp
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(24.dp))
            .background(shimmerBrush())
    )
}

/**
 * List row skeleton for lists
 */
@Composable
fun ListRowSkeleton(
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Avatar skeleton
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(shimmerBrush())
        )
        
        // Text skeletons
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SkeletonBox(height = 16.dp, width = 120.dp)
            SkeletonBox(height = 12.dp, width = 80.dp)
        }
    }
}

/**
 * Avatar skeleton for profile pictures
 */
@Composable
fun AvatarSkeleton(
    size: Dp = 80.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(shimmerBrush())
    )
}

/**
 * Quick action card skeleton
 */
@Composable
fun QuickActionSkeleton(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(90.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(shimmerBrush())
    )
}

/**
 * Form field skeleton
 */
@Composable
fun FormFieldSkeleton(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SkeletonBox(height = 14.dp, width = 80.dp) // Label
        SkeletonBox(height = 56.dp, cornerRadius = 12.dp) // Input field
    }
}

/**
 * Dashboard skeleton - shows placeholder for the entire dashboard
 */
@Composable
fun DashboardSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Summary cards
        CardSkeleton(height = 180.dp)
        CardSkeleton(height = 180.dp)
        
        // Quick actions title
        SkeletonBox(height = 20.dp, width = 120.dp)
        
        // Quick actions grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            QuickActionSkeleton(modifier = Modifier.weight(1f))
            QuickActionSkeleton(modifier = Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            QuickActionSkeleton(modifier = Modifier.weight(1f))
            QuickActionSkeleton(modifier = Modifier.weight(1f))
        }
    }
}

/**
 * Profile skeleton
 */
@Composable
fun ProfileSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Avatar
        AvatarSkeleton(size = 100.dp)
        
        // Name
        SkeletonBox(height = 24.dp, width = 150.dp)
        
        // Details
        SkeletonBox(height = 16.dp, width = 200.dp)
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Form fields
        FormFieldSkeleton()
        FormFieldSkeleton()
        FormFieldSkeleton()
    }
}

/**
 * Attendance list skeleton
 */
@Composable
fun AttendanceListSkeleton() {
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        repeat(5) {
            ListRowSkeleton()
        }
    }
}
