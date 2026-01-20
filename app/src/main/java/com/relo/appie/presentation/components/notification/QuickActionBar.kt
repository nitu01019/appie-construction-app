package com.relo.appie.presentation.components.notification

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.relo.appie.domain.model.notification.*

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * QUICK ACTION BAR - Notification Action Buttons
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Provides quick action buttons for notifications:
 * - Mark as done
 * - Reply
 * - Navigate
 * - Snooze
 * - Dismiss
 * ═══════════════════════════════════════════════════════════════════════════════
 */

private val ActionGreen = Color(0xFF25D366)
private val ActionBlue = Color(0xFF1E88E5)
private val ActionOrange = Color(0xFFF57C00)
private val ActionRed = Color(0xFFEF4444)
private val ActionGray = Color(0xFF5F6368)

@Composable
fun QuickActionBar(
    notification: EnhancedNotification,
    onAction: (NotificationActionType) -> Unit,
    modifier: Modifier = Modifier,
    showLabels: Boolean = true
) {
    val actions = remember(notification.type) {
        NotificationActionConfig.getActionsForCategory(notification.type).take(4)
    }
    
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        actions.forEach { action ->
            QuickActionButton(
                action = action,
                onClick = { onAction(action) },
                showLabel = showLabels
            )
        }
    }
}

@Composable
fun QuickActionButton(
    action: NotificationActionType,
    onClick: () -> Unit,
    showLabel: Boolean = true,
    modifier: Modifier = Modifier
) {
    val (icon, color, label) = remember(action) {
        getActionVisuals(action)
    }
    
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.9f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "scale"
    )
    
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable {
                isPressed = true
                onClick()
            }
            .padding(8.dp)
            .scale(scale),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = color,
                modifier = Modifier.size(22.dp)
            )
        }
        
        if (showLabel) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = color,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
    
    // Reset pressed state
    LaunchedEffect(isPressed) {
        if (isPressed) {
            kotlinx.coroutines.delay(100)
            isPressed = false
        }
    }
}

@Composable
fun SwipeRevealActions(
    notification: EnhancedNotification,
    onAction: (NotificationActionType) -> Unit,
    revealProgress: Float, // 0 to 1
    modifier: Modifier = Modifier
) {
    val actions = remember(notification.type) {
        NotificationActionConfig.getActionsForCategory(notification.type).take(3)
    }
    
    Row(
        modifier = modifier
            .fillMaxHeight()
            .background(Color(0xFFF0F2F5))
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        actions.forEachIndexed { index, action ->
            val delay = index * 50
            val itemProgress = ((revealProgress - (delay / 300f)) * 2f).coerceIn(0f, 1f)
            
            AnimatedVisibility(
                visible = revealProgress > 0.1f,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut()
            ) {
                val (icon, color, _) = getActionVisuals(action)
                
                IconButton(
                    onClick = { onAction(action) },
                    modifier = Modifier
                        .scale(itemProgress)
                        .padding(horizontal = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(color),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun InlineActionChips(
    notification: EnhancedNotification,
    onAction: (NotificationActionType) -> Unit,
    modifier: Modifier = Modifier
) {
    val actions = remember(notification.type) {
        NotificationActionConfig.getActionsForCategory(notification.type).take(3)
    }
    
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        actions.forEach { action ->
            val (icon, color, label) = getActionVisuals(action)
            
            AssistChip(
                onClick = { onAction(action) },
                label = {
                    Text(
                        text = label,
                        fontSize = 12.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = color.copy(alpha = 0.1f),
                    labelColor = color,
                    leadingIconContentColor = color
                ),
                border = null
            )
        }
    }
}

@Composable
fun OtpActionButtons(
    onApprove: () -> Unit,
    onReject: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Reject button
        OutlinedButton(
            onClick = onReject,
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = ActionRed
            ),
            border = ButtonDefaults.outlinedButtonBorder.copy(
                brush = androidx.compose.ui.graphics.SolidColor(ActionRed)
            )
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Reject")
        }
        
        // Approve button
        Button(
            onClick = onApprove,
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(
                containerColor = ActionGreen
            )
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Approve")
        }
    }
}

private fun getActionVisuals(action: NotificationActionType): Triple<ImageVector, Color, String> {
    return when (action) {
        is NotificationActionType.MarkDone -> Triple(
            Icons.Default.CheckCircle, ActionGreen, "Done"
        )
        is NotificationActionType.MarkRead -> Triple(
            Icons.Default.Done, ActionBlue, "Read"
        )
        is NotificationActionType.Reply -> Triple(
            Icons.Default.Reply, ActionBlue, "Reply"
        )
        is NotificationActionType.Navigate -> Triple(
            Icons.Default.OpenInNew, ActionBlue, "Open"
        )
        is NotificationActionType.Snooze -> Triple(
            Icons.Default.Snooze, ActionOrange, "Snooze"
        )
        is NotificationActionType.Dismiss -> Triple(
            Icons.Default.Close, ActionRed, "Dismiss"
        )
        is NotificationActionType.ViewWorker -> Triple(
            Icons.Default.Person, ActionBlue, "View"
        )
        is NotificationActionType.ViewProject -> Triple(
            Icons.Default.Business, ActionBlue, "Project"
        )
        is NotificationActionType.ApproveOtp -> Triple(
            Icons.Default.Check, ActionGreen, "Approve"
        )
        is NotificationActionType.RejectOtp -> Triple(
            Icons.Default.Close, ActionRed, "Reject"
        )
        is NotificationActionType.CallWorker -> Triple(
            Icons.Default.Call, ActionGreen, "Call"
        )
    }
}
