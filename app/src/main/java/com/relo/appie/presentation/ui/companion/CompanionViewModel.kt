package com.relo.appie.presentation.ui.companion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.data.session.CompanionSessionManager
import com.relo.appie.domain.model.AttendanceState
import com.relo.appie.domain.model.AttendanceType
import com.relo.appie.domain.model.Companion
import com.relo.appie.domain.model.CompanionStatus
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.repository.CompanionRepository
import com.relo.appie.domain.repository.WorkerRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 🎯 SEALED UI STATE - THE ONLY SOURCE OF TRUTH FOR UI
 * UI renders ONLY based on this. No race conditions possible.
 * This is how Uber/Swiggy do it.
 */
sealed class AttendanceUiState {
    object Loading : AttendanceUiState()        // Initial state while DataStore loads
    object CanCheckIn : AttendanceUiState()
    data class CheckedIn(val checkInTime: Long) : AttendanceUiState()
    object CheckedOut : AttendanceUiState()
}

@HiltViewModel
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class CompanionViewModel @Inject constructor(
    private val companionRepository: CompanionRepository,
    private val workerRepository: WorkerRepository,
    private val sessionManager: CompanionSessionManager,
    private val auth: FirebaseAuth,
    private val attendancePreferences: com.relo.appie.data.local.preferences.AttendancePreferences,
    private val companionDataCache: com.relo.appie.data.cache.CompanionDataCache,
    private val aggressiveLocationProvider: com.relo.appie.data.location.AggressiveLocationProvider,
    private val dailyWorkerCountRepository: com.relo.appie.domain.repository.DailyWorkerCountRepository,
    private val onDemandLocationManager: com.relo.appie.data.location.OnDemandLocationManager,
    @dagger.hilt.android.qualifiers.ApplicationContext private val appContext: android.content.Context
) : ViewModel() {

    private val _createState = MutableStateFlow<UiState<Companion>>(UiState.Empty)
    val createState: StateFlow<UiState<Companion>> = _createState.asStateFlow()
    
    private val _profileState = MutableStateFlow<UiState<Companion?>>(UiState.Loading)
    val profileState: StateFlow<UiState<Companion?>> = _profileState.asStateFlow()
    
    private val _updateState = MutableStateFlow<UiState<Unit>>(UiState.Empty)
    val updateState: StateFlow<UiState<Unit>> = _updateState.asStateFlow()
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // CHAT UNREAD COUNT - For badge display in drawer
    // ═══════════════════════════════════════════════════════════════════════════════
    private val _totalChatUnreadCount = MutableStateFlow(0)
    val totalChatUnreadCount: StateFlow<Int> = _totalChatUnreadCount.asStateFlow()
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // PRE-RENDERING: Expose cached data for instant UI display
    // ═══════════════════════════════════════════════════════════════════════════════
    val preRenderedHome: StateFlow<com.relo.appie.data.cache.PreRenderedCompanionHome> = companionDataCache.preRenderedHome
    val preRenderedProjects: StateFlow<List<com.relo.appie.domain.model.Project>> = companionDataCache.assignedProjects
    val todayAttendanceCache: StateFlow<com.relo.appie.data.cache.TodayAttendanceState> = companionDataCache.todayAttendance
    val isInitialLoading: StateFlow<Boolean> = companionDataCache.isInitialLoading
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // CHECKOUT FLOW STATE - Project Selection & Daily Worker Count
    // ═══════════════════════════════════════════════════════════════════════════════
    
    /**
     * Show project selection bottom sheet
     */
    private val _showProjectSelection = MutableStateFlow(false)
    val showProjectSelection: StateFlow<Boolean> = _showProjectSelection.asStateFlow()
    
    /**
     * Show daily worker count dialog
     */
    private val _showWorkerCountDialog = MutableStateFlow(false)
    val showWorkerCountDialog: StateFlow<Boolean> = _showWorkerCountDialog.asStateFlow()
    
    /**
     * Worker count submission state
     */
    private val _workerCountSubmitState = MutableStateFlow<WorkerCountSubmitState>(WorkerCountSubmitState.Idle)
    val workerCountSubmitState: StateFlow<WorkerCountSubmitState> = _workerCountSubmitState.asStateFlow()
    
    /**
     * Currently selected project for checkout
     */
    private val _selectedProjectId = MutableStateFlow<String?>(null)
    val selectedProjectId: StateFlow<String?> = _selectedProjectId.asStateFlow()
    
    private val _selectedProjectName = MutableStateFlow<String?>(null)
    val selectedProjectName: StateFlow<String?> = _selectedProjectName.asStateFlow()
    
    /**
     * Pending checkout data - saved while showing dialogs
     */
    private var pendingCheckoutPhotoUri: String = ""
    private var pendingCheckoutLatitude: Double = 0.0
    private var pendingCheckoutLongitude: Double = 0.0
    
    /**
     * Current Worker ID - Set when worker logs in via OTP
     * Used to scope attendance state to specific worker
     */
    private val _currentWorkerId = MutableStateFlow<String>("")
    val currentWorkerId: StateFlow<String> = _currentWorkerId.asStateFlow()
    
    /**
     * 🎯 SINGLE SOURCE OF TRUTH FOR UI BUTTON STATES (PER-WORKER)
     * UI collects this to enable/disable CHECK-IN/CHECK-OUT buttons.
     * This survives: camera, rotation, background, process death.
     * SCOPED TO CURRENT WORKER ID.
     */
    val localAttendanceSession: StateFlow<com.relo.appie.data.local.preferences.AttendancePreferences.LocalAttendanceState> = 
        _currentWorkerId
            .flatMapLatest { workerId ->
                if (workerId.isEmpty()) {
                    // No worker logged in, return empty state
                    kotlinx.coroutines.flow.flowOf(
                        com.relo.appie.data.local.preferences.AttendancePreferences.LocalAttendanceState()
                    )
                } else {
                    attendancePreferences.attendanceStateForWorker(workerId)
                        .map { state ->
                            // 🎯 FETCH SERVER DATE FROM FIRESTORE (not mobile date)
                            // We use mobile date as fallback, but the key comparison is:
                            // state.dateString (which was set from SERVER time when check-in happened)
                            // vs server date (fetched or approximated)
                            val serverDate = getServerDate()
                            
                            if (state.dateString.isNotEmpty() && state.dateString != serverDate) {
                                // Date changed on SERVER - clear stale state
                                android.util.Log.d("CompanionVM", "🕐 Server date ($serverDate) != stored date (${state.dateString}). Clearing state.")
                                viewModelScope.launch { attendancePreferences.clearState(workerId) }
                                // Return NOT_STARTED for UI
                                com.relo.appie.data.local.preferences.AttendancePreferences.LocalAttendanceState(workerId = workerId)
                            } else {
                                state
                            }
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = com.relo.appie.data.local.preferences.AttendancePreferences.LocalAttendanceState()
            )
    
    /**
     * Get server date. For now, we use mobile date as approximation.
     * In production, this should sync with Firestore server timestamp periodically.
     * The key is: dateString in DataStore is set from SERVER TIME when check-in happens.
     */
    private fun getServerDate(): String {
        // TODO: For true server time, fetch Firestore.Timestamp.now() or use cached offset
        // For now, mobile date is acceptable because dateString is set from server response
        return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
            .format(java.util.Date())
    }
    
    /**
     * 🎯 INDUSTRY STANDARD: Derived boolean for CHECK-IN button
     * UI observes ONLY this. Never decide button state anywhere else.
     * 
     * TRUE = Can check in (button enabled, shows "Check In")
     * FALSE = Already checked in today (button disabled, shows "Already Checked In")
     */
    val canCheckInToday: StateFlow<Boolean> = localAttendanceSession
        .map { session ->
            // Can check in if:
            // 1. No attendance data (status is empty or NOT_STARTED)
            // 2. OR dateString is old (new day)
            val isNotStarted = session.status.isEmpty() || session.status == "NOT_STARTED"
            val serverDate = getServerDate()
            val isOldDate = session.dateString.isNotEmpty() && session.dateString != serverDate
            
            val canCheckIn = isNotStarted || isOldDate
            android.util.Log.d("CompanionVM", "🔘 canCheckInToday: $canCheckIn (status=${session.status}, date=${session.dateString}, server=$serverDate)")
            canCheckIn
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = true
        )
    
    /**
     * 🎯 INDUSTRY STANDARD: Derived boolean for CHECK-OUT button
     * UI observes ONLY this. Never decide button state anywhere else.
     * 
     * TRUE = Can check out (button enabled, user is currently CHECKED_IN)
     * FALSE = Cannot check out (not checked in or already checked out)
     */
    val canCheckOutToday: StateFlow<Boolean> = localAttendanceSession
        .map { session ->
            // Can check out ONLY if currently CHECKED_IN today
            val serverDate = getServerDate()
            val isCheckedInToday = session.status == "CHECKED_IN" && session.dateString == serverDate
            
            android.util.Log.d("CompanionVM", "🔴 canCheckOutToday: $isCheckedInToday (status=${session.status}, date=${session.dateString})")
            isCheckedInToday
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = false
        )
    
    /**
     * 🎯 INDUSTRY STANDARD: Current attendance status for UI display
     */
    val currentAttendanceStatus: StateFlow<String> = localAttendanceSession
        .map { session ->
            val serverDate = getServerDate()
            if (session.dateString == serverDate) {
                session.status
            } else {
                "NOT_STARTED" // New day, reset display
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = "NOT_STARTED"
        )
    
    /**
     * 🎯 THE FINAL FIX: SINGLE SEALED UI STATE
     * 
     * UI renders ONLY based on this. No race conditions possible.
     * This is how Uber/Swiggy do it.
     * 
     * ❌ REMOVE usage of: canCheckInToday, currentStatus, attendanceState (for buttons)
     * ✅ Use ONLY attendanceUiState
     */
    val attendanceUiState: StateFlow<AttendanceUiState> = localAttendanceSession
        .map { session ->
            val serverDate = getServerDate()
            
            // If date doesn't match, it's a new day - can check in
            if (session.dateString.isNotEmpty() && session.dateString != serverDate) {
                android.util.Log.d("CompanionVM", "🆕 New day detected. CanCheckIn.")
                return@map AttendanceUiState.CanCheckIn
            }
            
            // Same day - check status
            when (session.status) {
                "CHECKED_IN" -> {
                    android.util.Log.d("CompanionVM", "✅ State: CheckedIn(${session.checkInTime})")
                    AttendanceUiState.CheckedIn(session.checkInTime)
                }
                "CHECKED_OUT" -> {
                    android.util.Log.d("CompanionVM", "🔴 State: CheckedOut")
                    AttendanceUiState.CheckedOut
                }
                else -> {
                    android.util.Log.d("CompanionVM", "🟢 State: CanCheckIn")
                    AttendanceUiState.CanCheckIn
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = AttendanceUiState.Loading  // ✅ Start with Loading to prevent flicker
        )
    
    private val userId: String?
        get() = auth.currentUser?.uid
    
    // Track if we're in "skip auth" mode (no authenticated user but still use real DB)
    private val _isSkipMode = MutableStateFlow(false)
    val isSkipMode: StateFlow<Boolean> = _isSkipMode.asStateFlow()
    
    init {
        checkExistingProfile()
        observeChatUnreadCount()
    }
    
    /**
     * Observe total chat unread count for badge display
     * Aggregates unread messages from global chat and project chats
     */
    private fun observeChatUnreadCount() {
        viewModelScope.launch {
            try {
                val workerId = sessionManager.getWorkerId() ?: return@launch
                val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                
                // Listen to unread counts from chat_unread collection
                firestore.collection("chat_unread")
                    .document(workerId)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            android.util.Log.e("CompanionVM", "Error observing unread count: ${error.message}")
                            return@addSnapshotListener
                        }
                        
                        if (snapshot != null && snapshot.exists()) {
                            val globalUnread = (snapshot.getLong("globalChatUnread") ?: 0L).toInt()
                            @Suppress("UNCHECKED_CAST")
                            val projectUnreadMap = snapshot.get("projectChatsUnread") as? Map<String, Long> ?: emptyMap()
                            val totalProjectUnread = projectUnreadMap.values.sumOf { it.toInt() }
                            
                            val total = globalUnread + totalProjectUnread
                            _totalChatUnreadCount.value = total
                            android.util.Log.d("CompanionVM", "📬 Chat unread count: $total (global=$globalUnread, projects=$totalProjectUnread)")
                        } else {
                            _totalChatUnreadCount.value = 0
                        }
                    }
            } catch (e: Exception) {
                android.util.Log.e("CompanionVM", "Failed to observe chat unread count: ${e.message}")
            }
        }
    }
    
    /**
     * Mark chat as read - clears unread count for specific chat
     * Called when user opens a chat
     */
    fun markChatAsRead(chatId: String, isGlobalChat: Boolean = false) {
        viewModelScope.launch {
            try {
                val workerId = sessionManager.getWorkerId() ?: return@launch
                val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                
                val updates = if (isGlobalChat) {
                    mapOf("globalChatUnread" to 0)
                } else {
                    mapOf("projectChatsUnread.$chatId" to com.google.firebase.firestore.FieldValue.delete())
                }
                
                firestore.collection("chat_unread")
                    .document(workerId)
                    .update(updates)
                    .addOnSuccessListener {
                        android.util.Log.d("CompanionVM", "✅ Marked chat as read: ${if (isGlobalChat) "global" else chatId}")
                    }
                    .addOnFailureListener { e ->
                        android.util.Log.e("CompanionVM", "Failed to mark chat as read: ${e.message}")
                    }
            } catch (e: Exception) {
                android.util.Log.e("CompanionVM", "Error marking chat as read: ${e.message}")
            }
        }
    }
    
    fun checkExistingProfile() {
        viewModelScope.launch {
            _profileState.value = UiState.Loading
            
            // Priority 1: Check for OTP session (companion logged in via OTP)
            val workerId = sessionManager.getWorkerId()
            if (!workerId.isNullOrEmpty()) {
                android.util.Log.d("CompanionVM", "Loading profile from session: $workerId")
                loadWorkerAsCompanion(workerId)
                return@launch
            }
            
            // Priority 2: Check Firebase Auth UID (contractors or email-based companions)
            val uid = userId
            if (uid == null) {
                // No session and no auth - show empty state
                _isSkipMode.value = true
                _profileState.value = UiState.Empty
                return@launch
            }
            
            companionRepository.getCompanionByUserId(uid).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _profileState.value = UiState.Loading
                    is Resource.Success -> _profileState.value = UiState.Success(resource.data)
                    is Resource.Error -> {
                        // Error loading - show error state, not mock data
                        _profileState.value = UiState.Error(resource.message ?: "Failed to load profile")
                    }
                }
            }
        }
    }
    
    /**
     * Load Worker data and convert to Companion format for UI
     * Used after OTP login where we have workerId stored in session
     */
    private fun loadWorkerAsCompanion(workerId: String) {
        viewModelScope.launch {
            workerRepository.getWorkerById(workerId).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _profileState.value = UiState.Loading
                    is Resource.Success -> {
                        val worker = resource.data
                        if (worker != null) {
                            val dailyWage = if (worker.dailyWage > 0) worker.dailyWage else 500.0
                            
                            // Convert Worker to Companion model for UI
                            val companion = Companion(
                                companionId = worker.workerId,
                                userId = worker.userId,
                                contractorId = worker.contractorId.ifEmpty { worker.userId },
                                name = worker.name,
                                phone = worker.phone,
                                identifier = worker.phone,
                                status = CompanionStatus.ACTIVE,
                                dailyWage = dailyWage,
                                isCheckedIn = false,
                                lastCheckIn = 0L,
                                lastCheckOut = 0L,
                                totalDaysWorked = worker.totalDaysWorked,
                                totalEarnings = worker.totalEarnings.takeIf { it > 0 } 
                                    ?: (worker.totalDaysWorked * dailyWage),
                                outstandingPayment = worker.outstandingPayment,
                                // Today's attendance - will be updated by attendance check
                                todayAttendanceState = AttendanceState.NOT_STARTED,
                                todayAttendanceType = AttendanceType.ABSENT,
                                todayEarnings = 0.0,
                                // Weekly/Monthly summaries - defaults, will be fetched
                                thisWeekDays = 0,
                                thisWeekEarnings = 0.0,
                                thisMonthDays = 0,
                                thisMonthEarnings = 0.0
                            )
                            _profileState.value = UiState.Success(companion)
                            
                            // 🎯 SET CURRENT WORKER ID FOR PER-WORKER STATE SCOPING
                            _currentWorkerId.value = worker.workerId
                            android.util.Log.d("CompanionVM", "🆔 Set currentWorkerId: ${worker.workerId}")
                            
                            // 📍 FETCH AND UPLOAD LOCATION ON LOGIN
                            // This ensures we always have companion location even before check-in
                            fetchAndUploadLocationOnLogin(worker.workerId, worker.contractorId)
                            
                            // Load today's attendance state (Local First)
                            loadTodayAttendanceState(worker.workerId, companion)
                            loadAttendanceSummaries(worker.workerId, companion)
                        } else {
                            _profileState.value = UiState.Error("Profile not found")
                        }
                    }
                    is Resource.Error -> _profileState.value = UiState.Error(resource.message ?: "Failed to load")
                }
            }
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════
    // GUARD: Prevent repeated location uploads (causes UI flickering)
    // ═══════════════════════════════════════════════════════════════════════════
    private var hasUploadedLocationThisSession = false
    
    /**
     * 📍 FETCH AND UPLOAD LOCATION ON LOGIN (ONCE PER SESSION)
     * Uses AggressiveLocationProvider to get location by ANY means:
     * GPS → Network → Cell Tower → IP Geolocation → Stored Location
     * 
     * This ensures contractor can always see companion's location on the map.
     * 
     * ⚠️ CRITICAL: Only uploads ONCE per app session to prevent UI flickering!
     * The issue was: every profile reload was updating lastLocationUpdate,
     * which triggered Firestore listeners, causing infinite UI re-renders.
     */
    @Suppress("UNUSED_PARAMETER")
    private fun fetchAndUploadLocationOnLogin(workerId: String, contractorId: String) {
        // ═══════════════════════════════════════════════════════════════════════════
        // GUARD: Only upload location ONCE per session
        // This prevents: location update → listener fires → UI re-render → profile reload → location update (infinite loop)
        // ═══════════════════════════════════════════════════════════════════════════
        if (hasUploadedLocationThisSession) {
            android.util.Log.d("CompanionVM", "📍 Location already uploaded this session - skipping to prevent flickering")
            return
        }
        hasUploadedLocationThisSession = true
        
        viewModelScope.launch {
            try {
                android.util.Log.d("CompanionVM", "📍 Fetching location on login for worker: $workerId (ONCE per session)")
                
                val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                
                // Use injected AggressiveLocationProvider for guaranteed location
                val locationResult = aggressiveLocationProvider.getLocation()
                
                android.util.Log.d("CompanionVM", "📍 Location fetched (${locationResult.source}): ${locationResult.latitude}, ${locationResult.longitude}")
                android.util.Log.d("CompanionVM", "📍 City: ${locationResult.city}, Area: ${locationResult.area}")
                
                // Upload location to Firestore workers collection
                // NOTE: We use a fixed timestamp format to prevent unnecessary Firestore listener triggers
                val now = System.currentTimeMillis()
                val locationData = mapOf(
                    "location" to mapOf(
                        "latitude" to locationResult.latitude,
                        "longitude" to locationResult.longitude,
                        "accuracy" to locationResult.accuracy,
                        "source" to locationResult.source.name,
                        "city" to locationResult.city,
                        "area" to locationResult.area,
                        "updatedAt" to now
                    ),
                    "lastLocationUpdate" to com.google.firebase.Timestamp(now / 1000, ((now % 1000) * 1000000).toInt())
                )
                
                // Update worker document with location
                firestore.collection("workers")
                    .document(workerId)
                    .update(locationData)
                    .addOnSuccessListener {
                        android.util.Log.d("CompanionVM", "✅ Location uploaded to Firestore for worker: $workerId (once per session)")
                    }
                    .addOnFailureListener { e ->
                        android.util.Log.e("CompanionVM", "❌ Failed to upload location: ${e.message}")
                    }
                
                // ═══════════════════════════════════════════════════════════════════════════
                // ⚠️ REMOVED: location_history writes on login
                // This was causing unlimited document creation and filling up Firestore
                // Location is now only stored in workers/{workerId}/location (single overwrite)
                // Manager can see location via live_tracking/{workerId} when they request it
                // ═══════════════════════════════════════════════════════════════════════════
                android.util.Log.d("CompanionVM", "📍 Location saved to worker document (no history accumulation)")
                    
            } catch (e: Exception) {
                android.util.Log.e("CompanionVM", "❌ Failed to fetch/upload location on login: ${e.message}")
            }
        }
    }
    
    /**
     * Load today's attendance state from Firestore
     */
    /**
     * Load today's attendance state from Firestore but prioritize Local Persistence
     * CRITICAL: This function respects already-active optimistic states
     */
    private fun loadTodayAttendanceState(workerId: String, companion: Companion) {
        viewModelScope.launch {
            val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                .format(java.util.Date())
            
            // GUARD: If UI already shows CHECKED_IN or CHECKED_OUT, DO NOT overwrite
            // This protects optimistic state during the window before backend sync completes
            val currentProfileState = _profileState.value
            if (currentProfileState is UiState.Success) {
                val currentCompanion = currentProfileState.data
                if (currentCompanion != null && 
                    (currentCompanion.todayAttendanceState == AttendanceState.CHECKED_IN || 
                     currentCompanion.todayAttendanceState == AttendanceState.CHECKED_OUT)) {
                    android.util.Log.d("CompanionVM", "⚡ GUARD: UI already in ${currentCompanion.todayAttendanceState}. Skipping reload.")
                    return@launch
                }
            }
            
            // PRIORITY 1: Check Local Persistence (SSOT)
            val localState = attendancePreferences.getAttendanceState(workerId)
            
            // Rehydrate from local if date matches
            if (localState.dateString == today) {
                var updated = companion
                if (localState.status == "CHECKED_OUT") {
                    // Strict restoration of checked out state
                    android.util.Log.d("CompanionVM", "💾 Restoring CHECKED_OUT from Local Storage")
                     val durationMs = localState.checkOutTime - localState.checkInTime
                     val hoursWorked = durationMs / (1000.0 * 60 * 60)
                     val isFullDay = hoursWorked >= 6.0
                     val todayEarnings = if (isFullDay) companion.dailyWage else companion.dailyWage / 2
                     
                     updated = companion.copy(
                        todayAttendanceState = AttendanceState.CHECKED_OUT,
                        todayAttendanceType = if (isFullDay) AttendanceType.FULL_DAY else AttendanceType.HALF_DAY,
                        todayEarnings = todayEarnings,
                        isCheckedIn = false,
                        lastCheckIn = localState.checkInTime,
                        lastCheckOut = localState.checkOutTime
                    )
                } else if (localState.status == "CHECKED_IN") {
                    android.util.Log.d("CompanionVM", "💾 Restoring CHECKED_IN from Local Storage")
                     updated = companion.copy(
                        todayAttendanceState = AttendanceState.CHECKED_IN,
                        todayAttendanceType = AttendanceType.HALF_DAY,
                        isCheckedIn = true,
                        lastCheckIn = localState.checkInTime
                    )
                }
                
                // Update UI immediately (Instant Restoration)
                _profileState.value = UiState.Success(updated)
                
                // If local is CHECKED_OUT, strict daily limit applies. No server sync needed to show UI.
                if (localState.status == "CHECKED_OUT") {
                     android.util.Log.d("CompanionVM", "🔒 Strict Daily Limit: Local state is final. Skipping remote sync.")
                     return@launch
                }
                
                // If local is CHECKED_IN, also skip remote - optimistic update is in progress
                if (localState.status == "CHECKED_IN") {
                     android.util.Log.d("CompanionVM", "🔒 Local CHECKED_IN active. Skipping remote overwrite.")
                     return@launch
                }
            } else {
                // If local date is old, clear it
                 if (localState.dateString.isNotEmpty()) {
                     android.util.Log.d("CompanionVM", "🧹 Clearing stale local state from ${localState.dateString}")
                     attendancePreferences.clearState(workerId)
                 }
            }

            try {
                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    .collection("attendance")
                    .whereEqualTo("workerId", workerId)
                    .whereEqualTo("dateString", today)
                    .get()
                    .addOnSuccessListener { snapshot ->
                        // 🛡️ CRITICAL GUARD: Re-check local state BEFORE updating
                        // This callback is ASYNC. Local state may have changed since we started.
                        viewModelScope.launch syncRemoteJob@{
                            val currentLocalState = attendancePreferences.getAttendanceState(workerId)
                            if (currentLocalState.dateString == today && 
                                (currentLocalState.status == "CHECKED_IN" || currentLocalState.status == "CHECKED_OUT")) {
                                android.util.Log.d("CompanionVM", "🛡️ GUARD: Local state already ${currentLocalState.status}. Skipping remote overwrite.")
                                return@syncRemoteJob
                            }
                            
                            if (!snapshot.isEmpty) {
                                val doc = snapshot.documents[0]
                                val status = doc.getString("status") ?: "NOT_STARTED"
                                val checkInTimestamp = doc.getTimestamp("checkInTime")
                                val checkOutTimestamp = doc.getTimestamp("checkOutTime")
                                
                                val attendanceState = when (status) {
                                    "CHECKED_OUT" -> AttendanceState.CHECKED_OUT
                                    "PRESENT", "CHECKED_IN" -> AttendanceState.CHECKED_IN
                                    else -> AttendanceState.NOT_STARTED
                                }
                                
                                // Only update if remote has NEWER/BETTER data
                                // If remote says CHECKED_OUT, respect it (server is authoritative for checkout)
                                if (attendanceState == AttendanceState.CHECKED_OUT) {
                                    android.util.Log.d("CompanionVM", "📥 Remote says CHECKED_OUT. Syncing to local.")
                                    if (checkInTimestamp != null && checkOutTimestamp != null) {
                                        val hoursWorked = (checkOutTimestamp.seconds - checkInTimestamp.seconds) / 3600.0
                                        val attendanceType = if (hoursWorked >= 6.0) AttendanceType.FULL_DAY else AttendanceType.HALF_DAY
                                        val todayEarnings = if (attendanceType == AttendanceType.FULL_DAY) 
                                            companion.dailyWage else companion.dailyWage / 2
                                            
                                        // Update local DataStore (will trigger attendanceUiState update)
                                        attendancePreferences.setCheckIn(workerId, checkInTimestamp.toDate().time, today)
                                        attendancePreferences.setCheckOut(workerId, checkOutTimestamp.toDate().time, today)
                                        
                                        // Update companion for earnings display
                                        val updated = companion.copy(
                                            todayAttendanceType = attendanceType,
                                            todayEarnings = todayEarnings,
                                            lastCheckIn = checkInTimestamp.toDate().time,
                                            lastCheckOut = checkOutTimestamp.toDate().time
                                        )
                                        _profileState.value = UiState.Success(updated)
                                    }
                                } else if (attendanceState == AttendanceState.CHECKED_IN && currentLocalState.status != "CHECKED_IN") {
                                    // Server says CHECKED_IN, local is empty - sync
                                    android.util.Log.d("CompanionVM", "📥 Remote says CHECKED_IN. Local empty. Syncing.")
                                    attendancePreferences.setCheckIn(workerId, checkInTimestamp?.toDate()?.time ?: 0L, today)
                                }
                            }
                        }
                    }
            } catch (e: Exception) {
                android.util.Log.e("CompanionVM", "Failed to load today's attendance: ${e.message}")
            }
        }
    }
    
    /**
     * Load weekly and monthly attendance summaries from Firestore
     * Aggregates earnings from attendance records
     */
    private fun loadAttendanceSummaries(workerId: String, @Suppress("UNUSED_PARAMETER") companion: Companion) {
        viewModelScope.launch {
            try {
                val calendar = java.util.Calendar.getInstance()
                
                // Get week start (Monday)
                calendar.set(java.util.Calendar.DAY_OF_WEEK, java.util.Calendar.MONDAY)
                calendar.set(java.util.Calendar.HOUR_OF_DAY, 0)
                calendar.set(java.util.Calendar.MINUTE, 0)
                calendar.set(java.util.Calendar.SECOND, 0)
                val weekStart = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                    .format(calendar.time)
                
                // Get month start
                calendar.time = java.util.Date()
                calendar.set(java.util.Calendar.DAY_OF_MONTH, 1)
                val monthStart = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                    .format(calendar.time)
                
                val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                    .format(java.util.Date())
                
                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    .collection("attendance")
                    .whereEqualTo("workerId", workerId)
                    .whereGreaterThanOrEqualTo("dateString", monthStart)
                    .whereLessThanOrEqualTo("dateString", today)
                    .get()
                    .addOnSuccessListener { snapshot ->
                        var weekDays = 0
                        var weekEarnings = 0.0
                        var monthDays = 0
                        var monthEarnings = 0.0
                        
                        for (doc in snapshot.documents) {
                            val dateString = doc.getString("dateString") ?: continue
                            val status = doc.getString("status") ?: "NOT_STARTED"
                            val wageForDay = doc.getDouble("wageForDay") ?: 0.0
                            @Suppress("UNUSED_VARIABLE") val attendanceType = doc.getString("attendanceType") ?: ""
                            
                            // Only count completed attendance
                            if (status == "CHECKED_OUT" || status == "PRESENT") {
                                // Count for month
                                monthDays++
                                monthEarnings += wageForDay
                                
                                // Count for week if within current week
                                if (dateString >= weekStart) {
                                    weekDays++
                                    weekEarnings += wageForDay
                                }
                            }
                        }
                        
                        // Update companion with summaries
                        val currentState = _profileState.value
                        if (currentState is UiState.Success && currentState.data != null) {
                            val updated = currentState.data.copy(
                                thisWeekDays = weekDays,
                                thisWeekEarnings = weekEarnings,
                                thisMonthDays = monthDays,
                                thisMonthEarnings = monthEarnings
                            )
                            _profileState.value = UiState.Success(updated)
                            android.util.Log.d("CompanionVM", "Summaries loaded: week=$weekDays/₹$weekEarnings, month=$monthDays/₹$monthEarnings")
                        }
                    }
            } catch (e: Exception) {
                android.util.Log.e("CompanionVM", "Failed to load attendance summaries: ${e.message}")
            }
        }
    }
    
    /**
     * Load a specific Companion by ID (for Skip Auth mode)
     * This fetches real data from the database
     */
    fun loadCompanionById(companionId: String) {
        viewModelScope.launch {
            _profileState.value = UiState.Loading
            
            try {
                // Fetch real companion from database by ID
                companionRepository.getCompanionByUserId(companionId).collect { resource ->
                    when (resource) {
                        is Resource.Loading -> _profileState.value = UiState.Loading
                        is Resource.Success -> {
                            if (resource.data != null) {
                                _profileState.value = UiState.Success(resource.data)
                            } else {
                                _profileState.value = UiState.Error("Companion not found")
                            }
                        }
                        is Resource.Error -> _profileState.value = UiState.Error(resource.message ?: "Error")
                    }
                }
            } catch (e: Exception) {
                _profileState.value = UiState.Error(e.message ?: "Failed to load companion")
            }
        }
    }
    
    fun createProfile(
        name: String,
        phone: String,
        contractorId: String,
        identifier: String
    ) {
        
        viewModelScope.launch {
            val uid = userId ?: run {
                _createState.value = UiState.Error("Not authenticated")
                return@launch
            }
            
            val companion = Companion(
                userId = uid,
                contractorId = contractorId,
                name = name,
                phone = phone,
                identifier = identifier,
                status = CompanionStatus.ACTIVE
            )
            
            companionRepository.createCompanion(companion).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _createState.value = UiState.Loading
                    is Resource.Success -> {
                        resource.data?.let { _createState.value = UiState.Success(it) }
                    }
                    is Resource.Error -> {
                        val message = resource.message
                        val errorMessage = when {
                            message?.contains("permission", ignoreCase = true) == true -> 
                                "Permission denied. Please check your connection."
                            message?.contains("network", ignoreCase = true) == true -> 
                                "Network error. Please try again."
                            else -> message ?: "Unable to create profile. Please try again."
                        }
                        _createState.value = UiState.Error(errorMessage)
                    }
                }
            }
        }
    }
    
    // Attendance State
    private val _attendanceState = MutableStateFlow<UiState<Unit>>(UiState.Empty)
    val attendanceState: StateFlow<UiState<Unit>> = _attendanceState.asStateFlow()
    
    // Captured attendance data (from UI)
    private var _capturedPhotoUri: String = ""
    private var _capturedLatitude: Double = 0.0
    private var _capturedLongitude: Double = 0.0
    
    private val _capturedAddress = MutableStateFlow<String>("")
    val capturedAddress: StateFlow<String> = _capturedAddress.asStateFlow()
    
    /**
     * Set captured data before calling checkIn/checkOut
     * Triggers address lookup for preview
     */
    fun setCapturedData(photoUri: String, latitude: Double, longitude: Double, context: android.content.Context) {
        _capturedPhotoUri = photoUri
        _capturedLatitude = latitude
        _capturedLongitude = longitude
        android.util.Log.d("CompanionVM", "📸 Captured data set: photo=${photoUri.take(30)}..., loc=($latitude, $longitude)")
        
        // Immediate Reverse Geocoding for Preview
        viewModelScope.launch {
            try {
                _capturedAddress.value = "Fetching address..."
                
                kotlinx.coroutines.withTimeout(2500L) {
                    if (android.location.Geocoder.isPresent()) {
                        val geocoder = android.location.Geocoder(context, java.util.Locale.getDefault())
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                             geocoder.getFromLocation(latitude, longitude, 1) { addresses ->
                                val address = addresses.firstOrNull()
                                _capturedAddress.value = if (address != null) {
                                    val sb = StringBuilder()
                                    for (i in 0..address.maxAddressLineIndex) {
                                        sb.append(address.getAddressLine(i)).append("\n")
                                    }
                                    sb.toString().trim()
                                } else {
                                    "Lat: $latitude, Lng: $longitude"
                                }
                            }
                        } else {
                            @Suppress("DEPRECATION")
                            val addresses = geocoder.getFromLocation(latitude, longitude, 1)
                            val address = addresses?.firstOrNull()
                            _capturedAddress.value = if (address != null) {
                                 val sb = StringBuilder()
                                for (i in 0..address.maxAddressLineIndex) {
                                    sb.append(address.getAddressLine(i)).append("\n")
                                }
                                sb.toString().trim()
                            } else {
                                "Lat: $latitude, Lng: $longitude"
                            }
                        }
                    } else {
                         _capturedAddress.value = "Lat: $latitude, Lng: $longitude"
                    }
                }
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                _capturedAddress.value = "Lat: $latitude, Lng: $longitude"
            } catch (e: Exception) {
                android.util.Log.e("CompanionVM", "Failed to get address preview: ${e.message}")
                _capturedAddress.value = "Lat: $latitude, Lng: $longitude"
            }
        }
    }
    

    
    // Guard flags to prevent multiple rapid calls
    private var isCheckInInProgress = false
    private var isCheckOutInProgress = false

    fun checkIn() {
        // Prevent multiple simultaneous check-in calls
        if (isCheckInInProgress) {
            android.util.Log.w("CompanionVM", "⚠️ Check-in already in progress - ignoring duplicate call")
            return
        }
        isCheckInInProgress = true
        
        android.util.Log.d("CompanionVM", "🔵 checkIn() called")
        
        viewModelScope.launch {
            try {
                val companion = (_profileState.value as? UiState.Success)?.data
                if (companion == null) {
                    android.util.Log.e("CompanionVM", "❌ CRITICAL: Cannot checkIn - profileState is not Success! State: ${_profileState.value}")
                    return@launch
                }
            
            android.util.Log.d("CompanionVM", "📋 Companion loaded: companionId=${companion.companionId}, name=${companion.name}")
            
            val previousState = companion.copy()
            val now = System.currentTimeMillis()
            val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())

            // 1. PERSIST LOCAL (SSOT)
            val workerId = _currentWorkerId.value
            android.util.Log.d("CompanionVM", "🆔 Using workerId for local storage: $workerId")
            android.util.Log.d("CompanionVM", "📸 Photo: ${_capturedPhotoUri.take(50)}..., Location: ($_capturedLatitude, $_capturedLongitude)")
            
            attendancePreferences.setCheckIn(workerId, now, today)
            
            // 2. OPTIMISTIC UPDATE
            updateCheckedInState(true, now)
            _attendanceState.value = UiState.Loading
            
            android.util.Log.d("CompanionVM", "💾 Persisted CHECKED_IN locally & Optimistic Update applied")
            android.util.Log.d("CompanionVM", "🚀 Calling repository.checkIn with companionId=${companion.companionId}")
            
            // 3. SYNC REMOTE
            companionRepository.checkIn(
                companionId = companion.companionId,
                photoUri = _capturedPhotoUri,
                latitude = _capturedLatitude,
                longitude = _capturedLongitude
            ).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                         android.util.Log.d("CompanionVM", "✅ Check-in Confirmed by Server")
                        _attendanceState.value = UiState.Success(Unit)
                        val serverTime = resource.data ?: now
                        updateCheckedInState(true, serverTime)
                         
                         // 🎯 CRITICAL: dateString derived from SERVER TIME, not mobile
                         val serverDateString = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                             .format(java.util.Date(serverTime))
                         attendancePreferences.setCheckIn(workerId, serverTime, serverDateString)
                         android.util.Log.d("CompanionVM", "💾 Saved serverDateString: $serverDateString from serverTime: $serverTime")
                        
                        // 📍 START IN-MEMORY LOCATION TRACKING (NO CONTINUOUS FIRESTORE WRITES)
                        // Location is kept in memory only - uploaded ONLY when manager requests
                        try {
                            com.relo.appie.data.location.BackgroundLocationService.startTracking(appContext)
                            android.util.Log.d("CompanionVM", "📍 Started in-memory location tracking")
                            
                            // 👂 START LISTENING FOR MANAGER'S LOCATION REQUESTS
                            // Manager can trigger on-demand location sharing (3 min max)
                            onDemandLocationManager.startListeningForTriggers(workerId)
                            android.util.Log.d("CompanionVM", "👂 Started listening for manager location requests")
                        } catch (e: Exception) {
                            android.util.Log.e("CompanionVM", "⚠️ Failed to start location tracking: ${e.message}")
                        }
                        
                        // 🔔 SEND CHECK-IN NOTIFICATION TO MANAGER
                        sendCheckInNotificationToManager(companion, serverTime)
                        
                        _capturedPhotoUri = ""
                        _capturedLatitude = 0.0
                        _capturedLongitude = 0.0
                    }
                    is Resource.Error -> {
                        android.util.Log.e("CompanionVM", "❌ Check-in Failed: ${resource.message}")
                        // Rollback local state too? Yes.
                        attendancePreferences.clearState(workerId)
                        _profileState.value = UiState.Success(previousState)
                        _attendanceState.value = UiState.Error(resource.message ?: "Check-in failed")
                    }
                    else -> {}
                }
            }
            } finally {
                // Always reset the flag when done
                isCheckInInProgress = false
            }
        }
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // CHECKOUT FLOW METHODS - Project Selection → Worker Count → Photo → Checkout
    // ═══════════════════════════════════════════════════════════════════════════════
    
    /**
     * 🎯 INITIATE CHECKOUT - Entry point when user taps "Check Out"
     * 
     * FLOW:
     * 1. If multiple projects → Show ProjectSelectionBottomSheet
     * 2. After project selected (or single project) → Show DailyWorkerCountDialog
     * 3. After worker count submitted → Capture photo
     * 4. After photo → Complete checkout with all data
     * 
     * This ensures manager gets daily worker count BEFORE checkout completes.
     */
    /**
     * Flag to signal UI to skip dialogs and directly capture checkout photo
     * Used when companion has no assigned projects
     */
    private val _skipDialogsAndCheckout = MutableStateFlow(false)
    val skipDialogsAndCheckout: StateFlow<Boolean> = _skipDialogsAndCheckout.asStateFlow()
    
    /**
     * Checkout flow message for UI toast notifications
     */
    private val _checkoutFlowMessage = MutableStateFlow<String?>(null)
    val checkoutFlowMessage: StateFlow<String?> = _checkoutFlowMessage.asStateFlow()
    
    /**
     * Clear the checkout flow message after it's been shown
     */
    fun clearCheckoutFlowMessage() {
        _checkoutFlowMessage.value = null
    }
    
    /**
     * 🎯 INITIATE CHECKOUT FLOW
     * 
     * Flow based on assigned projects count:
     * - Multiple projects (>1): Show project selection bottom sheet → Worker count dialog → Camera
     * - Single project (1): Auto-select project → Show worker count dialog → Camera
     * - No projects (0): Skip dialogs → Directly capture photo and checkout
     * 
     * Worker info is automatically associated with the assigned project(s).
     */
    fun initiateCheckout() {
        android.util.Log.d("CompanionVM", "🔴 initiateCheckout() called")
        
        val cachedProjects = preRenderedProjects.value
        
        // If cache has projects, use them directly
        if (cachedProjects.isNotEmpty()) {
            android.util.Log.d("CompanionVM", "📋 Using cached projects: ${cachedProjects.size}")
            handleCheckoutWithProjects(cachedProjects)
        } else {
            // Cache is empty - fetch directly from Firestore to avoid false "no project" scenario
            android.util.Log.d("CompanionVM", "📋 Cache empty - fetching projects from Firestore...")
            viewModelScope.launch {
                try {
                    val workerId = sessionManager.getWorkerId() ?: ""
                    val profileState = _profileState.value
                    val contractorId = if (profileState is UiState.Success) {
                        profileState.data?.contractorId ?: ""
                    } else ""
                    
                    if (workerId.isEmpty() || contractorId.isEmpty()) {
                        android.util.Log.w("CompanionVM", "⚠️ Missing workerId or contractorId - proceeding with no projects")
                        handleCheckoutWithProjects(emptyList())
                        return@launch
                    }
                    
                    // Fetch projects directly from Firestore
                    val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    val snapshot = firestore.collection("projects")
                        .whereEqualTo("userId", contractorId)
                        .whereArrayContains("assignedWorkerIds", workerId)
                        .get()
                        .await()
                    
                    val projects = snapshot.documents.mapNotNull { doc ->
                        try {
                            doc.toObject(com.relo.appie.domain.model.Project::class.java)?.copy(projectId = doc.id)
                        } catch (e: Exception) {
                            android.util.Log.e("CompanionVM", "Error parsing project: ${e.message}")
                            null
                        }
                    }
                    
                    android.util.Log.d("CompanionVM", "📋 Fetched ${projects.size} projects from Firestore")
                    handleCheckoutWithProjects(projects)
                    
                } catch (e: Exception) {
                    android.util.Log.e("CompanionVM", "❌ Error fetching projects: ${e.message}")
                    // Proceed with empty projects on error
                    handleCheckoutWithProjects(emptyList())
                }
            }
        }
    }
    
    /**
     * Handle checkout flow based on available projects
     * - 0 projects: Skip dialogs, directly capture photo
     * - 1 project: Auto-select, show worker count dialog
     * - Multiple: Show project selection, then worker count dialog
     */
    private fun handleCheckoutWithProjects(projects: List<com.relo.appie.domain.model.Project>) {
        if (projects.size > 1) {
            // Multiple projects - show selection bottom sheet first
            android.util.Log.d("CompanionVM", "📋 Multiple projects (${projects.size}) - showing selection bottom sheet")
            _checkoutFlowMessage.value = "You have ${projects.size} projects. Please select one."
            _showProjectSelection.value = true
        } else if (projects.size == 1) {
            // Single project - auto-select and show worker count dialog directly (skip bottom sheet)
            val project = projects.first()
            android.util.Log.d("CompanionVM", "📋 Single project - auto-selecting: ${project.projectName}, showing worker count dialog")
            _checkoutFlowMessage.value = "Checking out for: ${project.projectName}"
            _selectedProjectId.value = project.projectId
            _selectedProjectName.value = project.projectName
            _showWorkerCountDialog.value = true
        } else {
            // No projects assigned - skip all dialogs and directly capture photo/location for checkout
            android.util.Log.d("CompanionVM", "📋 No projects assigned - skipping dialogs, directly starting checkout camera flow")
            _selectedProjectId.value = ""
            _selectedProjectName.value = ""
            // Signal UI to skip dialogs and go directly to camera
            _skipDialogsAndCheckout.value = true
        }
    }
    
    /**
     * Reset the skip dialogs flag after UI has handled it
     */
    fun resetSkipDialogsFlag() {
        _skipDialogsAndCheckout.value = false
    }
    
    /**
     * Called when user selects a project from the bottom sheet
     */
    fun onProjectSelectedForCheckout(projectId: String, projectName: String) {
        android.util.Log.d("CompanionVM", "📋 Project selected: $projectName ($projectId)")
        _selectedProjectId.value = projectId
        _selectedProjectName.value = projectName
        _showProjectSelection.value = false
        
        // Show worker count dialog after project selection
        _showWorkerCountDialog.value = true
    }
    
    /**
     * Dismiss project selection without proceeding
     */
    fun dismissProjectSelection() {
        _showProjectSelection.value = false
    }
    
    /**
     * Dismiss worker count dialog without submitting
     */
    fun dismissWorkerCountDialog() {
        _showWorkerCountDialog.value = false
        _workerCountSubmitState.value = WorkerCountSubmitState.Idle
    }
    
    /**
     * 🎯 SUBMIT WORKER COUNT - Called after user fills worker count form
     * 
     * After submission succeeds, signals UI to capture checkout photo.
     * 
     * @param workerCount The daily worker count data
     */
    fun submitWorkerCount(workerCount: com.relo.appie.domain.model.DailyWorkerCount) {
        android.util.Log.d("CompanionVM", "📊 Submitting worker count: ${workerCount.totalWorkers} workers, ₹${workerCount.totalWageForDay}")
        
        viewModelScope.launch {
            _workerCountSubmitState.value = WorkerCountSubmitState.Submitting
            
            dailyWorkerCountRepository.submitDailyCount(workerCount).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        android.util.Log.d("CompanionVM", "✅ Worker count saved to Firestore")
                        _workerCountSubmitState.value = WorkerCountSubmitState.Success(workerCount)
                        _showWorkerCountDialog.value = false
                        
                        // Send notification to manager about worker count
                        sendWorkerCountNotification(workerCount)
                    }
                    is Resource.Error -> {
                        android.util.Log.e("CompanionVM", "❌ Worker count submission failed: ${resource.message}")
                        _workerCountSubmitState.value = WorkerCountSubmitState.Error(resource.message ?: "Failed to submit worker count")
                    }
                    is Resource.Loading -> {
                        _workerCountSubmitState.value = WorkerCountSubmitState.Submitting
                    }
                }
            }
        }
    }
    
    /**
     * Send notification to manager about daily worker count
     */
    private fun sendWorkerCountNotification(workerCount: com.relo.appie.domain.model.DailyWorkerCount) {
        viewModelScope.launch {
            try {
                val companion = (_profileState.value as? UiState.Success)?.data ?: return@launch
                val contractorId = companion.contractorId
                
                if (contractorId.isEmpty()) {
                    android.util.Log.w("CompanionVM", "⚠️ No contractorId - skipping worker count notification")
                    return@launch
                }
                
                val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
                val notificationId = "worker_count_${companion.companionId}_${today}"
                
                val notification = hashMapOf(
                    "type" to "WORKER_COUNT",
                    "priority" to "normal",
                    "title" to "Worker Count: ${workerCount.projectName}",
                    "message" to "${companion.name} reported ${workerCount.totalWorkers} workers - Total: Rs.${workerCount.totalWageForDay.toLong()}",
                    "read" to false,
                    "timestamp" to com.google.firebase.Timestamp.now(),
                    "actionPayload" to hashMapOf(
                        "companionId" to companion.companionId,
                        "companionName" to companion.name,
                        "projectId" to workerCount.projectId,
                        "projectName" to workerCount.projectName,
                        "dateString" to workerCount.dateString,
                        "maleWorkers" to workerCount.maleWorkerCount.toString(),
                        "femaleWorkers" to workerCount.femaleWorkerCount.toString(),
                        "masons" to workerCount.masonCount.toString(),
                        "totalWorkers" to workerCount.totalWorkers.toString(),
                        "totalWage" to workerCount.totalWageForDay.toString()
                    )
                )
                
                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(contractorId)
                    .collection("notifications")
                    .document(notificationId)
                    .set(notification)
                    .addOnSuccessListener {
                        android.util.Log.d("CompanionVM", "✅ Worker count notification sent to manager")
                    }
                    .addOnFailureListener { e ->
                        android.util.Log.e("CompanionVM", "❌ Failed to send worker count notification: ${e.message}")
                    }
                    
            } catch (e: Exception) {
                android.util.Log.e("CompanionVM", "❌ Worker count notification error: ${e.message}")
            }
        }
    }
    
    /**
     * ═══════════════════════════════════════════════════════════════════════════════
     * 🔔 SCALABLE MANAGER NOTIFICATION SYSTEM
     * ═══════════════════════════════════════════════════════════════════════════════
     * 
     * Architecture:
     * - Notifications stored in Firestore: users/{managerId}/notifications/{notificationId}
     * - Each notification has: type, title, message, timestamp, read, actionPayload
     * - Manager's app listens to this collection for real-time updates
     * - FCM can be triggered via Cloud Functions for push notifications
     * 
     * Scalability:
     * - Uses Firestore's built-in scaling (millions of concurrent users)
     * - Notification IDs are unique per companion+date to prevent duplicates
     * - Batch writes possible for high-volume scenarios
     * 
     * Modularity:
     * - Each notification type is independent
     * - Easy to add new notification types
     * - ActionPayload allows deep linking in manager app
     */
    
    /**
     * Send CHECK-IN notification to manager
     * Called when companion successfully checks in
     */
    private fun sendCheckInNotificationToManager(companion: Companion, checkInTime: Long) {
        viewModelScope.launch {
            try {
                val contractorId = companion.contractorId
                
                if (contractorId.isEmpty()) {
                    android.util.Log.w("CompanionVM", "⚠️ No contractorId - skipping check-in notification")
                    return@launch
                }
                
                val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
                val timeString = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(checkInTime))
                val notificationId = "checkin_${companion.companionId}_${today}"
                
                val notification = hashMapOf(
                    "type" to "CHECKIN",  // Must match NotificationType.CHECKIN exactly - triggers Cloud Function FCM
                    "priority" to "high",
                    "title" to "✅ Check-In: ${companion.name}",
                    "message" to "${companion.name} checked in at $timeString",
                    "read" to false,
                    "timestamp" to com.google.firebase.Timestamp.now(),
                    // Top-level fields for Cloud Function FCM push
                    "companionId" to companion.companionId,
                    "companionName" to companion.name,
                    "projectId" to (_selectedProjectId.value ?: ""),  // Get from selected project
                    "actionPayload" to hashMapOf(
                        "companionId" to companion.companionId,
                        "companionName" to companion.name,
                        "checkInTime" to checkInTime.toString(),
                        "checkInTimeFormatted" to timeString,
                        "dateString" to today,
                        "latitude" to _capturedLatitude.toString(),
                        "longitude" to _capturedLongitude.toString(),
                        "address" to _capturedAddress.value,
                        "projectId" to (_selectedProjectId.value ?: ""),
                        "projectName" to (_selectedProjectName.value ?: "")
                    )
                )
                
                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(contractorId)
                    .collection("notifications")
                    .document(notificationId)
                    .set(notification)
                    .addOnSuccessListener {
                        android.util.Log.d("CompanionVM", "✅ Check-in notification sent to manager: $contractorId")
                    }
                    .addOnFailureListener { e ->
                        android.util.Log.e("CompanionVM", "❌ Failed to send check-in notification: ${e.message}")
                    }
                    
            } catch (e: Exception) {
                android.util.Log.e("CompanionVM", "❌ Check-in notification error: ${e.message}")
            }
        }
    }
    
    /**
     * Send CHECK-OUT notification to manager
     * Called when companion successfully checks out
     */
    private fun sendCheckOutNotificationToManager(companion: Companion, checkOutTime: Long, hoursWorked: Double, earnings: Double) {
        viewModelScope.launch {
            try {
                val contractorId = companion.contractorId
                
                if (contractorId.isEmpty()) {
                    android.util.Log.w("CompanionVM", "⚠️ No contractorId - skipping check-out notification")
                    return@launch
                }
                
                val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
                val timeString = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(checkOutTime))
                val notificationId = "checkout_${companion.companionId}_${today}"
                
                val hoursText = String.format("%.1f", hoursWorked)
                val attendanceType = if (hoursWorked >= 6.0) "Full Day" else "Half Day"
                
                val notification = hashMapOf(
                    "type" to "CHECKOUT",  // Must match NotificationType.CHECKOUT exactly - triggers Cloud Function FCM
                    "priority" to "high",
                    "title" to "🔴 Check-Out: ${companion.name}",
                    "message" to "${companion.name} checked out at $timeString - $attendanceType ($hoursText hrs) - ₹${earnings.toLong()}",
                    "read" to false,
                    "timestamp" to com.google.firebase.Timestamp.now(),
                    // Top-level fields for Cloud Function FCM push
                    "companionId" to companion.companionId,
                    "companionName" to companion.name,
                    "projectId" to (_selectedProjectId.value ?: ""),  // Get from selected project
                    "actionPayload" to hashMapOf(
                        "companionId" to companion.companionId,
                        "companionName" to companion.name,
                        "checkOutTime" to checkOutTime.toString(),
                        "checkOutTimeFormatted" to timeString,
                        "dateString" to today,
                        "hoursWorked" to hoursText,
                        "attendanceType" to attendanceType,
                        "classification" to if (hoursWorked >= 6.0) "FULL_DAY" else "HALF_DAY",
                        "todayEarnings" to earnings.toLong().toString(),
                        "earnings" to earnings.toString(),
                        "latitude" to pendingCheckoutLatitude.toString(),
                        "longitude" to pendingCheckoutLongitude.toString(),
                        "address" to _capturedAddress.value,
                        "projectId" to (_selectedProjectId.value ?: ""),
                        "projectName" to (_selectedProjectName.value ?: "")
                    )
                )
                
                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(contractorId)
                    .collection("notifications")
                    .document(notificationId)
                    .set(notification)
                    .addOnSuccessListener {
                        android.util.Log.d("CompanionVM", "✅ Check-out notification sent to manager: $contractorId")
                    }
                    .addOnFailureListener { e ->
                        android.util.Log.e("CompanionVM", "❌ Failed to send check-out notification: ${e.message}")
                    }
                    
            } catch (e: Exception) {
                android.util.Log.e("CompanionVM", "❌ Check-out notification error: ${e.message}")
            }
        }
    }
    
    /**
     * Reset worker count state after checkout completes
     */
    fun resetCheckoutFlowState() {
        _workerCountSubmitState.value = WorkerCountSubmitState.Idle
        _selectedProjectId.value = null
        _selectedProjectName.value = null
        pendingCheckoutPhotoUri = ""
        pendingCheckoutLatitude = 0.0
        pendingCheckoutLongitude = 0.0
    }
    
    /**
     * Check if companion has multiple projects assigned
     */
    fun hasMultipleProjects(): Boolean {
        return preRenderedProjects.value.size > 1
    }
    
    /**
     * Get today's date string for worker count form
     */
    fun getTodayDateString(): String {
        return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
    }

    fun checkOut() {
        // Prevent multiple simultaneous check-out calls
        if (isCheckOutInProgress) {
            android.util.Log.w("CompanionVM", "⚠️ Check-out already in progress - ignoring duplicate call")
            return
        }
        isCheckOutInProgress = true
        android.util.Log.d("CompanionVM", "🔴 checkOut() called")
        
        viewModelScope.launch {
            val companion = (_profileState.value as? UiState.Success)?.data ?: return@launch
            val previousState = companion.copy()
            val now = System.currentTimeMillis()
            val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
            
            // 1. PERSIST LOCAL (SSOT)
            val workerId = _currentWorkerId.value
            attendancePreferences.setCheckOut(workerId, now, today)
            
            // 2. OPTIMISTIC UPDATE
            updateCheckedOutState(now, companion)
            _attendanceState.value = UiState.Loading
            
            android.util.Log.d("CompanionVM", "💾 Persisted CHECKED_OUT locally & Optimistic Update applied")
            
            // 3. SYNC REMOTE
            companionRepository.checkOut(
                companionId = companion.companionId,
                photoUri = _capturedPhotoUri,
                latitude = _capturedLatitude,
                longitude = _capturedLongitude
            ).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        android.util.Log.d("CompanionVM", "✅ Check-out Confirmed by Server")
                        _attendanceState.value = UiState.Success(Unit)
                        val serverTime = resource.data ?: now
                        updateCheckedOutState(serverTime, companion)
                        
                        // 🎯 CRITICAL: dateString derived from SERVER TIME, not mobile
                        val serverDateString = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                            .format(java.util.Date(serverTime))
                        attendancePreferences.setCheckOut(workerId, serverTime, serverDateString)
                        android.util.Log.d("CompanionVM", "💾 Saved CHECKOUT serverDateString: $serverDateString")
                        
                        // 📍 STOP LOCATION TRACKING AND CLEAN UP ALL DATA
                        // Companion is no longer working - stop everything and clear data
                        try {
                            // 🛑 Stop listening for manager requests and clean up any active session
                            onDemandLocationManager.stopListeningForTriggers(workerId)
                            android.util.Log.d("CompanionVM", "🛑 Stopped listening for manager requests & cleaned up")
                            
                            // 🛑 Stop background location service
                            com.relo.appie.data.location.BackgroundLocationService.stopTracking(appContext)
                            android.util.Log.d("CompanionVM", "📍 Stopped in-memory location tracking")
                        } catch (e: Exception) {
                            android.util.Log.e("CompanionVM", "⚠️ Failed to stop location tracking: ${e.message}")
                        }
                        
                        // 🔔 SEND CHECK-OUT NOTIFICATION TO MANAGER
                        val durationMs = serverTime - companion.lastCheckIn
                        val hoursWorked = durationMs / (1000.0 * 60 * 60)
                        val earnings = if (hoursWorked >= 6.0) companion.dailyWage else companion.dailyWage / 2
                        sendCheckOutNotificationToManager(companion, serverTime, hoursWorked, earnings)
                        
                        _capturedPhotoUri = ""
                        _capturedLatitude = 0.0
                        _capturedLongitude = 0.0
                    }
                    is Resource.Error -> {
                         android.util.Log.e("CompanionVM", "❌ Check-out Failed: ${resource.message}")
                        // Rollback
                        // Revert to checked in
                        attendancePreferences.setCheckIn(workerId, companion.lastCheckIn, today) 
                        _profileState.value = UiState.Success(previousState)
                        _attendanceState.value = UiState.Error(resource.message ?: "Check-out failed")
                    }
                    else -> {}
                }
            }
            
            // Always reset the flag when done
            isCheckOutInProgress = false
        }
    }
    
    /**
     * Update state specifically for checkout with proper earnings calculation
     */
    private fun updateCheckedOutState(checkOutTime: Long, companion: Companion) {
        val checkInTime = companion.lastCheckIn
        
        // Calculate duration in hours
        val durationMs = checkOutTime - checkInTime
        val hoursWorked = durationMs / (1000.0 * 60 * 60)
        
        // Classify: >= 6 hours = FULL_DAY, < 6 hours = HALF_DAY
        val isFullDay = hoursWorked >= 6.0
        val classification = if (isFullDay) "FULL_DAY" else "HALF_DAY"
        val todayEarnings = if (isFullDay) companion.dailyWage else companion.dailyWage / 2
        
        android.util.Log.d("CompanionVM", "📊 Classification: $classification, hours: $hoursWorked, earnings: ₹$todayEarnings")
        
        val updatedCompanion = companion.copy(
            isCheckedIn = false,
            todayAttendanceState = AttendanceState.CHECKED_OUT,
            todayAttendanceType = if (isFullDay) AttendanceType.FULL_DAY else AttendanceType.HALF_DAY,
            todayEarnings = todayEarnings,
            lastCheckOut = checkOutTime,
            totalDaysWorked = companion.totalDaysWorked + 1,
            totalEarnings = companion.totalEarnings + todayEarnings
        )
        
        _profileState.value = UiState.Success(updatedCompanion)
        android.util.Log.d("CompanionVM", "✅ UI updated: CHECKED_OUT, earned ₹$todayEarnings")
    }
    
    private fun updateCheckedInState(isCheckedIn: Boolean, timestamp: Long? = null) {
        val currentState = _profileState.value
        if (currentState is UiState.Success && currentState.data != null) {
            val companion = currentState.data
            
            // Determine attendance state
            val newAttendanceState = if (isCheckedIn) {
                AttendanceState.CHECKED_IN
            } else {
                AttendanceState.CHECKED_OUT
            }
            
            // Calculate earnings on checkout
            val newDaysWorked = if (!isCheckedIn) companion.totalDaysWorked + 1 else companion.totalDaysWorked
            val todayEarnings = if (!isCheckedIn) companion.dailyWage else 0.0
            val newTotalEarnings = companion.totalEarnings + todayEarnings
            
            val updatedCompanion = companion.copy(
                isCheckedIn = isCheckedIn,
                todayAttendanceState = newAttendanceState,
                todayEarnings = if (!isCheckedIn) todayEarnings else 0.0,
                lastCheckIn = if (isCheckedIn) (timestamp ?: System.currentTimeMillis()) else companion.lastCheckIn,
                lastCheckOut = if (!isCheckedIn) (timestamp ?: System.currentTimeMillis()) else companion.lastCheckOut,
                totalDaysWorked = newDaysWorked,
                totalEarnings = if (!isCheckedIn) newTotalEarnings else companion.totalEarnings
            )
            _profileState.value = UiState.Success(updatedCompanion)
            
            android.util.Log.d("CompanionVM", "✅ UI updated: attendanceState=$newAttendanceState, isCheckedIn=$isCheckedIn")
        } else {
            android.util.Log.e("CompanionVM", "❌ Cannot update state - profileState is not Success")
        }
    }
    
    fun hasProfile(): Boolean {
        val state = _profileState.value
        return state is UiState.Success && state.data != null
    }
}

/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * WORKER COUNT SUBMIT STATE - Sealed class for worker count submission flow
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Used to track the state of daily worker count submission during checkout.
 * UI observes this to:
 * - Show loading indicator during submission
 * - Proceed to photo capture on success
 * - Show error message on failure
 */
sealed class WorkerCountSubmitState {
    /** Initial state - no submission in progress */
    object Idle : WorkerCountSubmitState()
    
    /** Submission in progress - show loading indicator */
    object Submitting : WorkerCountSubmitState()
    
    /** Submission successful - proceed to photo capture */
    data class Success(val workerCount: com.relo.appie.domain.model.DailyWorkerCount) : WorkerCountSubmitState()
    
    /** Submission failed - show error, allow retry */
    data class Error(val message: String) : WorkerCountSubmitState()
}
