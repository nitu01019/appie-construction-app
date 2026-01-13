package com.relo.appie.presentation.ui.compliance

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * LOCATION CONSENT DIALOG - Play Store Compliance
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * This dialog is REQUIRED by Google Play Store for apps that:
 * 1. Collect location data
 * 2. Use background location
 * 3. Share location with others (employer in this case)
 * 
 * Shows clear disclosure about:
 * - What data is collected
 * - How it's used
 * - Who can see it
 * - User's rights
 */
@Composable
fun LocationConsentDialog(
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onPrivacyPolicyClick: () -> Unit
) {
    val context = LocalContext.current
    
    Dialog(
        onDismissRequest = { /* Cannot dismiss without action */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.9f),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            ) {
                // Header
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Text(
                        text = "Location Sharing Consent",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Text(
                        text = "Please review how we use your location",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                // Scrollable content
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    // What we collect
                    ConsentSection(
                        icon = Icons.Default.MyLocation,
                        title = "What We Collect",
                        items = listOf(
                            "Your precise GPS location when you check-in",
                            "Approximate location (city/area) for attendance",
                            "Location updates while you're working"
                        ),
                        color = Color(0xFF4285F4)
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Why we need it
                    ConsentSection(
                        icon = Icons.Default.Info,
                        title = "Why We Need It",
                        items = listOf(
                            "To verify your attendance at work sites",
                            "To help your manager coordinate the team",
                            "For your safety - manager knows where you are",
                            "To track work hours accurately"
                        ),
                        color = Color(0xFF34A853)
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Data collection methods (IP disclosure for Play Store compliance)
                    ConsentSection(
                        icon = Icons.Default.Cloud,
                        title = "How We Get Your Location",
                        items = listOf(
                            "GPS when available (most accurate)",
                            "WiFi and mobile network signals",
                            "IP address lookup when GPS is unavailable",
                            "Your IP is sent to secure geolocation services"
                        ),
                        color = Color(0xFF9C27B0)
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Who can see it
                    ConsentSection(
                        icon = Icons.Default.Visibility,
                        title = "Who Can See Your Location",
                        items = listOf(
                            "Your assigned contractor/manager only",
                            "Location is NOT shared with third parties",
                            "Location is NOT sold or used for advertising"
                        ),
                        color = Color(0xFFFBBC04)
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Your rights
                    ConsentSection(
                        icon = Icons.Default.Security,
                        title = "Your Rights",
                        items = listOf(
                            "You can disable location sharing anytime",
                            "You can request deletion of location history",
                            "Location is only tracked during work hours",
                            "You'll see a notification when tracking is active"
                        ),
                        color = Color(0xFFEA4335)
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Background location notice
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Background Location",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = "This app may collect location even when not in use, to ensure accurate attendance tracking. You will always see a notification when this is active.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Privacy Policy link
                TextButton(
                    onClick = onPrivacyPolicyClick,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Policy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Read Full Privacy Policy")
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDecline,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Decline")
                    }
                    
                    Button(
                        onClick = {
                            // Save consent
                            saveLocationConsent(context, true)
                            onAccept()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("I Agree")
                    }
                }
            }
        }
    }
}

/**
 * Consent section with icon, title and bullet points
 */
@Composable
private fun ConsentSection(
    icon: ImageVector,
    title: String,
    items: List<String>,
    color: Color
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = color.copy(alpha = 0.1f)
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = color
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            items.forEach { item ->
                Row(
                    modifier = Modifier.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = item,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// CONSENT PREFERENCES - Store user's consent status
// ═══════════════════════════════════════════════════════════════════════════════

private const val PREFS_NAME = "location_consent_prefs"
private const val KEY_CONSENT_GIVEN = "consent_given"
private const val KEY_CONSENT_TIME = "consent_time"
private const val KEY_CONSENT_VERSION = "consent_version"
private const val CURRENT_CONSENT_VERSION = 1

/**
 * Save user's location consent
 */
fun saveLocationConsent(context: Context, consented: Boolean) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_CONSENT_GIVEN, consented)
        .putLong(KEY_CONSENT_TIME, System.currentTimeMillis())
        .putInt(KEY_CONSENT_VERSION, CURRENT_CONSENT_VERSION)
        .apply()
}

/**
 * Check if user has given location consent
 */
fun hasLocationConsent(context: Context): Boolean {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val consented = prefs.getBoolean(KEY_CONSENT_GIVEN, false)
    val version = prefs.getInt(KEY_CONSENT_VERSION, 0)
    
    // Re-ask consent if version changed (policy updated)
    return consented && version >= CURRENT_CONSENT_VERSION
}

/**
 * Clear location consent (for logout or user request)
 */
fun clearLocationConsent(context: Context) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .clear()
        .apply()
}
