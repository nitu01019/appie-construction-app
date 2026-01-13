package com.relo.appie.presentation.components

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.relo.appie.data.local.preferences.UIStyle
import com.relo.appie.domain.model.ThemePreference
import com.relo.appie.domain.model.UserProfile
import com.relo.appie.presentation.theme.*

/**
 * App Navigation Drawer - Hamburger Menu
 */
@Composable
fun AppDrawer(
    userProfile: UserProfile?,
    currentTheme: ThemePreference,
    currentUIStyle: UIStyle = UIStyle.CLASSIC,
    onNavigateToDashboard: () -> Unit,
    onNavigateToProjects: () -> Unit,
    onNavigateToCompanions: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onUIStyleChange: (UIStyle) -> Unit = {},
    onLogout: () -> Unit,
    onCloseDrawer: () -> Unit
) {
    var showThemeDialog by remember { mutableStateOf(false) }
    var showUIStyleDialog by remember { mutableStateOf(false) }
    
    ModalDrawerSheet(
        drawerContainerColor = Color.White,
        modifier = Modifier.width(300.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxHeight()
        ) {
            // Header with Profile
            DrawerHeader(
                userProfile = userProfile,
                onClick = {
                    onNavigateToProfile()
                    onCloseDrawer()
                }
            )
            
            Divider(color = Parchment)
            
            // Menu Items
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp)
            ) {
                DrawerMenuItem(
                    icon = Icons.Default.Dashboard,
                    title = "Dashboard",
                    onClick = {
                        onNavigateToDashboard()
                        onCloseDrawer()
                    }
                )
                
                DrawerMenuItem(
                    icon = Icons.Default.Business,
                    title = "Projects",
                    onClick = {
                        onNavigateToProjects()
                        onCloseDrawer()
                    }
                )
                
                DrawerMenuItem(
                    icon = Icons.Default.People,
                    title = "Companions",
                    onClick = {
                        onNavigateToCompanions()
                        onCloseDrawer()
                    }
                )
                DrawerMenuItem(
                    icon = Icons.Default.BarChart,
                    title = "Reports",
                    onClick = {
                        onNavigateToReports()
                        onCloseDrawer()
                    }
                )
            }
            
            Divider(color = Parchment)
            
            // UI Style Selection
            DrawerMenuItem(
                icon = when (currentUIStyle) {
                    UIStyle.CLASSIC -> Icons.Default.Dashboard
                    UIStyle.GLASS -> Icons.Default.BlurOn
                    UIStyle.NEON -> Icons.Default.Flare
                    UIStyle.MINIMAL -> Icons.Default.CropSquare
                    UIStyle.GRADIENT -> Icons.Default.Gradient
                    UIStyle.COMPACT -> Icons.Default.ViewCompact
                },
                title = "UI Style: ${currentUIStyle.name.lowercase().replaceFirstChar { it.uppercase() }}",
                onClick = { showUIStyleDialog = true }
            )
            
            // Theme Toggle
            DrawerMenuItem(
                icon = when (currentTheme) {
                    ThemePreference.LIGHT -> Icons.Default.LightMode
                    ThemePreference.DARK -> Icons.Default.DarkMode
                    ThemePreference.SYSTEM -> Icons.Default.SettingsBrightness
                },
                title = "Theme: ${currentTheme.name.lowercase().replaceFirstChar { it.uppercase() }}",
                onClick = { showThemeDialog = true }
            )
            
            // Logout
            DrawerMenuItem(
                icon = Icons.Default.Logout,
                title = "Logout",
                tint = Error,
                onClick = {
                    onLogout()
                    onCloseDrawer()
                }
            )
            
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
    
    // UI Style Selection Dialog
    if (showUIStyleDialog) {
        AlertDialog(
            onDismissRequest = { showUIStyleDialog = false },
            title = { 
                Text(
                    "Select UI Style",
                    fontWeight = FontWeight.Bold
                ) 
            },
            text = {
                Column {
                    UIStyle.values().forEach { style ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUIStyleChange(style)
                                    showUIStyleDialog = false
                                    onCloseDrawer()
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RadioButton(
                                selected = currentUIStyle == style,
                                onClick = {
                                    onUIStyleChange(style)
                                    showUIStyleDialog = false
                                    onCloseDrawer()
                                },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = AccentPurple
                                )
                            )
                            Column {
                                Text(
                                    text = style.name.lowercase().replaceFirstChar { it.uppercase() },
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = when (style) {
                                        UIStyle.CLASSIC -> "Original dark purple theme"
                                        UIStyle.GLASS -> "Modern glassmorphism effect"
                                        UIStyle.NEON -> "Cyberpunk neon glow style"
                                        UIStyle.MINIMAL -> "Clean minimal white theme"
                                        UIStyle.GRADIENT -> "Colorful gradient cards"
                                        UIStyle.COMPACT -> "Information-dense layout"
                                    },
                                    fontSize = 12.sp,
                                    color = Color.Gray
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showUIStyleDialog = false }) {
                    Text("Cancel", color = AccentPurple)
                }
            }
        )
    }
    
    // Theme Selection Dialog
    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Select Theme") },
            text = {
                Column {
                    ThemePreference.values().forEach { theme ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onThemeChange(theme)
                                    showThemeDialog = false
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RadioButton(
                                selected = currentTheme == theme,
                                onClick = {
                                    onThemeChange(theme)
                                    showThemeDialog = false
                                }
                            )
                            Text(theme.name.lowercase().replaceFirstChar { it.uppercase() })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun DrawerHeader(
    userProfile: UserProfile?,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                    colors = listOf(DeepPurple, DeepNavy)
                )
            )
            .clickable(onClick = onClick)
            .padding(24.dp)
    ) {
        Column {
            // Profile Photo
            if (userProfile?.profilePhoto?.isNotBlank() == true) {
                AsyncImage(
                    model = userProfile.profilePhoto,
                    contentDescription = "Profile",
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Lavender),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                        tint = DeepPurple
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Name
            Text(
                text = userProfile?.name?.ifBlank { "User" } ?: "User",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            
            // Email
            Text(
                text = userProfile?.email ?: "",
                fontSize = 14.sp,
                color = Color.White.copy(alpha = 0.8f)
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Role badge
            Surface(
                color = if (userProfile?.roleType?.name == "CONTRACTOR") 
                    PetalFrost else Lavender,
                shape = RoundedCornerShape(4.dp)
            ) {
                Text(
                    text = userProfile?.roleType?.name ?: "CONTRACTOR",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepNavy
                )
            }
        }
    }
}

@Composable
private fun DrawerMenuItem(
    icon: ImageVector,
    title: String,
    tint: Color = DeepNavy,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
        Text(
            text = title,
            fontSize = 16.sp,
            color = tint
        )
    }
}
