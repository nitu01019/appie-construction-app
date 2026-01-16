# Appiey - Construction Management App

A comprehensive Android mobile application for construction project management, built with Kotlin and Jetpack Compose.

[![Release](https://img.shields.io/badge/release-v1.0.0--working-green.svg)](https://github.com/nitu01019/appiey/releases)
[![Platform](https://img.shields.io/badge/platform-Android-blue.svg)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/kotlin-1.9.0-purple.svg)](https://kotlinlang.org)

## 🚀 Features

### Core Features
- **Multi-Role Authentication**: Contractor, Companion (Worker), and Hirer roles
- **Phone OTP & Google Sign-In**: Secure authentication options
- **Project Management**: Create, track, and manage construction projects
- **Expense & Income Tracking**: Voice-enabled financial management
- **Real-time Chat**: WhatsApp-like chat with themes, forwarding, starring messages
- **Location Tracking**: On-demand and background location for workers
- **Attendance System**: Daily worker count and attendance management
- **Notification Center**: Real-time notifications for all activities

### Technical Features
- **Modern UI**: Built with Jetpack Compose for declarative UI
- **MVVM Architecture**: Clean architecture with separation of concerns
- **Offline Support**: Local caching with Room Database
- **Dependency Injection**: Hilt for dependency management
- **Firebase Integration**: Auth, Firestore, Storage, Cloud Functions
- **Material Design 3**: Following latest Material Design guidelines

## 📱 User Roles

1. **Contractor**: Manage projects, track expenses/income, monitor workers
2. **Companion (Worker)**: Check-in/out, view assignments, chat with team
3. **Hirer**: Post job requirements, find workers, manage postings

## 🏗️ Architecture

The app follows **MVVM (Model-View-ViewModel)** architecture pattern:

```
app/
├── data/                   # Data layer
│   ├── local/             # Local data sources
│   │   ├── dao/          # Room DAOs
│   │   ├── database/     # Room Database
│   │   ├── entity/       # Room Entities
│   │   └── preferences/  # DataStore Preferences
│   ├── remote/           # Remote data sources
│   │   ├── api/         # Retrofit API interfaces
│   │   └── dto/         # Data Transfer Objects
│   └── repository/       # Repository implementations
├── domain/               # Domain layer
│   ├── model/           # Domain models
│   └── repository/      # Repository interfaces
├── presentation/         # Presentation layer
│   ├── components/      # Reusable UI components
│   ├── navigation/      # Navigation configuration
│   ├── screen/          # Screen composables
│   ├── theme/           # App theme and styling
│   └── viewmodel/       # ViewModels
├── di/                  # Dependency Injection modules
└── util/                # Utility classes and extensions
```

## 🛠️ Tech Stack

- **Language**: Kotlin
- **UI Framework**: Jetpack Compose
- **Architecture**: MVVM with Clean Architecture
- **Dependency Injection**: Hilt
- **Database**: Room
- **Networking**: Retrofit + OkHttp
- **Async**: Coroutines + Flow
- **Image Loading**: Coil
- **Local Storage**: DataStore Preferences
- **Navigation**: Compose Navigation

## 📦 Dependencies

### Core Dependencies
- AndroidX Core KTX
- Jetpack Compose (BOM)
- Material Design 3
- Lifecycle & ViewModel

### Architecture Components
- Hilt (Dependency Injection)
- Room Database
- Navigation Compose
- DataStore Preferences

### Networking
- Retrofit
- OkHttp
- Gson Converter

### Image Loading
- Coil

### Testing
- JUnit
- Espresso
- Compose UI Testing

## 🔧 Setup Instructions

### Prerequisites
- Android Studio Ladybug | 2024.2.1 or later (recommended)
- JDK 17 (bundled with Android Studio)
- Android SDK 34
- Minimum SDK: 26 (Android 8.0)
- Firebase project configured

### Installation

1. **Clone the repository:**
```bash
git clone https://github.com/nitu01019/appiey.git
cd appiey
```

2. **Open in Android Studio:**
   - Open Android Studio
   - Select "Open an existing project"
   - Navigate to the cloned `appiey` folder

3. **Firebase Setup:**
   - Create a Firebase project at [Firebase Console](https://console.firebase.google.com)
   - Enable Authentication (Phone & Google Sign-In)
   - Enable Firestore Database
   - Enable Storage
   - Download `google-services.json` and place it in `app/` folder

4. **Sync & Build:**
   - Click "Sync Project with Gradle Files"
   - Wait for dependencies to download
   - Build the project (Build → Make Project)

5. **Run:**
   - Connect an Android device or start an emulator
   - Click Run (▶️) or press `Shift + F10`

## 🔑 Configuration

### Firebase Configuration
Place your `google-services.json` file in the `app/` directory. This file contains:
- Firebase project configuration
- API keys for authentication
- Firestore and Storage settings

### Cloud Functions
Deploy Firebase Cloud Functions for backend operations:
```bash
cd functions
npm install
firebase deploy --only functions
```

### Firestore Security Rules
Deploy security rules:
```bash
firebase deploy --only firestore:rules
```

## 🎨 Customization

### Themes
Customize app colors in:
- `app/src/main/java/com/app/cem/presentation/theme/Color.kt`
- `app/src/main/java/com/app/cem/presentation/theme/Theme.kt`

### Typography
Update text styles in:
- `app/src/main/java/com/app/cem/presentation/theme/Type.kt`

### Strings
All user-facing strings are in:
- `app/src/main/res/values/strings.xml`

## 📱 Building the App

### Using Android Studio (Recommended)
1. Open the project in Android Studio
2. Select Build → Make Project (or press `Ctrl+F9`)
3. For APK: Build → Build Bundle(s) / APK(s) → Build APK(s)

### Using Command Line

**Debug Build:**
```bash
# On macOS/Linux with Android Studio JDK
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew assembleDebug
```

**Release Build:**
```bash
./gradlew assembleRelease
```

**APK Location:**
- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Release: `app/build/outputs/apk/release/app-release.apk`

## 🧪 Testing

### Run Unit Tests
```bash
./gradlew test
```

### Run Instrumented Tests
```bash
./gradlew connectedAndroidTest
```

### Test Coverage
The project includes tests for:
- Authentication flows (Login, Registration, OTP)
- Dashboard functionality
- Chat services (Read receipts, Message deletion, Forwarding)
- Location tracking
- Attendance features
- Cache management

## 📄 API Integration

The app is ready to integrate with your REST API. Update the following files:

1. **API Interface**: `data/remote/api/ContentApi.kt`
2. **DTO Models**: `data/remote/dto/ContentDto.kt`
3. **Base URL**: `di/AppModule.kt`

Example API endpoint structure:
```
GET /content - Get all content items
GET /content/{id} - Get specific content item
```

## 🔐 Permissions

The app requires the following permissions:
- `INTERNET` - For network requests
- `ACCESS_NETWORK_STATE` - To check network connectivity
- `POST_NOTIFICATIONS` - For push notifications (Android 13+)
- `ACCESS_FINE_LOCATION` - For precise location tracking
- `ACCESS_COARSE_LOCATION` - For approximate location
- `ACCESS_BACKGROUND_LOCATION` - For background location updates
- `FOREGROUND_SERVICE` - For location tracking service
- `CAMERA` - For selfie capture during onboarding
- `RECORD_AUDIO` - For voice input features
- `RECEIVE_BOOT_COMPLETED` - For reminder scheduling

## 📋 ProGuard

ProGuard rules are configured in `app/proguard-rules.pro` for release builds.

## 🤝 Contributing

1. Fork the project
2. Create your feature branch (`git checkout -b feature/AmazingFeature`)
3. Commit your changes (`git commit -m 'Add some AmazingFeature'`)
4. Push to the branch (`git push origin feature/AmazingFeature`)
5. Open a Pull Request

## 📝 License

This project is licensed under the MIT License - see the LICENSE file for details.

## 📧 Contact

For questions or support, please open an issue in the repository.

## 🎯 Roadmap

### ✅ Completed
- [x] Multi-role user authentication (Phone OTP, Google Sign-In)
- [x] Project management with expense/income tracking
- [x] Real-time chat system with themes
- [x] Message forwarding and starring
- [x] Location tracking (on-demand & background)
- [x] Attendance system with daily worker count
- [x] Notification center
- [x] Voice input for expenses/income
- [x] Dark mode support
- [x] Offline caching

### 🔜 Upcoming
- [ ] Push notifications via FCM
- [ ] Analytics integration
- [ ] Multi-language support
- [ ] Payment integration
- [ ] Reports export (PDF)
- [ ] Worker performance metrics

## 📸 Screenshots

_Screenshots coming soon_

## 📚 Documentation

- [Backend Developer Guide](BACKEND_DEVELOPER_GUIDE.md)
- [Chat System Documentation](CHAT_SYSTEM_DOCUMENTATION.md)
- [Location Tracking PRD](LOCATION_TRACKING_PRD.md)
- [Cloud Functions Deployment](CLOUD_FUNCTIONS_DEPLOYMENT.md)
- [Data Safety Form](DATA_SAFETY_FORM.md)

## 🙏 Acknowledgments

- Material Design 3 Guidelines
- Android Developers Documentation
- Jetpack Compose Community
- Firebase Documentation

## 📧 Contact

**Developer:** Nitish Bhardwaj  
**Repository:** [github.com/nitu01019/appiey](https://github.com/nitu01019/appiey)

---

**Version:** v1.0.0-working  
**Last Updated:** January 2026
