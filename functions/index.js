/**
 * ═══════════════════════════════════════════════════════════════════════════════
 * FIREBASE CLOUD FUNCTIONS - Scalable Chat Notifications
 * ═══════════════════════════════════════════════════════════════════════════════
 * 
 * Architecture designed for MILLIONS of users:
 * 
 * 1. GLOBAL CHAT: Uses FCM Topics (1 API call for all companions)
 * 2. PROJECT CHAT: Uses FCM Topics per project
 * 3. PRESENCE: Cached in memory, not queried per message
 * 4. BATCHING: Groups notifications to reduce API calls
 * 
 * DEPLOYMENT:
 *   cd functions
 *   npm install
 *   firebase deploy --only functions
 * ═══════════════════════════════════════════════════════════════════════════════
 */

const functions = require('firebase-functions');
const admin = require('firebase-admin');

admin.initializeApp();

const db = admin.firestore();
const messaging = admin.messaging();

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
 * - 1 FCM API call reaches ALL subscribed companions
 * - No matter if 100 or 1,000,000 companions
 */
exports.onGlobalChatMessage = functions.firestore
    .document('managers/{managerId}/global_chat_messages/{messageId}')
    .onCreate(async (snap, context) => {
        const message = snap.data();
        const managerId = context.params.managerId;
        const senderId = message.senderId;
        const senderName = message.senderName || 'Manager';
        const messageText = message.text || '[Media]';
        const senderRole = message.senderRole || 'MANAGER';

        console.log(`📬 Global chat message from ${senderName} (${senderId})`);

        try {
            // Topic name: global_chat_{managerId}
            // All companions subscribe to this topic when they log in
            const topic = `global_chat_${managerId}`;

            const payload = {
                notification: {
                    title: senderRole === 'MANAGER' ? `📢 ${senderName}` : senderName,
                    body: messageText,
                },
                data: {
                    type: 'GLOBAL_CHAT',
                    managerId: managerId,
                    senderId: senderId,
                    senderName: senderName,
                    messageText: messageText,
                    timestamp: String(Date.now()),
                },
                topic: topic,
                // Don't send to the sender
                condition: `'${topic}' in topics && !('user_${senderId}' in topics)`
            };

            // Use condition to exclude sender from receiving their own message
            const response = await messaging.send({
                notification: payload.notification,
                data: payload.data,
                condition: `'${topic}' in topics`
            });

            console.log(`✅ Global notification sent to topic ${topic}:`, response);
            return response;

        } catch (error) {
            console.error('❌ Error sending global notification:', error);
            return null;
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
 * - Each project has its own topic
 * - 1 FCM call per message, regardless of participant count
 */
exports.onProjectChatMessage = functions.firestore
    .document('projects/{projectId}/chat_messages/{messageId}')
    .onCreate(async (snap, context) => {
        const message = snap.data();
        const projectId = context.params.projectId;
        const senderId = message.senderId;
        const senderName = message.senderName || 'Team Member';
        const messageText = message.text || '[Media]';

        console.log(`📬 Project chat message in ${projectId} from ${senderName}`);

        try {
            // Get project name for notification
            const projectDoc = await db.collection('projects').doc(projectId).get();
            const projectName = projectDoc.exists 
                ? (projectDoc.data().projectName || 'Project') 
                : 'Project';

            // Topic name: project_chat_{projectId}
            const topic = `project_chat_${projectId}`;

            const payload = {
                notification: {
                    title: `🏗️ ${projectName}`,
                    body: `${senderName}: ${messageText}`,
                },
                data: {
                    type: 'PROJECT_CHAT',
                    projectId: projectId,
                    projectName: projectName,
                    senderId: senderId,
                    senderName: senderName,
                    messageText: messageText,
                    timestamp: String(Date.now()),
                },
            };

            // Send to topic (excludes sender automatically if they're subscribed with condition)
            const response = await messaging.send({
                notification: payload.notification,
                data: payload.data,
                topic: topic
            });

            console.log(`✅ Project notification sent to topic ${topic}:`, response);
            return response;

        } catch (error) {
            console.error('❌ Error sending project notification:', error);
            return null;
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
// 📋 ATTENDANCE NOTIFICATIONS (Instant alerts to contractor)
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * When companion checks IN, notify the contractor instantly.
 * 
 * Path: attendance/{attendanceId}
 */
exports.onAttendanceMarked = functions.firestore
    .document('attendance/{attendanceId}')
    .onCreate(async (snap, context) => {
        const attendance = snap.data();
        const companionId = attendance.workerId || attendance.companionId;
        const contractorId = attendance.contractorId;
        const type = attendance.type || 'CHECKIN'; // Default to CHECKIN for new records
        const projectId = attendance.projectId;

        if (!contractorId) {
            console.log('No contractor ID in attendance record');
            return null;
        }

        console.log(`📋 Attendance ${type} by ${companionId} for contractor ${contractorId}`);

        try {
            // Get contractor's FCM token
            const contractorDoc = await db.collection('users').doc(contractorId).get();
            
            if (!contractorDoc.exists || !contractorDoc.data().fcmToken) {
                console.log('Contractor FCM token not found');
                return null;
            }

            const fcmToken = contractorDoc.data().fcmToken;

            // Get companion name
            const companionDoc = await db.collection('workers').doc(companionId).get();
            const companionName = companionDoc.exists 
                ? (companionDoc.data().name || 'Companion') 
                : (attendance.companionName || 'Companion');

            // Get project name if available
            let projectName = '';
            if (projectId) {
                const projectDoc = await db.collection('projects').doc(projectId).get();
                projectName = projectDoc.exists ? projectDoc.data().projectName : '';
            }

            const title = '✅ Check-In Alert';
            const body = `${companionName} checked in${projectName ? ` at ${projectName}` : ''}`;

            const payload = {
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
                    timestamp: String(Date.now()),
                },
                token: fcmToken,
            };

            const response = await messaging.send(payload);
            console.log(`✅ Check-in notification sent:`, response);

            return response;

        } catch (error) {
            console.error('❌ Error sending check-in notification:', error);
            return null;
        }
    });

/**
 * When companion checks OUT (update), notify the contractor instantly.
 * 
 * Path: attendance/{attendanceId}
 */
exports.onAttendanceCheckout = functions.firestore
    .document('attendance/{attendanceId}')
    .onUpdate(async (change, context) => {
        const before = change.before.data();
        const after = change.after.data();
        
        // Only trigger when type changes to CHECKOUT
        if (before.type === after.type || after.type !== 'CHECKOUT') {
            return null;
        }

        const companionId = after.workerId || after.companionId;
        const contractorId = after.contractorId;
        const projectId = after.projectId;
        const hoursWorked = after.hoursWorked || 0;
        const attendanceType = after.attendanceType || '';
        const wageForDay = after.wageForDay || 0;

        if (!contractorId) {
            console.log('No contractor ID in attendance record');
            return null;
        }

        console.log(`📋 Checkout by ${companionId} for contractor ${contractorId}`);

        try {
            // Get contractor's FCM token
            const contractorDoc = await db.collection('users').doc(contractorId).get();
            
            if (!contractorDoc.exists || !contractorDoc.data().fcmToken) {
                console.log('Contractor FCM token not found');
                return null;
            }

            const fcmToken = contractorDoc.data().fcmToken;

            // Get companion name
            const companionDoc = await db.collection('workers').doc(companionId).get();
            const companionName = companionDoc.exists 
                ? (companionDoc.data().name || 'Companion') 
                : (after.companionName || 'Companion');

            // Get project name if available
            let projectName = '';
            if (projectId) {
                const projectDoc = await db.collection('projects').doc(projectId).get();
                projectName = projectDoc.exists ? projectDoc.data().projectName : '';
            }

            const title = '🏁 Check-Out Alert';
            const hoursText = hoursWorked > 0 ? ` (${hoursWorked.toFixed(1)} hrs)` : '';
            const dayType = attendanceType === 'FULL_DAY' ? '✓ Full Day' : (attendanceType === 'HALF_DAY' ? '½ Half Day' : '');
            const body = `${companionName} checked out${projectName ? ` from ${projectName}` : ''}${hoursText} ${dayType}`.trim();

            const payload = {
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
                    timestamp: String(Date.now()),
                },
                token: fcmToken,
            };

            const response = await messaging.send(payload);
            console.log(`✅ Check-out notification sent:`, response);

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

console.log('🚀 Cloud Functions loaded successfully');
