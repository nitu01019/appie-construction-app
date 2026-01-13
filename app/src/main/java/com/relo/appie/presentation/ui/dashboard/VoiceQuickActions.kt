package com.relo.appie.presentation.ui.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Voice Quick Actions Widget
 * Shows voice-assisted actions on dashboard for quick access
 */
@Composable
fun VoiceQuickActionsCard(
    onNavigateToVoiceProject: () -> Unit,
    onNavigateToVoiceExpense: () -> Unit,
    onNavigateToVoiceIncome: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.Mic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    "Voice Assistant",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            
            Text(
                "Create projects and record transactions using your voice",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            
            Spacer(modifier = Modifier.height(4.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VoiceActionButton(
                    text = "Create Project",
                    icon = Icons.Default.Build,
                    onClick = onNavigateToVoiceProject,
                    modifier = Modifier.weight(1f)
                )
                
                VoiceActionButton(
                    text = "Add Expense",
                    icon = Icons.Default.ShoppingCart,
                    onClick = onNavigateToVoiceExpense,
                    modifier = Modifier.weight(1f)
                )
                
                VoiceActionButton(
                    text = "Record Income",
                    icon = Icons.Default.Paid,
                    onClick = onNavigateToVoiceIncome,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun VoiceActionButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        )
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 2
            )
        }
    }
}
