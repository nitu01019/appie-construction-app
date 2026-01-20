# 🔧 Backend Developer Guide - Appie Construction Manager

## 📋 Quick Overview

This document provides backend developers with everything needed to understand, maintain, and scale the Appie app.

---

## 🏗️ Architecture Overview

```
┌─────────────────────────────────────────────────────────────────┐
│                      PRESENTATION LAYER                         │
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────────────────┐ │
│  │   Screens   │  │  ViewModels │  │  UI Components          │ │
│  │  (Compose)  │  │  (Hilt DI)  │  │  (Reusable)             │ │
│  └─────────────┘  └─────────────┘  └─────────────────────────┘ │
└─────────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────────┐
│                        DOMAIN LAYER                             │
│  ┌─────────────────┐  ┌─────────────────┐  ┌────────────────┐  │
│  │  Repository     │  │  Domain Models  │  │  Use Cases     │  │
│  │  Interfaces     │  │  (Pure Kotlin)  │  │  (Business)    │  │
│  └─────────────────┘  └─────────────────┘  └────────────────┘  │
└─────────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────────┐
│                         DATA LAYER                              │
│  ┌──────────────┐  ┌──────────────┐  ┌───────────────────────┐ │
│  │  Repository  │  │    Cache     │  │  Remote (Firebase)    │ │
│  │  Impl        │  │  (Memory)    │  │  Firestore/Storage    │ │
│  └──────────────┘  └──────────────┘  └───────────────────────┘ │
│  ┌──────────────┐  ┌──────────────┐  ┌───────────────────────┐ │
│  │  Local DB    │  │  DataStore   │  │  Location Services    │ │
│  │  (Room)      │  │  (Prefs)     │  │  (On-Demand)          │ │
│  └──────────────┘  └──────────────┘  └───────────────────────┘ │
└─────────────────────────────────────────────────────────────────┘
```

---

## 🗄️ Firestore Collections Schema

### Core Collections

| Collection | Purpose | Key Fields | Indexed Fields |
|------------|---------|------------|----------------|
| `users` | Manager/Contractor profiles | `userId`, `email`, `name`, `role` | `userId` |
| `workers` | Worker/Companion profiles | `workerId`, `contractorId`, `phone`, `dailyWage` | `contractorId`, `phone` |
| `attendance` | Daily attendance records | `workerId`, `dateString`, `status`, `checkInTime` | `workerId + dateString` |
| `projects` | Construction projects | `projectId`, `userId`, `name`, `status` | `userId` |
| `notifications` | Push notification queue | `type`, `timestamp`, `read` | `timestamp` |

### Location Collections (On-Demand Only)

| Collection | Purpose | Lifecycle |
|------------|---------|-----------|
| `tracking_triggers/{workerId}` | Manager requests location | Created on request, cleared after |
| `live_tracking/{workerId}` | Live location data | **Deleted after 3 min session** |

### Chat Collections

| Collection | Purpose |
|------------|---------|
| `global_chat_messages` | Team-wide messages |
| `project_chats/{projectId}/messages` | Project-specific messages |

---

## 🔄 Data Flow Patterns

### 1. Repository Pattern
```kotlin
// Interface (domain layer) - defines contract
interface WorkerRepository {
    fun getAllWorkers(contractorId: String): Flow<Resource<List<Worker>>>
}

// Implementation (data layer) - handles Firestore
class WorkerRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore
) : WorkerRepository {
    override fun getAllWorkers(contractorId: String) = callbackFlow {
        // Real-time listener with Resource wrapper
    }
}
```

### 2. Resource Wrapper
```kotlin
sealed class Resource<T> {
    class Success<T>(data: T) : Resource<T>()
    class Error<T>(message: String) : Resource<T>()
    class Loading<T>() : Resource<T>()
}
```

### 3. UI State
```kotlin
sealed class UiState<out T> {
    object Loading : UiState<Nothing>()
    data class Success<T>(val data: T) : UiState<T>()
    data class Error(val message: String) : UiState<Nothing>()
    object Empty : UiState<Nothing>()
}
```

---

## ⚡ Scalability Features (Millions of Users)

### 1. Query Optimization
```kotlin
// ✅ GOOD - Uses limit, indexed field
firestore.collection("workers")
    .whereEqualTo("contractorId", id)  // Indexed
    .limit(20)                          // Paginated
    .get()

// ❌ BAD - No limit, full collection scan
firestore.collection("workers").get()
```

### 2. Pagination Helper
```kotlin
// Located: data/paging/PaginationHelper.kt
val helper = PaginationHelper<Worker>(
    query = firestore.collection("workers").whereEqualTo("contractorId", id),
    pageSize = 20,
    mapper = { doc -> doc.toObject(Worker::class.java) }
)

// Load pages
helper.loadNextPage().collect { result -> ... }
```

### 3. Query Deduplication
```kotlin
// Located: data/cache/QueryOptimizer.kt
// Prevents duplicate queries within 500ms window
queryOptimizer.executeWithDedup(
    queryKey = "workers_$contractorId",
    query = firestore.collection("workers").whereEqualTo("contractorId", id),
    mapper = { it.toObject(Worker::class.java) }
)
```

### 4. Cache-First Strategy
```kotlin
// All queries try cache first, then server
val snapshot = try {
    query.get(Source.CACHE).await()
} catch (e: Exception) {
    query.get(Source.SERVER).await()
}
```

---

## 📍 Location Tracking System

### Architecture: ON-DEMAND ONLY (No Continuous Tracking)

```
┌─────────────────┐     ┌──────────────────┐     ┌─────────────────┐
│    MANAGER      │     │    FIRESTORE     │     │    WORKER       │
│                 │     │                  │     │                 │
│ Click "Track"   │────▶│tracking_triggers │────▶│ Receives trigger│
│                 │     │   /{workerId}    │     │                 │
│                 │     │                  │     │ Fetches GPS     │
│ Observes        │◀────│ live_tracking    │◀────│ Uploads location│
│ location        │     │   /{workerId}    │     │ (30 sec interval)│
│                 │     │                  │     │                 │
│ 3 min timeout   │     │ AUTO DELETE      │     │ Session ends    │
└─────────────────┘     └──────────────────┘     └─────────────────┘
```

### Key Files:
- `OnDemandLocationManager.kt` - Main location orchestrator
- `BackgroundLocationService.kt` - Foreground service (NO tracking)
- `LocationProvider.kt` - GPS fetching

### Firestore Writes:
- **Session**: Max 6 writes per 3-min session (30 sec intervals)
- **Daily Max**: ~12 sessions × 6 writes = 72 writes/worker/day
- **Document**: Single overwrite (not append)

---

## 🔐 Security Rules (Development)

### Firestore Rules
```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /{document=**} {
      allow read, write: if true;  // ⚠️ DEV ONLY
    }
  }
}
```

### Storage Rules
```javascript
rules_version = '2';
service firebase.storage {
  match /b/{bucket}/o {
    match /{allPaths=**} {
      allow read, write: if true;  // ⚠️ DEV ONLY
    }
  }
}
```

### Production Rules (TODO)
```javascript
// Replace with authenticated rules before production
allow read, write: if request.auth != null;
```

---

## 📁 Key Files Reference

### Dependency Injection
| File | Purpose |
|------|---------|
| `di/AppModule.kt` | All Hilt providers (Firestore, Auth, Repositories) |

### Repositories (Data Layer)
| File | Purpose |
|------|---------|
| `WorkerRepositoryImpl.kt` | Worker CRUD, OTP verification |
| `AttendanceRepositoryImpl.kt` | Check-in/out, attendance history |
| `CompanionRepositoryImpl.kt` | Companion check-in/out with photos |
| `ProjectRepositoryImpl.kt` | Project management |
| `ChatRepositoryImpl.kt` | Messaging system |

### ViewModels (Presentation Layer)
| File | Purpose |
|------|---------|
| `DashboardViewModel.kt` | Manager dashboard |
| `CompanionViewModel.kt` | Worker/Companion home |
| `AttendanceViewModel.kt` | Attendance management |

### Cache & Optimization
| File | Purpose |
|------|---------|
| `QueryOptimizer.kt` | Query batching & deduplication |
| `PaginationHelper.kt` | Cursor-based pagination |
| `CacheManager.kt` | In-memory caching |
| `CompanionDataCache.kt` | Pre-rendered companion data |

---

## 🧪 Testing

### Run Unit Tests
```bash
./gradlew test
```

### Key Test Files
- `AttendanceClassificationTest.kt` - Full/Half day logic
- `AttendanceIdempotencyTest.kt` - Duplicate prevention
- `OnDemandLocationTrackingTest.kt` - Location system
- `CompanionViewModelTest.kt` - Check-in/out flow

---

## 🚀 Build Commands

```bash
# Debug build
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew assembleDebug

# Release build
./gradlew assembleRelease

# Run tests
./gradlew test

# Clean build
./gradlew clean assembleDebug
```

---

## 📊 Performance Benchmarks

| Operation | Target | Actual |
|-----------|--------|--------|
| App startup | < 2s | ~1.5s |
| Dashboard load | < 1s | ~800ms (cached) |
| Check-in flow | < 3s | ~2s (with photo) |
| Location fetch | < 5s | ~2-3s |
| Message send | < 500ms | ~300ms |

---

## 🔧 Configuration Files

### local.properties (Required)
```properties
GOOGLE_WEB_CLIENT_ID=your-web-client-id.apps.googleusercontent.com
MAPS_API_KEY=your-google-maps-api-key
```

### google-services.json
Place in `app/` folder. Download from Firebase Console.

---

## ⚠️ Common Issues & Fixes

| Issue | Cause | Fix |
|-------|-------|-----|
| "Web Client ID not configured" | Missing local.properties | Add GOOGLE_WEB_CLIENT_ID |
| Google Sign-In fails | Provider not enabled | Enable in Firebase Console → Auth |
| Firestore permission denied | Rules not deployed | Deploy rules via Console |
| Location not updating | GPS disabled | Check device GPS settings |
| Photo upload fails (412) | Storage bucket issue | Re-link bucket in Firebase Console |

---

## 📞 Support

For questions about this codebase:
1. Check inline code comments (extensive documentation)
2. Review test files for expected behavior
3. Check `android.util.Log` tags in Logcat

**Key Log Tags:**
- `CompanionVM` - Companion ViewModel flow
- `CompanionRepo` - Repository operations
- `OnDemandLocationMgr` - Location tracking
- `BackgroundLocationSvc` - Foreground service

---

## 🔔 Notification System Architecture

### Overview
The notification system supports **BOTH** user types with real-time popups and badge counts:
- **Managers**: Firebase Auth users - receive OTP requests & chat notifications
- **Companions**: OTP-authenticated workers - receive chat notifications only

### Architecture Diagram
```
┌─────────────────────────────────────────────────────────────────────────┐
│                        NOTIFICATION FLOW                                 │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                          │
│  ┌──────────────────┐      ┌──────────────────┐      ┌───────────────┐  │
│  │   FIRESTORE      │      │  NOTIFICATION    │      │    UI LAYER   │  │
│  │                  │      │   MANAGERS       │      │               │  │
│  │ users/{userId}   │─────▶│                  │─────▶│ Popup Overlay │  │
│  │   globalChatUnread│     │ ChatNotification │      │ Badge Count   │  │
│  │   projectChatsUnread│   │ Manager          │      │ TopBar Icons  │  │
│  │                  │      │                  │      │               │  │
│  │ otp_requests/    │─────▶│ OtpNotification  │─────▶│ OTP Popup     │  │
│  │                  │      │ QueueManager     │      │               │  │
│  └──────────────────┘      └──────────────────┘      └───────────────┘  │
│                                                                          │
└─────────────────────────────────────────────────────────────────────────┘
```

### Key Files
| File | Purpose | User Type |
|------|---------|-----------|
| `ChatNotificationManager.kt` | Chat popups & unread badges | Both |
| `OtpNotificationQueueManager.kt` | OTP request notifications | Manager only |
| `ChatNotificationPopup.kt` | UI popup component | Both |
| `UnreadBadge.kt` | Badge count component | Both |

### Scalability Design (Millions of Users)

#### 1. Efficient Firestore Listeners
```kotlin
// ONE listener per user - not per chat
unreadListener = firestore.collection("users")
    .document(userId)  // Single document
    .addSnapshotListener { snapshot, error ->
        // Unread counts aggregated server-side
        val globalUnread = snapshot.getLong("globalChatUnread")
        val projectUnread = snapshot.get("projectChatsUnread") as Map<String, Long>
    }
```

#### 2. Server-Side Aggregation (Cloud Functions)
```javascript
// Firebase Cloud Function - updates unread counts atomically
exports.onNewMessage = functions.firestore
    .document('global_chat_messages/{messageId}')
    .onCreate(async (snap, context) => {
        // Increment unread count for all users EXCEPT sender
        // Uses batch writes for efficiency
    });
```

#### 3. In-Memory Queue (No Database Writes)
```kotlin
// Notifications queue in memory - no Firestore writes for UI state
private val notificationQueue = mutableListOf<ChatNotification>()
private val shownNotificationIds = ConcurrentHashMap<String, Long>()
```

#### 4. Automatic Deduplication
```kotlin
// Prevents showing same notification twice within 60s
val lastShown = shownNotificationIds[notification.messageId]
if (lastShown != null && System.currentTimeMillis() - lastShown < 60_000) {
    return  // Skip duplicate
}
```

### Firestore Schema for Notifications

```
users/{userId}
├── globalChatUnread: number          // Count of unread global chat messages
├── projectChatsUnread: {             // Map of project ID → unread count
│     "projectId1": 5,
│     "projectId2": 2
│   }
└── lastNotificationRead: timestamp   // For notification center

otp_requests/{requestId}              // Manager-only
├── workerId: string
├── workerName: string
├── requestType: "check_in" | "check_out"
├── timestamp: timestamp
├── status: "pending" | "approved" | "rejected"
└── managerId: string                 // Who should see this
```

### Adding Notification Support to New Features

1. **Update unread counts in Cloud Functions** (server-side)
2. **Listen to existing user document** (no new listeners needed)
3. **Use existing UI components** (`UnreadBadge`, `ChatNotificationPopup`)

### Performance Metrics
| Metric | Target | Design Choice |
|--------|--------|---------------|
| Listeners per user | 1-2 | Single user document listener |
| Firestore reads/notification | 0 | In-memory queue |
| Popup display latency | <100ms | StateFlow + Compose |
| Badge update latency | <500ms | Real-time listener |

---

## 🔄 Session Management

### Dual Authentication System
```
┌─────────────────────────────────────────────────────────────────┐
│                     AUTH FLOW DECISION                           │
├─────────────────────────────────────────────────────────────────┤
│                                                                  │
│  App Start → Check Firebase Auth → If logged in → MANAGER flow  │
│                    ↓                                             │
│              If not logged in                                    │
│                    ↓                                             │
│         Check CompanionSessionManager                            │
│                    ↓                                             │
│         If workerId exists → COMPANION flow                      │
│                    ↓                                             │
│         Otherwise → Login Screen                                 │
│                                                                  │
└─────────────────────────────────────────────────────────────────┘
```

### Key Session Classes
| Class | Purpose | Storage |
|-------|---------|---------|
| `FirebaseAuth` | Manager authentication | Firebase |
| `CompanionSessionManager` | Worker OTP session | SharedPreferences |
| `ChatContainerManager` | Unified session context | In-memory StateFlow |

### Session Initialization (MainActivity.kt)
```kotlin
LaunchedEffect(Unit) {
    // Check Firebase Auth first (managers)
    val firebaseUser = FirebaseAuth.getInstance().currentUser
    if (firebaseUser != null) {
        otpQueueManager.startListening(firebaseUser.uid)
        chatNotificationManager.startListening()
    } else {
        // Check Companion Session (workers)
        val companionId = CompanionSessionManager(context).getWorkerId()
        if (!companionId.isNullOrEmpty()) {
            chatNotificationManager.startListening()
        }
    }
}
```

---

## 📱 Modularity Guidelines

### Adding New Features
1. **Domain Model** → `domain/model/NewFeature.kt`
2. **Repository Interface** → `domain/repository/NewFeatureRepository.kt`
3. **Repository Impl** → `data/repository/NewFeatureRepositoryImpl.kt`
4. **Hilt Provider** → Add to `di/AppModule.kt`
5. **ViewModel** → `presentation/ui/newfeature/NewFeatureViewModel.kt`
6. **Screen** → `presentation/ui/newfeature/NewFeatureScreen.kt`

### Code Organization Principle
```
feature/
├── domain/           # Pure Kotlin - no Android deps
│   ├── model/        # Data classes
│   └── repository/   # Interfaces only
├── data/             # Implementation - Android + Firebase
│   ├── repository/   # Repository implementations
│   ├── cache/        # Caching logic
│   └── remote/       # API/Firestore calls
└── presentation/     # UI - Compose + ViewModels
    ├── ui/           # Screens
    └── components/   # Reusable UI
```

---

*Last Updated: January 2026*
