package com.relo.appie.presentation.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * SKELETON LOADING COMPONENTS - Instant Perceived Performance
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * WHY SKELETONS:
 * - Users perceive loading as faster when they see content structure
 * - Reduces perceived wait time by 30-40%
 * - Better than spinners for content-heavy screens
 * 
 * COMPONENTS:
 * - ShimmerBox: Basic shimmer rectangle
 * - SkeletonText: Text line placeholder
 * - SkeletonCircle: Avatar/icon placeholder
 * - SkeletonCard: Card placeholder with shimmer
 * - SkeletonListItem: List item with avatar + text
 * - DashboardSkeleton: Full dashboard placeholder
 * - CompanionHomeSkeleton: Full companion home placeholder
 * 
 * Backend devs: Show these while data loads for instant UI feedback
 * ═══════════════════════════════════════════════════════════════════════════════
 */

// ═══════════════════════════════════════════════════════════════════════════════
// SHIMMER ANIMATION
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Creates shimmer effect brush for loading animations
 */
@Composable
fun shimmerBrush(
    baseColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    highlightColor: Color = MaterialTheme.colorScheme.surface
): Brush {
    val shimmerColors = listOf(
        baseColor,
        highlightColor,
        baseColor
    )
    
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnimation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 1200,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerTranslate"
    )
    
    return Brush.linearGradient(
        colors = shimmerColors,
        start = Offset(translateAnimation - 500f, 0f),
        end = Offset(translateAnimation, 0f)
    )
}

// ═══════════════════════════════════════════════════════════════════════════════
// BASIC SKELETON COMPONENTS
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Basic shimmer box - building block for skeletons
 */
@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(4.dp)
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(shimmerBrush())
    )
}

/**
 * Skeleton text line
 */
@Composable
fun SkeletonText(
    modifier: Modifier = Modifier,
    width: Dp = 100.dp,
    height: Dp = 14.dp
) {
    ShimmerBox(
        modifier = modifier
            .width(width)
            .height(height),
        shape = RoundedCornerShape(2.dp)
    )
}

/**
 * Skeleton circle (avatar)
 */
@Composable
fun SkeletonCircle(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp
) {
    ShimmerBox(
        modifier = modifier.size(size),
        shape = CircleShape
    )
}

/**
 * Skeleton card
 */
@Composable
fun SkeletonCard(
    modifier: Modifier = Modifier,
    height: Dp = 120.dp
) {
    ShimmerBox(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        shape = RoundedCornerShape(12.dp)
    )
}

// ═══════════════════════════════════════════════════════════════════════════════
// COMPOSITE SKELETON COMPONENTS
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * List item skeleton with avatar and text
 */
@Composable
fun SkeletonListItem(
    modifier: Modifier = Modifier,
    showAvatar: Boolean = true,
    avatarSize: Dp = 48.dp,
    lines: Int = 2
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showAvatar) {
            SkeletonCircle(size = avatarSize)
            Spacer(modifier = Modifier.width(12.dp))
        }
        
        Column(modifier = Modifier.weight(1f)) {
            SkeletonText(width = 150.dp, height = 16.dp)
            if (lines >= 2) {
                Spacer(modifier = Modifier.height(8.dp))
                SkeletonText(width = 100.dp, height = 12.dp)
            }
            if (lines >= 3) {
                Spacer(modifier = Modifier.height(6.dp))
                SkeletonText(width = 80.dp, height = 12.dp)
            }
        }
    }
}

/**
 * Stat card skeleton (for dashboard)
 */
@Composable
fun SkeletonStatCard(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(shimmerBrush())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ShimmerBox(
            modifier = Modifier.size(32.dp),
            shape = CircleShape
        )
        Spacer(modifier = Modifier.height(8.dp))
        SkeletonText(width = 40.dp, height = 20.dp)
        Spacer(modifier = Modifier.height(4.dp))
        SkeletonText(width = 60.dp, height = 12.dp)
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// FULL SCREEN SKELETONS
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Dashboard screen skeleton (Manager)
 */
@Composable
fun DashboardSkeleton(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Header skeleton
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                SkeletonText(width = 120.dp, height = 20.dp)
                Spacer(modifier = Modifier.height(4.dp))
                SkeletonText(width = 80.dp, height = 14.dp)
            }
            SkeletonCircle(size = 48.dp)
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // Stats row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            repeat(3) {
                SkeletonStatCard(
                    modifier = Modifier
                        .weight(1f)
                        .height(100.dp)
                )
            }
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // Main card skeleton
        SkeletonCard(height = 150.dp)
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Quick actions skeleton
        SkeletonText(width = 100.dp, height = 16.dp)
        Spacer(modifier = Modifier.height(12.dp))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            repeat(4) {
                ShimmerBox(
                    modifier = Modifier
                        .weight(1f)
                        .height(80.dp),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // Companions section
        SkeletonText(width = 120.dp, height = 16.dp)
        Spacer(modifier = Modifier.height(12.dp))
        
        repeat(3) {
            SkeletonListItem()
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

/**
 * Companion home screen skeleton
 */
@Composable
fun CompanionHomeSkeleton(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Header with profile
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                SkeletonText(width = 80.dp, height = 14.dp)
                Spacer(modifier = Modifier.height(4.dp))
                SkeletonText(width = 140.dp, height = 22.dp)
            }
            SkeletonCircle(size = 56.dp)
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // Status card
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
            shape = RoundedCornerShape(16.dp)
        )
        
        Spacer(modifier = Modifier.height(20.dp))
        
        // Action buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ShimmerBox(
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp),
                shape = RoundedCornerShape(28.dp)
            )
            ShimmerBox(
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp),
                shape = RoundedCornerShape(28.dp)
            )
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // Earnings section
        SkeletonText(width = 100.dp, height = 16.dp)
        Spacer(modifier = Modifier.height(12.dp))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            repeat(2) {
                ShimmerBox(
                    modifier = Modifier
                        .weight(1f)
                        .height(100.dp),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }
    }
}

/**
 * Worker list skeleton
 */
@Composable
fun WorkerListSkeleton(
    modifier: Modifier = Modifier,
    itemCount: Int = 5
) {
    Column(modifier = modifier.fillMaxSize()) {
        repeat(itemCount) {
            SkeletonListItem(lines = 2)
            if (it < itemCount - 1) {
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}

/**
 * Project list skeleton
 */
@Composable
fun ProjectListSkeleton(
    modifier: Modifier = Modifier,
    itemCount: Int = 4
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        repeat(itemCount) {
            SkeletonCard(height = 140.dp)
            if (it < itemCount - 1) {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

/**
 * Job listing skeleton (Find Work)
 */
@Composable
fun JobListSkeleton(
    modifier: Modifier = Modifier,
    itemCount: Int = 5
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        repeat(itemCount) {
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                shape = RoundedCornerShape(12.dp)
            )
            if (it < itemCount - 1) {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
