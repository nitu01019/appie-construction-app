package com.relo.appie.presentation.ui.auth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.relo.appie.presentation.components.FullScreenLoading
import com.relo.appie.presentation.ui.profile.ProfileViewModel
import kotlinx.coroutines.tasks.await

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════
 * MULTI-DEVICE LOGIN OPTIMIZED Profile Check Screen
 * ═══════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * CRITICAL RULE: Phone number = UID mapping (ONE TIME ONLY)
 * 
 * ✅ FIRST EVER LOGIN: Ask for phone + profile fields, save mapping
 * ✅ ALL FUTURE LOGINS (ANY DEVICE): Skip onboarding, load profile immediately
 * 
 * MULTI-DEVICE BEHAVIOR:
 * - If auth.uid exists in Firestore with valid data → GO TO DASHBOARD
 * - Auto-mark profile complete if data exists but flag missing
 * - NEVER ask for phone again if it's already saved
 * - NEVER show "number already exists" for valid returning users
 * 
 * PERFORMANCE: O(1) single document read
 * ═══════════════════════════════════════════════════════════════════════════════════════════════
 */
@Composable
fun ProfileCheckScreen(
    onNavigateToProfile: () -> Unit,
    onNavigateToProfileCompletion: (loginMethod: String, name: String, email: String, phone: String) -> Unit = { _, _, _, _ -> onNavigateToProfile() },
    onNavigateToDashboard: () -> Unit,
    @Suppress("UNUSED_PARAMETER")
    onNavigateToPhoneVerification: () -> Unit = {}, // Kept for backward compatibility
    profileViewModel: ProfileViewModel = hiltViewModel()
) {
    val isProfileComplete by profileViewModel.isProfileComplete.collectAsStateWithLifecycle()
    
    // Profile data state
    var profileChecked by remember { mutableStateOf(false) }
    var loginMethod by remember { mutableStateOf("email") } // "email" or "phone"
    var existingName by remember { mutableStateOf("") }
    var existingEmail by remember { mutableStateOf("") }
    var existingPhone by remember { mutableStateOf("") }
    var isProfileMarkedComplete by remember { mutableStateOf(false) }
    var shouldAutoMarkComplete by remember { mutableStateOf(false) }
    
    // Check profile data and determine login method - OPTIMIZED for multi-device
    LaunchedEffect(Unit) {
        try {
            val uid = FirebaseAuth.getInstance().currentUser?.uid
            val firebaseEmail = FirebaseAuth.getInstance().currentUser?.email
            val firebasePhone = FirebaseAuth.getInstance().currentUser?.phoneNumber
            
            if (uid != null) {
                // Determine login method based on Firebase Auth provider
                val user = FirebaseAuth.getInstance().currentUser
                val providers = user?.providerData?.map { it.providerId } ?: emptyList()
                
                loginMethod = when {
                    providers.contains("phone") -> "phone"
                    providers.contains("google.com") -> "email"
                    providers.contains("password") -> {
                        // Check if registered with phone-based email
                        if (firebaseEmail?.endsWith("@appie.local") == true) "phone" else "email"
                    }
                    else -> "email"
                }
                
                // ═══════════════════════════════════════════════════════════════════════
                // O(1) PROFILE FETCH - Single document read by UID
                // ═══════════════════════════════════════════════════════════════════════
                val contractorDoc = FirebaseFirestore.getInstance()
                    .collection("contractors")
                    .document(uid)
                    .get()
                    .await()
                
                if (contractorDoc.exists()) {
                    existingName = contractorDoc.getString("name") ?: ""
                    existingEmail = contractorDoc.getString("email") ?: firebaseEmail ?: ""
                    existingPhone = contractorDoc.getString("phone") ?: firebasePhone ?: ""
                    isProfileMarkedComplete = contractorDoc.getBoolean("profileComplete") ?: false
                    
                    // ═══════════════════════════════════════════════════════════════════════
                    // AUTO-COMPLETE: If user has valid data but missing flag, auto-fix it
                    // This handles existing users from before profileComplete flag was added
                    // ═══════════════════════════════════════════════════════════════════════
                    val hasValidName = existingName.isNotBlank() && existingName.length >= 2
                    val hasValidPhone = existingPhone.isNotBlank() && existingPhone.replace(Regex("[^0-9]"), "").length >= 10
                    
                    if (!isProfileMarkedComplete && hasValidName && hasValidPhone) {
                        // User has all required data but profileComplete=false
                        // This is a returning user on new device - AUTO-FIX
                        android.util.Log.d("ProfileCheck", "🔄 Auto-marking profile complete for existing user")
                        shouldAutoMarkComplete = true
                        isProfileMarkedComplete = true // Treat as complete for navigation
                        
                        // Background update to Firestore (non-blocking)
                        FirebaseFirestore.getInstance()
                            .collection("contractors")
                            .document(uid)
                            .update("profileComplete", true)
                            .addOnSuccessListener {
                                android.util.Log.d("ProfileCheck", "✅ Profile auto-marked complete in Firestore")
                            }
                            .addOnFailureListener { e ->
                                android.util.Log.w("ProfileCheck", "⚠️ Failed to auto-mark profile: ${e.message}")
                            }
                    }
                } else {
                    // Try users collection as fallback
                    val userDoc = FirebaseFirestore.getInstance()
                        .collection("users")
                        .document(uid)
                        .get()
                        .await()
                    
                    if (userDoc.exists()) {
                        existingName = userDoc.getString("name") ?: ""
                        existingEmail = userDoc.getString("email") ?: firebaseEmail ?: ""
                        existingPhone = userDoc.getString("phone") ?: firebasePhone ?: ""
                        isProfileMarkedComplete = userDoc.getBoolean("profileComplete") ?: false
                        
                        // Same auto-complete logic for users collection
                        val hasValidName = existingName.isNotBlank() && existingName.length >= 2
                        val hasValidPhone = existingPhone.isNotBlank() && existingPhone.replace(Regex("[^0-9]"), "").length >= 10
                        
                        if (!isProfileMarkedComplete && hasValidName && hasValidPhone) {
                            android.util.Log.d("ProfileCheck", "🔄 Auto-marking profile complete (users collection)")
                            shouldAutoMarkComplete = true
                            isProfileMarkedComplete = true
                            
                            FirebaseFirestore.getInstance()
                                .collection("users")
                                .document(uid)
                                .update("profileComplete", true)
                        }
                    } else {
                        // Truly new user - use Firebase Auth data
                        existingEmail = firebaseEmail ?: ""
                        existingPhone = firebasePhone ?: ""
                        android.util.Log.d("ProfileCheck", "🆕 New user detected - needs onboarding")
                    }
                }
                
                android.util.Log.d("ProfileCheck", """
                    ═══════════════════════════════════════════════════════════
                    📋 PROFILE CHECK RESULT (Multi-Device Optimized)
                    ═══════════════════════════════════════════════════════════
                    - UID: $uid
                    - Login Method: $loginMethod
                    - Name: $existingName
                    - Email: $existingEmail  
                    - Phone: $existingPhone
                    - Marked Complete: $isProfileMarkedComplete
                    - Auto-Fixed: $shouldAutoMarkComplete
                    ═══════════════════════════════════════════════════════════
                """.trimIndent())
            }
        } catch (e: Exception) {
            android.util.Log.e("ProfileCheck", "Error checking profile: ${e.message}")
        }
        
        profileChecked = true
    }
    
    // Navigation logic - FAST PATH for existing users
    LaunchedEffect(isProfileComplete, profileChecked, isProfileMarkedComplete) {
        if (!profileChecked) {
            // Still loading, wait
            return@LaunchedEffect
        }
        
        // ═══════════════════════════════════════════════════════════════════════
        // MULTI-DEVICE LOGIN: Check actual data, not just the flag
        // If phone exists in Firestore → user already completed setup once
        // ═══════════════════════════════════════════════════════════════════════
        val hasValidName = existingName.isNotBlank() && existingName.length >= 2
        val hasValidPhone = existingPhone.isNotBlank() && existingPhone.replace(Regex("[^0-9]"), "").length >= 10
        
        // CRITICAL: For existing users, we check DATA not just the flag
        // This ensures multi-device login works even if profileComplete flag is missing
        val isExistingUserWithData = when (loginMethod) {
            "email" -> hasValidName && hasValidPhone
            "phone" -> hasValidName  // Phone login already has phone via Firebase Auth
            else -> hasValidName && hasValidPhone
        }
        
        // Profile is truly complete if:
        // 1. Flag is set AND data is valid, OR
        // 2. Data exists (existing user on new device)
        val isTrulyComplete = (isProfileMarkedComplete && isExistingUserWithData) || isExistingUserWithData
        
        android.util.Log.d("ProfileCheck", """
            ═══════════════════════════════════════════════════════════
            🔒 NAVIGATION DECISION
            ═══════════════════════════════════════════════════════════
            - Has Valid Name: $hasValidName
            - Has Valid Phone: $hasValidPhone
            - Is Existing User: $isExistingUserWithData
            - Profile Flag: $isProfileMarkedComplete
            - FINAL DECISION: ${if (isTrulyComplete) "→ DASHBOARD" else "→ PROFILE COMPLETION"}
            ═══════════════════════════════════════════════════════════
        """.trimIndent())
        
        when {
            isTrulyComplete -> {
                // ═══════════════════════════════════════════════════════════
                // FAST PATH: Existing user → Dashboard immediately
                // No phone prompt, no onboarding, no blocking
                // ═══════════════════════════════════════════════════════════
                android.util.Log.d("ProfileCheck", "✅ EXISTING USER → Dashboard (multi-device login success)")
                onNavigateToDashboard()
            }
            else -> {
                // New user OR incomplete profile → Show completion screen
                android.util.Log.d("ProfileCheck", "🆕 NEW USER → ProfileCompletion")
                onNavigateToProfileCompletion(
                    loginMethod,
                    existingName,
                    existingEmail,
                    existingPhone
                )
            }
        }
    }
    
    // Show Lottie loading while checking profile
    FullScreenLoading(message = "Checking profile...")
}
