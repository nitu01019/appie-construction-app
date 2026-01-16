[LOCATION_TRACKING_PRD.md](LOCATION_TRACKING_PRD.md)# Product Requirements Document: On-Demand Worker Location Tracking System

## 1. Overview

### Problem Statement
The current location tracking system writes to Firestore continuously, consuming 10,000+ database writes and causing excessive costs. We need an on-demand tracking system that only writes to the database when necessary, while still providing managers with real-time location visibility.

### Solution
Implement a two-tier location system:
- **LIVE TRACKING**: Real-time location updates that overwrite a single document (minimal writes)
- **ATTENDANCE PROOF**: Event-based snapshots stored permanently (check-in/check-out only)

## 2. User Roles
- **Worker (Companion)**: Field worker whose location is tracked
- **Manager**: Supervisor who monitors worker locations on-demand

## 3. Core Features

### 3.1 Background Location Collection (Worker Side)

**Trigger**: When worker opens the companion dashboard

**Behavior**:
- Start collecting device GPS location in the background
- Location permission must be granted by worker (consent dialog already implemented)
- Location updates continuously while dashboard is open
- **Important**: Location is NOT written to database at this stage

**Technical Requirements**:
- Use device's native location services
- Update frequency: Every 10-30 seconds (configurable)
- Store location temporarily in device memory only

### 3.2 Check-In Process

**Trigger**: Worker clicks "Check-In" button

**Actions (in sequence)**:
1. Capture worker's photo
2. Get current GPS location (already being tracked in background)
3. Record timestamp
4. Submit all data to Firestore as a single write (attendance event)
5. Show success notification to worker

**Database Write**:
```
Collection: attendance_events
Document: {workerId}_{timestamp}
Fields:
  - workerId
  - timestamp
  - location: {lat, lng}
  - photo_url
  - event_type: "check_in"
```

**Write Count**: 1 write per check-in

### 3.3 Check-Out Process

**Trigger**: Worker clicks "Check-Out" button

#### Step 1: Project Selection (Bottom Sheet)
- Bottom sheet opens from bottom of screen
- Shows list of projects the worker is assigned to
- Worker selects the project they are currently working on
- This determines where all the checkout data will be saved
- **Important**: If worker is assigned to multiple projects, they MUST select which project this checkout is for

#### Step 2: Worker Data Entry (Dialogue Box)
- After project selection, dialogue box appears
- Worker enters today's worker count data:
  - Number of male workers
  - Number of female workers
  - Any other worker categories (if applicable)
- This data will be submitted to the SELECTED PROJECT
- **Note**: This worker data system is already implemented - do not modify

#### Step 3: Photo Capture
- Camera opens automatically
- Worker takes checkout photo
- Photo is captured and prepared for submission

#### Step 4: Location Capture
- Get current GPS location (already being tracked in background)
- Location is captured at the exact moment of checkout

#### Step 5: Final Submission
- Worker clicks "Submit" button
- All data submitted together in a single transaction:
  - Checkout photo
  - GPS location
  - Timestamp
  - Worker count data (male/female/others)
  - Selected project ID

**Database Write**:
```
Collection: attendance_events
Document: {workerId}_{timestamp}
Fields:
  - workerId
  - projectId (selected project)
  - timestamp
  - location: {lat, lng}
  - photo_url
  - event_type: "check_out"
  - worker_data: {
      male_workers: X,
      female_workers: Y,
      other_categories: {...}
    }
  - total_worker_count: (calculated sum)
```

#### Step 6: Manager Notification
- Send notification to manager of the selected project
- Notification content:
  - "{Worker Name} checked out"
  - "Location: {Address or coordinates}"
  - "Today's Workers: {Total Count} (Male: X, Female: Y)"
- Click notification to see full details

**Write Count**: 1 write per check-out (all data in single transaction)

**UI Flow Summary**:
1. Click "Check-Out" → Bottom sheet opens (project selection)
2. Select project → Dialogue box opens (worker data entry)
3. Enter worker counts → Camera opens (photo capture)
4. Take photo → Location captured automatically
5. Click "Submit" → Everything sent to selected project
6. Success message → Manager receives notification

### 3.4 On-Demand Live Location (Manager Side)

#### 3.4.1 Manager Interface

**UI Component**: "Location" icon/button in manager dashboard

**Display**:
- List of all active workers (those who have checked in but not checked out)
- Each worker shows:
  - Name
  - Last known location timestamp
  - "Track Location" button
  - Location status indicator (idle/fetching/active)

#### 3.4.2 Location Request Flow

**Trigger**: Manager clicks "Track Location" button for a specific worker

**Step-by-Step Process**:

1. **Manager clicks button**
   - Button shows "Fetching Location..." state
   - Send trigger signal to worker's device via push notification or real-time listener

2. **Worker device receives trigger**
   - Worker's app receives location request signal
   - Immediately get current GPS coordinates with HIGH ACCURACY
   - Send location to temporary live tracking document

3. **Location sent to manager**
   - Worker's location written to temporary document:
   ```
   Collection: live_tracking
   Document: {workerId}
   Fields:
     - workerId
     - location: {lat, lng}
     - accuracy: (in meters)
     - timestamp
     - expiresAt: (timestamp + 3 minutes)
   ```
   - This document gets **overwritten** each time (same document ID)

4. **Manager sees location on map**
   - GPS coordinates (latitude, longitude) are rendered on interactive map
   - Map displays worker's EXACT current location with precise marker
   - Show marker with worker's name and timestamp
   - Map should auto-center on worker's location
   - Update location in real-time as worker moves (marker updates position)

**CRITICAL REQUIREMENT - Map Accuracy**:
- GPS coordinates must be translated to exact map position
- Use high-accuracy location mode on worker's device
- Map should show the precise point where worker is standing
- Marker should update smoothly as worker moves
- Display accuracy radius if GPS accuracy is lower than 20 meters

**Write Count**: 1 write per location request (overwrites same document)

### 3.5 Auto-Timeout Mechanism

**Time Limit**: Manager can track location for maximum 2.5-3 minutes per session

**Behavior**:

**Option A - Manager closes location page**:
- Stop sending location requests immediately
- Clear the live_tracking document for that worker
- Worker's device stops sending location updates

**Option B - 3-minute timeout expires**:
- Automatically stop tracking
- Show notification to manager: "Tracking session expired. Click to track again."
- Clear the live_tracking document
- Worker's device stops sending location updates

**Important**: If manager closes and reopens, it counts as a NEW tracking session (resets 3-minute timer)

## 4. Technical Architecture

### 4.1 Database Structure

**Firestore Collections**:
```
1. attendance_events (permanent storage)
   - Purpose: Check-in/check-out records with photos
   - Write frequency: 2 writes per day per worker (check-in + check-out)
   
2. live_tracking (temporary storage)
   - Purpose: Real-time location during active tracking
   - Write frequency: Only when manager requests + overwrites same doc
   - Auto-delete: Use Firestore TTL or cleanup function for expired docs

3. tracking_triggers (signaling)
   - Purpose: Send location request signal from manager to worker
   - Write frequency: Only when manager clicks "Track Location"
   - Worker listens to this collection for their workerId
```

### 4.2 Communication Flow

**Manager → Worker Communication**:
- Use Firestore real-time listeners OR Firebase Cloud Messaging (FCM)
- Manager writes to `tracking_triggers/{workerId}` with request
- Worker's app listens to their document and responds with location

**Worker → Manager Communication**:
- Worker writes location to `live_tracking/{workerId}` (overwrites)
- Manager listens to this document for real-time updates

## 5. Database Write Optimization

### Current Problem
- Continuous writes: 10,000+ per day
- Excessive cost and quota consumption

### New Solution Write Count

**Per worker per day**:
- Check-in: 1 write
- Check-out: 1 write
- Live tracking requests: ~5-10 writes (manager-initiated, overwrites)
- **Total**: ~12 writes per worker per day

**For 100 workers**:
- Old system: 10,000+ writes
- New system: ~1,200 writes
- **Savings: 88% reduction**

## 6. User Flows

### 6.1 Worker Daily Flow
1. Open companion dashboard → Background location starts
2. Arrive at work site → Click "Check-In" → Photo + location saved
3. Work throughout the day → Location tracked in background (NOT saved)
4. Manager may request location 2-3 times → Respond automatically
5. Finish work → Click "Check-Out" → Photo + location saved
6. Close dashboard → Location tracking stops

## 7. Implementation Requirements

### Worker App (Companion)

**Must Have**:
- Background location permission and tracking
- HIGH ACCURACY GPS mode - use fine location, not coarse
- Real-time listener for tracking triggers
- Automatic location response when triggered with precise coordinates
- Photo capture for check-in/check-out
- Network handling (offline queue if needed)

### Manager Dashboard

**Must Have**:
- "Location" icon in dashboard navigation
- Click location icon → Shows list of active workers
- Click on specific worker → Shows "Track Location" button
- Real-time map display (Google Maps or Mapbox)
- Accurate coordinate-to-map translation - GPS coordinates must render at EXACT position
- Map should use satellite or hybrid view option for better context
- Smooth marker updates as worker moves
- 3-minute session timer with auto-stop
- Loading states ("Fetching Location...")
- Display GPS accuracy indicator (if accuracy > 20m, show warning)

### Backend/Firebase

**Must Have**:
- Firestore security rules to prevent unauthorized access
- Auto-cleanup for expired live_tracking documents
- Cloud function to handle timeout cleanup (optional)
- FCM setup for push notifications (if using FCM instead of listeners)
- Store GPS accuracy metadata with location data

## 8. Security & Privacy

### Location Permissions
- Worker must grant location permission (consent dialog)
- Clear explanation: "Location is used for check-in/check-out and when manager requests your location"

### Data Access
- Managers can only see their assigned workers
- Workers can only write their own location data
- Firestore security rules enforce role-based access

### Data Retention
- Attendance events: Kept permanently (compliance)
- Live tracking data: Auto-deleted after 3 minutes
- Location history: Only check-in/check-out stored, not continuous trail

## 9. Edge Cases & Error Handling

### Worker's Phone Issues
- **No GPS signal**: Show error to manager "Worker location unavailable"
- **App closed**: Cannot respond to tracking request, show "Worker offline"
- **Network issues**: Queue location update, send when reconnected

### Manager Side Issues
- **Multiple managers tracking same worker**: Allow (each gets own session)
- **Manager forgets to close page**: Auto-timeout after 3 minutes
- **Network issues**: Show "Connection lost" and retry

## 10. Success Metrics

### Database Efficiency
- **Target**: <2,000 writes per day for 100 workers
- **Current**: 10,000+ writes per day
- **Success**: 80%+ reduction achieved

### User Experience
- Manager gets location within 5 seconds of request
- Worker doesn't notice performance impact
- No battery drain complaints

### Reliability
- 95%+ success rate for location requests
- <5% failed location fetches

## 11. Future Enhancements (Out of Scope for V1)
- Route history/playback for completed shifts
- Geofencing alerts (worker enters/leaves site)
- Batch location requests (track all workers at once)
- Location accuracy indicator
- Worker movement analytics

## 12. Implementation Priority

### Phase 1 (Critical)
- Background location tracking for workers
- On-demand location request system
- 3-minute auto-timeout
- Check-in/check-out with photo + location

### Phase 2 (Important)
- Manager UI polish (loading states, error messages)
- Offline handling
- Auto-cleanup for expired documents

### Phase 3 (Nice to Have)
- Multiple worker tracking
- Location history visualization
- Performance monitoring dashboard
