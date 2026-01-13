# 📋 Google Play Console - Data Safety Form Guide

## Overview
This document contains all the information needed to fill out the Data Safety form in Google Play Console for the Appiey app.

---

## Section 1: Data Collection & Security

### Does your app collect or share any of the required user data types?
**Answer: YES**

### Is all of the user data collected by your app encrypted in transit?
**Answer: YES** (All network calls use HTTPS/TLS)

### Do you provide a way for users to request that their data is deleted?
**Answer: YES** (Users can contact support@appiey.com)

---

## Section 2: Data Types

### 📍 LOCATION

| Field | Value |
|-------|-------|
| **Collected** | Yes |
| **Shared** | Yes |
| **Data Type** | Precise location, Approximate location |
| **Purpose** | App functionality |
| **Is this data required?** | Yes (for companions/workers) |
| **Processing** | Data processed on device, Data transferred off device |

**Disclosure Text:**
> Location data is collected to verify attendance at work sites, track working hours, and enable managers to coordinate their teams. Location is shared only with the user's assigned contractor/manager.

---

### 📱 PERSONAL INFO

#### Name
| Field | Value |
|-------|-------|
| **Collected** | Yes |
| **Shared** | Yes (with employer) |
| **Purpose** | App functionality, Account management |
| **Is this data required?** | Yes |

#### Phone Number
| Field | Value |
|-------|-------|
| **Collected** | Yes |
| **Shared** | Yes (with employer) |
| **Purpose** | App functionality, Account management |
| **Is this data required?** | Yes |

---

### 📷 PHOTOS AND VIDEOS

#### Photos
| Field | Value |
|-------|-------|
| **Collected** | Yes |
| **Shared** | Yes (with employer) |
| **Purpose** | App functionality (attendance verification) |
| **Is this data required?** | Yes (for check-in) |

**Disclosure Text:**
> Selfie photos are collected during check-in for attendance verification. Photos are shared only with the user's assigned manager.

---

### 🔧 APP ACTIVITY

#### App interactions
| Field | Value |
|-------|-------|
| **Collected** | Yes |
| **Shared** | No |
| **Purpose** | Analytics |
| **Is this data required?** | No |

---

### 📲 DEVICE OR OTHER IDs

#### Device or other IDs
| Field | Value |
|-------|-------|
| **Collected** | Yes |
| **Shared** | No |
| **Purpose** | App functionality (push notifications) |
| **Is this data required?** | Yes |

---

## Section 3: Data Usage & Handling

### Data Retention
- **Location History:** 90 days
- **Attendance Photos:** 30 days
- **Personal Information:** Until account deletion

### Data Deletion
Users can request data deletion by:
1. Emailing support@appiey.com
2. Using in-app account deletion feature (if available)

### Children's Privacy
- App is NOT directed at children under 13
- App does NOT knowingly collect data from children

---

## Section 4: Background Location Declaration

### Why does your app need background location access?

**Feature Name:** Attendance Tracking & Team Coordination

**Core Functionality Description:**
> Appiey is a construction site management app that helps contractors track worker attendance and coordinate teams across multiple sites. Background location access is essential for:
>
> 1. **Accurate Attendance Tracking:** Workers often forget to manually check-in/check-out. Background location ensures accurate work hour tracking even when the app is not open.
>
> 2. **Safety Monitoring:** Construction sites can be hazardous. Managers need to know worker locations in case of emergencies.
>
> 3. **Automatic Check-out:** When a worker leaves a site, the app can automatically mark them as checked out, preventing forgotten check-outs.

**User Benefit:**
> Workers get accurate payroll based on actual hours worked. Managers can ensure team safety and coordinate resources efficiently.

**User Consent:**
> Users are shown a clear consent dialog explaining location usage before any tracking begins. Users can disable tracking at any time.

**Visible Indicator:**
> A persistent notification is shown whenever background location tracking is active.

---

## Section 5: Screenshots Required for Background Location

### Screenshot 1: Consent Dialog
- Show the LocationConsentDialog with all disclosure information

### Screenshot 2: Background Location Permission Screen
- Show the BackgroundLocationScreen explaining why permission is needed

### Screenshot 3: Active Tracking Notification
- Show the persistent notification displayed during tracking

### Screenshot 4: Settings to Disable
- Show how users can disable location tracking

---

## Section 6: Video Demonstration

Create a 30-60 second video showing:
1. User opening the app
2. Consent dialog appearing
3. User accepting consent
4. Background location permission request with explanation
5. Check-in process with location verification
6. Notification showing tracking is active
7. How to disable tracking in settings

---

## 📝 Privacy Policy URL
**URL:** https://appiey.com/privacy-policy

*(Create this webpage before submitting to Play Store)*

---

## 📧 Contact Information
- **Developer Email:** support@appiey.com
- **Privacy Contact:** privacy@appiey.com

---

## ✅ Checklist Before Submission

- [ ] Privacy Policy webpage created and accessible
- [ ] All data types correctly declared in Play Console
- [ ] Background location declaration form submitted
- [ ] Video demonstration recorded
- [ ] Screenshots prepared
- [ ] In-app consent dialog implemented ✅
- [ ] In-app privacy policy screen implemented ✅
- [ ] Background location justification screen implemented ✅
- [ ] Persistent notification for active tracking ✅
- [ ] User can disable tracking ✅

---

## 🚀 Submission Timeline

1. **Submit app for review** (Day 1)
2. **Background location review** (7-14 days additional)
3. **Respond to any reviewer questions** (as needed)
4. **App published** (after approval)

---

*Last Updated: January 2026*
