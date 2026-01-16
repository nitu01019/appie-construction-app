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

*Last Updated: January 2026*
