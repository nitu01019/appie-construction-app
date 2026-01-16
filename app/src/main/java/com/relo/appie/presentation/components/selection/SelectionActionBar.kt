package com.relo.appie.presentation.components.selection

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════
 * SELECTION ACTION BAR - WhatsApp-Style Message Selection Actions
 * ═══════════════════════════════════════════════════════════════════════════════════════
 * 
 * Shows when messages are selected with actions:
 * - Back arrow (exit selection mode)
 * - Selection count
 * - Reply, Star, Delete, Forward icons
 * - 3-dots menu: Info, Copy, Pin
 * 
 * Features:
 * - Smooth animated entrance/exit
 * - Adaptive icon visibility based on selection
 * - Theme-aware colors
 * ═══════════════════════════════════════════════════════════════════════════════════════
 */

/**
 * Callback interface for selection actions
 */
data class SelectionActionCallbacks(
    val onClose: () -> Unit,
    val onReply: () -> Unit = {},
    val onStar: () -> Unit = {},
    val onDelete: () -> Unit,
    val onForward: () -> Unit = {},
    val onCopy: () -> Unit,
    val onInfo: () -> Unit = {},
    val onPin: () -> Unit = {}
)

/**
 * WhatsApp-style selection action bar
 * 
 * @param selectedCount Number of selected messages
 * @param canReply Whether reply action is available (single message)
 * @param canDelete Whether delete action is available
 * @param canCopy Whether copy action is available (has text messages)
 * @param callbacks Action callbacks
 * @param backgroundColor Background color of the action bar
 * @param contentColor Color for icons and text
 */
@Composable
fun SelectionActionBar(
    selectedCount: Int,
    canReply: Boolean = true,
    canDelete: Boolean = true,
    canCopy: Boolean = true,
    callbacks: SelectionActionCallbacks,
    backgroundColor: Color = Color(0xFF075E54), // WhatsApp green
    contentColor: Color = Color.White,
    modifier: Modifier = Modifier
) {
    var showMoreMenu by remember { mutableStateOf(false) }
    
    Surface(
        color = backgroundColor,
        shadowElevation = 4.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Back arrow - exit selection mode
            IconButton(onClick = callbacks.onClose) {
                Icon(
                    Icons.Default.ArrowBack,
                    contentDescription = "Exit selection",
                    tint = contentColor
                )
            }
            
            // Selection count
            Text(
                text = selectedCount.toString(),
                color = contentColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 8.dp)
            )
            
            Spacer(modifier = Modifier.weight(1f))
            
            // Reply action (only for single message)
            if (canReply && selectedCount == 1) {
                IconButton(onClick = callbacks.onReply) {
                    Icon(
                        Icons.Default.Reply,
                        contentDescription = "Reply",
                        tint = contentColor
                    )
                }
            }
            
            // Star action
            IconButton(onClick = callbacks.onStar) {
                Icon(
                    Icons.Outlined.StarOutline,
                    contentDescription = "Star",
                    tint = contentColor
                )
            }
            
            // Delete action
            if (canDelete) {
                IconButton(onClick = callbacks.onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = contentColor
                    )
                }
            }
            
            // Forward action
            IconButton(onClick = callbacks.onForward) {
                Icon(
                    Icons.Default.Forward,
                    contentDescription = "Forward",
                    tint = contentColor
                )
            }
            
            // More options menu
            Box {
                IconButton(onClick = { showMoreMenu = true }) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "More",
                        tint = contentColor
                    )
                }
                
                DropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false }
                ) {
                    // Info - only for single message
                    if (selectedCount == 1) {
                        DropdownMenuItem(
                            text = { Text("Info") },
                            leadingIcon = {
                                Icon(Icons.Default.Info, null, modifier = Modifier.size(20.dp))
                            },
                            onClick = {
                                showMoreMenu = false
                                callbacks.onInfo()
                            }
                        )
                    }
                    
                    // Copy - only if has text
                    if (canCopy) {
                        DropdownMenuItem(
                            text = { Text("Copy") },
                            leadingIcon = {
                                Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(20.dp))
                            },
                            onClick = {
                                showMoreMenu = false
                                callbacks.onCopy()
                            }
                        )
                    }
                    
                    // Pin
                    DropdownMenuItem(
                        text = { Text("Pin") },
                        leadingIcon = {
                            Icon(Icons.Default.PushPin, null, modifier = Modifier.size(20.dp))
                        },
                        onClick = {
                            showMoreMenu = false
                            callbacks.onPin()
                        }
                    )
                }
            }
        }
    }
}

/**
 * Animated wrapper that shows either normal top bar or selection action bar
 */
@Composable
fun AnimatedSelectionActionBar(
    isSelectionMode: Boolean,
    selectedCount: Int,
    canReply: Boolean = true,
    canDelete: Boolean = true,
    canCopy: Boolean = true,
    callbacks: SelectionActionCallbacks,
    backgroundColor: Color = Color(0xFF075E54),
    contentColor: Color = Color.White,
    normalTopBar: @Composable () -> Unit
) {
    AnimatedContent(
        targetState = isSelectionMode,
        transitionSpec = {
            fadeIn() + slideInVertically() togetherWith fadeOut() + slideOutVertically()
        },
        label = "selection_bar_animation"
    ) { inSelectionMode ->
        if (inSelectionMode) {
            SelectionActionBar(
                selectedCount = selectedCount,
                canReply = canReply,
                canDelete = canDelete,
                canCopy = canCopy,
                callbacks = callbacks,
                backgroundColor = backgroundColor,
                contentColor = contentColor
            )
        } else {
            normalTopBar()
        }
    }
}

/**
 * Delete confirmation dialog
 */
@Composable
fun DeleteConfirmationDialog(
    selectedCount: Int,
    canDeleteForEveryone: Boolean,
    onDismiss: () -> Unit,
    onDeleteForMe: () -> Unit,
    onDeleteForEveryone: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (selectedCount == 1) "Delete message?" else "Delete $selectedCount messages?"
            )
        },
        text = {
            Text(
                text = if (canDeleteForEveryone) {
                    "You can delete messages for everyone or just for yourself."
                } else {
                    "This message will be deleted for you."
                }
            )
        },
        confirmButton = {
            if (canDeleteForEveryone) {
                Column {
                    TextButton(
                        onClick = onDeleteForEveryone,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Delete for everyone")
                    }
                    TextButton(onClick = onDeleteForMe) {
                        Text("Delete for me")
                    }
                }
            } else {
                TextButton(
                    onClick = onDeleteForMe,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Delete for me")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Message info dialog
 */
@Composable
fun MessageInfoDialog(
    senderName: String,
    timestamp: Long,
    status: String,
    onDismiss: () -> Unit
) {
    val dateFormatter = remember {
        java.text.SimpleDateFormat("MMM dd, yyyy 'at' HH:mm", java.util.Locale.getDefault())
    }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Message info") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoRow(label = "From", value = senderName)
                InfoRow(label = "Sent", value = dateFormatter.format(java.util.Date(timestamp)))
                InfoRow(label = "Status", value = status)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("OK")
            }
        }
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = Color.Gray,
            fontSize = 14.sp
        )
        Text(
            text = value,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp
        )
    }
}
