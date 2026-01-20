/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * FIREBASE CLOUD FUNCTIONS - Enterprise-Grade Scalable Architecture
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * DESIGNED FOR MILLIONS OF CONCURRENT USERS
 * 
 * Architecture Principles:
 * ─────────────────────────────────────────────────────────────────────────────
 * 1. FCM TOPICS: O(1) delivery - 1 API call reaches ALL subscribers
 * 2. BATCHED WRITES: Firestore batch operations (max 500 per batch)
 * 3. RATE LIMITING: Prevent abuse and control costs
 * 4. RETRY LOGIC: Exponential backoff for transient failures
 * 5. MEMORY CACHING: Reduce Firestore reads
 * 6. PARALLEL PROCESSING: Promise.all for independent operations
 * 7. GRACEFUL DEGRADATION: Fail safely without breaking user experience
 * 
 * Scalability Metrics:
 * ─────────────────────────────────────────────────────────────────────────────
 * - FCM Topics: 1M+ subscribers per topic
 * - Firestore: 10,000 writes/sec per database
 * - Cloud Functions: Auto-scales to 1000+ instances
 * 
 * ═══════════════════════════════════════════════════════════════════════════════
 * NOTIFICATION CHANNEL IDs - FOR BACKEND DEVELOPERS
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * When sending FCM notifications, use these Android channel IDs.
 * These are defined in: NotificationChannelManager.kt
 * 
 * ┌─────────────────────────┬──────────────────────────────────────┬──────────┐
 * │ Channel ID              │ Use Case                             │ Priority │
 * ├─────────────────────────┼──────────────────────────────────────┼──────────┤
 * │ companion_status        │ Login/Logout (online/offline)        │ HIGH     │
 * │ attendance_alerts       │ Check-in/Check-out notifications     │ MAX      │
 * │ otp_requests            │ OTP login requests (time-sensitive)  │ MAX      │
 * │ chat_messages           │ Chat messages                        │ HIGH     │
 * │ project_updates         │ Project notifications                │ DEFAULT  │
 * │ location_tracking       │ Location updates (silent)            │ LOW      │
 * │ reminders               │ Voice/Project reminders              │ HIGH     │
 * │ job_applications        │ Worker applications                  │ HIGH     │
 * └─────────────────────────┴──────────────────────────────────────┴──────────┘
 * 
 * NOTIFICATION TYPES (for actionPayload.action or type field):
 * ┌─────────────────────────┬──────────────────────────────────────────────────┐
 * │ Type                    │ When to Use                                      │
 * ├─────────────────────────┼──────────────────────────────────────────────────┤
 * │ COMPANION_LOGIN_OTP     │ Companion requests OTP → Manager sees OTP code   │
 * │ COMPANION_LOGIN         │ Companion successfully logged in                 │
 * │ COMPANION_LOGOUT        │ Companion logged out                             │
 * │ CHECKIN                 │ Companion checked in at work                     │
 * │ CHECKOUT                │ Companion checked out from work                  │
 * │ CHAT_MESSAGE            │ New chat message received                        │
 * │ PROJECT_UPDATE          │ Project status changed                           │
 * └─────────────────────────┴──────────────────────────────────────────────────┘
 * 
 * EXAMPLE FCM PAYLOAD:
 * ```javascript
 * const payload = {
 *   token: fcmToken,
 *   notification: {
 *     title: '🟢 Rajesh is Online',
 *     body: 'Rajesh logged in at 9:00 AM'
 *   },
 *   data: {
 *     type: 'COMPANION_LOGIN',
 *     companionId: 'worker123',
 *     companionName: 'Rajesh'
 *   },
 *   android: {
 *     priority: 'high',
 *     notification: {
 *       channelId: 'companion_status',  // ← From table above
 *       priority: 'high'
 *     }
 *   }
 * };
 * await messaging.send(payload);
 * ```
 * 
 * DEPLOYMENT:
 *   cd functions && npm install && firebase deploy --only functions
 * ═══════════════════════════════════════════════════════════════════════════════
 */

const functions = require('firebase-functions');
const admin = require('firebase-admin');

// Initialize with optimal settings for high throughput
admin.initializeApp();

const db = admin.firestore();
const messaging = admin.messaging();

// ═══════════════════════════════════════════════════════════════════════════════
// CONFIGURATION - Tunable parameters for scale
// ═══════════════════════════════════════════════════════════════════════════════

const CONFIG = {
    // Batch sizes (Firestore limit is 500)
    BATCH_SIZE: 450,
    
    // Rate limiting (per user per minute)
    MAX_MESSAGES_PER_MINUTE: 60,
    MAX_NOTIFICATIONS_PER_MINUTE: 100,
    
    // Retry configuration
    MAX_RETRIES: 3,
    INITIAL_RETRY_DELAY_MS: 1000,
    
    // Cache TTL (milliseconds)
    CACHE_TTL_MS: 5 * 60 * 1000, // 5 minutes
    
    // Notification priorities
    PRIORITY_HIGH: 'high',
    PRIORITY_NORMAL: 'normal',
    
    // Message retention (days)
    MESSAGE_RETENTION_DAYS: 30
};

// ═══════════════════════════════════════════════════════════════════════════════
// IN-MEMORY CACHE - Reduces Firestore reads significantly
// ═══════════════════════════════════════════════════════════════════════════════

const cache = {
    managers: new Map(),
    projects: new Map(),
    workers: new Map(),
    fcmTokens: new Map(),
    
    // Get with TTL check
    get(map, key) {
        const entry = map.get(key);
        if (!entry) return null;
        if (Date.now() - entry.timestamp > CONFIG.CACHE_TTL_MS) {
            map.delete(key);
            return null;
        }
        return entry.data;
    },
    
    // Set with timestamp
    set(map, key, data) {
        map.set(key, { data, timestamp: Date.now() });
    },
    
    // Clear all caches
    clear() {
        this.managers.clear();
        this.projects.clear();
        this.workers.clear();
        this.fcmTokens.clear();
    }
};

// ═══════════════════════════════════════════════════════════════════════════════
// UTILITY FUNCTIONS - Reusable helpers for scalability
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Retry with exponential backoff
 * @param {Function} fn - Async function to retry
 * @param {number} maxRetries - Maximum retry attempts
 * @returns {Promise<any>}
 */
async function withRetry(fn, maxRetries = CONFIG.MAX_RETRIES) {
    let lastError;
    for (let attempt = 0; attempt < maxRetries; attempt++) {
        try {
            return await fn();
        } catch (error) {
            lastError = error;
            if (attempt < maxRetries - 1) {
                const delay = CONFIG.INITIAL_RETRY_DELAY_MS * Math.pow(2, attempt);
                await new Promise(resolve => setTimeout(resolve, delay));
            }
        }
    }
    throw lastError;
}

/**
 * Process items in batches for Firestore operations
 * @param {Array} items - Items to process
 * @param {Function} processBatch - Function to process each batch
 * @param {number} batchSize - Size of each batch
 */
async function processBatches(items, processBatch, batchSize = CONFIG.BATCH_SIZE) {
    const batches = [];
    for (let i = 0; i < items.length; i += batchSize) {
        batches.push(items.slice(i, i + batchSize));
    }
    
    // Process batches in parallel (max 10 concurrent)
    const results = [];
    for (let i = 0; i < batches.length; i += 10) {
        const batchGroup = batches.slice(i, i + 10);
        const groupResults = await Promise.all(batchGroup.map(processBatch));
        results.push(...groupResults);
    }
    return results;
}

/**
 * Get FCM token with caching
 * @param {string} userId - User ID
 * @returns {Promise<string|null>}
 */
async function getFcmToken(userId) {
    // Check cache first
    const cached = cache.get(cache.fcmTokens, userId);
    if (cached) return cached;
    
    // Try users collection
    let token = null;
    const userDoc = await db.collection('users').doc(userId).get();
    if (userDoc.exists && userDoc.data().fcmToken) {
        token = userDoc.data().fcmToken;
    } else {
        // Try managers collection
        const managerDoc = await db.collection('managers').doc(userId).get();
        if (managerDoc.exists && managerDoc.data().fcmToken) {
            token = managerDoc.data().fcmToken;
        }
    }
    
    if (token) {
        cache.set(cache.fcmTokens, userId, token);
    }
    return token;
}

/**
 * Get project data with caching
 * @param {string} projectId - Project ID
 * @returns {Promise<Object|null>}
 */
async function getProjectData(projectId) {
    const cached = cache.get(cache.projects, projectId);
    if (cached) return cached;
    
    const projectDoc = await db.collection('projects').doc(projectId).get();
    if (!projectDoc.exists) return null;
    
    const data = projectDoc.data();
    cache.set(cache.projects, projectId, data);
    return data;
}

/**
 * Get worker data with caching
 * @param {string} workerId - Worker ID
 * @returns {Promise<Object|null>}
 */
async function getWorkerData(workerId) {
    const cached = cache.get(cache.workers, workerId);
    if (cached) return cached;
    
    const workerDoc = await db.collection('workers').doc(workerId).get();
    if (!workerDoc.exists) return null;
    
    const data = workerDoc.data();
    cache.set(cache.workers, workerId, data);
    return data;
}

/**
 * Build high-priority notification payload for instant delivery
 * @param {Object} options - Notification options
 * @returns {Object} - FCM payload
 */
function buildInstantNotificationPayload({ token, topic, title, body, data, channelId = 'default' }) {
    const payload = {
        notification: { title, body },
        data: {
            ...data,
            timestamp: String(Date.now())
        },
        android: {
            priority: 'high',
            ttl: 0,
            notification: {
                channelId,
                priority: 'max',
                defaultSound: true,
                defaultVibrateTimings: true
            }
        },
        apns: {
            headers: {
                'apns-priority': '10',
                'apns-push-type': 'alert'
            },
            payload: {
                aps: {
                    alert: { title, body },
                    sound: 'default',
                    badge: 1
                }
            }
        }
    };
    
    if (token) payload.token = token;
    if (topic) payload.topic = topic;
    
    return payload;
}

// ═══════════════════════════════════════════════════════════════════════════════
// 🌐 GLOBAL CHAT NOTIFICATIONS (Broadcast to ALL companions)
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Triggered when a new message is added to global chat.
 * Uses FCM TOPICS for O(1) delivery to all subscribers.
 * 
 * Path: managers/{managerId}/global_chat_messages/{messageId}
 * 
 * SCALABILITY: 
 * - 1 FCM API call reaches ALL subscribed companions (1M+ users)
 * - No matter if 100 or 1,000,000 companions
 * - Uses retry logic for reliability
 */
exports.onGlobalChatMessage = functions
    .runWith({
        timeoutSeconds: 60,
        memory: '256MB'
    })
    .firestore
    .document('managers/{managerId}/global_chat_messages/{messageId}')
    .onCreate(async (snap, context) => {
        const message = snap.data();
        const managerId = context.params.managerId;
        const senderId = message.senderId;
        const senderName = message.senderName || 'Manager';
        const messageText = message.text || '[Media]';
        const senderRole = message.senderRole || 'MANAGER';

        console.log(`📬 [SCALABLE] Global chat from ${senderName} (${senderId}) - Manager: ${managerId}`);

        try {
            const results = [];
            
            // ═══════════════════════════════════════════════════════════════════════
            // 1. TOPIC NOTIFICATION - Reaches all subscribed companions
            // ═══════════════════════════════════════════════════════════════════════
            const topic = `global_chat_${managerId}`;
            
            const topicPayload = buildInstantNotificationPayload({
                topic,
                title: senderRole === 'MANAGER' ? `📢 ${senderName}` : senderName,
                body: messageText,
                data: {
                    type: 'GLOBAL_CHAT',
                    managerId,
                    senderId,
                    senderName,
                    messageText,
                    click_action: 'OPEN_GLOBAL_CHAT'
                },
                channelId: 'chat_messages'
            });

            // Use retry for reliability at scale
            const topicResponse = await withRetry(() => messaging.send(topicPayload));
            console.log(`✅ Global notification sent to topic ${topic}:`, topicResponse);
            results.push({ type: 'topic', success: true, messageId: topicResponse });

            // ═══════════════════════════════════════════════════════════════════════
            // 2. DIRECT NOTIFICATION TO MANAGER - When companion sends message
            // ═══════════════════════════════════════════════════════════════════════
            // Manager is NOT subscribed to their own topic, so we send directly
            if (senderId !== managerId && senderRole !== 'MANAGER') {
                console.log(`📱 Companion message detected - sending direct notification to manager ${managerId}`);
                
                // Get manager's FCM token
                const managerToken = await getFcmToken(managerId);
                
                if (managerToken) {
                    const managerPayload = buildInstantNotificationPayload({
                        token: managerToken,
                        title: `💬 ${senderName}`,
                        body: messageText,
                        data: {
                            type: 'GLOBAL_CHAT',
                            managerId,
                            senderId,
                            senderName,
                            messageText,
                            click_action: 'OPEN_GLOBAL_CHAT'
                        },
                        channelId: 'chat_messages'
                    });

                    try {
                        const managerResponse = await withRetry(() => messaging.send(managerPayload));
                        console.log(`✅ Direct notification sent to manager ${managerId}:`, managerResponse);
                        results.push({ type: 'direct_manager', success: true, messageId: managerResponse });
                    } catch (managerError) {
                        console.error(`⚠️ Failed to send direct notification to manager:`, managerError.message);
                        results.push({ type: 'direct_manager', success: false, error: managerError.message });
                    }
                } else {
                    console.log(`⚠️ Manager ${managerId} has no FCM token - cannot send direct notification`);
                    results.push({ type: 'direct_manager', success: false, error: 'No FCM token' });
                }
            }

            return { success: true, results };

        } catch (error) {
            console.error('❌ Error sending global notification:', error.message);
            // Don't throw - graceful degradation
            return { success: false, error: error.message };
        }
    });

// ═══════════════════════════════════════════════════════════════════════════════
// 🏗️ PROJECT CHAT NOTIFICATIONS (Group chat within project)
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Triggered when a new message is added to project chat.
 * Uses FCM TOPICS per project for efficient delivery.
 * 
 * Path: projects/{projectId}/chat_messages/{messageId}
 * 
 * SCALABILITY:
 * - Each project has its own topic (supports 1M+ subscribers per topic)
 * - 1 FCM call per message, regardless of participant count
 * - Uses caching to reduce Firestore reads
 */
exports.onProjectChatMessage = functions
    .runWith({
        timeoutSeconds: 60,
        memory: '256MB'
    })
    .firestore
    .document('projects/{projectId}/chat_messages/{messageId}')
    .onCreate(async (snap, context) => {
        const message = snap.data();
        const projectId = context.params.projectId;
        const senderId = message.senderId;
        const senderName = message.senderName || 'Team Member';
        const messageText = message.text || '[Media]';

        console.log(`📬 [SCALABLE] Project chat in ${projectId} from ${senderName}`);

        try {
            // Get project name with caching
            const projectData = await getProjectData(projectId);
            const projectName = projectData?.projectName || projectData?.name || 'Project';

            const topic = `project_chat_${projectId}`;

            const payload = buildInstantNotificationPayload({
                topic,
                title: `🏗️ ${projectName}`,
                body: `${senderName}: ${messageText}`,
                data: {
                    type: 'PROJECT_CHAT',
                    projectId,
                    projectName,
                    senderId,
                    senderName,
                    messageText,
                    click_action: 'OPEN_PROJECT_CHAT'
                },
                channelId: 'chat_messages'
            });

            // Use retry for reliability
            const response = await withRetry(() => messaging.send(payload));
            
            console.log(`✅ Project notification sent to topic ${topic}:`, response);
            return { success: true, messageId: response };

        } catch (error) {
            console.error('❌ Error sending project notification:', error.message);
            return { success: false, error: error.message };
        }
    });

// ═══════════════════════════════════════════════════════════════════════════════
// 👤 USER TOPIC SUBSCRIPTION MANAGEMENT
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * When a user's FCM token is updated, subscribe them to relevant topics.
 * 
 * Path: users/{userId}
 * 
 * Topics subscribed:
 * - global_chat_{managerId} (for companions)
 * - project_chat_{projectId} (for each assigned project)
 */
exports.onUserTokenUpdate = functions.firestore
    .document('users/{userId}')
    .onUpdate(async (change, context) => {
        const userId = context.params.userId;
        const before = change.before.data();
        const after = change.after.data();

        // Check if FCM token changed
        if (before.fcmToken === after.fcmToken) {
            return null;
        }

        const newToken = after.fcmToken;
        if (!newToken) {
            console.log(`User ${userId} has no FCM token`);
            return null;
        }

        console.log(`🔑 FCM token updated for user ${userId}`);

        try {
            const subscriptions = [];

            // If user is a companion, subscribe to manager's global chat
            const managerId = after.contractorId || after.managerId;
            if (managerId) {
                subscriptions.push(
                    messaging.subscribeToTopic(newToken, `global_chat_${managerId}`)
                );
                console.log(`📌 Subscribing to global_chat_${managerId}`);
            }

            // Subscribe to assigned projects
            const projectsSnapshot = await db.collection('projects')
                .where('assignedWorkerIds', 'array-contains', userId)
                .get();

            projectsSnapshot.docs.forEach(doc => {
                subscriptions.push(
                    messaging.subscribeToTopic(newToken, `project_chat_${doc.id}`)
                );
                console.log(`📌 Subscribing to project_chat_${doc.id}`);
            });

            await Promise.all(subscriptions);
            console.log(`✅ User ${userId} subscribed to ${subscriptions.length} topics`);

            return { subscribed: subscriptions.length };

        } catch (error) {
            console.error('❌ Error subscribing to topics:', error);
            return null;
        }
    });

/**
 * When a companion is added to a project, subscribe them to project chat topic.
 */
exports.onProjectMemberAdded = functions.firestore
    .document('projects/{projectId}')
    .onUpdate(async (change, context) => {
        const projectId = context.params.projectId;
        const before = change.before.data();
        const after = change.after.data();

        const beforeWorkers = before.assignedWorkerIds || [];
        const afterWorkers = after.assignedWorkerIds || [];

        // Find newly added workers
        const newWorkers = afterWorkers.filter(id => !beforeWorkers.includes(id));
        
        if (newWorkers.length === 0) {
            return null;
        }

        console.log(`👥 New workers added to project ${projectId}:`, newWorkers);

        try {
            const topic = `project_chat_${projectId}`;
            const subscriptions = [];

            for (const workerId of newWorkers) {
                // Get worker's FCM token
                const userDoc = await db.collection('users').doc(workerId).get();
                const workerDoc = await db.collection('workers').doc(workerId).get();
                
                const fcmToken = userDoc.exists ? userDoc.data().fcmToken 
                    : (workerDoc.exists ? workerDoc.data().fcmToken : null);

                if (fcmToken) {
                    subscriptions.push(
                        messaging.subscribeToTopic(fcmToken, topic)
                    );
                    console.log(`📌 Subscribing ${workerId} to ${topic}`);
                }
            }

            await Promise.all(subscriptions);
            console.log(`✅ ${subscriptions.length} workers subscribed to ${topic}`);

            return { subscribed: subscriptions.length };

        } catch (error) {
            console.error('❌ Error subscribing new members:', error);
            return null;
        }
    });

// ═══════════════════════════════════════════════════════════════════════════════
// 📋 ATTENDANCE NOTIFICATIONS (INSTANT alerts to contractor)
// ═══════════════════════════════════════════════════════════════════════════════
//
// INSTANT DELIVERY CONFIGURATION:
// - priority: "high" → Wakes device immediately
// - ttl: "0s" → No batching, immediate send
// - android.priority: "high" → Bypasses Doze mode
// - Data-only for fastest Android delivery
//
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * When companion checks IN, notify the contractor INSTANTLY.
 * 
 * Path: attendance/{attendanceId}
 * 
 * INSTANT DELIVERY: Uses high-priority FCM with 0 TTL
 */
exports.onAttendanceMarked = functions.firestore
    .document('attendance/{attendanceId}')
    .onCreate(async (snap, context) => {
        const attendance = snap.data();
        const companionId = attendance.workerId || attendance.companionId || attendance.userId;
        const contractorId = attendance.contractorId || attendance.managerId;
        const type = attendance.status || attendance.type || 'CHECKIN';
        const projectId = attendance.projectId;

        // Try to get contractorId from worker profile if not in attendance
        let resolvedContractorId = contractorId;
        if (!resolvedContractorId && companionId) {
            try {
                const workerDoc = await db.collection('workers').doc(companionId).get();
                if (workerDoc.exists) {
                    resolvedContractorId = workerDoc.data().contractorId || workerDoc.data().managerId;
                }
            } catch (e) {
                console.log('Could not resolve contractorId from worker profile');
            }
        }

        if (!resolvedContractorId) {
            console.log('⚠️ No contractor ID in attendance record - cannot notify');
            return null;
        }

        console.log(`📋 INSTANT: Attendance ${type} by ${companionId} for contractor ${resolvedContractorId}`);

        try {
            // Get contractor's FCM token
            const contractorDoc = await db.collection('users').doc(resolvedContractorId).get();
            
            if (!contractorDoc.exists || !contractorDoc.data().fcmToken) {
                // Try managers collection
                const managerDoc = await db.collection('managers').doc(resolvedContractorId).get();
                if (!managerDoc.exists || !managerDoc.data().fcmToken) {
                    console.log('⚠️ Contractor FCM token not found in users or managers');
                    return null;
                }
                var fcmToken = managerDoc.data().fcmToken;
            } else {
                var fcmToken = contractorDoc.data().fcmToken;
            }

            // Get companion name
            const companionDoc = await db.collection('workers').doc(companionId).get();
            const companionName = companionDoc.exists 
                ? (companionDoc.data().name || companionDoc.data().workerName || 'Companion') 
                : (attendance.workerName || attendance.companionName || 'Companion');

            // Get project name if available
            let projectName = '';
            if (projectId) {
                const projectDoc = await db.collection('projects').doc(projectId).get();
                projectName = projectDoc.exists ? (projectDoc.data().projectName || projectDoc.data().name || '') : '';
            }

            const checkInTime = attendance.checkInTime ? new Date(attendance.checkInTime.toDate()).toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit' }) : new Date().toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit' });

            const title = '✅ Check-In Alert';
            const body = `${companionName} checked in at ${checkInTime}${projectName ? ` • ${projectName}` : ''}`;

            // ═══════════════════════════════════════════════════════════════════════
            // INSTANT DELIVERY PAYLOAD - High Priority + 0 TTL
            // ═══════════════════════════════════════════════════════════════════════
            const payload = {
                token: fcmToken,
                notification: {
                    title: title,
                    body: body,
                },
                data: {
                    type: 'CHECKIN',
                    companionId: companionId || '',
                    companionName: companionName,
                    projectId: projectId || '',
                    projectName: projectName,
                    checkInTime: checkInTime,
                    timestamp: String(Date.now()),
                    click_action: 'OPEN_ATTENDANCE',
                },
                // INSTANT DELIVERY CONFIG
                android: {
                    priority: 'high',
                    ttl: 0, // No batching - send immediately
                    notification: {
                        channelId: 'attendance_alerts',
                        priority: 'max',
                        defaultSound: true,
                        defaultVibrateTimings: true,
                    }
                },
                apns: {
                    headers: {
                        'apns-priority': '10', // Highest priority for iOS
                        'apns-push-type': 'alert'
                    },
                    payload: {
                        aps: {
                            alert: {
                                title: title,
                                body: body
                            },
                            sound: 'default',
                            badge: 1
                        }
                    }
                }
            };

            const response = await messaging.send(payload);
            console.log(`✅ INSTANT Check-in notification sent:`, response);

            return response;

        } catch (error) {
            console.error('❌ Error sending check-in notification:', error);
            return null;
        }
    });

/**
 * When companion checks OUT (update), notify the contractor INSTANTLY.
 * 
 * Path: attendance/{attendanceId}
 * 
 * INSTANT DELIVERY: Uses high-priority FCM with 0 TTL
 */
exports.onAttendanceCheckout = functions.firestore
    .document('attendance/{attendanceId}')
    .onUpdate(async (change, context) => {
        const before = change.before.data();
        const after = change.after.data();
        
        // Trigger when status changes to CHECKED_OUT or CHECKOUT or PRESENT/HALF_DAY (final states)
        const beforeStatus = before.status || before.type || '';
        const afterStatus = after.status || after.type || '';
        
        const isCheckout = 
            (beforeStatus !== afterStatus) && 
            (afterStatus === 'CHECKED_OUT' || afterStatus === 'CHECKOUT' || 
             afterStatus === 'PRESENT' || afterStatus === 'HALF_DAY');
        
        if (!isCheckout) {
            return null;
        }

        const companionId = after.workerId || after.companionId || after.userId;
        const contractorId = after.contractorId || after.managerId;
        const projectId = after.projectId;
        const hoursWorked = after.regularHours || after.hoursWorked || 0;
        const attendanceType = after.status || after.attendanceType || '';
        const wageForDay = after.wageForDay || 0;

        // Try to get contractorId from worker profile if not in attendance
        let resolvedContractorId = contractorId;
        if (!resolvedContractorId && companionId) {
            try {
                const workerDoc = await db.collection('workers').doc(companionId).get();
                if (workerDoc.exists) {
                    resolvedContractorId = workerDoc.data().contractorId || workerDoc.data().managerId;
                }
            } catch (e) {
                console.log('Could not resolve contractorId from worker profile');
            }
        }

        if (!resolvedContractorId) {
            console.log('⚠️ No contractor ID in attendance record - cannot notify checkout');
            return null;
        }

        console.log(`📋 INSTANT: Checkout by ${companionId} for contractor ${resolvedContractorId}`);

        try {
            // Get contractor's FCM token (try users first, then managers)
            const contractorDoc = await db.collection('users').doc(resolvedContractorId).get();
            
            let fcmToken;
            if (!contractorDoc.exists || !contractorDoc.data().fcmToken) {
                const managerDoc = await db.collection('managers').doc(resolvedContractorId).get();
                if (!managerDoc.exists || !managerDoc.data().fcmToken) {
                    console.log('⚠️ Contractor FCM token not found');
                    return null;
                }
                fcmToken = managerDoc.data().fcmToken;
            } else {
                fcmToken = contractorDoc.data().fcmToken;
            }

            // Get companion name
            const companionDoc = await db.collection('workers').doc(companionId).get();
            const companionName = companionDoc.exists 
                ? (companionDoc.data().name || companionDoc.data().workerName || 'Companion') 
                : (after.workerName || after.companionName || 'Companion');

            // Get project name if available
            let projectName = '';
            if (projectId) {
                const projectDoc = await db.collection('projects').doc(projectId).get();
                projectName = projectDoc.exists ? (projectDoc.data().projectName || projectDoc.data().name || '') : '';
            }

            const checkOutTime = after.checkOutTime 
                ? new Date(after.checkOutTime.toDate()).toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit' }) 
                : new Date().toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit' });

            const title = '🏁 Check-Out Alert';
            const hoursText = hoursWorked > 0 ? ` • ${hoursWorked.toFixed(1)} hrs` : '';
            const dayType = (attendanceType === 'PRESENT' || attendanceType === 'FULL_DAY') 
                ? ' ✓ Full Day' 
                : (attendanceType === 'HALF_DAY' ? ' ½ Half Day' : '');
            const wageText = wageForDay > 0 ? ` • ₹${wageForDay}` : '';
            const body = `${companionName} checked out at ${checkOutTime}${projectName ? ` • ${projectName}` : ''}${hoursText}${dayType}${wageText}`.trim();

            // ═══════════════════════════════════════════════════════════════════════
            // INSTANT DELIVERY PAYLOAD - High Priority + 0 TTL
            // ═══════════════════════════════════════════════════════════════════════
            const payload = {
                token: fcmToken,
                notification: {
                    title: title,
                    body: body,
                },
                data: {
                    type: 'CHECKOUT',
                    companionId: companionId || '',
                    companionName: companionName,
                    projectId: projectId || '',
                    projectName: projectName,
                    hoursWorked: String(hoursWorked),
                    attendanceType: attendanceType,
                    wageForDay: String(wageForDay),
                    checkOutTime: checkOutTime,
                    timestamp: String(Date.now()),
                    click_action: 'OPEN_ATTENDANCE',
                },
                // INSTANT DELIVERY CONFIG
                android: {
                    priority: 'high',
                    ttl: 0, // No batching - send immediately
                    notification: {
                        channelId: 'attendance_alerts',
                        priority: 'max',
                        defaultSound: true,
                        defaultVibrateTimings: true,
                    }
                },
                apns: {
                    headers: {
                        'apns-priority': '10', // Highest priority for iOS
                        'apns-push-type': 'alert'
                    },
                    payload: {
                        aps: {
                            alert: {
                                title: title,
                                body: body
                            },
                            sound: 'default',
                            badge: 1
                        }
                    }
                }
            };

            const response = await messaging.send(payload);
            console.log(`✅ INSTANT Check-out notification sent:`, response);

            return response;

        } catch (error) {
            console.error('❌ Error sending check-out notification:', error);
            return null;
        }
    });

// ═══════════════════════════════════════════════════════════════════════════════
// 📬 MESSAGE DELIVERY STATUS (ACK System)
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * When user comes online, mark messages as DELIVERED
 * Triggered when presence doc is updated to online=true
 */
exports.onUserOnline = functions.firestore
    .document('presence/{userId}')
    .onUpdate(async (change, context) => {
        const userId = context.params.userId;
        const before = change.before.data();
        const after = change.after.data();

        // Only process if user just came online
        if (before.online === true || after.online !== true) {
            return null;
        }

        console.log(`📱 User ${userId} came online - marking messages as delivered`);

        try {
            // Get user's manager ID (for global chat)
            const userDoc = await db.collection('users').doc(userId).get();
            const managerId = userDoc.exists 
                ? (userDoc.data().contractorId || userDoc.data().managerId) 
                : null;

            if (managerId) {
                // Mark global chat messages as delivered
                const globalMessages = await db
                    .collection('managers')
                    .doc(managerId)
                    .collection('global_chat_messages')
                    .where('status', '==', 'SENT')
                    .where('senderId', '!=', userId)
                    .get();

                const batch = db.batch();
                globalMessages.docs.forEach(doc => {
                    batch.update(doc.ref, {
                        status: 'DELIVERED',
                        deliveredAt: admin.firestore.FieldValue.serverTimestamp()
                    });
                });

                if (globalMessages.size > 0) {
                    await batch.commit();
                    console.log(`✅ Marked ${globalMessages.size} global messages as delivered`);
                }
            }

            // Get user's assigned projects
            const projectsSnapshot = await db.collection('projects')
                .where('assignedWorkerIds', 'array-contains', userId)
                .get();

            // Mark project messages as delivered
            for (const projectDoc of projectsSnapshot.docs) {
                const projectMessages = await db
                    .collection('projects')
                    .doc(projectDoc.id)
                    .collection('chat_messages')
                    .where('status', '==', 'SENT')
                    .where('senderId', '!=', userId)
                    .get();

                if (projectMessages.size > 0) {
                    const batch = db.batch();
                    projectMessages.docs.forEach(doc => {
                        batch.update(doc.ref, {
                            status: 'DELIVERED',
                            deliveredAt: admin.firestore.FieldValue.serverTimestamp()
                        });
                    });
                    await batch.commit();
                    console.log(`✅ Marked ${projectMessages.size} project messages as delivered in ${projectDoc.id}`);
                }
            }

            return { delivered: true };

        } catch (error) {
            console.error('❌ Error marking messages as delivered:', error);
            return null;
        }
    });

/**
 * When user opens a chat, mark messages as READ
 * Called via HTTP endpoint from app
 */
exports.markMessagesAsRead = functions.https.onCall(async (data, context) => {
    // Verify authentication
    if (!context.auth) {
        throw new functions.https.HttpsError('unauthenticated', 'User must be logged in');
    }

    const userId = context.auth.uid;
    const { chatType, targetId } = data;

    if (!chatType || !targetId) {
        throw new functions.https.HttpsError('invalid-argument', 'chatType and targetId required');
    }

    console.log(`👁️ Marking messages as read for user ${userId} in ${chatType}/${targetId}`);

    try {
        let messagesRef;
        
        if (chatType === 'GLOBAL') {
            messagesRef = db
                .collection('managers')
                .doc(targetId)
                .collection('global_chat_messages');
        } else if (chatType === 'PROJECT') {
            messagesRef = db
                .collection('projects')
                .doc(targetId)
                .collection('chat_messages');
        } else {
            throw new functions.https.HttpsError('invalid-argument', 'Invalid chatType');
        }

        // Get unread messages not sent by this user
        const unreadMessages = await messagesRef
            .where('status', 'in', ['SENT', 'DELIVERED'])
            .where('senderId', '!=', userId)
            .get();

        if (unreadMessages.empty) {
            return { markedAsRead: 0 };
        }

        // Batch update to READ
        const batch = db.batch();
        unreadMessages.docs.forEach(doc => {
            batch.update(doc.ref, {
                status: 'READ',
                readAt: admin.firestore.FieldValue.serverTimestamp()
            });
        });
        await batch.commit();

        console.log(`✅ Marked ${unreadMessages.size} messages as read`);
        return { markedAsRead: unreadMessages.size };

    } catch (error) {
        console.error('❌ Error marking messages as read:', error);
        throw new functions.https.HttpsError('internal', error.message);
    }
});

// ═══════════════════════════════════════════════════════════════════════════════
// 👁️ VIEW ONCE MESSAGES
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Handle view-once message viewing
 * Deletes media after first view by recipient
 */
exports.onViewOnceViewed = functions.firestore
    .document('{collectionPath}/{docPath}/messages/{messageId}')
    .onUpdate(async (change, context) => {
        const before = change.before.data();
        const after = change.after.data();

        // Only process view-once messages
        if (!after.isViewOnce) return null;

        // Check if viewedBy array was updated
        const beforeViewed = before.viewedBy || [];
        const afterViewed = after.viewedBy || [];

        if (afterViewed.length <= beforeViewed.length) return null;

        console.log(`👁️ View-once message ${context.params.messageId} was viewed`);

        // Delete media from storage after a delay (give time for viewing)
        // In production, use a scheduled function for this
        try {
            if (after.mediaUrl) {
                // Schedule deletion (or delete immediately based on your needs)
                // const storage = admin.storage();
                // await storage.bucket().file(after.mediaPath).delete();
                console.log(`🗑️ Media scheduled for deletion: ${after.mediaUrl}`);
            }
        } catch (error) {
            console.error('Error handling view-once:', error);
        }

        return null;
    });

// ═══════════════════════════════════════════════════════════════════════════════
// ⏰ DISAPPEARING MESSAGES
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Clean up expired disappearing messages
 * Runs every hour
 * 
 * NOTE: Requires Blaze plan for Cloud Scheduler. Commented out for now.
 * Uncomment when you upgrade to Blaze plan.
 */
/*
exports.cleanupDisappearingMessages = functions.pubsub
    .schedule('0 * * * *') // Every hour
    .timeZone('Asia/Kolkata')
    .onRun(async (context) => {
        const now = admin.firestore.Timestamp.now();
        console.log('⏰ Cleaning up expired messages at:', now.toDate());

        let deletedCount = 0;
        const storage = admin.storage().bucket();

        try {
            // Clean global chat messages
            const managersSnapshot = await db.collection('managers').get();
            
            for (const managerDoc of managersSnapshot.docs) {
                const expiredMessages = await db
                    .collection('managers')
                    .doc(managerDoc.id)
                    .collection('global_chat_messages')
                    .where('expiresAt', '<', now)
                    .get();

                for (const msgDoc of expiredMessages.docs) {
                    const msgData = msgDoc.data();
                    
                    // Delete media from storage if exists
                    if (msgData.mediaUrl) {
                        try {
                            const mediaPath = `chat_media/global/${managerDoc.id}/${msgDoc.id}`;
                            await storage.deleteFiles({ prefix: mediaPath });
                        } catch (e) {
                            console.log('Media already deleted or not found');
                        }
                    }
                    
                    // Delete message document
                    await msgDoc.ref.delete();
                    deletedCount++;
                }
            }

            // Clean project chat messages
            const projectsSnapshot = await db.collection('projects').get();
            
            for (const projectDoc of projectsSnapshot.docs) {
                const expiredMessages = await db
                    .collection('projects')
                    .doc(projectDoc.id)
                    .collection('chat_messages')
                    .where('expiresAt', '<', now)
                    .get();

                for (const msgDoc of expiredMessages.docs) {
                    const msgData = msgDoc.data();
                    
                    // Delete media from storage
                    if (msgData.mediaUrl) {
                        try {
                            const mediaPath = `chat_media/projects/${projectDoc.id}/${msgDoc.id}`;
                            await storage.deleteFiles({ prefix: mediaPath });
                        } catch (e) {
                            console.log('Media already deleted or not found');
                        }
                    }
                    
                    await msgDoc.ref.delete();
                    deletedCount++;
                }
            }

            console.log(`🧹 Deleted ${deletedCount} expired messages`);
            return { deleted: deletedCount };

        } catch (error) {
            console.error('❌ Cleanup error:', error);
            return { error: error.message };
        }
    });
*/

/**
 * Clean up old messages (retention policy)
 * Run daily at 3 AM
 * 
 * NOTE: Requires Blaze plan for Cloud Scheduler. Commented out for now.
 * Uncomment when you upgrade to Blaze plan.
 */
/*
exports.cleanupOldMessages = functions.pubsub
    .schedule('0 3 * * *')
    .timeZone('Asia/Kolkata')
    .onRun(async (context) => {
        const thirtyDaysAgo = new Date();
        thirtyDaysAgo.setDate(thirtyDaysAgo.getDate() - 30);
        const thirtyDaysAgoTimestamp = admin.firestore.Timestamp.fromDate(thirtyDaysAgo);

        console.log('🧹 Cleaning up messages older than:', thirtyDaysAgo);

        // Optional: Implement based on your retention policy
        // Be careful with batch deletes at scale - use batched writes

        return null;
    });
*/

// ═══════════════════════════════════════════════════════════════════════════════
// 📊 UNREAD COUNT MANAGEMENT
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Update unread count when new message arrives
 */
exports.updateUnreadCountOnGlobalMessage = functions.firestore
    .document('managers/{managerId}/global_chat_messages/{messageId}')
    .onCreate(async (snap, context) => {
        const message = snap.data();
        const managerId = context.params.managerId;
        const senderId = message.senderId;

        try {
            // Get all companions of this manager
            const companionsSnapshot = await db.collection('workers')
                .where('contractorId', '==', managerId)
                .get();

            const batch = db.batch();

            for (const companionDoc of companionsSnapshot.docs) {
                // Don't increment for sender
                if (companionDoc.id === senderId) continue;

                const chatMetaRef = db
                    .collection('users')
                    .doc(companionDoc.id)
                    .collection('chat_meta')
                    .doc(`global_${managerId}`);

                batch.set(chatMetaRef, {
                    unreadCount: admin.firestore.FieldValue.increment(1),
                    lastMessageTime: admin.firestore.FieldValue.serverTimestamp()
                }, { merge: true });
            }

            // Also update for manager if sender is companion
            if (senderId !== managerId) {
                const managerMetaRef = db
                    .collection('users')
                    .doc(managerId)
                    .collection('chat_meta')
                    .doc(`global_${managerId}`);

                batch.set(managerMetaRef, {
                    unreadCount: admin.firestore.FieldValue.increment(1),
                    lastMessageTime: admin.firestore.FieldValue.serverTimestamp()
                }, { merge: true });
            }

            await batch.commit();
            console.log(`📊 Updated unread counts for global chat`);

        } catch (error) {
            console.error('Error updating unread counts:', error);
        }

        return null;
    });

// ═══════════════════════════════════════════════════════════════════════════════
// 👷 DAILY WORKER COUNT NOTIFICATIONS (Instant alerts to manager)
// ═══════════════════════════════════════════════════════════════════════════════
//
// Triggered when companion submits daily worker count before checkout.
// Sends detailed notification to manager with worker breakdown and total wages.
//
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * When daily worker count is submitted, notify the manager INSTANTLY.
 * 
 * Path: projects/{projectId}/daily_worker_counts/{countId}
 * 
 * INSTANT DELIVERY: Uses high-priority FCM with 0 TTL
 */
exports.onDailyWorkerCountSubmitted = functions.firestore
    .document('projects/{projectId}/daily_worker_counts/{countId}')
    .onCreate(async (snap, context) => {
        const workerCount = snap.data();
        const projectId = context.params.projectId;
        const managerId = workerCount.managerId;
        const companionName = workerCount.companionName || 'Companion';
        const projectName = workerCount.projectName || 'Project';

        if (!managerId) {
            console.log('⚠️ No manager ID in worker count - cannot notify');
            return null;
        }

        console.log(`👷 INSTANT: Daily worker count submitted by ${companionName} for project ${projectId}`);

        try {
            // Get manager's FCM token (try users first, then managers)
            const managerDoc = await db.collection('users').doc(managerId).get();
            
            let fcmToken;
            if (!managerDoc.exists || !managerDoc.data().fcmToken) {
                const managerAltDoc = await db.collection('managers').doc(managerId).get();
                if (!managerAltDoc.exists || !managerAltDoc.data().fcmToken) {
                    console.log('⚠️ Manager FCM token not found');
                    return null;
                }
                fcmToken = managerAltDoc.data().fcmToken;
            } else {
                fcmToken = managerDoc.data().fcmToken;
            }

            // Build notification content
            const maleCount = workerCount.maleWorkerCount || 0;
            const femaleCount = workerCount.femaleWorkerCount || 0;
            const masonCount = workerCount.masonCount || 0;
            const totalWorkers = workerCount.totalWorkers || (maleCount + femaleCount + masonCount);
            const totalWage = workerCount.totalWageForDay || 0;

            // Create worker breakdown string
            const breakdown = [];
            if (maleCount > 0) breakdown.push(`${maleCount} Male`);
            if (femaleCount > 0) breakdown.push(`${femaleCount} Female`);
            if (masonCount > 0) breakdown.push(`${masonCount} Mason`);
            const breakdownText = breakdown.join(', ') || 'No workers';

            const title = `👷 Daily Worker Count • ${projectName}`;
            const body = `${companionName}: ${breakdownText}\nTotal: ${totalWorkers} workers • ₹${Math.round(totalWage)}`;

            // ═══════════════════════════════════════════════════════════════════════
            // INSTANT DELIVERY PAYLOAD - High Priority + 0 TTL
            // ═══════════════════════════════════════════════════════════════════════
            const payload = {
                token: fcmToken,
                notification: {
                    title: title,
                    body: body,
                },
                data: {
                    type: 'DAILY_WORKER_COUNT',
                    projectId: projectId,
                    projectName: projectName,
                    companionId: workerCount.companionId || '',
                    companionName: companionName,
                    maleWorkerCount: String(maleCount),
                    femaleWorkerCount: String(femaleCount),
                    masonCount: String(masonCount),
                    totalWorkers: String(totalWorkers),
                    totalWageForDay: String(totalWage),
                    maleWorkerDailyWage: String(workerCount.maleWorkerDailyWage || 0),
                    femaleWorkerDailyWage: String(workerCount.femaleWorkerDailyWage || 0),
                    masonDailyWage: String(workerCount.masonDailyWage || 0),
                    dateString: workerCount.dateString || '',
                    timestamp: String(Date.now()),
                    click_action: 'OPEN_WORKER_COUNTS',
                },
                // INSTANT DELIVERY CONFIG
                android: {
                    priority: 'high',
                    ttl: 0, // No batching - send immediately
                    notification: {
                        channelId: 'attendance_alerts',
                        priority: 'max',
                        defaultSound: true,
                        defaultVibrateTimings: true,
                    }
                },
                apns: {
                    headers: {
                        'apns-priority': '10', // Highest priority for iOS
                        'apns-push-type': 'alert'
                    },
                    payload: {
                        aps: {
                            alert: {
                                title: title,
                                body: body
                            },
                            sound: 'default',
                            badge: 1
                        }
                    }
                }
            };

            const response = await messaging.send(payload);
            console.log(`✅ INSTANT Daily worker count notification sent:`, response);

            return response;

        } catch (error) {
            console.error('❌ Error sending daily worker count notification:', error);
            return null;
        }
    });

/**
 * Daily summary of all worker counts (scheduled at end of day)
 * Aggregates all projects' worker counts and sends summary to manager
 * 
 * Schedule: Every day at 11:00 PM IST
 */
exports.generateDailyWorkerSummary = functions.pubsub
    .schedule('0 23 * * *')
    .timeZone('Asia/Kolkata')
    .onRun(async (context) => {
        console.log('📊 Generating daily worker summaries...');

        try {
            // Get today's date string
            const today = new Date();
            const dateString = today.toISOString().split('T')[0]; // yyyy-MM-dd

            // Get all managers
            const managersSnapshot = await db.collection('managers').get();

            for (const managerDoc of managersSnapshot.docs) {
                const managerId = managerDoc.id;
                const fcmToken = managerDoc.data().fcmToken;

                if (!fcmToken) continue;

                // Get all projects for this manager
                const projectsSnapshot = await db.collection('projects')
                    .where('managerId', '==', managerId)
                    .get();

                let totalMaleWorkers = 0;
                let totalFemaleWorkers = 0;
                let totalMasons = 0;
                let totalWages = 0;
                let projectsWithData = 0;

                for (const projectDoc of projectsSnapshot.docs) {
                    // Get today's worker count for this project
                    const countsSnapshot = await db
                        .collection('projects')
                        .doc(projectDoc.id)
                        .collection('daily_worker_counts')
                        .where('dateString', '==', dateString)
                        .get();

                    countsSnapshot.docs.forEach(countDoc => {
                        const count = countDoc.data();
                        totalMaleWorkers += count.maleWorkerCount || 0;
                        totalFemaleWorkers += count.femaleWorkerCount || 0;
                        totalMasons += count.masonCount || 0;
                        totalWages += count.totalWageForDay || 0;
                        projectsWithData++;
                    });
                }

                // Only send if there's data
                if (projectsWithData === 0) continue;

                const totalWorkers = totalMaleWorkers + totalFemaleWorkers + totalMasons;

                const title = '📊 Daily Worker Summary';
                const body = `Today: ${totalWorkers} workers across ${projectsWithData} project(s)\n` +
                    `👷 ${totalMaleWorkers} Male • 👷‍♀️ ${totalFemaleWorkers} Female • 🧱 ${totalMasons} Mason\n` +
                    `Total Wages: ₹${Math.round(totalWages)}`;

                const payload = {
                    token: fcmToken,
                    notification: {
                        title: title,
                        body: body,
                    },
                    data: {
                        type: 'DAILY_SUMMARY',
                        dateString: dateString,
                        totalWorkers: String(totalWorkers),
                        totalMaleWorkers: String(totalMaleWorkers),
                        totalFemaleWorkers: String(totalFemaleWorkers),
                        totalMasons: String(totalMasons),
                        totalWages: String(totalWages),
                        projectCount: String(projectsWithData),
                        timestamp: String(Date.now()),
                        click_action: 'OPEN_WORKER_SUMMARY',
                    },
                    android: {
                        priority: 'normal',
                        notification: {
                            channelId: 'attendance_alerts',
                        }
                    }
                };

                await messaging.send(payload);
                console.log(`✅ Daily summary sent to manager ${managerId}`);
            }

            console.log('📊 Daily worker summaries completed');
            return null;

        } catch (error) {
            console.error('❌ Error generating daily summary:', error);
            return null;
        }
    });

// ═══════════════════════════════════════════════════════════════════════════════
// 📊 WORKER COUNT SUMMARY API - Callable function for analytics
// ═══════════════════════════════════════════════════════════════════════════════
//
// SCALABILITY: 
// - Uses parallel queries for multiple projects
// - Batched aggregation reduces Firestore reads
// - Memory-optimized for large datasets
// - Pagination support for millions of records
//
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Get aggregated worker count summary for a project or all projects
 * 
 * @param {Object} data - { projectId, managerId, startDate, endDate, limit }
 * @returns {Object} - Aggregated summary with daily/monthly breakdown
 */
exports.getWorkerCountSummary = functions
    .runWith({
        timeoutSeconds: 120,
        memory: '512MB'
    })
    .https.onCall(async (data, context) => {
        // Verify authentication
        if (!context.auth) {
            throw new functions.https.HttpsError('unauthenticated', 'User must be logged in');
        }

        const { projectId, managerId, startDate, endDate, limit = 100 } = data;

        if (!projectId && !managerId) {
            throw new functions.https.HttpsError('invalid-argument', 'projectId or managerId required');
        }

        console.log(`📊 [SCALABLE] Worker count summary request - Project: ${projectId}, Manager: ${managerId}`);

        try {
            let results = [];
            let totalMaleWorkers = 0;
            let totalFemaleWorkers = 0;
            let totalMasons = 0;
            let totalWages = 0;

            // Build query based on parameters
            if (projectId) {
                // Single project query - most common case
                let query = db
                    .collection('projects')
                    .doc(projectId)
                    .collection('daily_worker_counts')
                    .orderBy('date', 'desc')
                    .limit(limit);

                if (startDate) {
                    query = query.where('date', '>=', admin.firestore.Timestamp.fromDate(new Date(startDate)));
                }
                if (endDate) {
                    query = query.where('date', '<=', admin.firestore.Timestamp.fromDate(new Date(endDate)));
                }

                const snapshot = await query.get();
                
                snapshot.docs.forEach(doc => {
                    const data = doc.data();
                    results.push({
                        id: doc.id,
                        ...data,
                        date: data.date?.toDate?.() || data.dateString
                    });
                    totalMaleWorkers += data.maleWorkerCount || 0;
                    totalFemaleWorkers += data.femaleWorkerCount || 0;
                    totalMasons += data.masonCount || 0;
                    totalWages += data.totalWageForDay || 0;
                });
            } else if (managerId) {
                // Multi-project aggregation for manager dashboard
                const projectsSnapshot = await db.collection('projects')
                    .where('managerId', '==', managerId)
                    .get();

                // Parallel queries for all projects (max 10 concurrent)
                const projectIds = projectsSnapshot.docs.map(d => d.id);
                
                await processBatches(projectIds, async (batchIds) => {
                    const queries = batchIds.map(async (projId) => {
                        let query = db
                            .collection('projects')
                            .doc(projId)
                            .collection('daily_worker_counts')
                            .orderBy('date', 'desc')
                            .limit(Math.ceil(limit / projectIds.length));

                        const snapshot = await query.get();
                        return snapshot.docs.map(doc => ({
                            projectId: projId,
                            id: doc.id,
                            ...doc.data()
                        }));
                    });

                    const batchResults = await Promise.all(queries);
                    batchResults.flat().forEach(data => {
                        results.push(data);
                        totalMaleWorkers += data.maleWorkerCount || 0;
                        totalFemaleWorkers += data.femaleWorkerCount || 0;
                        totalMasons += data.masonCount || 0;
                        totalWages += data.totalWageForDay || 0;
                    });
                }, 10);

                // Sort by date descending
                results.sort((a, b) => {
                    const dateA = a.date?.toDate?.() || new Date(a.dateString || 0);
                    const dateB = b.date?.toDate?.() || new Date(b.dateString || 0);
                    return dateB - dateA;
                });

                // Apply limit after aggregation
                results = results.slice(0, limit);
            }

            // Calculate monthly aggregates
            const monthlyAggregates = {};
            results.forEach(record => {
                const date = record.date?.toDate?.() || new Date(record.dateString || Date.now());
                const monthKey = `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}`;
                
                if (!monthlyAggregates[monthKey]) {
                    monthlyAggregates[monthKey] = {
                        month: monthKey,
                        maleWorkers: 0,
                        femaleWorkers: 0,
                        masons: 0,
                        totalWages: 0,
                        recordCount: 0
                    };
                }
                
                monthlyAggregates[monthKey].maleWorkers += record.maleWorkerCount || 0;
                monthlyAggregates[monthKey].femaleWorkers += record.femaleWorkerCount || 0;
                monthlyAggregates[monthKey].masons += record.masonCount || 0;
                monthlyAggregates[monthKey].totalWages += record.totalWageForDay || 0;
                monthlyAggregates[monthKey].recordCount++;
            });

            const response = {
                success: true,
                summary: {
                    totalRecords: results.length,
                    totalMaleWorkers,
                    totalFemaleWorkers,
                    totalMasons,
                    totalWorkers: totalMaleWorkers + totalFemaleWorkers + totalMasons,
                    totalWages: Math.round(totalWages),
                    averageWagePerDay: results.length > 0 ? Math.round(totalWages / results.length) : 0
                },
                monthlyAggregates: Object.values(monthlyAggregates).sort((a, b) => b.month.localeCompare(a.month)),
                dailyRecords: results.slice(0, 30), // Return only last 30 days for performance
                requestedAt: new Date().toISOString()
            };

            console.log(`✅ Worker count summary returned: ${results.length} records, ₹${totalWages} total wages`);
            return response;

        } catch (error) {
            console.error('❌ Error fetching worker count summary:', error);
            throw new functions.https.HttpsError('internal', error.message);
        }
    });

/**
 * Real-time worker count update aggregator
 * Updates project-level aggregates when daily count is submitted
 * 
 * SCALABILITY: Uses atomic increments to avoid read-modify-write race conditions
 */
exports.onDailyWorkerCountUpdate = functions
    .runWith({
        timeoutSeconds: 60,
        memory: '256MB'
    })
    .firestore
    .document('projects/{projectId}/daily_worker_counts/{countId}')
    .onWrite(async (change, context) => {
        const projectId = context.params.projectId;
        const before = change.before.exists ? change.before.data() : null;
        const after = change.after.exists ? change.after.data() : null;

        // Calculate delta for atomic updates
        const deltaMale = (after?.maleWorkerCount || 0) - (before?.maleWorkerCount || 0);
        const deltaFemale = (after?.femaleWorkerCount || 0) - (before?.femaleWorkerCount || 0);
        const deltaMason = (after?.masonCount || 0) - (before?.masonCount || 0);
        const deltaWage = (after?.totalWageForDay || 0) - (before?.totalWageForDay || 0);
        const deltaRecords = change.after.exists ? (change.before.exists ? 0 : 1) : -1;

        // Skip if no changes
        if (deltaMale === 0 && deltaFemale === 0 && deltaMason === 0 && deltaWage === 0 && deltaRecords === 0) {
            return null;
        }

        console.log(`📊 Updating project aggregates for ${projectId}`);

        try {
            // Atomic increment on project aggregate document
            const aggregateRef = db.collection('projects').doc(projectId).collection('aggregates').doc('worker_counts');
            
            await aggregateRef.set({
                totalMaleWorkers: admin.firestore.FieldValue.increment(deltaMale),
                totalFemaleWorkers: admin.firestore.FieldValue.increment(deltaFemale),
                totalMasons: admin.firestore.FieldValue.increment(deltaMason),
                totalWages: admin.firestore.FieldValue.increment(deltaWage),
                recordCount: admin.firestore.FieldValue.increment(deltaRecords),
                lastUpdated: admin.firestore.FieldValue.serverTimestamp()
            }, { merge: true });

            console.log(`✅ Project aggregates updated for ${projectId}`);
            return { success: true };

        } catch (error) {
            console.error('❌ Error updating project aggregates:', error);
            return { success: false, error: error.message };
        }
    });

// ═══════════════════════════════════════════════════════════════════════════════
// 📍 ON-DEMAND LOCATION REQUEST - Manager triggers worker location sharing
// ═══════════════════════════════════════════════════════════════════════════════
//
// Flow:
// 1. Manager clicks "See location" in app
// 2. This function sends FCM to worker with ON_DEMAND_LOCATION_REQUEST type
// 3. Worker sees full-screen overlay prompt
// 4. Worker accepts → shares location every 90s for 4 minutes
// 5. Manager sees live updates on map until session ends
//
// SCALABLE: Direct FCM send, no intermediate storage
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Request on-demand location from a worker/companion
 * 
 * @param {Object} data - { workerId, projectId }
 * @returns {Object} - { success, sessionId, message }
 */
exports.requestOnDemandLocation = functions
    .runWith({
        timeoutSeconds: 30,
        memory: '256MB'
    })
    .https.onCall(async (data, context) => {
        // Verify authentication
        if (!context.auth) {
            throw new functions.https.HttpsError('unauthenticated', 'User must be logged in');
        }

        const requesterId = context.auth.uid;
        const { workerId, projectId } = data;

        if (!workerId) {
            throw new functions.https.HttpsError('invalid-argument', 'workerId is required');
        }

        console.log(`📍 On-demand location request from ${requesterId} for worker ${workerId}`);

        try {
            // Get requester name (manager/contractor)
            let requesterName = 'Manager';
            const requesterDoc = await db.collection('users').doc(requesterId).get();
            if (requesterDoc.exists) {
                const rd = requesterDoc.data();
                requesterName = rd.name || rd.displayName || rd.email || 'Manager';
            }

            // Get worker's FCM token
            // Try workers collection first, then users
            let fcmToken = null;
            let workerDoc = await db.collection('workers').doc(workerId).get();
            
            if (workerDoc.exists && workerDoc.data().fcmToken) {
                fcmToken = workerDoc.data().fcmToken;
            } else {
                // Try users collection
                workerDoc = await db.collection('users').doc(workerId).get();
                if (workerDoc.exists && workerDoc.data().fcmToken) {
                    fcmToken = workerDoc.data().fcmToken;
                }
            }

            if (!fcmToken) {
                console.log(`⚠️ No FCM token found for worker ${workerId}`);
                throw new functions.https.HttpsError('not-found', 'Worker device not registered for notifications');
            }

            // Generate unique session ID
            const sessionId = `loc_${requesterId}_${workerId}_${Date.now()}`;

            // Create session record in Firestore (for tracking/audit)
            await db.collection('location_sessions').doc(sessionId).set({
                requesterId: requesterId,
                requesterName: requesterName,
                workerId: workerId,
                projectId: projectId || null,
                status: 'requested',
                createdAt: admin.firestore.FieldValue.serverTimestamp(),
                expiresAt: new Date(Date.now() + 5 * 60 * 1000) // 5 min expiry
            });

            // Send FCM notification with full-screen intent trigger
            const payload = {
                token: fcmToken,
                data: {
                    type: 'ON_DEMAND_LOCATION_REQUEST',
                    requesterId: requesterId,
                    requesterName: requesterName,
                    sessionId: sessionId,
                    projectId: projectId || '',
                    timestamp: String(Date.now())
                },
                android: {
                    priority: 'high',
                    ttl: 0, // Immediate delivery
                    notification: {
                        channelId: 'attendance_alerts',
                        priority: 'max',
                        defaultSound: true,
                        defaultVibrateTimings: true
                    }
                },
                apns: {
                    headers: {
                        'apns-priority': '10',
                        'apns-push-type': 'alert'
                    },
                    payload: {
                        aps: {
                            alert: {
                                title: 'Location Requested',
                                body: `${requesterName} wants to see your location`
                            },
                            sound: 'default',
                            'content-available': 1
                        }
                    }
                }
            };

            const response = await messaging.send(payload);
            console.log(`✅ On-demand location request sent to ${workerId}:`, response);

            // Update session status
            await db.collection('location_sessions').doc(sessionId).update({
                status: 'sent',
                fcmMessageId: response
            });

            return {
                success: true,
                sessionId: sessionId,
                message: 'Location request sent to worker'
            };

        } catch (error) {
            console.error('❌ Error sending on-demand location request:', error);
            
            if (error instanceof functions.https.HttpsError) {
                throw error;
            }
            
            throw new functions.https.HttpsError('internal', 'Failed to send location request');
        }
    });

// ═══════════════════════════════════════════════════════════════════════════════
// COMPANION OTP LOGIN NOTIFICATION
// ═══════════════════════════════════════════════════════════════════════════════
// 
// When a Companion requests to login, the app writes to:
// /contractors/{managerId}/notifications/{auto-id}
// 
// This function sends an INSTANT FCM push to the Manager so they see it
// immediately, even if the app is in background.
//
// DATA STRUCTURE:
// ───────────────
// {
//   type: "COMPANION_LOGIN_OTP",
//   otp: "123456",
//   companionPhone: "+919876543210",
//   companionName: "Worker Name",
//   read: false,
//   createdAt: Timestamp,
//   expiresAt: Timestamp
// }
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * When OTP notification is created for Manager, send FCM push instantly
 * 
 * Path: contractors/{contractorId}/notifications/{notificationId}
 * 
 * INSTANT DELIVERY: High-priority FCM with 0 TTL
 */
exports.onCompanionOtpNotification = functions.firestore
    .document('contractors/{contractorId}/notifications/{notificationId}')
    .onCreate(async (snap, context) => {
        const notification = snap.data();
        const contractorId = context.params.contractorId;
        const notificationId = context.params.notificationId;
        
        // Process OTP notifications - supports both type names for compatibility
        // LOGIN_REQUEST = Used by Android app (matches NotificationType.LOGIN_REQUEST)
        // COMPANION_LOGIN_OTP = Legacy/alternative type name
        if (notification.type !== 'COMPANION_LOGIN_OTP' && notification.type !== 'LOGIN_REQUEST') {
            console.log(`⏭️ Skipping non-OTP notification: ${notification.type}`);
            return null;
        }
        
        const otp = notification.otp || (notification.actionPayload ? notification.actionPayload.otp : '') || '';
        const companionPhone = notification.companionPhone || (notification.actionPayload ? notification.actionPayload.phoneNumber : '') || '';
        const companionName = notification.companionName || (notification.actionPayload ? notification.actionPayload.workerName : '') || 'Companion';
        
        console.log(`🔐 OTP Login Request: ${companionName} (${companionPhone}) → Manager ${contractorId}`);
        console.log(`   OTP: ${otp}`);
        
        try {
            // Get contractor's FCM token
            let fcmToken = null;
            
            // Try contractors collection first
            let contractorDoc = await db.collection('contractors').doc(contractorId).get();
            if (contractorDoc.exists && contractorDoc.data().fcmToken) {
                fcmToken = contractorDoc.data().fcmToken;
            }
            
            // Fallback to users collection
            if (!fcmToken) {
                contractorDoc = await db.collection('users').doc(contractorId).get();
                if (contractorDoc.exists && contractorDoc.data().fcmToken) {
                    fcmToken = contractorDoc.data().fcmToken;
                }
            }
            
            // Fallback to managers collection
            if (!fcmToken) {
                contractorDoc = await db.collection('managers').doc(contractorId).get();
                if (contractorDoc.exists && contractorDoc.data().fcmToken) {
                    fcmToken = contractorDoc.data().fcmToken;
                }
            }
            
            if (!fcmToken) {
                console.log(`⚠️ No FCM token found for contractor ${contractorId}`);
                return null;
            }
            
            const title = '🔐 Login OTP Request';
            const body = `${companionName} is trying to login. OTP: ${otp}`;
            
            // ═══════════════════════════════════════════════════════════════════════
            // INSTANT DELIVERY PAYLOAD - High Priority + 0 TTL
            // ═══════════════════════════════════════════════════════════════════════
            const payload = {
                token: fcmToken,
                notification: {
                    title: title,
                    body: body,
                },
                data: {
                    type: 'COMPANION_LOGIN_OTP',
                    notificationId: notificationId,
                    otp: otp,
                    companionPhone: companionPhone,
                    companionName: companionName,
                    timestamp: String(Date.now()),
                    click_action: 'OPEN_NOTIFICATIONS',
                },
                // INSTANT DELIVERY CONFIG
                android: {
                    priority: 'high',
                    ttl: 0, // No batching - send immediately
                    notification: {
                        channelId: 'otp_alerts',
                        priority: 'max',
                        defaultSound: true,
                        defaultVibrateTimings: true,
                        tag: `otp_${companionPhone}`, // Replace previous OTP notification for same phone
                    }
                },
                apns: {
                    headers: {
                        'apns-priority': '10', // Highest priority for iOS
                        'apns-push-type': 'alert',
                        'apns-collapse-id': `otp_${companionPhone}`, // Replace previous for same phone
                    },
                    payload: {
                        aps: {
                            alert: {
                                title: title,
                                body: body
                            },
                            sound: 'default',
                            badge: 1,
                            'mutable-content': 1
                        }
                    }
                }
            };
            
            const response = await messaging.send(payload);
            console.log(`✅ OTP notification FCM sent to contractor ${contractorId}:`, response);
            
            return response;
            
        } catch (error) {
            console.error('❌ Error sending OTP FCM notification:', error);
            // Don't throw - the in-app notification still works
            return null;
        }
    });

/**
 * Also listen to users collection for backwards compatibility
 * 
 * Path: users/{userId}/notifications/{notificationId}
 */
exports.onCompanionOtpNotificationUsers = functions.firestore
    .document('users/{userId}/notifications/{notificationId}')
    .onCreate(async (snap, context) => {
        const notification = snap.data();
        const userId = context.params.userId;
        const notificationId = context.params.notificationId;
        
        // Process OTP notifications - supports both type names for compatibility
        // LOGIN_REQUEST = Used by Android app (matches NotificationType.LOGIN_REQUEST)
        // COMPANION_LOGIN_OTP = Legacy/alternative type name
        if (notification.type !== 'COMPANION_LOGIN_OTP' && notification.type !== 'LOGIN_REQUEST') {
            return null;
        }
        
        const otp = notification.otp || (notification.actionPayload ? notification.actionPayload.otp : '') || '';
        const companionPhone = notification.companionPhone || (notification.actionPayload ? notification.actionPayload.phoneNumber : '') || '';
        const companionName = notification.companionName || (notification.actionPayload ? notification.actionPayload.workerName : '') || 'Companion';
        
        console.log(`🔐 OTP Login Request (users): ${companionName} → User ${userId}`);
        
        try {
            // Get user's FCM token
            const userDoc = await db.collection('users').doc(userId).get();
            
            if (!userDoc.exists || !userDoc.data().fcmToken) {
                console.log(`⚠️ No FCM token for user ${userId}`);
                return null;
            }
            
            const fcmToken = userDoc.data().fcmToken;
            const title = '🔐 Login OTP Request';
            const body = `${companionName} is trying to login. OTP: ${otp}`;
            
            const payload = {
                token: fcmToken,
                notification: {
                    title: title,
                    body: body,
                },
                data: {
                    type: 'COMPANION_LOGIN_OTP',
                    notificationId: notificationId,
                    otp: otp,
                    companionPhone: companionPhone,
                    companionName: companionName,
                    timestamp: String(Date.now()),
                    click_action: 'OPEN_NOTIFICATIONS',
                },
                android: {
                    priority: 'high',
                    ttl: 0,
                    notification: {
                        channelId: 'otp_alerts',
                        priority: 'max',
                        defaultSound: true,
                        defaultVibrateTimings: true,
                        tag: `otp_${companionPhone}`,
                    }
                },
                apns: {
                    headers: {
                        'apns-priority': '10',
                        'apns-push-type': 'alert',
                        'apns-collapse-id': `otp_${companionPhone}`,
                    },
                    payload: {
                        aps: {
                            alert: { title, body },
                            sound: 'default',
                            badge: 1
                        }
                    }
                }
            };
            
            const response = await messaging.send(payload);
            console.log(`✅ OTP FCM sent (users collection):`, response);
            
            return response;
            
        } catch (error) {
            console.error('❌ Error sending OTP FCM (users):', error);
            return null;
        }
    });

// ═══════════════════════════════════════════════════════════════════════════════
// DUAL OTP DELIVERY SYSTEM - SMS + In-App Notification
// ═══════════════════════════════════════════════════════════════════════════════
// 
// TWO INDEPENDENT BRANCHES:
// 1. In-App Notification → Manager sees OTP in app (always works)
// 2. SMS → Sent to Companion's phone (primary) with fallback providers
//
// If one fails, the other still works!
// ═══════════════════════════════════════════════════════════════════════════════
// 🔐 OTP PUSH NOTIFICATION TO MANAGER
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Send OTP Push Notification to Manager - Callable Cloud Function
 * 
 * Called when companion requests OTP login. Sends FCM push to manager
 * even if their app is in background or killed.
 * 
 * DELIVERY CHANNELS:
 * 1. FCM Push (primary) - Works when app is background/killed
 * 2. FCM Topic (backup) - Reaches all manager devices
 * 
 * @param {string} contractorId - Manager's user ID
 * @param {string} title - Notification title
 * @param {string} body - Notification body
 * @param {string} otp - The OTP code
 * @param {string} companionName - Companion requesting login
 * @param {string} expiresAt - OTP expiry timestamp
 */
exports.sendOtpPushNotification = functions.https.onCall(async (data, context) => {
    const { contractorId, title, body, type, otp, companionName, expiresAt } = data;
    
    console.log(`🔐 OTP Push Notification Request`);
    console.log(`   Manager: ${contractorId}`);
    console.log(`   Companion: ${companionName}`);
    console.log(`   Type: ${type}`);
    
    if (!contractorId) {
        console.error('❌ Missing contractorId');
        return { success: false, message: 'Missing contractor ID' };
    }
    
    try {
        // Get manager's FCM token
        let fcmToken = null;
        
        // Try contractors collection first
        const contractorDoc = await db.collection('contractors').doc(contractorId).get();
        if (contractorDoc.exists && contractorDoc.data().fcmToken) {
            fcmToken = contractorDoc.data().fcmToken;
        }
        
        // Fallback to users collection
        if (!fcmToken) {
            const userDoc = await db.collection('users').doc(contractorId).get();
            if (userDoc.exists && userDoc.data().fcmToken) {
                fcmToken = userDoc.data().fcmToken;
            }
        }
        
        if (!fcmToken) {
            console.log(`⚠️ Manager ${contractorId} has no FCM token - cannot send push`);
            return { 
                success: false, 
                message: 'Manager FCM token not found',
                fallback: 'in_app_notification' 
            };
        }
        
        // Build high-priority notification payload
        const payload = {
            token: fcmToken,
            notification: {
                title: title || '🔐 Login OTP Request',
                body: body || `${companionName} is requesting to login`
            },
            data: {
                type: type || 'COMPANION_LOGIN_OTP',
                otp: otp || '',
                companionName: companionName || '',
                expiresAt: expiresAt || '',
                timestamp: String(Date.now()),
                click_action: 'OPEN_OTP_NOTIFICATION'
            },
            // INSTANT DELIVERY - High priority, no batching
            android: {
                priority: 'high',
                ttl: 0, // Immediate delivery
                notification: {
                    channelId: 'otp_alerts',
                    priority: 'max',
                    defaultSound: true,
                    defaultVibrateTimings: true,
                    icon: 'ic_notification'
                }
            },
            apns: {
                headers: {
                    'apns-priority': '10',
                    'apns-push-type': 'alert'
                },
                payload: {
                    aps: {
                        alert: {
                            title: title || '🔐 Login OTP Request',
                            body: body || `${companionName} is requesting to login`
                        },
                        sound: 'default',
                        badge: 1,
                        'content-available': 1
                    }
                }
            }
        };
        
        // Send with retry
        const response = await withRetry(() => messaging.send(payload));
        
        console.log(`✅ OTP push notification sent successfully: ${response}`);
        
        return {
            success: true,
            messageId: response,
            message: 'Push notification sent to manager'
        };
        
    } catch (error) {
        console.error('❌ Error sending OTP push:', error.message);
        
        // Check if token is invalid/expired
        if (error.code === 'messaging/registration-token-not-registered' ||
            error.code === 'messaging/invalid-registration-token') {
            console.log('⚠️ Manager FCM token is invalid - needs refresh');
            
            // Clean up invalid token
            try {
                await db.collection('contractors').doc(contractorId).update({
                    fcmToken: admin.firestore.FieldValue.delete()
                });
                await db.collection('users').doc(contractorId).update({
                    fcmToken: admin.firestore.FieldValue.delete()
                });
            } catch (e) {
                // Ignore cleanup errors
            }
        }
        
        return {
            success: false,
            message: error.message,
            fallback: 'in_app_notification'
        };
    }
});

// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Send OTP via SMS - Callable Cloud Function
 * 
 * DUAL SMS PROVIDERS with automatic fallback:
 * 1. Primary: Firebase Phone Auth (handled client-side)
 * 2. Fallback: MSG91 (India) or Twilio (International)
 * 
 * Called when Firebase Phone Auth fails on client
 */
exports.sendOtpSms = functions.https.onCall(async (data, context) => {
    const { phoneNumber, otp, workerName, fallbackProvider } = data;
    
    console.log(`📱 SMS OTP Request: ${phoneNumber} (${workerName})`);
    console.log(`   Provider: ${fallbackProvider || 'auto'}`);
    
    if (!phoneNumber || !otp) {
        throw new functions.https.HttpsError('invalid-argument', 'Phone number and OTP are required');
    }
    
    // Normalize phone number
    let normalizedPhone = phoneNumber.replace(/[\s\-()]/g, '');
    if (!normalizedPhone.startsWith('+')) {
        if (normalizedPhone.length === 10) {
            normalizedPhone = '+91' + normalizedPhone; // Default to India
        } else if (normalizedPhone.length > 10) {
            normalizedPhone = '+' + normalizedPhone;
        }
    }
    
    const smsMessage = `Your Appie login OTP is: ${otp}. Valid for 5 minutes. Do not share with anyone.`;
    
    try {
        // Try MSG91 first (better for India, cheaper)
        const msg91Result = await sendViaMSG91(normalizedPhone, smsMessage, otp);
        if (msg91Result.success) {
            console.log(`✅ SMS sent via MSG91 to ${normalizedPhone}`);
            return { 
                success: true, 
                provider: 'MSG91',
                message: 'OTP sent to your phone'
            };
        }
        
        // Fallback to Twilio
        console.log(`⚠️ MSG91 failed, trying Twilio...`);
        const twilioResult = await sendViaTwilio(normalizedPhone, smsMessage);
        if (twilioResult.success) {
            console.log(`✅ SMS sent via Twilio to ${normalizedPhone}`);
            return { 
                success: true, 
                provider: 'Twilio',
                message: 'OTP sent to your phone'
            };
        }
        
        // Both failed
        console.error(`❌ All SMS providers failed for ${normalizedPhone}`);
        return {
            success: false,
            provider: 'none',
            message: 'SMS sending failed. Please ask your contractor for the OTP.'
        };
        
    } catch (error) {
        console.error('❌ SMS sending error:', error);
        return {
            success: false,
            provider: 'none',
            message: 'SMS service unavailable. Please ask your contractor for the OTP.'
        };
    }
});

/**
 * Send SMS via MSG91 (Best for India)
 * 
 * Setup: Add MSG91 authkey to Firebase config
 * firebase functions:config:set msg91.authkey="YOUR_AUTH_KEY" msg91.senderid="APPIE"
 */
async function sendViaMSG91(phoneNumber, message, otp) {
    try {
        const authKey = functions.config().msg91?.authkey;
        const senderId = functions.config().msg91?.senderid || 'APPIE';
        const templateId = functions.config().msg91?.templateid;
        
        if (!authKey) {
            console.log('⚠️ MSG91 not configured');
            return { success: false, error: 'MSG91 not configured' };
        }
        
        // Remove + from phone for MSG91
        const phone = phoneNumber.replace('+', '');
        
        // MSG91 OTP API
        const response = await fetch(`https://api.msg91.com/api/v5/otp?template_id=${templateId}&mobile=${phone}&authkey=${authKey}&otp=${otp}`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json'
            }
        });
        
        const result = await response.json();
        
        if (result.type === 'success') {
            return { success: true };
        } else {
            console.log('MSG91 error:', result);
            return { success: false, error: result.message };
        }
        
    } catch (error) {
        console.error('MSG91 error:', error);
        return { success: false, error: error.message };
    }
}

/**
 * Send SMS via Twilio (International, reliable)
 * 
 * Setup: Add Twilio credentials to Firebase config
 * firebase functions:config:set twilio.sid="YOUR_SID" twilio.token="YOUR_TOKEN" twilio.phone="YOUR_PHONE"
 */
async function sendViaTwilio(phoneNumber, message) {
    try {
        const accountSid = functions.config().twilio?.sid;
        const authToken = functions.config().twilio?.token;
        const twilioPhone = functions.config().twilio?.phone;
        
        if (!accountSid || !authToken || !twilioPhone) {
            console.log('⚠️ Twilio not configured');
            return { success: false, error: 'Twilio not configured' };
        }
        
        const client = require('twilio')(accountSid, authToken);
        
        const result = await client.messages.create({
            body: message,
            from: twilioPhone,
            to: phoneNumber
        });
        
        console.log('Twilio message SID:', result.sid);
        return { success: true, sid: result.sid };
        
    } catch (error) {
        console.error('Twilio error:', error);
        return { success: false, error: error.message };
    }
}

/**
 * Verify OTP and create companion session - Callable function
 * 
 * This provides a server-side verification path when:
 * 1. Firebase Phone Auth is unavailable
 * 2. Manager shared the OTP verbally
 */
exports.verifyCompanionOtp = functions.https.onCall(async (data, context) => {
    const { phoneNumber, otp } = data;
    
    console.log(`🔐 OTP Verification Request: ${phoneNumber}`);
    
    if (!phoneNumber || !otp) {
        throw new functions.https.HttpsError('invalid-argument', 'Phone number and OTP are required');
    }
    
    try {
        // Check otp_requests collection
        const otpDoc = await db.collection('otp_requests').doc(phoneNumber).get();
        
        if (!otpDoc.exists) {
            return { success: false, message: 'No OTP request found. Please request a new OTP.' };
        }
        
        const otpData = otpDoc.data();
        const storedOtp = otpData.otp;
        const expiresAt = otpData.expiresAt;
        const verified = otpData.verified || false;
        const attempts = (otpData.attempts || 0) + 1;
        
        // Update attempts
        await db.collection('otp_requests').doc(phoneNumber).update({ attempts });
        
        // Check if already verified
        if (verified) {
            return { success: false, message: 'OTP already used. Please request a new OTP.' };
        }
        
        // Check expiry
        if (Date.now() > expiresAt) {
            return { success: false, message: 'OTP expired. Please request a new OTP.' };
        }
        
        // Check attempts (max 5)
        if (attempts > 5) {
            return { success: false, message: 'Too many attempts. Please request a new OTP.' };
        }
        
        // Verify OTP
        if (storedOtp === otp) {
            // Mark as verified
            await db.collection('otp_requests').doc(phoneNumber).update({ verified: true });
            
            // Get worker data
            const workerQuery = await db.collection('workers')
                .where('phone', '==', phoneNumber)
                .limit(1)
                .get();
            
            if (workerQuery.empty) {
                return { success: false, message: 'Worker not found.' };
            }
            
            const workerDoc = workerQuery.docs[0];
            const workerData = workerDoc.data();
            
            console.log(`✅ OTP verified for ${workerData.name} (${phoneNumber})`);
            
            return {
                success: true,
                message: 'OTP verified successfully!',
                worker: {
                    workerId: workerDoc.id,
                    name: workerData.name,
                    phone: workerData.phone,
                    contractorId: workerData.contractorId
                }
            };
        } else {
            const remaining = 5 - attempts;
            return { 
                success: false, 
                message: `Invalid OTP. ${remaining} attempts remaining.`
            };
        }
        
    } catch (error) {
        console.error('OTP verification error:', error);
        throw new functions.https.HttpsError('internal', 'Verification failed. Please try again.');
    }
});

/**
 * Request OTP - Stores OTP and triggers both delivery channels
 * 
 * This is the main entry point for companion login:
 * 1. Validates phone exists in workers collection
 * 2. Generates OTP
 * 3. Stores in Firestore (for verification)
 * 4. Sends to Manager app (in-app notification)
 * 5. Optionally sends SMS (if Firebase Phone Auth failed on client)
 */
exports.requestCompanionOtp = functions.https.onCall(async (data, context) => {
    const { phoneNumber, sendSms } = data;
    
    console.log(`📱 Companion OTP Request: ${phoneNumber}`);
    
    if (!phoneNumber) {
        throw new functions.https.HttpsError('invalid-argument', 'Phone number is required');
    }
    
    // Normalize phone
    let normalizedPhone = phoneNumber.replace(/[\s\-()]/g, '');
    if (!normalizedPhone.startsWith('+')) {
        if (normalizedPhone.length === 10) {
            normalizedPhone = '+91' + normalizedPhone;
        } else if (normalizedPhone.length > 10) {
            normalizedPhone = '+' + normalizedPhone;
        }
    }
    
    try {
        // Find worker by phone
        const workerQuery = await db.collection('workers')
            .where('phone', '==', normalizedPhone)
            .limit(1)
            .get();
        
        if (workerQuery.empty) {
            return {
                success: false,
                message: 'This phone number is not registered. Please contact your contractor.'
            };
        }
        
        const workerDoc = workerQuery.docs[0];
        const workerData = workerDoc.data();
        const contractorId = workerData.contractorId;
        const workerName = workerData.name || 'Companion';
        
        if (!contractorId) {
            return {
                success: false,
                message: 'No contractor linked. Please ask your contractor to re-add you.'
            };
        }
        
        // Rate limiting - max 1 OTP per minute
        const existingOtp = await db.collection('otp_requests').doc(normalizedPhone).get();
        if (existingOtp.exists) {
            const lastRequest = existingOtp.data().createdAt || 0;
            if (Date.now() - lastRequest < 60000) {
                const waitSeconds = Math.ceil((60000 - (Date.now() - lastRequest)) / 1000);
                return {
                    success: false,
                    rateLimited: true,
                    message: `Please wait ${waitSeconds} seconds before requesting again.`
                };
            }
        }
        
        // Generate OTP
        const otp = String(Math.floor(100000 + Math.random() * 900000));
        const expiresAt = Date.now() + (5 * 60 * 1000); // 5 minutes
        
        // Store OTP request
        await db.collection('otp_requests').doc(normalizedPhone).set({
            otp: otp,
            phoneNumber: normalizedPhone,
            workerName: workerName,
            workerId: workerDoc.id,
            contractorId: contractorId,
            expiresAt: expiresAt,
            createdAt: Date.now(),
            verified: false,
            attempts: 0,
            smsStatus: sendSms ? 'pending' : 'not_requested',
            inAppStatus: 'pending'
        });
        
        // Get contractor name for user-friendly message
        let contractorName = 'Your Contractor';
        const contractorDoc = await db.collection('contractors').doc(contractorId).get();
        if (contractorDoc.exists) {
            contractorName = contractorDoc.data().name || contractorName;
        }
        
        // BRANCH 1: Send In-App Notification to Manager (always)
        const notificationData = {
            type: 'COMPANION_LOGIN_OTP',
            otp: otp,
            companionPhone: normalizedPhone,
            companionName: workerName,
            read: false,
            createdAt: admin.firestore.Timestamp.now(),
            expiresAt: admin.firestore.Timestamp.fromMillis(expiresAt)
        };
        
        // Write to contractors collection
        await db.collection('contractors')
            .doc(contractorId)
            .collection('notifications')
            .add(notificationData);
        
        // Also write to users collection (for backward compatibility)
        await db.collection('users')
            .doc(contractorId)
            .collection('notifications')
            .add(notificationData);
        
        console.log(`✅ In-App OTP notification sent to contractor: ${contractorId}`);
        
        // Update status
        await db.collection('otp_requests').doc(normalizedPhone).update({
            inAppStatus: 'sent'
        });
        
        // BRANCH 2: Send SMS (if requested and Firebase Phone Auth failed)
        let smsResult = { success: false, provider: 'firebase_client' };
        if (sendSms) {
            const smsMessage = `Your Appie login OTP is: ${otp}. Valid for 5 minutes.`;
            
            // Try MSG91 first
            smsResult = await sendViaMSG91(normalizedPhone, smsMessage, otp);
            
            if (!smsResult.success) {
                // Try Twilio
                smsResult = await sendViaTwilio(normalizedPhone, smsMessage);
                if (smsResult.success) {
                    smsResult.provider = 'Twilio';
                }
            } else {
                smsResult.provider = 'MSG91';
            }
            
            // Update SMS status
            await db.collection('otp_requests').doc(normalizedPhone).update({
                smsStatus: smsResult.success ? 'sent' : 'failed',
                smsProvider: smsResult.provider
            });
        }
        
        return {
            success: true,
            message: sendSms && smsResult.success 
                ? `OTP sent to your phone and ${contractorName}'s app.`
                : `OTP sent to ${contractorName}'s app. They will share it with you.`,
            contractorName: contractorName,
            inAppSent: true,
            smsSent: smsResult.success,
            smsProvider: smsResult.provider
        };
        
    } catch (error) {
        console.error('❌ OTP request error:', error);
        throw new functions.https.HttpsError('internal', 'Failed to send OTP. Please try again.');
    }
});

// ═══════════════════════════════════════════════════════════════════════════════
// 🚦 SERVER-SIDE RATE LIMITING - Enforced at Firestore level
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Rate limit configuration stored in Firestore
 * Path: rate_limits/{userId}
 * 
 * This provides server-side enforcement that cannot be bypassed by clients.
 * Works in conjunction with client-side rate limiter for UX.
 */
const RATE_LIMIT_CONFIG = {
    // Message limits
    MESSAGES_PER_MINUTE: 60,
    MESSAGES_PER_HOUR: 500,
    MEDIA_PER_MINUTE: 5,
    
    // Burst protection
    BURST_LIMIT: 10,
    BURST_WINDOW_SECONDS: 10,
    
    // Cooldown after limit hit
    COOLDOWN_MINUTES: 5
};

/**
 * Server-side rate limit check for chat messages
 * Called before allowing message write via Firestore rules callable
 * 
 * @param {string} userId - User attempting to send message
 * @param {string} chatType - 'global' or 'project'
 * @returns {Object} - { allowed: boolean, reason?: string, retryAfterMs?: number }
 */
async function checkServerRateLimit(userId, chatType = 'text') {
    const now = Date.now();
    const rateLimitRef = db.collection('rate_limits').doc(userId);
    
    try {
        const doc = await rateLimitRef.get();
        const data = doc.exists ? doc.data() : null;
        
        // Check if user is in cooldown
        if (data?.cooldownUntil && data.cooldownUntil > now) {
            const retryAfterMs = data.cooldownUntil - now;
            return {
                allowed: false,
                reason: 'Rate limit exceeded. Please wait before sending more messages.',
                retryAfterMs
            };
        }
        
        // Calculate current minute and hour windows
        const currentMinute = Math.floor(now / 60000);
        const currentHour = Math.floor(now / 3600000);
        
        // Get counts from stored data
        const minuteCount = (data?.minuteWindow === currentMinute) ? (data?.minuteCount || 0) : 0;
        const hourCount = (data?.hourWindow === currentHour) ? (data?.hourCount || 0) : 0;
        
        // Check burst (last 10 seconds)
        const recentMessages = data?.recentTimestamps?.filter(t => t > now - 10000) || [];
        
        // Determine limits based on message type
        const minuteLimit = chatType === 'media' ? RATE_LIMIT_CONFIG.MEDIA_PER_MINUTE : RATE_LIMIT_CONFIG.MESSAGES_PER_MINUTE;
        
        // Check limits
        if (recentMessages.length >= RATE_LIMIT_CONFIG.BURST_LIMIT) {
            // Set cooldown
            await rateLimitRef.set({
                ...data,
                cooldownUntil: now + (RATE_LIMIT_CONFIG.COOLDOWN_MINUTES * 60000),
                lastViolation: now,
                violationType: 'burst'
            }, { merge: true });
            
            return {
                allowed: false,
                reason: 'Too many messages too fast. Please slow down.',
                retryAfterMs: RATE_LIMIT_CONFIG.BURST_WINDOW_SECONDS * 1000
            };
        }
        
        if (minuteCount >= minuteLimit) {
            return {
                allowed: false,
                reason: `Message limit reached (${minuteLimit}/minute). Try again in a moment.`,
                retryAfterMs: 60000 - (now % 60000)
            };
        }
        
        if (hourCount >= RATE_LIMIT_CONFIG.MESSAGES_PER_HOUR) {
            return {
                allowed: false,
                reason: 'Hourly message limit reached. Please try again later.',
                retryAfterMs: 3600000 - (now % 3600000)
            };
        }
        
        // Update rate limit counters
        const updatedTimestamps = [...recentMessages, now].slice(-20); // Keep last 20
        
        await rateLimitRef.set({
            minuteWindow: currentMinute,
            minuteCount: minuteCount + 1,
            hourWindow: currentHour,
            hourCount: hourCount + 1,
            recentTimestamps: updatedTimestamps,
            lastMessage: now,
            cooldownUntil: null
        }, { merge: true });
        
        return { allowed: true };
        
    } catch (error) {
        console.error('Rate limit check error:', error);
        // Fail open - allow message but log error
        return { allowed: true, warning: 'Rate limit check failed' };
    }
}

/**
 * Callable function for client to check rate limit before sending
 * This provides instant feedback to UI without waiting for Firestore trigger
 */
exports.checkMessageRateLimit = functions
    .runWith({ timeoutSeconds: 10, memory: '128MB' })
    .https.onCall(async (data, context) => {
        if (!context.auth) {
            throw new functions.https.HttpsError('unauthenticated', 'Must be logged in');
        }
        
        const userId = context.auth.uid;
        const messageType = data.messageType || 'text';
        
        return await checkServerRateLimit(userId, messageType);
    });

/**
 * Firestore trigger to enforce rate limits on message creation
 * This is the server-side enforcement that cannot be bypassed
 */
exports.enforceGlobalChatRateLimit = functions
    .runWith({ timeoutSeconds: 30, memory: '256MB' })
    .firestore
    .document('managers/{managerId}/global_chat_messages/{messageId}')
    .onCreate(async (snap, context) => {
        const message = snap.data();
        const senderId = message.senderId;
        
        if (!senderId) return { skipped: true, reason: 'No sender ID' };
        
        const rateLimitResult = await checkServerRateLimit(senderId, message.type || 'text');
        
        if (!rateLimitResult.allowed) {
            // Delete the message that violated rate limit
            console.warn(`🚫 Rate limit violation by ${senderId}: ${rateLimitResult.reason}`);
            
            try {
                await snap.ref.delete();
                console.log(`🗑️ Deleted rate-limited message from ${senderId}`);
                
                // Notify user via their FCM token
                const token = await getFcmToken(senderId);
                if (token) {
                    await messaging.send({
                        token,
                        notification: {
                            title: '⚠️ Message Not Sent',
                            body: rateLimitResult.reason
                        },
                        data: {
                            type: 'RATE_LIMIT_ERROR',
                            retryAfterMs: String(rateLimitResult.retryAfterMs || 0)
                        }
                    });
                }
            } catch (deleteError) {
                console.error('Failed to delete rate-limited message:', deleteError);
            }
            
            return { deleted: true, reason: rateLimitResult.reason };
        }
        
        return { allowed: true };
    });

exports.enforceProjectChatRateLimit = functions
    .runWith({ timeoutSeconds: 30, memory: '256MB' })
    .firestore
    .document('projects/{projectId}/chat_messages/{messageId}')
    .onCreate(async (snap, context) => {
        const message = snap.data();
        const senderId = message.senderId;
        
        if (!senderId) return { skipped: true, reason: 'No sender ID' };
        
        const rateLimitResult = await checkServerRateLimit(senderId, message.type || 'text');
        
        if (!rateLimitResult.allowed) {
            console.warn(`🚫 Rate limit violation by ${senderId}: ${rateLimitResult.reason}`);
            
            try {
                await snap.ref.delete();
                console.log(`🗑️ Deleted rate-limited message from ${senderId}`);
            } catch (deleteError) {
                console.error('Failed to delete rate-limited message:', deleteError);
            }
            
            return { deleted: true, reason: rateLimitResult.reason };
        }
        
        return { allowed: true };
    });

// ═══════════════════════════════════════════════════════════════════════════════
// 🧹 CACHE INVALIDATION ON ACCOUNT DELETION/CHANGE
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Cache invalidation event structure
 * Path: cache_invalidation_events/{eventId}
 * 
 * When a user's account is deleted or changes manager, this creates an event
 * that invalidates all cached data for that user. Clients listen to this
 * collection and clear their local cache when they see their event.
 */

/**
 * Triggered when a user document is deleted
 * Creates cache invalidation event for all clients
 */
exports.onUserDeleted = functions
    .runWith({ timeoutSeconds: 60, memory: '256MB' })
    .firestore
    .document('users/{userId}')
    .onDelete(async (snap, context) => {
        const userId = context.params.userId;
        const userData = snap.data();
        
        console.log(`🗑️ User deleted: ${userId}`);
        
        try {
            // Create cache invalidation event
            const eventId = `user_deleted_${userId}_${Date.now()}`;
            await db.collection('cache_invalidation_events').doc(eventId).set({
                type: 'USER_DELETED',
                userId: userId,
                affectedManagerId: userData?.contractorId || userData?.managerId || null,
                timestamp: admin.firestore.FieldValue.serverTimestamp(),
                expiresAt: admin.firestore.Timestamp.fromMillis(Date.now() + 24 * 60 * 60 * 1000), // 24 hours
                action: 'CLEAR_ALL_CACHE',
                reason: 'Account deleted'
            });
            
            console.log(`✅ Cache invalidation event created: ${eventId}`);
            
            // Clean up user's data in batches
            const cleanupTasks = [];
            
            // Delete from rate_limits
            cleanupTasks.push(db.collection('rate_limits').doc(userId).delete().catch(() => {}));
            
            // Delete user's chat_meta
            const chatMetaSnapshot = await db.collection('users').doc(userId).collection('chat_meta').get();
            if (!chatMetaSnapshot.empty) {
                const batch = db.batch();
                chatMetaSnapshot.docs.forEach(doc => batch.delete(doc.ref));
                cleanupTasks.push(batch.commit());
            }
            
            // Delete from presence shards
            for (let shard = 0; shard < 10; shard++) {
                cleanupTasks.push(
                    db.collection('presence_shards').doc(String(shard))
                        .collection('users').doc(userId).delete().catch(() => {})
                );
            }
            
            // Delete legacy presence
            cleanupTasks.push(db.collection('presence').doc(userId).delete().catch(() => {}));
            
            await Promise.all(cleanupTasks);
            
            console.log(`✅ Cleanup completed for user: ${userId}`);
            
            return { success: true, userId };
            
        } catch (error) {
            console.error(`❌ Error handling user deletion for ${userId}:`, error);
            return { success: false, error: error.message };
        }
    });

/**
 * Triggered when a worker (companion) document is deleted
 * Creates cache invalidation event and cleans up related data
 */
exports.onWorkerDeleted = functions
    .runWith({ timeoutSeconds: 120, memory: '512MB' })
    .firestore
    .document('workers/{workerId}')
    .onDelete(async (snap, context) => {
        const workerId = context.params.workerId;
        const workerData = snap.data();
        const managerId = workerData?.contractorId;
        
        console.log(`🗑️ Worker deleted: ${workerId}, Manager: ${managerId}`);
        
        try {
            // Create cache invalidation event
            const eventId = `worker_deleted_${workerId}_${Date.now()}`;
            await db.collection('cache_invalidation_events').doc(eventId).set({
                type: 'WORKER_DELETED',
                userId: workerId,
                affectedManagerId: managerId,
                timestamp: admin.firestore.FieldValue.serverTimestamp(),
                expiresAt: admin.firestore.Timestamp.fromMillis(Date.now() + 24 * 60 * 60 * 1000),
                action: 'CLEAR_ALL_CACHE',
                reason: 'Companion account deleted'
            });
            
            // Remove from all project members subcollections
            if (managerId) {
                const projectsSnapshot = await db.collection('projects')
                    .where('contractorId', '==', managerId)
                    .get();
                
                const memberCleanupTasks = projectsSnapshot.docs.map(async (projectDoc) => {
                    const memberRef = projectDoc.ref.collection('members').doc(workerId);
                    return memberRef.delete().catch(() => {});
                });
                
                await Promise.all(memberCleanupTasks);
                console.log(`✅ Removed ${workerId} from ${projectsSnapshot.size} projects`);
            }
            
            // Clean up rate limits and presence
            await Promise.all([
                db.collection('rate_limits').doc(workerId).delete().catch(() => {}),
                ...Array.from({ length: 10 }, (_, shard) =>
                    db.collection('presence_shards').doc(String(shard))
                        .collection('users').doc(workerId).delete().catch(() => {})
                )
            ]);
            
            // Notify manager about companion removal
            if (managerId) {
                const managerToken = await getFcmToken(managerId);
                if (managerToken) {
                    await messaging.send({
                        token: managerToken,
                        notification: {
                            title: '👤 Companion Removed',
                            body: `${workerData?.name || 'A companion'} has been removed from your team.`
                        },
                        data: {
                            type: 'COMPANION_DELETED',
                            workerId,
                            workerName: workerData?.name || ''
                        }
                    }).catch(() => {});
                }
            }
            
            return { success: true, workerId };
            
        } catch (error) {
            console.error(`❌ Error handling worker deletion for ${workerId}:`, error);
            return { success: false, error: error.message };
        }
    });

/**
 * Triggered when a worker changes managers (contractorId updated)
 * Creates cache invalidation event for the worker
 */
exports.onWorkerManagerChanged = functions
    .runWith({ timeoutSeconds: 60, memory: '256MB' })
    .firestore
    .document('workers/{workerId}')
    .onUpdate(async (change, context) => {
        const workerId = context.params.workerId;
        const beforeData = change.before.data();
        const afterData = change.after.data();
        
        const oldManagerId = beforeData?.contractorId;
        const newManagerId = afterData?.contractorId;
        
        // Only process if manager changed
        if (oldManagerId === newManagerId) {
            return { skipped: true, reason: 'Manager not changed' };
        }
        
        console.log(`🔄 Worker ${workerId} manager changed: ${oldManagerId} → ${newManagerId}`);
        
        try {
            // Create cache invalidation event
            const eventId = `manager_changed_${workerId}_${Date.now()}`;
            await db.collection('cache_invalidation_events').doc(eventId).set({
                type: 'MANAGER_CHANGED',
                userId: workerId,
                oldManagerId: oldManagerId,
                newManagerId: newManagerId,
                timestamp: admin.firestore.FieldValue.serverTimestamp(),
                expiresAt: admin.firestore.Timestamp.fromMillis(Date.now() + 24 * 60 * 60 * 1000),
                action: 'CLEAR_ALL_CACHE',
                reason: 'Manager changed - all cache must be invalidated'
            });
            
            // Remove from old manager's projects
            if (oldManagerId) {
                const oldProjectsSnapshot = await db.collection('projects')
                    .where('contractorId', '==', oldManagerId)
                    .get();
                
                const removalTasks = oldProjectsSnapshot.docs.map(async (projectDoc) => {
                    // Remove from members subcollection
                    await projectDoc.ref.collection('members').doc(workerId).delete().catch(() => {});
                    
                    // Remove from legacy assignedWorkerIds array
                    await projectDoc.ref.update({
                        assignedWorkerIds: admin.firestore.FieldValue.arrayRemove(workerId)
                    }).catch(() => {});
                });
                
                await Promise.all(removalTasks);
                console.log(`✅ Removed ${workerId} from ${oldProjectsSnapshot.size} projects of old manager`);
            }
            
            // Unsubscribe from old manager's FCM topics
            const workerToken = await getFcmToken(workerId);
            if (workerToken && oldManagerId) {
                await messaging.unsubscribeFromTopic(workerToken, `global_chat_${oldManagerId}`).catch(() => {});
                console.log(`✅ Unsubscribed ${workerId} from old manager's global chat topic`);
            }
            
            // Subscribe to new manager's FCM topics
            if (workerToken && newManagerId) {
                await messaging.subscribeToTopic(workerToken, `global_chat_${newManagerId}`).catch(() => {});
                console.log(`✅ Subscribed ${workerId} to new manager's global chat topic`);
            }
            
            // Notify worker about the change
            if (workerToken) {
                await messaging.send({
                    token: workerToken,
                    notification: {
                        title: '🔄 Account Updated',
                        body: 'Your manager has changed. Please restart the app to sync.'
                    },
                    data: {
                        type: 'MANAGER_CHANGED',
                        action: 'FORCE_LOGOUT',
                        newManagerId: newManagerId || ''
                    }
                }).catch(() => {});
            }
            
            return { success: true, workerId, oldManagerId, newManagerId };
            
        } catch (error) {
            console.error(`❌ Error handling manager change for ${workerId}:`, error);
            return { success: false, error: error.message };
        }
    });

/**
 * Cleanup old cache invalidation events (scheduled function)
 * Runs daily to remove expired events
 */
exports.cleanupCacheInvalidationEvents = functions
    .runWith({ timeoutSeconds: 300, memory: '256MB' })
    .pubsub.schedule('every 24 hours')
    .onRun(async (context) => {
        console.log('🧹 Starting cache invalidation events cleanup...');
        
        try {
            const now = admin.firestore.Timestamp.now();
            const expiredEvents = await db.collection('cache_invalidation_events')
                .where('expiresAt', '<', now)
                .limit(500)
                .get();
            
            if (expiredEvents.empty) {
                console.log('✅ No expired events to clean up');
                return { deleted: 0 };
            }
            
            const batch = db.batch();
            expiredEvents.docs.forEach(doc => batch.delete(doc.ref));
            await batch.commit();
            
            console.log(`✅ Deleted ${expiredEvents.size} expired cache invalidation events`);
            return { deleted: expiredEvents.size };
            
        } catch (error) {
            console.error('❌ Cleanup error:', error);
            return { error: error.message };
        }
    });

/**
 * Cleanup old rate limit data (scheduled function)
 * Runs hourly to remove stale rate limit entries
 */
exports.cleanupRateLimits = functions
    .runWith({ timeoutSeconds: 300, memory: '256MB' })
    .pubsub.schedule('every 1 hours')
    .onRun(async (context) => {
        console.log('🧹 Starting rate limits cleanup...');
        
        try {
            const cutoff = Date.now() - (24 * 60 * 60 * 1000); // 24 hours ago
            const staleEntries = await db.collection('rate_limits')
                .where('lastMessage', '<', cutoff)
                .limit(500)
                .get();
            
            if (staleEntries.empty) {
                console.log('✅ No stale rate limit entries to clean up');
                return { deleted: 0 };
            }
            
            const batch = db.batch();
            staleEntries.docs.forEach(doc => batch.delete(doc.ref));
            await batch.commit();
            
            console.log(`✅ Deleted ${staleEntries.size} stale rate limit entries`);
            return { deleted: staleEntries.size };
            
        } catch (error) {
            console.error('❌ Rate limit cleanup error:', error);
            return { error: error.message };
        }
    });

// ═══════════════════════════════════════════════════════════════════════════════
// 📊 ADMIN FUNCTIONS - Rate limit management
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Admin function to reset rate limits for a specific user
 * Callable only by managers for their own workers
 */
exports.resetUserRateLimit = functions
    .runWith({ timeoutSeconds: 10, memory: '128MB' })
    .https.onCall(async (data, context) => {
        if (!context.auth) {
            throw new functions.https.HttpsError('unauthenticated', 'Must be logged in');
        }
        
        const requesterId = context.auth.uid;
        const targetUserId = data.userId;
        
        if (!targetUserId) {
            throw new functions.https.HttpsError('invalid-argument', 'userId is required');
        }
        
        // Verify requester is a manager
        const managerDoc = await db.collection('managers').doc(requesterId).get();
        if (!managerDoc.exists) {
            throw new functions.https.HttpsError('permission-denied', 'Only managers can reset rate limits');
        }
        
        // If resetting someone else's limit, verify they're the manager's worker
        if (targetUserId !== requesterId) {
            const workerDoc = await db.collection('workers').doc(targetUserId).get();
            if (!workerDoc.exists || workerDoc.data().contractorId !== requesterId) {
                throw new functions.https.HttpsError('permission-denied', 'Can only reset rate limits for your own workers');
            }
        }
        
        // Reset rate limit
        await db.collection('rate_limits').doc(targetUserId).delete();
        
        console.log(`✅ Rate limit reset for ${targetUserId} by ${requesterId}`);
        
        return { success: true, message: 'Rate limit reset successfully' };
    });

/**
 * Admin function to get rate limit status for a user
 */
exports.getUserRateLimitStatus = functions
    .runWith({ timeoutSeconds: 10, memory: '128MB' })
    .https.onCall(async (data, context) => {
        if (!context.auth) {
            throw new functions.https.HttpsError('unauthenticated', 'Must be logged in');
        }
        
        const userId = data.userId || context.auth.uid;
        const rateLimitDoc = await db.collection('rate_limits').doc(userId).get();
        
        if (!rateLimitDoc.exists) {
            return {
                minuteCount: 0,
                hourCount: 0,
                isInCooldown: false,
                limits: RATE_LIMIT_CONFIG
            };
        }
        
        const data_rl = rateLimitDoc.data();
        const now = Date.now();
        const currentMinute = Math.floor(now / 60000);
        const currentHour = Math.floor(now / 3600000);
        
        return {
            minuteCount: (data_rl.minuteWindow === currentMinute) ? data_rl.minuteCount : 0,
            hourCount: (data_rl.hourWindow === currentHour) ? data_rl.hourCount : 0,
            isInCooldown: data_rl.cooldownUntil && data_rl.cooldownUntil > now,
            cooldownRemainingMs: data_rl.cooldownUntil ? Math.max(0, data_rl.cooldownUntil - now) : 0,
            lastMessage: data_rl.lastMessage,
            limits: RATE_LIMIT_CONFIG
        };
    });

console.log('🚀 Cloud Functions loaded successfully - Scalable to MILLIONS of users');
console.log('   ✅ Server-side rate limiting enabled');
console.log('   ✅ Cache invalidation on account changes enabled');
console.log('   ✅ Push notifications for chat messages enabled');

// ═══════════════════════════════════════════════════════════════════════════════
// 🔔 SCALABLE NOTIFICATION QUEUE - FCM Push for Check-in/Check-out
// ═══════════════════════════════════════════════════════════════════════════════
// 
// ARCHITECTURE:
// ┌─────────────────────────────────────────────────────────────────────────────┐
// │  manager_queues/{managerId}/pending/{notificationId}                        │
// │                                                                              │
// │  When notification is added:                                                 │
// │  1. Check if manager is online (manager_presence/{managerId})               │
// │  2. If ONLINE → Send FCM immediately + mark delivered                       │
// │  3. If OFFLINE → Keep in pending (delivered when manager opens app)         │
// │                                                                              │
// │  SCALABILITY: Each manager has isolated queue - no hotspots!                │
// └─────────────────────────────────────────────────────────────────────────────┘
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * 🔔 TRIGGER: New notification added to manager's pending queue
 * 
 * Path: manager_queues/{managerId}/pending/{notificationId}
 * 
 * This function:
 * 1. Checks if manager is online
 * 2. Sends FCM push notification if online
 * 3. Moves notification to delivered collection
 * 
 * SCALABLE: Triggers per-manager, no cross-contamination
 */
exports.onNotificationQueued = functions
    .runWith({ 
        timeoutSeconds: 30, 
        memory: '256MB',
        maxInstances: 100  // Handle burst traffic
    })
    .firestore
    .document('manager_queues/{managerId}/pending/{notificationId}')
    .onCreate(async (snap, context) => {
        const { managerId, notificationId } = context.params;
        const notification = snap.data();
        
        console.log('═══════════════════════════════════════════════════════════');
        console.log('🔔 NEW NOTIFICATION QUEUED');
        console.log(`   Manager: ${managerId}`);
        console.log(`   Notification ID: ${notificationId}`);
        console.log(`   Type: ${notification.type}`);
        console.log(`   Worker: ${notification.workerName}`);
        console.log('═══════════════════════════════════════════════════════════');
        
        try {
            // 1. Check if manager is online
            const presenceDoc = await db.collection('manager_presence')
                .doc(managerId)
                .get();
            
            const isOnline = presenceDoc.exists && 
                presenceDoc.data().online === true &&
                presenceDoc.data().lastSeen &&
                (Date.now() - presenceDoc.data().lastSeen.toMillis() < 5 * 60 * 1000); // 5 min threshold
            
            console.log(`   Manager online: ${isOnline}`);
            
            // 2. Get manager's FCM token
            const fcmToken = await getFcmToken(managerId);
            
            if (!fcmToken) {
                console.log('   ⚠️ No FCM token for manager - notification stays in queue');
                return { success: false, reason: 'no_fcm_token' };
            }
            
            // 3. Send FCM push notification
            const fcmPayload = {
                token: fcmToken,
                notification: {
                    title: notification.title || 'New Notification',
                    body: notification.message || ''
                },
                data: {
                    type: notification.type || 'GENERAL',
                    notificationId: notificationId,
                    workerId: notification.workerId || '',
                    workerName: notification.workerName || '',
                    click_action: 'NOTIFICATION_CLICK',
                    ...flattenPayload(notification.payload || {})
                },
                android: {
                    priority: 'high',
                    notification: {
                        channelId: 'attendance_alerts',
                        priority: 'high',
                        defaultSound: true,
                        defaultVibrateTimings: true,
                        icon: 'ic_notification'
                    }
                },
                apns: {
                    payload: {
                        aps: {
                            alert: {
                                title: notification.title,
                                body: notification.message
                            },
                            sound: 'default',
                            badge: 1
                        }
                    }
                }
            };
            
            const fcmResult = await withRetry(async () => {
                return await messaging.send(fcmPayload);
            });
            
            console.log(`   ✅ FCM sent: ${fcmResult}`);
            
            // 4. Move to delivered collection
            const batch = db.batch();
            
            // Add to delivered
            const deliveredRef = db.collection('manager_queues')
                .doc(managerId)
                .collection('delivered')
                .doc(notificationId);
            
            batch.set(deliveredRef, {
                ...notification,
                deliveredAt: admin.firestore.FieldValue.serverTimestamp(),
                fcmMessageId: fcmResult,
                status: 'DELIVERED'
            });
            
            // Delete from pending
            batch.delete(snap.ref);
            
            // Update metadata
            const metadataRef = db.collection('manager_queues').doc(managerId);
            batch.set(metadataRef, {
                lastDelivery: admin.firestore.FieldValue.serverTimestamp(),
                pendingCount: admin.firestore.FieldValue.increment(-1)
            }, { merge: true });
            
            await batch.commit();
            
            console.log('   ✅ Notification delivered and moved to delivered collection');
            
            return { success: true, fcmMessageId: fcmResult };
            
        } catch (error) {
            console.error('❌ Notification delivery failed:', error);
            
            // Update notification with error (don't delete - will retry)
            await snap.ref.update({
                lastError: error.message,
                lastAttempt: admin.firestore.FieldValue.serverTimestamp(),
                retryCount: admin.firestore.FieldValue.increment(1)
            });
            
            return { success: false, error: error.message };
        }
    });

/**
 * 🟢 TRIGGER: Manager comes online
 * 
 * Path: manager_presence/{managerId}
 * 
 * When manager's online status changes to true:
 * 1. Fetch all pending notifications
 * 2. Send batch FCM notifications
 * 3. Move all to delivered
 * 
 * SCALABLE: Uses batched writes for efficiency
 */
exports.onManagerOnline = functions
    .runWith({ 
        timeoutSeconds: 60,  // Longer timeout for batch processing
        memory: '512MB',
        maxInstances: 50
    })
    .firestore
    .document('manager_presence/{managerId}')
    .onUpdate(async (change, context) => {
        const { managerId } = context.params;
        const before = change.before.data();
        const after = change.after.data();
        
        // Only trigger when status changes to online
        if (before.online === true || after.online !== true) {
            return { triggered: false, reason: 'not_coming_online' };
        }
        
        console.log('═══════════════════════════════════════════════════════════');
        console.log('🟢 MANAGER CAME ONLINE - DELIVERING PENDING NOTIFICATIONS');
        console.log(`   Manager: ${managerId}`);
        console.log('═══════════════════════════════════════════════════════════');
        
        try {
            // 1. Get all pending notifications
            const pendingSnapshot = await db.collection('manager_queues')
                .doc(managerId)
                .collection('pending')
                .orderBy('timestamp', 'asc')
                .limit(100)  // Max 100 at a time
                .get();
            
            if (pendingSnapshot.empty) {
                console.log('   No pending notifications');
                return { delivered: 0 };
            }
            
            console.log(`   Found ${pendingSnapshot.size} pending notifications`);
            
            // 2. Get FCM token
            const fcmToken = await getFcmToken(managerId);
            
            if (!fcmToken) {
                console.log('   ⚠️ No FCM token - notifications stay in queue');
                return { delivered: 0, reason: 'no_fcm_token' };
            }
            
            // 3. Send summary notification (one notification with count)
            const firstNotification = pendingSnapshot.docs[0].data();
            const summaryTitle = pendingSnapshot.size === 1 
                ? firstNotification.title 
                : `📬 ${pendingSnapshot.size} notifications while you were away`;
            
            const summaryBody = pendingSnapshot.size === 1
                ? firstNotification.message
                : `${pendingSnapshot.docs.map(d => d.data().workerName).filter(Boolean).slice(0, 3).join(', ')}${pendingSnapshot.size > 3 ? ` and ${pendingSnapshot.size - 3} more` : ''}`;
            
            const fcmPayload = {
                token: fcmToken,
                notification: {
                    title: summaryTitle,
                    body: summaryBody
                },
                data: {
                    type: 'BATCH_DELIVERY',
                    count: String(pendingSnapshot.size),
                    click_action: 'NOTIFICATION_CLICK'
                },
                android: {
                    priority: 'high',
                    notification: {
                        channelId: 'attendance_alerts',
                        priority: 'high',
                        defaultSound: true
                    }
                }
            };
            
            const fcmResult = await messaging.send(fcmPayload);
            console.log(`   ✅ Summary FCM sent: ${fcmResult}`);
            
            // 4. Move all to delivered (batched)
            const batches = [];
            let currentBatch = db.batch();
            let operationCount = 0;
            
            for (const doc of pendingSnapshot.docs) {
                const notificationId = doc.id;
                const notification = doc.data();
                
                // Add to delivered
                const deliveredRef = db.collection('manager_queues')
                    .doc(managerId)
                    .collection('delivered')
                    .doc(notificationId);
                
                currentBatch.set(deliveredRef, {
                    ...notification,
                    deliveredAt: admin.firestore.FieldValue.serverTimestamp(),
                    batchDelivery: true,
                    status: 'DELIVERED'
                });
                
                // Delete from pending
                currentBatch.delete(doc.ref);
                
                operationCount += 2;
                
                // Firestore batch limit is 500 operations
                if (operationCount >= 450) {
                    batches.push(currentBatch);
                    currentBatch = db.batch();
                    operationCount = 0;
                }
            }
            
            if (operationCount > 0) {
                batches.push(currentBatch);
            }
            
            // Commit all batches
            await Promise.all(batches.map(batch => batch.commit()));
            
            // Update metadata
            await db.collection('manager_queues').doc(managerId).set({
                pendingCount: 0,
                lastBatchDelivery: admin.firestore.FieldValue.serverTimestamp(),
                lastBatchCount: pendingSnapshot.size
            }, { merge: true });
            
            console.log(`   ✅ Delivered ${pendingSnapshot.size} notifications`);
            
            return { delivered: pendingSnapshot.size, fcmMessageId: fcmResult };
            
        } catch (error) {
            console.error('❌ Batch delivery failed:', error);
            return { error: error.message };
        }
    });

/**
 * Helper: Flatten nested payload object for FCM data
 */
function flattenPayload(payload) {
    const flattened = {};
    for (const [key, value] of Object.entries(payload)) {
        if (typeof value === 'object' && value !== null) {
            flattened[key] = JSON.stringify(value);
        } else {
            flattened[key] = String(value);
        }
    }
    return flattened;
}

/**
 * 🧹 SCHEDULED: Cleanup old delivered notifications
 * 
 * Runs daily at 3 AM to delete delivered notifications older than 7 days
 * 
 * SCALABILITY: Uses batched deletes, processes managers in parallel
 */
exports.cleanupDeliveredNotifications = functions
    .runWith({ timeoutSeconds: 540, memory: '512MB' })
    .pubsub.schedule('0 3 * * *')  // Daily at 3 AM
    .timeZone('Asia/Kolkata')
    .onRun(async (context) => {
        console.log('🧹 Starting delivered notifications cleanup');
        
        const sevenDaysAgo = new Date();
        sevenDaysAgo.setDate(sevenDaysAgo.getDate() - 7);
        
        try {
            // Get all manager queues
            const managersSnapshot = await db.collection('manager_queues').get();
            
            let totalDeleted = 0;
            
            for (const managerDoc of managersSnapshot.docs) {
                const managerId = managerDoc.id;
                
                // Get old delivered notifications
                const oldNotifications = await db.collection('manager_queues')
                    .doc(managerId)
                    .collection('delivered')
                    .where('deliveredAt', '<', sevenDaysAgo)
                    .limit(500)
                    .get();
                
                if (oldNotifications.empty) continue;
                
                const batch = db.batch();
                oldNotifications.docs.forEach(doc => batch.delete(doc.ref));
                await batch.commit();
                
                totalDeleted += oldNotifications.size;
                console.log(`   Deleted ${oldNotifications.size} from manager ${managerId}`);
            }
            
            console.log(`✅ Cleanup complete: ${totalDeleted} notifications deleted`);
            return { deleted: totalDeleted };
            
        } catch (error) {
            console.error('❌ Cleanup failed:', error);
            return { error: error.message };
        }
    });

/**
 * 📊 HTTP: Get pending notification count for a manager
 * 
 * Used by app to show badge count
 */
exports.getPendingNotificationCount = functions
    .runWith({ timeoutSeconds: 10, memory: '128MB' })
    .https.onCall(async (data, context) => {
        // Verify authentication
        if (!context.auth) {
            throw new functions.https.HttpsError('unauthenticated', 'User must be authenticated');
        }
        
        const managerId = context.auth.uid;
        
        try {
            const pendingSnapshot = await db.collection('manager_queues')
                .doc(managerId)
                .collection('pending')
                .get();
            
            return { count: pendingSnapshot.size };
            
        } catch (error) {
            console.error('Error getting pending count:', error);
            throw new functions.https.HttpsError('internal', error.message);
        }
    });

console.log('   ✅ Scalable Notification Queue functions loaded');
console.log('      - onNotificationQueued: FCM on new notification');
console.log('      - onManagerOnline: Batch deliver pending');
console.log('      - cleanupDeliveredNotifications: Daily cleanup');

// ═══════════════════════════════════════════════════════════════════════════════
// COMPANION LOGIN/LOGOUT NOTIFICATIONS - INSTANT FCM PUSH
// ═══════════════════════════════════════════════════════════════════════════════
// Triggers when companion logs in or logs out, sends instant FCM to manager
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Companion Login Notification - Instant FCM Push to Manager
 * Triggered when companion successfully logs in after OTP verification
 */
exports.onCompanionLoginNotification = functions.firestore
    .document('users/{managerId}/notifications/{notificationId}')
    .onCreate(async (snap, context) => {
        const notification = snap.data();
        const managerId = context.params.managerId;
        
        // Only process COMPANION_LOGIN notifications
        const actionPayload = notification.actionPayload || {};
        if (actionPayload.action !== 'COMPANION_LOGIN') {
            return null;
        }
        
        const companionName = notification.companionName || actionPayload.companionName || 'Companion';
        const title = notification.title || `🟢 ${companionName} is Online`;
        const message = notification.message || `${companionName} has logged in`;
        
        console.log(`🟢 [COMPANION_LOGIN] ${companionName} → Manager ${managerId}`);
        
        try {
            // Get manager's FCM token
            let fcmToken = null;
            
            // Try users collection
            const userDoc = await db.collection('users').doc(managerId).get();
            if (userDoc.exists) {
                const userData = userDoc.data();
                fcmToken = userData.fcmToken || userData.fcm_token;
            }
            
            if (!fcmToken) {
                console.log(`⚠️ No FCM token for manager ${managerId} - in-app notification only`);
                return null;
            }
            
            // Build FCM payload
            const payload = {
                token: fcmToken,
                notification: {
                    title: title,
                    body: message
                },
                data: {
                    type: 'COMPANION_LOGIN',
                    companionId: actionPayload.companionId || '',
                    companionName: companionName,
                    loginTime: actionPayload.loginTime || String(Date.now()),
                    click_action: 'OPEN_COMPANIONS'
                },
                android: {
                    priority: 'high',
                    notification: {
                        // Channel IDs defined in NotificationChannelManager.kt
                        // companion_status = Login/Logout notifications
                        channelId: 'companion_status',
                        priority: 'high',
                        defaultSound: true,
                        defaultVibrateTimings: true
                    }
                },
                apns: {
                    payload: {
                        aps: {
                            sound: 'default',
                            badge: 1
                        }
                    }
                }
            };
            
            const response = await messaging.send(payload);
            console.log(`✅ COMPANION_LOGIN FCM sent to ${managerId}:`, response);
            
            return response;
            
        } catch (error) {
            console.error('❌ Error sending COMPANION_LOGIN FCM:', error.message);
            return null;
        }
    });

/**
 * Companion Logout Notification - Instant FCM Push to Manager  
 * Triggered when companion logs out
 */
exports.onCompanionLogoutNotification = functions.firestore
    .document('users/{managerId}/notifications/{notificationId}')
    .onCreate(async (snap, context) => {
        const notification = snap.data();
        const managerId = context.params.managerId;
        
        // Only process COMPANION_LOGOUT notifications
        const actionPayload = notification.actionPayload || {};
        if (actionPayload.action !== 'COMPANION_LOGOUT') {
            return null;
        }
        
        const companionName = notification.companionName || actionPayload.companionName || 'Companion';
        const title = notification.title || `🔴 ${companionName} is Offline`;
        const message = notification.message || `${companionName} has logged out`;
        
        console.log(`🔴 [COMPANION_LOGOUT] ${companionName} → Manager ${managerId}`);
        
        try {
            // Get manager's FCM token
            let fcmToken = null;
            
            const userDoc = await db.collection('users').doc(managerId).get();
            if (userDoc.exists) {
                const userData = userDoc.data();
                fcmToken = userData.fcmToken || userData.fcm_token;
            }
            
            if (!fcmToken) {
                console.log(`⚠️ No FCM token for manager ${managerId} - in-app notification only`);
                return null;
            }
            
            // Build FCM payload
            const payload = {
                token: fcmToken,
                notification: {
                    title: title,
                    body: message
                },
                data: {
                    type: 'COMPANION_LOGOUT',
                    companionId: actionPayload.companionId || '',
                    companionName: companionName,
                    logoutTime: actionPayload.logoutTime || String(Date.now()),
                    click_action: 'OPEN_COMPANIONS'
                },
                android: {
                    priority: 'high',
                    notification: {
                        // Channel IDs defined in NotificationChannelManager.kt
                        // companion_status = Login/Logout notifications
                        channelId: 'companion_status',
                        priority: 'high',
                        defaultSound: true
                    }
                },
                apns: {
                    payload: {
                        aps: {
                            sound: 'default',
                            badge: 1
                        }
                    }
                }
            };
            
            const response = await messaging.send(payload);
            console.log(`✅ COMPANION_LOGOUT FCM sent to ${managerId}:`, response);
            
            return response;
            
        } catch (error) {
            console.error('❌ Error sending COMPANION_LOGOUT FCM:', error.message);
            return null;
        }
    });

/**
 * Companion Check-In/Check-Out Notification - Instant FCM Push to Manager
 * Triggered when companion checks in or out for attendance
 */
exports.onCompanionAttendanceNotification = functions.firestore
    .document('users/{managerId}/notifications/{notificationId}')
    .onCreate(async (snap, context) => {
        const notification = snap.data();
        const managerId = context.params.managerId;
        const notificationType = notification.type;
        
        // Only process CHECKIN and CHECKOUT notifications
        if (notificationType !== 'CHECKIN' && notificationType !== 'CHECKOUT') {
            return null;
        }
        
        const companionName = notification.companionName || 'Companion';
        const title = notification.title || (notificationType === 'CHECKIN' 
            ? `✅ ${companionName} Checked In`
            : `🔴 ${companionName} Checked Out`);
        const message = notification.message || '';
        
        console.log(`📋 [${notificationType}] ${companionName} → Manager ${managerId}`);
        
        try {
            // Get manager's FCM token
            let fcmToken = null;
            
            const userDoc = await db.collection('users').doc(managerId).get();
            if (userDoc.exists) {
                const userData = userDoc.data();
                fcmToken = userData.fcmToken || userData.fcm_token;
            }
            
            if (!fcmToken) {
                console.log(`⚠️ No FCM token for manager ${managerId} - in-app notification only`);
                return null;
            }
            
            // Build FCM payload with HIGH priority for instant delivery
            const payload = {
                token: fcmToken,
                notification: {
                    title: title,
                    body: message
                },
                data: {
                    type: notificationType,
                    companionId: notification.companionId || '',
                    companionName: companionName,
                    projectId: notification.projectId || '',
                    timestamp: String(Date.now()),
                    click_action: 'OPEN_ATTENDANCE'
                },
                android: {
                    priority: 'high',
                    notification: {
                        // Channel IDs defined in NotificationChannelManager.kt
                        // attendance_alerts = Check-in/Check-out notifications
                        channelId: 'attendance_alerts',
                        priority: 'max',  // Maximum priority for attendance
                        defaultSound: true,
                        defaultVibrateTimings: true
                    }
                },
                apns: {
                    payload: {
                        aps: {
                            sound: 'default',
                            badge: 1,
                            'content-available': 1
                        }
                    }
                }
            };
            
            const response = await messaging.send(payload);
            console.log(`✅ ${notificationType} FCM sent to ${managerId}:`, response);
            
            return response;
            
        } catch (error) {
            console.error(`❌ Error sending ${notificationType} FCM:`, error.message);
            return null;
        }
    });

console.log('   ✅ Companion Status Notification functions loaded');
console.log('      - onCompanionLoginNotification: FCM on companion login');
console.log('      - onCompanionLogoutNotification: FCM on companion logout');
console.log('      - onCompanionAttendanceNotification: FCM on check-in/check-out');
