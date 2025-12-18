---
description: Build and test workflow - always verify before deploying
---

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
