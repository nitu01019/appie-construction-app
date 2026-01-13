package com.relo.appie.presentation.ui.worker

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.sin

// Colors
private val AccentYellow = Color(0xFFFFC107)
private val AccentOrange = Color(0xFFFF9800)
private val AccentBlue = Color(0xFF2196F3)
private val DarkBlue = Color(0xFF1A237E)
private val LightBlue = Color(0xFF3F51B5)
private val GreenSuccess = Color(0xFF4CAF50)
private val PinkAccent = Color(0xFFE91E63)

/**
 * Onboarding data for each page
 */
private data class OnboardingPage(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val highlightText: String,
    val highlightColor: Color
)

/**
 * Floating icon data
 */
private data class FloatingIcon(
    val icon: ImageVector,
    val color: Color,
    val xOffset: Dp,
    val yOffset: Dp,
    val size: Dp,
    val animationDelay: Int
)

/**
 * Worker Onboarding Screen
 * Shows after language selection - explains earning potential
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WorkerOnboardingScreen(
    onGetStarted: () -> Unit,
    onBack: () -> Unit
) {
    val pages = listOf(
        OnboardingPage(
            icon = Icons.Default.Work,
            title = "Work & Earn",
            subtitle = "Your earnings depend on your skills\nMore you work, more you earn",
            highlightText = "More than ₹25,000/month",
            highlightColor = GreenSuccess
        ),
        OnboardingPage(
            icon = Icons.Default.Schedule,
            title = "Flexible Hours",
            subtitle = "Work when you want\nNo fixed timings, be your own boss",
            highlightText = "24/7 Available",
            highlightColor = AccentBlue
        ),
        OnboardingPage(
            icon = Icons.Default.CurrencyRupee,
            title = "Daily Earnings",
            subtitle = "Work 26 days = ₹25,000+\nThat's ₹960+ per day!",
            highlightText = "₹800 - ₹1200/day",
            highlightColor = AccentOrange
        )
    )
    
    // Smaller icons positioned at corners - not overlapping content
    val floatingIcons = listOf(
        FloatingIcon(Icons.Default.Handyman, AccentOrange.copy(alpha = 0.6f), 10.dp, 50.dp, 36.dp, 0),
        FloatingIcon(Icons.Default.ElectricBolt, AccentYellow.copy(alpha = 0.6f), 320.dp, 40.dp, 32.dp, 200),
        FloatingIcon(Icons.Default.Plumbing, PinkAccent.copy(alpha = 0.6f), 15.dp, 280.dp, 30.dp, 100)
    )
    
    val pagerState = rememberPagerState(pageCount = { pages.size })
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Top Section with Gradient
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.55f)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                DarkBlue,
                                LightBlue,
                                DarkBlue.copy(alpha = 0.9f)
                            )
                        )
                    )
            ) {
                // Back Button at top-left (above everything)
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .padding(8.dp)
                        .align(Alignment.TopStart)
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
                
                // Floating Icons - positioned at edges only
                floatingIcons.forEach { floatingIcon ->
                    FloatingIconWithTail(
                        icon = floatingIcon.icon,
                        color = floatingIcon.color,
                        xOffset = floatingIcon.xOffset,
                        yOffset = floatingIcon.yOffset,
                        size = floatingIcon.size,
                        animationDelay = floatingIcon.animationDelay
                    )
                }
                
                // Pager Content (centered)
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    OnboardingPageContent(pages[page])
                }
            }
            
            // Bottom Section (White)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.45f)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(16.dp))
                
                // Page Indicators
                Row(
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    repeat(pages.size) { index ->
                        val isSelected = pagerState.currentPage == index
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .height(8.dp)
                                .width(if (isSelected) 24.dp else 8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) DarkBlue else Color.Gray.copy(alpha = 0.3f)
                                )
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(32.dp))
                
                // Benefits List
                BenefitItem(
                    icon = Icons.Default.Star,
                    text = "Get rated by customers & earn more"
                )
                BenefitItem(
                    icon = Icons.Default.Build,
                    text = "Work as Helper, Driver, Technician & more"
                )
                
                Spacer(modifier = Modifier.weight(1f))
                
                // Get Started Button with Gradient
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .shadow(8.dp, RoundedCornerShape(30.dp))
                        .clip(RoundedCornerShape(30.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(AccentOrange, AccentYellow)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Button(
                        onClick = onGetStarted,
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(30.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp)
                    ) {
                        Text(
                            text = "Start Working",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Icon(
                            imageVector = Icons.Default.ArrowForward,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun FloatingIconWithTail(
    icon: ImageVector,
    color: Color,
    xOffset: Dp,
    yOffset: Dp,
    size: Dp,
    animationDelay: Int
) {
    // Gentle floating animation
    val infiniteTransition = rememberInfiniteTransition(label = "float")
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, delayMillis = animationDelay, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floatY"
    )
    
    val swayOffset by infiniteTransition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(3500, delayMillis = animationDelay, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "swayX"
    )
    
    Box(
        modifier = Modifier
            .offset(x = xOffset + swayOffset.dp, y = yOffset + floatOffset.dp)
    ) {
        // Tail/Thread
        Canvas(
            modifier = Modifier
                .size(size)
                .offset(y = size)
        ) {
            val path = Path().apply {
                moveTo(size.toPx() / 2, 0f)
                val controlX = size.toPx() / 2 + sin(swayOffset * 0.1f) * 8
                quadraticBezierTo(
                    controlX, size.toPx() * 0.5f,
                    size.toPx() / 2 + swayOffset, size.toPx() * 0.8f
                )
            }
            drawPath(
                path = path,
                color = Color.White.copy(alpha = 0.4f),
                style = Stroke(width = 1.5f)
            )
        }
        
        // Icon Bubble
        Box(
            modifier = Modifier
                .size(size)
                .shadow(3.dp, CircleShape)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            color,
                            color.copy(alpha = 0.5f)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.5f)
            )
        }
    }
}

@Composable
private fun OnboardingPageContent(page: OnboardingPage) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 40.dp, vertical = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Icon
        Box(
            modifier = Modifier
                .size(90.dp)
                .shadow(6.dp, CircleShape)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.25f),
                            Color.White.copy(alpha = 0.1f)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = page.icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(48.dp)
            )
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // Title
        Text(
            text = page.title,
            fontSize = 30.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        // Highlight Text with background
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(page.highlightColor.copy(alpha = 0.2f))
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Text(
                text = page.highlightText,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = page.highlightColor
            )
        }
        
        Spacer(modifier = Modifier.height(14.dp))
        
        // Subtitle
        Text(
            text = page.subtitle,
            fontSize = 15.sp,
            color = Color.White.copy(alpha = 0.85f),
            textAlign = TextAlign.Center,
            lineHeight = 22.sp
        )
    }
}

@Composable
private fun BenefitItem(
    icon: ImageVector,
    text: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(DarkBlue.copy(alpha = 0.1f), LightBlue.copy(alpha = 0.1f))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = DarkBlue,
                modifier = Modifier.size(22.dp)
            )
        }
        
        Spacer(modifier = Modifier.width(14.dp))
        
        Text(
            text = text,
            fontSize = 15.sp,
            color = Color.Black.copy(alpha = 0.75f),
            fontWeight = FontWeight.Medium
        )
    }
}
