# 🚀 Cloud Functions Deployment Guide

## ⚠️ STATUS: PENDING - Requires Blaze Plan Setup

**Last Updated:** January 14, 2026

---

## 📋 What Needs To Be Done

### Step 1: Upgrade Firebase to Blaze Plan

1. Open this link: **https://console.firebase.google.com/project/studio-61935094-d2e44/usage/details**
2. Click **"Upgrade"** or **"Modify plan"**
3. Select **"Blaze (pay-as-you-go)"**
4. Add a credit/debit card

### Step 2: Deploy Cloud Functions

After upgrading to Blaze, run these commands:

```bash
cd Desktop/appie/functions
npm install
firebase deploy --only functions
```

### Step 3: Verify Deployment

After deployment, check the Firebase Console:
- Go to: https://console.firebase.google.com/project/studio-61935094-d2e44/functions
- You should see these functions listed:
  - `onGlobalChatMessage`
  - `onProjectChatMessage`
  - `onUserTokenUpdate`
  - `onProjectMemberAdded`
  - `onAttendanceMarked` ← Check-in notifications
  - `onAttendanceCheckout` ← Check-out notifications (NEW)
  - `onUserOnline`
  - `markMessagesAsRead`
  - `onViewOnceViewed`
  - `updateUnreadCountOnGlobalMessage`

---

## 💰 Cost Information

**Don't worry about costs!** Blaze plan has generous FREE limits:

| Resource | Free Limit/Month |
|----------|------------------|
| Function Invocations | 2,000,000 |
| GB-seconds | 400,000 |
| CPU-seconds | 200,000 |
| Outbound Networking | 5 GB |

For a typical construction management app, you'll stay well within free limits unless you have millions of users.

---

## 🔔 What These Functions Do

### Attendance Notifications (IMPORTANT!)

| Function | Trigger | What It Does |
|----------|---------|--------------|
| `onAttendanceMarked` | Companion checks IN | Sends "✅ Check-In Alert" push notification to manager |
| `onAttendanceCheckout` | Companion checks OUT | Sends "🏁 Check-Out Alert" push notification to manager |

**Why they matter:** These functions send notifications to the manager's phone **even when the app is completely closed!**

### Chat Notifications

| Function | Trigger | What It Does |
|----------|---------|--------------|
| `onGlobalChatMessage` | New global chat message | Notifies all companions |
| `onProjectChatMessage` | New project chat message | Notifies project members |

---

## 📝 Changes Made (Ready to Deploy)

### 1. `functions/index.js` - Updated
- ✅ Added `onAttendanceCheckout` function for check-out notifications
- ✅ Updated `onAttendanceMarked` for proper check-in notifications
- ✅ Commented out scheduled functions (require Cloud Scheduler)

### 2. `CompanionRepositoryImpl.kt` - Updated
- ✅ Added `type: "CHECKIN"` field when creating attendance record
- ✅ Added `type: "CHECKOUT"` field when updating attendance record
- ✅ Added `companionId` field for FCM to identify worker

---

## 🔧 Optional: Enable Scheduled Cleanup Functions

After upgrading to Blaze plan, you can also enable the cleanup functions by uncommenting them in `functions/index.js`:

1. Open `Desktop/appie/functions/index.js`
2. Find and uncomment `cleanupDisappearingMessages`
3. Find and uncomment `cleanupOldMessages`
4. Redeploy: `firebase deploy --only functions`

These functions automatically clean up:
- Disappearing messages (every hour)
- Old messages older than 30 days (daily at 3 AM)

---

## 🐛 Troubleshooting

### Error: "billing account associated"
→ You need to upgrade to Blaze plan first

### Error: "cloudscheduler.googleapis.com"
→ The scheduled functions require Blaze plan. They're already commented out.

### Functions not triggering?
1. Check Firestore rules allow the function to read/write
2. Check the contractor has an `fcmToken` in their user document
3. Check Firebase Console → Functions → Logs for errors

---

## ✅ Verification Checklist

After deployment, test these scenarios:

- [ ] Companion checks in → Manager gets notification (app closed)
- [ ] Companion checks out → Manager gets notification (app closed)
- [ ] New global chat message → Companions get notification
- [ ] New project chat message → Project members get notification

---

## 📞 Need Help?

If you encounter any issues during deployment, the error messages in the terminal will help identify the problem. Common fixes:

1. **Re-login to Firebase:** `firebase login --reauth`
2. **Check project:** `firebase use` (should show studio-61935094-d2e44)
3. **Check functions logs:** Go to Firebase Console → Functions → Logs

---

**Remember:** Once you upgrade to Blaze and deploy, background notifications will work automatically! 🎉
