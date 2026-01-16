---
description: Build and test workflow - always verify before deploying
---

# AI Backend Safety Rules — Google / Firebase Projects

## Context
This project uses Google-managed backend services (Firebase / GCP serverless).
Infrastructure scaling is handled by Google.
Architecture correctness is YOUR responsibility.

Follow these rules strictly.

---

## 1. Do NOT Assume Google Fixes Bad Design

Google auto-scales infrastructure,
but it does NOT fix:
- Bad database structure
- Inefficient queries
- Excessive reads/writes
- Poor client behavior
- High-cost patterns

Always design for efficiency.

---

## 2. Database (Firestore) Rules

- Do NOT create “hot documents” updated by many users
- Do NOT store large objects in a single document
- Do NOT read full collections without limits
- Do NOT fetch data repeatedly if it can be cached
- Always use indexed queries
- Prefer pagination over full fetch

If data can grow → design for growth first.

---

## 3. Cloud Functions Rules

- Keep functions small and fast
- Avoid long-running logic
- Avoid recursive triggers
- Avoid fan-out explosions
- Ensure functions are idempotent
- Never trigger a function that writes back to the same path unintentionally

If logic can be client-side → keep it client-side.

---

## 4. Client-Side Usage Rules (VERY IMPORTANT)

- Do NOT refetch data on every screen open
- Do NOT leave listeners attached unnecessarily
- Always detach listeners when screen closes
- Cache data locally after first load
- Prefer event-driven updates over polling

Bad client usage = high backend cost.

---

## 5. Caching Is Mandatory

- Cache frequently read data
- Use local cache + TTL
- Avoid repeated reads for the same data
- Reuse cached responses when possible

No caching = slow app + high bill.

---

## 6. Security Rules Are NOT Optional

- Lock data by user / role
- Prevent cross-user reads
- Prevent mass reads
- Never expose admin paths
- Assume client is untrusted

One bad rule can expose everything.

---

## 7. Cost Awareness Rule

Before adding any new read/write:
- Ask: “How often will this run?”
- Ask: “How many users will trigger this?”
- Ask: “Can this be cached or batched?”

If cost impact is unclear → stop and ask.

---

## 8. Do NOT Over-Engineer Infrastructure

- Do NOT introduce Docker
- Do NOT introduce Kubernetes
- Do NOT introduce custom servers

Unless explicitly instructed, stay inside:
- Firebase Auth
- Firestore
- Cloud Functions
- Firebase Storage
- Managed Cloud Run

---

## 9. Change Safety Rule

Before modifying backend logic:
- Understand existing behavior
- Ensure no extra reads/writes are added
- Ensure behavior remains the same
- Ensure build and runtime are stable

Breaking existing behavior is not acceptable.

---

## Final Directive

Google handles scaling.
You must ensure:
- Correct architecture
- Efficient data access
- Controlled cost
- Secure access

If unsure, ask before implementing.

# Build & Test Workflow

**RULE**: Always test every change before committing.

## Steps

// turbo-all

1. After making code changes, run the build:
```bash
cd /Users/nitishbhardwaj/Desktop/appie && ./gradlew assembleDebug
```

2. Check for compilation errors in output

3. If errors exist:
   - Fix all errors
   - Run build again
   - Repeat until build passes

4. Only commit after successful build:
```bash
git add -A && git commit -m "Your message"
```

## Quick Commands

- **Debug Build**: `./gradlew assembleDebug`
- **Release Build**: `./gradlew assembleRelease`
- **Clean Build**: `./gradlew clean assembleDebug`
- **Check Only**: `./gradlew compileDebugKotlin`