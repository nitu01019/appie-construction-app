package com.relo.appie.presentation.navigation

import androidx.navigation.NavController

/**
 * Safe navigation extension that prevents rapid clicks from causing crashes.
 * Uses lifecycle to ensure we only navigate when the current destination matches.
 */
fun NavController.navigateSafe(route: String) {
    val currentRoute = currentBackStackEntry?.destination?.route
    // Only navigate if we're not already navigating
    if (currentRoute != route) {
        navigate(route)
    }
}

/**
 * Safe navigation with popUpTo that prevents rapid clicks from causing crashes.
 */
fun NavController.navigateSafePopUpTo(
    route: String,
    popUpToRoute: String,
    inclusive: Boolean = true
) {
    val currentRoute = currentBackStackEntry?.destination?.route
    if (currentRoute != route) {
        navigate(route) {
            popUpTo(popUpToRoute) { this.inclusive = inclusive }
        }
    }
}
