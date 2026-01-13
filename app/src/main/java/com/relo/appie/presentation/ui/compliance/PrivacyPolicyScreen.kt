package com.relo.appie.presentation.ui.compliance

import android.content.Intent
import android.net.Uri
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * PRIVACY POLICY SCREEN - Play Store Compliance
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Required by Google Play Store for apps that collect personal data.
 * This screen displays the privacy policy and links to the full web version.
 * 
 * UPDATE: Replace PRIVACY_POLICY_URL with your actual privacy policy URL
 */

// TODO: Replace with your actual privacy policy URL before publishing
const val PRIVACY_POLICY_URL = "https://appiey.com/privacy-policy"
const val TERMS_OF_SERVICE_URL = "https://appiey.com/terms-of-service"
const val SUPPORT_EMAIL = "support@appiey.com"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Privacy Policy", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Header
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Policy,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Appiey Privacy Policy",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Last Updated: January 2026",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Introduction
            PolicySection(
                title = "Introduction",
                content = "Appiey (\"we\", \"our\", or \"us\") is committed to protecting your privacy. This Privacy Policy explains how we collect, use, disclose, and safeguard your information when you use our mobile application."
            )
            
            // Information We Collect
            PolicySectionWithList(
                title = "Information We Collect",
                items = listOf(
                    PolicyItem(
                        icon = Icons.Default.Person,
                        title = "Personal Information",
                        description = "Name, phone number, and profile photo for account identification"
                    ),
                    PolicyItem(
                        icon = Icons.Default.LocationOn,
                        title = "Location Data",
                        description = "Precise and approximate location for attendance tracking and team coordination"
                    ),
                    PolicyItem(
                        icon = Icons.Default.CameraAlt,
                        title = "Photos",
                        description = "Selfie photos for attendance verification"
                    ),
                    PolicyItem(
                        icon = Icons.Default.Phone,
                        title = "Device Information",
                        description = "Device type and network information for app functionality"
                    ),
                    PolicyItem(
                        icon = Icons.Default.Cloud,
                        title = "IP Address",
                        description = "Used for approximate location when GPS is unavailable. Sent to secure third-party geolocation services (ipapi.co, ipwho.is)"
                    ),
                    PolicyItem(
                        icon = Icons.Default.Analytics,
                        title = "Analytics Data",
                        description = "App usage patterns and crash reports via Firebase Analytics to improve the app"
                    )
                )
            )
            
            // How We Use Your Information
            PolicySectionWithList(
                title = "How We Use Your Information",
                items = listOf(
                    PolicyItem(
                        icon = Icons.Default.CheckCircle,
                        title = "Attendance Tracking",
                        description = "To verify your presence at work sites and track working hours"
                    ),
                    PolicyItem(
                        icon = Icons.Default.People,
                        title = "Team Coordination",
                        description = "To help managers locate and coordinate team members"
                    ),
                    PolicyItem(
                        icon = Icons.Default.Security,
                        title = "Safety",
                        description = "To ensure worker safety by knowing their location"
                    ),
                    PolicyItem(
                        icon = Icons.Default.Receipt,
                        title = "Payroll",
                        description = "To accurately calculate working hours for payment"
                    )
                )
            )
            
            // Data Sharing
            PolicySection(
                title = "Who We Share Data With",
                content = "Your location and attendance data is shared ONLY with your assigned contractor/manager. We do NOT sell your data to third parties. We do NOT share your data with advertisers. We may share anonymized, aggregated data for analytics purposes."
            )
            
            // Third-Party Services (Play Store requirement)
            PolicySection(
                title = "Third-Party Services",
                content = "We use the following third-party services:\n\n• Google Firebase - Authentication, database, analytics, crash reporting\n• Google Maps - Map display and navigation\n• IP Geolocation APIs (ipapi.co, ipwho.is) - Location fallback when GPS unavailable\n\nThese services have their own privacy policies and may collect data as described in their respective policies."
            )
            
            // Data Retention
            PolicySection(
                title = "Data Retention",
                content = "We retain your location history for 90 days for attendance records. Attendance photos are retained for 30 days. You can request deletion of your data at any time by contacting support."
            )
            
            // Your Rights
            PolicySectionWithList(
                title = "Your Rights",
                items = listOf(
                    PolicyItem(
                        icon = Icons.Default.Visibility,
                        title = "Access",
                        description = "Request a copy of your personal data"
                    ),
                    PolicyItem(
                        icon = Icons.Default.Edit,
                        title = "Correction",
                        description = "Request correction of inaccurate data"
                    ),
                    PolicyItem(
                        icon = Icons.Default.Delete,
                        title = "Deletion",
                        description = "Request deletion of your personal data"
                    ),
                    PolicyItem(
                        icon = Icons.Default.Block,
                        title = "Opt-Out",
                        description = "Disable location tracking at any time"
                    )
                )
            )
            
            // Background Location
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFFFF3E0)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = null,
                            tint = Color(0xFFE65100)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Background Location Usage",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE65100)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "This app collects location data to enable attendance tracking even when the app is closed or not in use. This is necessary to:\n\n• Track accurate work hours\n• Verify presence at work sites\n• Ensure worker safety\n\nYou will always see a notification when background location is active. You can disable this in Settings at any time.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF5D4037)
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Security
            PolicySection(
                title = "Security",
                content = "We implement industry-standard security measures including:\n• Encryption in transit (HTTPS/TLS)\n• Secure cloud storage (Google Firebase)\n• Access controls and authentication\n• Regular security audits"
            )
            
            // Contact
            PolicySection(
                title = "Contact Us",
                content = "If you have questions about this Privacy Policy or want to exercise your rights, contact us at:"
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:$SUPPORT_EMAIL")
                            putExtra(Intent.EXTRA_SUBJECT, "Privacy Policy Inquiry - Appiey")
                        }
                        context.startActivity(intent)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Email Us")
                }
                
                Button(
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL))
                        context.startActivity(intent)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Full Policy")
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Footer
            Text(
                text = "By using Appiey, you agree to this Privacy Policy and our Terms of Service.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun PolicySection(
    title: String,
    content: String
) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = content,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
        )
    }
}

data class PolicyItem(
    val icon: ImageVector,
    val title: String,
    val description: String
)

@Composable
private fun PolicySectionWithList(
    title: String,
    items: List<PolicyItem>
) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(12.dp))
        
        items.forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}
