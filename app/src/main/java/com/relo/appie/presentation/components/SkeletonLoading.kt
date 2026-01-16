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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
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

// ═══════════════════════════════════════════════════════════════════════════════
// PROJECT SCREEN SKELETONS
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Project card skeleton - matches the ProjectCard design
 */
@Composable
fun ProjectCardSkeleton(
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(shimmerBrush())
            .padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Project icon placeholder
        ShimmerBox(
            modifier = Modifier.size(80.dp),
            shape = RoundedCornerShape(20.dp)
        )
        
        // Project details
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Project name
            SkeletonText(width = 180.dp, height = 19.dp)
            
            // Location
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShimmerBox(modifier = Modifier.size(16.dp), shape = CircleShape)
                Spacer(modifier = Modifier.width(4.dp))
                SkeletonText(width = 100.dp, height = 12.dp)
            }
            
            // Status badge
            ShimmerBox(
                modifier = Modifier
                    .width(70.dp)
                    .height(24.dp),
                shape = RoundedCornerShape(4.dp)
            )
            
            // Budget
            SkeletonText(width = 120.dp, height = 12.dp)
            
            // Progress bar
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp),
                shape = RoundedCornerShape(2.dp)
            )
        }
    }
}

/**
 * Project list skeleton - shows multiple project card skeletons
 */
@Composable
fun ProjectListSkeleton(
    modifier: Modifier = Modifier,
    itemCount: Int = 4
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        repeat(itemCount) {
            ProjectCardSkeleton()
        }
    }
}

/**
 * Worker/Companion card skeleton
 */
@Composable
fun WorkerCardSkeleton(
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(shimmerBrush())
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Avatar
        SkeletonCircle(size = 56.dp)
        
        // Details
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SkeletonText(width = 140.dp, height = 16.dp)
            SkeletonText(width = 100.dp, height = 12.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShimmerBox(
                    modifier = Modifier.width(60.dp).height(20.dp),
                    shape = RoundedCornerShape(10.dp)
                )
                ShimmerBox(
                    modifier = Modifier.width(50.dp).height(20.dp),
                    shape = RoundedCornerShape(10.dp)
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
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(itemCount) {
            WorkerCardSkeleton()
        }
    }
}

/**
 * Expense/Income card skeleton
 */
@Composable
fun TransactionCardSkeleton(
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(shimmerBrush())
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ShimmerBox(modifier = Modifier.size(40.dp), shape = CircleShape)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SkeletonText(width = 100.dp, height = 14.dp)
                SkeletonText(width = 70.dp, height = 11.dp)
            }
        }
        SkeletonText(width = 80.dp, height = 16.dp)
    }
}

/**
 * Job posting card skeleton for Hirer screens
 */
@Composable
fun PostingCardSkeleton(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(shimmerBrush())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Title and status row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SkeletonText(width = 180.dp, height = 18.dp)
            ShimmerBox(
                modifier = Modifier.width(60.dp).height(24.dp),
                shape = RoundedCornerShape(12.dp)
            )
        }
        
        // Location
        Row(verticalAlignment = Alignment.CenterVertically) {
            ShimmerBox(modifier = Modifier.size(16.dp), shape = CircleShape)
            Spacer(modifier = Modifier.width(8.dp))
            SkeletonText(width = 120.dp, height = 14.dp)
        }
        
        // Stats row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SkeletonText(width = 80.dp, height = 12.dp)
            SkeletonText(width = 80.dp, height = 12.dp)
            SkeletonText(width = 60.dp, height = 12.dp)
        }
    }
}

/**
 * Postings list skeleton
 */
@Composable
fun PostingsListSkeleton(
    modifier: Modifier = Modifier,
    itemCount: Int = 4
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        repeat(itemCount) {
            PostingCardSkeleton()
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// PROJECT DETAIL SCREEN SKELETONS
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Income card skeleton - matches the IncomeCard design with green theme
 */
@Composable
fun IncomeCardSkeleton(
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFF1F8E9))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Income icon placeholder
        ShimmerBox(
            modifier = Modifier.size(48.dp),
            shape = RoundedCornerShape(8.dp)
        )
        
        // Details
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SkeletonText(width = 120.dp, height = 16.dp)
            SkeletonText(width = 100.dp, height = 12.dp)
            SkeletonText(width = 140.dp, height = 10.dp)
        }
        
        // Amount
        SkeletonText(width = 80.dp, height = 18.dp)
    }
}

/**
 * Expense card skeleton - matches the ExpenseCard design with red/orange theme
 */
@Composable
fun ExpenseCardSkeleton(
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFFFF3E0))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Expense icon placeholder
        ShimmerBox(
            modifier = Modifier.size(48.dp),
            shape = RoundedCornerShape(8.dp)
        )
        
        // Details
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SkeletonText(width = 100.dp, height = 16.dp)
            SkeletonText(width = 140.dp, height = 12.dp)
            SkeletonText(width = 120.dp, height = 10.dp)
        }
        
        // Amount
        SkeletonText(width = 70.dp, height = 18.dp)
    }
}

/**
 * Project overview card skeleton - matches the ProjectOverviewCardWithIncome design
 */
@Composable
fun ProjectOverviewCardSkeleton(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF4A5BB8),
                        Color(0xFF6B7DD4)
                    )
                )
            )
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Project name and status row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ShimmerBox(
                modifier = Modifier
                    .width(180.dp)
                    .height(24.dp),
                shape = RoundedCornerShape(4.dp)
            )
            ShimmerBox(
                modifier = Modifier
                    .width(80.dp)
                    .height(28.dp),
                shape = RoundedCornerShape(14.dp)
            )
        }
        
        // Location
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ShimmerBox(modifier = Modifier.size(16.dp), shape = CircleShape)
            ShimmerBox(
                modifier = Modifier
                    .width(150.dp)
                    .height(14.dp),
                shape = RoundedCornerShape(2.dp)
            )
        }
        
        // Financial stats grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            repeat(2) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.15f))
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ShimmerBox(
                        modifier = Modifier
                            .width(60.dp)
                            .height(12.dp),
                        shape = RoundedCornerShape(2.dp)
                    )
                    ShimmerBox(
                        modifier = Modifier
                            .width(80.dp)
                            .height(20.dp),
                        shape = RoundedCornerShape(2.dp)
                    )
                }
            }
        }
        
        // Second row of stats
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            repeat(2) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.15f))
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ShimmerBox(
                        modifier = Modifier
                            .width(70.dp)
                            .height(12.dp),
                        shape = RoundedCornerShape(2.dp)
                    )
                    ShimmerBox(
                        modifier = Modifier
                            .width(90.dp)
                            .height(20.dp),
                        shape = RoundedCornerShape(2.dp)
                    )
                }
            }
        }
    }
}

/**
 * Full Project Detail screen skeleton - shows while loading project data
 */
@Composable
fun ProjectDetailSkeleton(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Project overview card
        ProjectOverviewCardSkeleton()
        
        // Complete project button skeleton
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(24.dp)
        )
        
        // Cash Received Section Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ShimmerBox(modifier = Modifier.size(24.dp), shape = CircleShape)
                SkeletonText(width = 120.dp, height = 18.dp)
            }
            SkeletonText(width = 80.dp, height = 16.dp)
        }
        
        // Income cards skeleton
        repeat(2) {
            IncomeCardSkeleton()
        }
        
        // Expenses Section Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ShimmerBox(modifier = Modifier.size(24.dp), shape = CircleShape)
                SkeletonText(width = 100.dp, height = 18.dp)
            }
            SkeletonText(width = 70.dp, height = 16.dp)
        }
        
        // Expense cards skeleton
        repeat(3) {
            ExpenseCardSkeleton()
        }
    }
}

/**
 * Income/Expense section skeleton - for partial loading states
 */
@Composable
fun TransactionSectionSkeleton(
    modifier: Modifier = Modifier,
    itemCount: Int = 3,
    isIncome: Boolean = false
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(itemCount) {
            if (isIncome) {
                IncomeCardSkeleton()
            } else {
                ExpenseCardSkeleton()
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// WORKER SUMMARY SKELETON
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Skeleton for Worker Count Summary screen - shows while loading worker data
 * Used in: WorkerCountSummaryScreen
 */
@Composable
fun WorkerSummarySkeleton(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Summary card skeleton (large)
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
            shape = RoundedCornerShape(16.dp)
        )
        
        // Section header
        SkeletonText(width = 160.dp, height = 18.dp)
        
        // Daily count cards
        repeat(4) {
            WorkerCountCardSkeleton()
        }
    }
}

/**
 * Single worker count card skeleton
 */
@Composable
fun WorkerCountCardSkeleton(
    modifier: Modifier = Modifier
) {
    ShimmerBox(
        modifier = modifier
            .fillMaxWidth()
            .height(100.dp),
        shape = RoundedCornerShape(12.dp)
    )
}

/**
 * Skeleton for category payment cards in Payments tab
 */
@Composable
fun CategoryPaymentSkeleton(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Grand total card
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
            shape = RoundedCornerShape(16.dp)
        )
        
        // Section header
        SkeletonText(width = 180.dp, height = 18.dp)
        
        // Category cards (Male, Female, Mason)
        repeat(3) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(shimmerBrush()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Emoji placeholder
                ShimmerBox(
                    modifier = Modifier
                        .padding(16.dp)
                        .size(40.dp),
                    shape = CircleShape
                )
                
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SkeletonText(width = 100.dp, height = 16.dp)
                    SkeletonText(width = 80.dp, height = 12.dp)
                }
                
                Column(
                    modifier = Modifier.padding(end = 16.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    SkeletonText(width = 70.dp, height = 20.dp)
                    SkeletonText(width = 50.dp, height = 10.dp)
                }
            }
        }
    }
}
