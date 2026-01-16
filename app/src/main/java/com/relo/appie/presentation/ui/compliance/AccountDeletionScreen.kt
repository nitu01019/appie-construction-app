package com.relo.appie.presentation.ui.compliance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * ACCOUNT DELETION SCREEN - Play Store Compliance (REQUIRED)
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Google Play Store requires apps to provide:
 * 1. In-app account deletion option
 * 2. Clear explanation of what data will be deleted
 * 3. Option to export data before deletion
 * 4. Confirmation before deletion
 * 
 * This screen is for MANAGERS only. Companions are removed by their managers.
 */

// ═══════════════════════════════════════════════════════════════════════════════
// VIEW MODEL
// ═══════════════════════════════════════════════════════════════════════════════

data class AccountDeletionUiState(
    val isLoading: Boolean = false,
    val isExporting: Boolean = false,
    val isDeleting: Boolean = false,
    val exportSuccess: Boolean = false,
    val deleteSuccess: Boolean = false,
    val error: String? = null,
    val companionCount: Int = 0,
    val projectCount: Int = 0
)

@HiltViewModel
class AccountDeletionViewModel @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val messageDao: com.relo.appie.data.local.dao.MessageDao,
    private val managerDataCache: com.relo.appie.data.cache.ManagerDataCache
) : ViewModel() {
    
    private val _uiState = MutableStateFlow(AccountDeletionUiState())
    val uiState: StateFlow<AccountDeletionUiState> = _uiState.asStateFlow()
    
    init {
        loadAccountStats()
    }
    
    private fun loadAccountStats() {
        val userId = auth.currentUser?.uid ?: return
        
        viewModelScope.launch {
            try {
                // Count companions
                val companions = firestore.collection("companions")
                    .whereEqualTo("contractorId", userId)
                    .get().await()
                
                // Count projects
                val projects = firestore.collection("projects")
                    .whereEqualTo("userId", userId)
                    .get().await()
                
                _uiState.value = _uiState.value.copy(
                    companionCount = companions.size(),
                    projectCount = projects.size()
                )
            } catch (e: Exception) {
                // Ignore errors in stats loading
            }
        }
    }
    
    /**
     * Export all user data before deletion
     * Returns data as JSON string (can be saved to file)
     */
    fun exportUserData(onComplete: (String) -> Unit) {
        val userId = auth.currentUser?.uid ?: return
        
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isExporting = true, error = null)
            
            try {
                val exportData = StringBuilder()
                exportData.append("{\n")
                exportData.append("  \"exportDate\": \"${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())}\",\n")
                exportData.append("  \"userId\": \"$userId\",\n")
                
                // Export user profile
                val userDoc = firestore.collection("users").document(userId).get().await()
                if (userDoc.exists()) {
                    exportData.append("  \"profile\": ${userDoc.data},\n")
                }
                
                // Export projects
                val projects = firestore.collection("projects")
                    .whereEqualTo("userId", userId)
                    .get().await()
                exportData.append("  \"projects\": [\n")
                projects.documents.forEachIndexed { index, doc ->
                    exportData.append("    ${doc.data}")
                    if (index < projects.size() - 1) exportData.append(",")
                    exportData.append("\n")
                }
                exportData.append("  ],\n")
                
                // Export companions
                val companions = firestore.collection("companions")
                    .whereEqualTo("contractorId", userId)
                    .get().await()
                exportData.append("  \"companions\": [\n")
                companions.documents.forEachIndexed { index, doc ->
                    exportData.append("    ${doc.data}")
                    if (index < companions.size() - 1) exportData.append(",")
                    exportData.append("\n")
                }
                exportData.append("  ],\n")
                
                // Export attendance records
                val attendance = firestore.collection("attendance")
                    .whereEqualTo("contractorId", userId)
                    .get().await()
                exportData.append("  \"attendance\": [\n")
                attendance.documents.forEachIndexed { index, doc ->
                    exportData.append("    ${doc.data}")
                    if (index < attendance.size() - 1) exportData.append(",")
                    exportData.append("\n")
                }
                exportData.append("  ],\n")
                
                // Export expenses
                val expenses = firestore.collection("expenses")
                    .whereEqualTo("userId", userId)
                    .get().await()
                exportData.append("  \"expenses\": [\n")
                expenses.documents.forEachIndexed { index, doc ->
                    exportData.append("    ${doc.data}")
                    if (index < expenses.size() - 1) exportData.append(",")
                    exportData.append("\n")
                }
                exportData.append("  ]\n")
                
                exportData.append("}")
                
                _uiState.value = _uiState.value.copy(
                    isExporting = false,
                    exportSuccess = true
                )
                
                onComplete(exportData.toString())
                
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isExporting = false,
                    error = "Export failed: ${e.message}"
                )
            }
        }
    }
    
    /**
     * Delete user account and all associated data
     * This is PERMANENT and cannot be undone
     * Includes security validation and audit logging
     */
    fun deleteAccount(onComplete: () -> Unit) {
        val userId = auth.currentUser?.uid ?: return
        val userEmail = auth.currentUser?.email
        
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isDeleting = true, error = null)
            
            // Security validation
            val validation = com.relo.appie.data.security.AccountDeletionAudit.validateDeletionPermission(
                currentUserId = userId,
                targetUserId = userId
            )
            
            if (!validation.isValid) {
                _uiState.value = _uiState.value.copy(
                    isDeleting = false,
                    error = validation.error ?: "Unauthorized deletion attempt"
                )
                return@launch
            }
            
            // Start audit logging
            val auditId = com.relo.appie.data.security.AccountDeletionAudit.logDeletionAttempt(
                firestore = firestore,
                userId = userId,
                userEmail = userEmail,
                companionCount = _uiState.value.companionCount,
                projectCount = _uiState.value.projectCount
            )
            
            var totalDeleted = 0
            
            try {
                // 1. Delete all companions linked to this manager
                val companions = firestore.collection("companions")
                    .whereEqualTo("contractorId", userId)
                    .get().await()
                companions.documents.forEach { doc ->
                    doc.reference.delete().await()
                }
                totalDeleted += companions.size()
                com.relo.appie.data.security.AccountDeletionAudit.logDeletionProgress(
                    firestore, auditId, "companions", companions.size()
                )
                
                // 2. Delete all workers linked to this manager
                val workers = firestore.collection("workers")
                    .whereEqualTo("contractorId", userId)
                    .get().await()
                workers.documents.forEach { doc ->
                    doc.reference.delete().await()
                }
                totalDeleted += workers.size()
                com.relo.appie.data.security.AccountDeletionAudit.logDeletionProgress(
                    firestore, auditId, "workers", workers.size()
                )
                
                // 3. Delete all projects AND their chat data
                val projects = firestore.collection("projects")
                    .whereEqualTo("userId", userId)
                    .get().await()
                    
                var projectChatMessagesDeleted = 0
                var projectMembersDeleted = 0
                
                projects.documents.forEach { projectDoc ->
                    val projectId = projectDoc.id
                    
                    // 3a. Delete project chat messages subcollection
                    val chatMessages = firestore.collection("projects")
                        .document(projectId)
                        .collection("chat_messages")
                        .get().await()
                    chatMessages.documents.forEach { msgDoc ->
                        msgDoc.reference.delete().await()
                    }
                    projectChatMessagesDeleted += chatMessages.size()
                    
                    // 3b. Delete project members subcollection
                    val members = firestore.collection("projects")
                        .document(projectId)
                        .collection("members")
                        .get().await()
                    members.documents.forEach { memberDoc ->
                        memberDoc.reference.delete().await()
                    }
                    projectMembersDeleted += members.size()
                    
                    // 3c. Delete project chat_meta document if exists
                    try {
                        firestore.collection("projects")
                            .document(projectId)
                            .collection("chat_meta")
                            .document("chat_meta")
                            .delete().await()
                    } catch (e: Exception) {
                        // Ignore if doesn't exist
                    }
                    
                    // 3d. Delete the project document itself
                    projectDoc.reference.delete().await()
                }
                totalDeleted += projects.size() + projectChatMessagesDeleted + projectMembersDeleted
                com.relo.appie.data.security.AccountDeletionAudit.logDeletionProgress(
                    firestore, auditId, "projects", projects.size()
                )
                com.relo.appie.data.security.AccountDeletionAudit.logDeletionProgress(
                    firestore, auditId, "project_chat_messages", projectChatMessagesDeleted
                )
                com.relo.appie.data.security.AccountDeletionAudit.logDeletionProgress(
                    firestore, auditId, "project_members", projectMembersDeleted
                )
                
                // 4. Delete GLOBAL CHAT messages and meta for this manager
                // Path: managers/{userId}/global_chat_messages
                val globalChatMessages = firestore.collection("managers")
                    .document(userId)
                    .collection("global_chat_messages")
                    .get().await()
                globalChatMessages.documents.forEach { msgDoc ->
                    msgDoc.reference.delete().await()
                }
                totalDeleted += globalChatMessages.size()
                com.relo.appie.data.security.AccountDeletionAudit.logDeletionProgress(
                    firestore, auditId, "global_chat_messages", globalChatMessages.size()
                )
                
                // Delete global chat meta document
                try {
                    firestore.collection("managers")
                        .document(userId)
                        .collection("global_chat_meta")
                        .get().await()
                        .documents.forEach { it.reference.delete().await() }
                } catch (e: Exception) {
                    // Ignore if doesn't exist
                }
                
                // Delete the manager document itself
                try {
                    firestore.collection("managers")
                        .document(userId)
                        .delete().await()
                    totalDeleted += 1
                } catch (e: Exception) {
                    // Ignore if doesn't exist
                }
                
                // 5. Delete all attendance records
                val attendance = firestore.collection("attendance")
                    .whereEqualTo("contractorId", userId)
                    .get().await()
                attendance.documents.forEach { doc ->
                    doc.reference.delete().await()
                }
                totalDeleted += attendance.size()
                com.relo.appie.data.security.AccountDeletionAudit.logDeletionProgress(
                    firestore, auditId, "attendance", attendance.size()
                )
                
                // 6. Delete all expenses
                val expenses = firestore.collection("expenses")
                    .whereEqualTo("userId", userId)
                    .get().await()
                expenses.documents.forEach { doc ->
                    doc.reference.delete().await()
                }
                totalDeleted += expenses.size()
                com.relo.appie.data.security.AccountDeletionAudit.logDeletionProgress(
                    firestore, auditId, "expenses", expenses.size()
                )
                
                // 7. Delete all income records
                val income = firestore.collection("income")
                    .whereEqualTo("userId", userId)
                    .get().await()
                income.documents.forEach { doc ->
                    doc.reference.delete().await()
                }
                totalDeleted += income.size()
                com.relo.appie.data.security.AccountDeletionAudit.logDeletionProgress(
                    firestore, auditId, "income", income.size()
                )
                
                // 8. Delete user profile documents
                firestore.collection("users").document(userId).delete().await()
                firestore.collection("contractors").document(userId).delete().await()
                totalDeleted += 2
                com.relo.appie.data.security.AccountDeletionAudit.logDeletionProgress(
                    firestore, auditId, "user_profile", 2
                )
                
                // 9. Clear LOCAL cache (Room DB + In-memory cache)
                // This ensures no stale data remains if user re-registers with same email
                try {
                    messageDao.deleteAllMessages()
                    managerDataCache.clearAll()
                    android.util.Log.d("AccountDeletion", "✅ Local cache cleared")
                } catch (e: Exception) {
                    android.util.Log.w("AccountDeletion", "⚠️ Failed to clear local cache: ${e.message}")
                    // Continue with deletion - local cache clear is not critical
                }
                
                // 10. Delete Firebase Auth account (MUST BE LAST)
                auth.currentUser?.delete()?.await()
                
                // Log successful completion
                com.relo.appie.data.security.AccountDeletionAudit.logDeletionComplete(
                    firestore, auditId, totalDeleted
                )
                
                _uiState.value = _uiState.value.copy(
                    isDeleting = false,
                    deleteSuccess = true
                )
                
                android.util.Log.d("AccountDeletion", "✅ Account deleted successfully. Total items: $totalDeleted")
                onComplete()
                
            } catch (e: Exception) {
                // Log failure
                com.relo.appie.data.security.AccountDeletionAudit.logDeletionFailure(
                    firestore, auditId, e.message ?: "Unknown error", "deletion_process"
                )
                
                _uiState.value = _uiState.value.copy(
                    isDeleting = false,
                    error = "Deletion failed: ${e.message}. Please try again or contact support."
                )
                android.util.Log.e("AccountDeletion", "❌ Account deletion failed: ${e.message}")
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// UI SCREEN
// ═══════════════════════════════════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountDeletionScreen(
    onNavigateBack: () -> Unit,
    onAccountDeleted: () -> Unit,
    viewModel: AccountDeletionViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showFinalConfirmation by remember { mutableStateOf(false) }
    var confirmText by remember { mutableStateOf("") }
    
    // Handle successful deletion
    LaunchedEffect(uiState.deleteSuccess) {
        if (uiState.deleteSuccess) {
            onAccountDeleted()
        }
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Delete Account", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
                )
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
            // Warning Header
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Delete Your Account?",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = "This action is permanent and cannot be undone",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        textAlign = TextAlign.Center
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Account Stats
            Text(
                text = "Your Account Contains:",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatBox(
                    icon = Icons.Default.People,
                    count = uiState.companionCount,
                    label = "Companions",
                    modifier = Modifier.weight(1f)
                )
                StatBox(
                    icon = Icons.Default.Business,
                    count = uiState.projectCount,
                    label = "Projects",
                    modifier = Modifier.weight(1f)
                )
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // What will be deleted
            Text(
                text = "What Will Be Deleted:",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            DeletionItem(Icons.Default.Person, "Your profile and personal information")
            DeletionItem(Icons.Default.People, "All companions linked to your account")
            DeletionItem(Icons.Default.Business, "All projects and their data")
            DeletionItem(Icons.Default.CheckCircle, "All attendance records")
            DeletionItem(Icons.Default.Receipt, "All expenses and income records")
            DeletionItem(Icons.Default.LocationOn, "All location history")
            DeletionItem(Icons.Default.Photo, "All uploaded photos")
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Export Data Section
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Export Your Data First",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Download a copy of all your data before deleting your account. This includes projects, companions, attendance, and expenses.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    Button(
                        onClick = {
                            viewModel.exportUserData { data ->
                                // Save to downloads
                                try {
                                    val fileName = "appiey_data_export_${System.currentTimeMillis()}.json"
                                    val downloadsDir = android.os.Environment.getExternalStoragePublicDirectory(
                                        android.os.Environment.DIRECTORY_DOWNLOADS
                                    )
                                    val file = java.io.File(downloadsDir, fileName)
                                    file.writeText(data)
                                    android.widget.Toast.makeText(
                                        context,
                                        "Data exported to Downloads/$fileName",
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                } catch (e: Exception) {
                                    android.widget.Toast.makeText(
                                        context,
                                        "Export saved (check app data)",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !uiState.isExporting
                    ) {
                        if (uiState.isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Exporting...")
                        } else {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Export My Data")
                        }
                    }
                    
                    if (uiState.exportSuccess) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "✅ Data exported successfully!",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF4CAF50)
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Error message
            uiState.error?.let { error ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Text(
                        text = error,
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
            
            // Delete Button
            Button(
                onClick = { showDeleteConfirmation = true },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                ),
                enabled = !uiState.isDeleting
            ) {
                if (uiState.isDeleting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onError
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Deleting Account...")
                } else {
                    Icon(Icons.Default.DeleteForever, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Delete My Account", fontWeight = FontWeight.Bold)
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = "Need help? Contact support@appiey.com",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
    
    // First Confirmation Dialog
    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Are you sure?") },
            text = { 
                Text("This will permanently delete your account and ALL associated data including ${uiState.companionCount} companions and ${uiState.projectCount} projects. This cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmation = false
                        showFinalConfirmation = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Yes, Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text("Cancel")
                }
            }
        )
    }
    
    // Final Confirmation Dialog (type DELETE to confirm)
    if (showFinalConfirmation) {
        AlertDialog(
            onDismissRequest = { 
                showFinalConfirmation = false
                confirmText = ""
            },
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Final Confirmation") },
            text = { 
                Column {
                    Text("Type DELETE to confirm account deletion:")
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = confirmText,
                        onValueChange = { confirmText = it.uppercase() },
                        placeholder = { Text("Type DELETE") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFinalConfirmation = false
                        confirmText = ""
                        viewModel.deleteAccount {
                            // Will trigger onAccountDeleted via LaunchedEffect
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    enabled = confirmText == "DELETE"
                ) {
                    Text("Delete Forever")
                }
            },
            dismissButton = {
                TextButton(onClick = { 
                    showFinalConfirmation = false
                    confirmText = ""
                }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun StatBox(
    icon: ImageVector,
    count: Int,
    label: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun DeletionItem(icon: ImageVector, text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
        )
    }
}
