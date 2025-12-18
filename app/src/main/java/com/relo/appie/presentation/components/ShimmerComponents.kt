package com.relo.appie.presentation.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shimmer effect for loading states - gives partial pre-rendering appearance
 */
@Composable
fun shimmerBrush(): Brush {
    val shimmerColors = listOf(
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    )
    
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnim = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer"
    )
    
    return Brush.linearGradient(
        colors = shimmerColors,
        start = Offset.Zero,
        end = Offset(x = translateAnim.value, y = translateAnim.value)
    )
}

/**
 * Shimmer box placeholder
 */
@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    height: Dp = 20.dp,
    radius: Dp = 4.dp
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(radius))
            .background(shimmerBrush())
    )
}

/**
 * Shimmer circle placeholder
 */
@Composable
fun ShimmerCircle(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(shimmerBrush())
    )
}

/**
 * Project card shimmer - shows before project data loads
 */
@Composable
fun ProjectCardShimmer() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Title
            ShimmerBox(
                modifier = Modifier.fillMaxWidth(0.7f),
                height = 24.dp
            )
            // Subtitle
            ShimmerBox(
                modifier = Modifier.fillMaxWidth(0.5f),
                height = 16.dp
            )
            // Budget info
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ShimmerBox(modifier = Modifier.width(80.dp), height = 20.dp)
                ShimmerBox(modifier = Modifier.width(60.dp), height = 20.dp)
            }
        }
    }
}

/**
 * Worker card shimmer
 */
@Composable
fun WorkerCardShimmer() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Photo
            ShimmerCircle(size = 56.dp)
            
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Name
                ShimmerBox(
                    modifier = Modifier.fillMaxWidth(0.6f),
                    height = 20.dp
                )
                // Specialization
                ShimmerBox(
                    modifier = Modifier.fillMaxWidth(0.4f),
                    height = 14.dp
                )
                // Wage
                ShimmerBox(
                    modifier = Modifier.width(80.dp),
                    height = 16.dp
                )
            }
        }
    }
}

/**
 * Expense card shimmer
 */
@Composable
fun ExpenseCardShimmer() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Icon
            ShimmerBox(
                modifier = Modifier.size(48.dp),
                height = 48.dp,
                radius = 8.dp
            )
            
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.5f), height = 18.dp)
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.3f), height = 12.dp)
            }
            
            // Amount
            ShimmerBox(modifier = Modifier.width(70.dp), height = 20.dp)
        }
    }
}

/**
 * Dashboard summary card shimmer
 */
@Composable
fun DashboardSummaryShimmer() {
    Card(
        modifier = Modifier
            .width(160.dp)
            .height(120.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            ShimmerCircle(size = 32.dp)
            Spacer(modifier = Modifier.weight(1f))
            ShimmerBox(modifier = Modifier.width(60.dp), height = 28.dp)
            ShimmerBox(modifier = Modifier.fillMaxWidth(0.8f), height = 12.dp)
        }
    }
}

/**
 * List shimmer - shows multiple card shimmers
 */
@Composable
fun ProjectListShimmer(count: Int = 3) {
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(count) {
            ProjectCardShimmer()
        }
    }
}

@Composable
fun WorkerListShimmer(count: Int = 3) {
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(count) {
            WorkerCardShimmer()
        }
    }
}

@Composable
fun ExpenseListShimmer(count: Int = 4) {
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(count) {
            ExpenseCardShimmer()
        }
    }
}
