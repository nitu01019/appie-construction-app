@file:Suppress("UNUSED_PARAMETER")
package com.relo.appie.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Brush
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

/**
 * Styled Drawer that matches each UI Style
 */
@Composable
fun StyledAppDrawer(
    uiStyle: UIStyle,
    userProfile: UserProfile?,
    currentTheme: ThemePreference,
    currentUIStyle: UIStyle,
    onNavigateToDashboard: () -> Unit,
    onNavigateToProjects: () -> Unit,
    onNavigateToCompanions: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onUIStyleChange: (UIStyle) -> Unit,
    onLogout: () -> Unit,
    onCloseDrawer: () -> Unit
) {
    when (uiStyle) {
        UIStyle.GLASS -> GlassDrawer(
            userProfile, currentTheme, currentUIStyle,
            onNavigateToDashboard, onNavigateToProjects, onNavigateToCompanions,
            onNavigateToReports, onNavigateToProfile, onThemeChange, onUIStyleChange,
            onLogout, onCloseDrawer
        )
        UIStyle.NEON -> NeonDrawer(
            userProfile, currentTheme, currentUIStyle,
            onNavigateToDashboard, onNavigateToProjects, onNavigateToCompanions,
            onNavigateToReports, onNavigateToProfile, onThemeChange, onUIStyleChange,
            onLogout, onCloseDrawer
        )
        UIStyle.MINIMAL -> MinimalDrawer(
            userProfile, currentTheme, currentUIStyle,
            onNavigateToDashboard, onNavigateToProjects, onNavigateToCompanions,
            onNavigateToReports, onNavigateToProfile, onThemeChange, onUIStyleChange,
            onLogout, onCloseDrawer
        )
        UIStyle.GRADIENT -> GradientDrawer(
            userProfile, currentTheme, currentUIStyle,
            onNavigateToDashboard, onNavigateToProjects, onNavigateToCompanions,
            onNavigateToReports, onNavigateToProfile, onThemeChange, onUIStyleChange,
            onLogout, onCloseDrawer
        )
        UIStyle.COMPACT -> CompactDrawer(
            userProfile, currentTheme, currentUIStyle,
            onNavigateToDashboard, onNavigateToProjects, onNavigateToCompanions,
            onNavigateToReports, onNavigateToProfile, onThemeChange, onUIStyleChange,
            onLogout, onCloseDrawer
        )
        else -> {} // Classic uses default AppDrawer
    }
}

// Glass Colors
private val GlassBackground = Color(0xFF0F0F23)
private val GlassSurface = Color(0x30FFFFFF)
private val GlassAccentCyan = Color(0xFF22D3EE)
private val GlassAccentPurple = Color(0xFFA78BFA)
private val GlassTextPrimary = Color.White
private val GlassTextSecondary = Color(0xB3FFFFFF)

// Neon Colors  
private val NeonBackground = Color(0xFF0A0A0F)
private val NeonCyan = Color(0xFF00FFFF)
private val NeonPink = Color(0xFFFF00FF)
private val NeonGreen = Color(0xFF39FF14)

// Minimal Colors
private val MinimalBackground = Color(0xFFF8F9FA)
private val MinimalPrimary = Color(0xFF2563EB)
private val MinimalTextPrimary = Color(0xFF1F2937)
private val MinimalTextSecondary = Color(0xFF6B7280)

// Gradient Colors
private val GradientBackground = Color(0xFF1A1A2E)

/**
 * Glass UI Drawer
 */
@Composable
fun GlassDrawer(
    userProfile: UserProfile?,
    currentTheme: ThemePreference,
    currentUIStyle: UIStyle,
    onNavigateToDashboard: () -> Unit,
    onNavigateToProjects: () -> Unit,
    onNavigateToCompanions: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onUIStyleChange: (UIStyle) -> Unit,
    onLogout: () -> Unit,
    onCloseDrawer: () -> Unit
) {
    var showUIStyleDialog by remember { mutableStateOf(false) }
    
    ModalDrawerSheet(
        drawerContainerColor = GlassBackground,
        modifier = Modifier.width(300.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF0F0F23),
                            Color(0xFF1A1A2E),
                            Color(0xFF0F0F23)
                        )
                    )
                )
                .padding(16.dp)
        ) {
            // Profile Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(GlassSurface)
                    .border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(20.dp))
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(
                                brush = Brush.linearGradient(
                                    colors = listOf(GlassAccentCyan, GlassAccentPurple)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (userProfile?.profilePhoto?.isNotBlank() == true) {
                            AsyncImage(
                                model = userProfile.profilePhoto,
                                contentDescription = "Profile",
                                modifier = Modifier.size(52.dp).clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = userProfile?.name?.takeIf { it.isNotBlank() } ?: "Manager",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = GlassTextPrimary
                        )
                        Text(
                            text = userProfile?.email ?: "",
                            fontSize = 12.sp,
                            color = GlassTextSecondary
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Menu Items
            GlassDrawerItem(Icons.Default.Dashboard, "Dashboard", GlassAccentCyan) {
                onNavigateToDashboard()
                onCloseDrawer()
            }
            GlassDrawerItem(Icons.Default.Business, "Projects", GlassAccentPurple) {
                onNavigateToProjects()
                onCloseDrawer()
            }
            GlassDrawerItem(Icons.Default.People, "Companions", GlassAccentCyan) {
                onNavigateToCompanions()
                onCloseDrawer()
            }
            GlassDrawerItem(Icons.Default.BarChart, "Reports", GlassAccentPurple) {
                onNavigateToReports()
                onCloseDrawer()
            }
            GlassDrawerItem(Icons.Default.Person, "Profile", GlassAccentCyan) {
                onNavigateToProfile()
                onCloseDrawer()
            }
            
            Spacer(modifier = Modifier.weight(1f))
            
            // UI Style
            GlassDrawerItem(Icons.Default.Palette, "UI Style: ${currentUIStyle.name}", GlassAccentPurple) {
                showUIStyleDialog = true
            }
            
            // Logout
            GlassDrawerItem(Icons.Default.Logout, "Logout", Color(0xFFEF4444)) {
                onLogout()
                onCloseDrawer()
            }
        }
    }
    
    if (showUIStyleDialog) {
        UIStyleDialog(currentUIStyle, onUIStyleChange) { showUIStyleDialog = false }
    }
}

@Composable
private fun GlassDrawerItem(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(color.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(label, fontSize = 15.sp, color = GlassTextPrimary, fontWeight = FontWeight.Medium)
    }
}

/**
 * Neon UI Drawer
 */
@Composable
fun NeonDrawer(
    userProfile: UserProfile?,
    currentTheme: ThemePreference,
    currentUIStyle: UIStyle,
    onNavigateToDashboard: () -> Unit,
    onNavigateToProjects: () -> Unit,
    onNavigateToCompanions: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onUIStyleChange: (UIStyle) -> Unit,
    onLogout: () -> Unit,
    onCloseDrawer: () -> Unit
) {
    var showUIStyleDialog by remember { mutableStateOf(false) }
    
    ModalDrawerSheet(
        drawerContainerColor = NeonBackground,
        modifier = Modifier.width(300.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .background(NeonBackground)
                .padding(16.dp)
        ) {
            // Neon Profile Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(2.dp, Brush.linearGradient(listOf(NeonCyan, NeonPink)), RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .border(2.dp, NeonPink, CircleShape)
                            .padding(2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (userProfile?.profilePhoto?.isNotBlank() == true) {
                            AsyncImage(
                                model = userProfile.profilePhoto,
                                contentDescription = "Profile",
                                modifier = Modifier.size(48.dp).clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(Icons.Default.Person, null, tint = NeonPink, modifier = Modifier.size(28.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = (userProfile?.name?.takeIf { it.isNotBlank() } ?: "MANAGER").uppercase(),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan,
                            letterSpacing = 2.sp
                        )
                        Text(
                            text = userProfile?.email ?: "",
                            fontSize = 11.sp,
                            color = Color(0xFFB0B0B0)
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Menu Items
            NeonDrawerItem(Icons.Default.Dashboard, "DASHBOARD", NeonCyan) { onNavigateToDashboard(); onCloseDrawer() }
            NeonDrawerItem(Icons.Default.Business, "PROJECTS", NeonPink) { onNavigateToProjects(); onCloseDrawer() }
            NeonDrawerItem(Icons.Default.People, "WORKERS", NeonGreen) { onNavigateToCompanions(); onCloseDrawer() }
            NeonDrawerItem(Icons.Default.BarChart, "REPORTS", NeonCyan) { onNavigateToReports(); onCloseDrawer() }
            NeonDrawerItem(Icons.Default.Person, "PROFILE", NeonPink) { onNavigateToProfile(); onCloseDrawer() }
            
            Spacer(modifier = Modifier.weight(1f))
            
            NeonDrawerItem(Icons.Default.Palette, "UI: ${currentUIStyle.name}", NeonGreen) { showUIStyleDialog = true }
            NeonDrawerItem(Icons.Default.Logout, "LOGOUT", Color(0xFFFF073A)) { onLogout(); onCloseDrawer() }
        }
    }
    
    if (showUIStyleDialog) {
        UIStyleDialog(currentUIStyle, onUIStyleChange) { showUIStyleDialog = false }
    }
}

@Composable
private fun NeonDrawerItem(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .border(1.dp, color.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(label, fontSize = 13.sp, color = color, fontWeight = FontWeight.Medium, letterSpacing = 1.sp)
    }
}

/**
 * Minimal UI Drawer
 */
@Composable
fun MinimalDrawer(
    userProfile: UserProfile?,
    currentTheme: ThemePreference,
    currentUIStyle: UIStyle,
    onNavigateToDashboard: () -> Unit,
    onNavigateToProjects: () -> Unit,
    onNavigateToCompanions: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onUIStyleChange: (UIStyle) -> Unit,
    onLogout: () -> Unit,
    onCloseDrawer: () -> Unit
) {
    var showUIStyleDialog by remember { mutableStateOf(false) }
    
    ModalDrawerSheet(
        drawerContainerColor = MinimalBackground,
        modifier = Modifier.width(300.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .background(MinimalBackground)
                .padding(20.dp)
        ) {
            // Clean Profile Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MinimalPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    if (userProfile?.profilePhoto?.isNotBlank() == true) {
                        AsyncImage(
                            model = userProfile.profilePhoto,
                            contentDescription = "Profile",
                            modifier = Modifier.size(56.dp).clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = userProfile?.name?.takeIf { it.isNotBlank() } ?: "Manager",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MinimalTextPrimary
                    )
                    Text(
                        text = userProfile?.email ?: "",
                        fontSize = 13.sp,
                        color = MinimalTextSecondary
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            Divider(color = Color(0xFFE5E7EB))
            Spacer(modifier = Modifier.height(16.dp))
            
            // Menu Items
            MinimalDrawerItem(Icons.Default.Dashboard, "Dashboard") { onNavigateToDashboard(); onCloseDrawer() }
            MinimalDrawerItem(Icons.Default.Business, "Projects") { onNavigateToProjects(); onCloseDrawer() }
            MinimalDrawerItem(Icons.Default.People, "Companions") { onNavigateToCompanions(); onCloseDrawer() }
            MinimalDrawerItem(Icons.Default.BarChart, "Reports") { onNavigateToReports(); onCloseDrawer() }
            MinimalDrawerItem(Icons.Default.Person, "Profile") { onNavigateToProfile(); onCloseDrawer() }
            
            Spacer(modifier = Modifier.weight(1f))
            
            Divider(color = Color(0xFFE5E7EB))
            Spacer(modifier = Modifier.height(16.dp))
            
            MinimalDrawerItem(Icons.Default.Palette, "UI Style") { showUIStyleDialog = true }
            MinimalDrawerItem(Icons.Default.Logout, "Logout", Color(0xFFEF4444)) { onLogout(); onCloseDrawer() }
        }
    }
    
    if (showUIStyleDialog) {
        UIStyleDialog(currentUIStyle, onUIStyleChange) { showUIStyleDialog = false }
    }
}

@Composable
private fun MinimalDrawerItem(icon: ImageVector, label: String, color: Color = MinimalTextPrimary, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(16.dp))
        Text(label, fontSize = 15.sp, color = color, fontWeight = FontWeight.Medium)
    }
}

/**
 * Gradient UI Drawer
 */
@Composable
fun GradientDrawer(
    userProfile: UserProfile?,
    currentTheme: ThemePreference,
    currentUIStyle: UIStyle,
    onNavigateToDashboard: () -> Unit,
    onNavigateToProjects: () -> Unit,
    onNavigateToCompanions: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onUIStyleChange: (UIStyle) -> Unit,
    onLogout: () -> Unit,
    onCloseDrawer: () -> Unit
) {
    var showUIStyleDialog by remember { mutableStateOf(false) }
    
    ModalDrawerSheet(
        drawerContainerColor = GradientBackground,
        modifier = Modifier.width(300.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF1A1A2E), Color(0xFF16213E), Color(0xFF0F3460))
                    )
                )
                .padding(16.dp)
        ) {
            // Gradient Profile Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF667EEA), Color(0xFF764BA2))
                        )
                    )
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (userProfile?.profilePhoto?.isNotBlank() == true) {
                            AsyncImage(
                                model = userProfile.profilePhoto,
                                contentDescription = "Profile",
                                modifier = Modifier.size(52.dp).clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = userProfile?.name?.takeIf { it.isNotBlank() } ?: "Manager",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = userProfile?.email ?: "",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Menu Items with gradients
            GradientDrawerItem(Icons.Default.Dashboard, "Dashboard", listOf(Color(0xFF2193B0), Color(0xFF6DD5ED))) { onNavigateToDashboard(); onCloseDrawer() }
            GradientDrawerItem(Icons.Default.Business, "Projects", listOf(Color(0xFF667EEA), Color(0xFF764BA2))) { onNavigateToProjects(); onCloseDrawer() }
            GradientDrawerItem(Icons.Default.People, "Companions", listOf(Color(0xFF11998E), Color(0xFF38EF7D))) { onNavigateToCompanions(); onCloseDrawer() }
            GradientDrawerItem(Icons.Default.BarChart, "Reports", listOf(Color(0xFFF7971E), Color(0xFFFFD200))) { onNavigateToReports(); onCloseDrawer() }
            GradientDrawerItem(Icons.Default.Person, "Profile", listOf(Color(0xFFEC008C), Color(0xFFFC6767))) { onNavigateToProfile(); onCloseDrawer() }
            
            Spacer(modifier = Modifier.weight(1f))
            
            GradientDrawerItem(Icons.Default.Palette, "UI Style", listOf(Color(0xFF8E2DE2), Color(0xFF4A00E0))) { showUIStyleDialog = true }
            GradientDrawerItem(Icons.Default.Logout, "Logout", listOf(Color(0xFFFF512F), Color(0xFFDD2476))) { onLogout(); onCloseDrawer() }
        }
    }
    
    if (showUIStyleDialog) {
        UIStyleDialog(currentUIStyle, onUIStyleChange) { showUIStyleDialog = false }
    }
}

@Composable
private fun GradientDrawerItem(icon: ImageVector, label: String, gradientColors: List<Color>, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(brush = Brush.linearGradient(gradientColors)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(label, fontSize = 15.sp, color = Color.White, fontWeight = FontWeight.Medium)
    }
}

/**
 * Compact UI Drawer
 */
@Composable
fun CompactDrawer(
    userProfile: UserProfile?,
    currentTheme: ThemePreference,
    currentUIStyle: UIStyle,
    onNavigateToDashboard: () -> Unit,
    onNavigateToProjects: () -> Unit,
    onNavigateToCompanions: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onUIStyleChange: (UIStyle) -> Unit,
    onLogout: () -> Unit,
    onCloseDrawer: () -> Unit
) {
    var showUIStyleDialog by remember { mutableStateOf(false) }
    val CompactBg = Color(0xFF121218)
    val CompactPrimary = Color(0xFF6366F1)
    
    ModalDrawerSheet(
        drawerContainerColor = CompactBg,
        modifier = Modifier.width(280.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .background(CompactBg)
                .padding(12.dp)
        ) {
            // Compact Profile
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1C1C24))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(CompactPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    if (userProfile?.profilePhoto?.isNotBlank() == true) {
                        AsyncImage(
                            model = userProfile.profilePhoto,
                            contentDescription = "Profile",
                            modifier = Modifier.size(44.dp).clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = userProfile?.name?.takeIf { it.isNotBlank() } ?: "Manager",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Text(
                        text = userProfile?.email ?: "",
                        fontSize = 11.sp,
                        color = Color(0xFF9CA3AF)
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Compact Menu Grid
            CompactDrawerItem(Icons.Default.Dashboard, "Dashboard", CompactPrimary) { onNavigateToDashboard(); onCloseDrawer() }
            CompactDrawerItem(Icons.Default.Business, "Projects", Color(0xFF8B5CF6)) { onNavigateToProjects(); onCloseDrawer() }
            CompactDrawerItem(Icons.Default.People, "Companions", Color(0xFF22C55E)) { onNavigateToCompanions(); onCloseDrawer() }
            CompactDrawerItem(Icons.Default.BarChart, "Reports", Color(0xFFF59E0B)) { onNavigateToReports(); onCloseDrawer() }
            CompactDrawerItem(Icons.Default.Person, "Profile", Color(0xFF0EA5E9)) { onNavigateToProfile(); onCloseDrawer() }
            
            Spacer(modifier = Modifier.weight(1f))
            
            CompactDrawerItem(Icons.Default.Palette, "UI Style", Color(0xFF8B5CF6)) { showUIStyleDialog = true }
            CompactDrawerItem(Icons.Default.Logout, "Logout", Color(0xFFEF4444)) { onLogout(); onCloseDrawer() }
        }
    }
    
    if (showUIStyleDialog) {
        UIStyleDialog(currentUIStyle, onUIStyleChange) { showUIStyleDialog = false }
    }
}

@Composable
private fun CompactDrawerItem(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .background(Color(0xFF1C1C24))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Text(label, fontSize = 14.sp, color = Color.White)
    }
}

/**
 * UI Style Selection Dialog - Common for all drawers
 */
@Composable
private fun UIStyleDialog(
    currentUIStyle: UIStyle,
    onUIStyleChange: (UIStyle) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select UI Style", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                UIStyle.values().forEach { style ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onUIStyleChange(style)
                                onDismiss()
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = currentUIStyle == style,
                            onClick = {
                                onUIStyleChange(style)
                                onDismiss()
                            }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(style.name.lowercase().replaceFirstChar { it.uppercase() }, fontWeight = FontWeight.SemiBold)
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
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
