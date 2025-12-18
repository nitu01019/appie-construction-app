# CEM Mobile App

A modern Android mobile application built with Kotlin and Jetpack Compose.

## 🚀 Features

- **Modern UI**: Built with Jetpack Compose for declarative UI
- **MVVM Architecture**: Clean architecture with separation of concerns
- **Offline Support**: Local caching with Room Database
- **Dependency Injection**: Hilt for dependency management
- **Navigation**: Compose Navigation with bottom navigation bar
- **Reactive Programming**: Kotlin Coroutines and Flow
- **Network Layer**: Retrofit for API communication
- **Material Design 3**: Following latest Material Design guidelines

## 📱 Screens

1. **Home Screen**: Displays a list of content items with pull-to-refresh
2. **Detail Screen**: Shows detailed information about selected items
3. **Profile Screen**: User profile and settings management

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
- Android Studio Hedgehog | 2023.1.1 or later
- JDK 17
- Android SDK 34
- Minimum SDK: 24 (Android 7.0)

### Installation

1. Clone the repository:
```bash
git clone <repository-url>
cd CEMApp
```

2. Open the project in Android Studio

3. Update the API base URL in `app/src/main/java/com/app/cem/di/AppModule.kt`:
```kotlin
.baseUrl("https://your-api-url.com/") // Replace with your actual API URL
```

4. Sync Gradle files

5. Build and run the app on an emulator or physical device

## 🔑 Configuration

### API Configuration
Update the base URL in `AppModule.kt`:
```kotlin
@Provides
@Singleton
fun provideRetrofit(okHttpClient: OkHttpClient): Retrofit {
    return Retrofit.Builder()
        .baseUrl("https://api.example.com/") // Update this
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
}
```

### Database Configuration
The app uses Room Database for local caching. Database name can be changed in `AppModule.kt`.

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

### Debug Build
```bash
./gradlew assembleDebug
```

### Release Build
```bash
./gradlew assembleRelease
```

## 🧪 Testing

### Run Unit Tests
```bash
./gradlew test
```

### Run Instrumented Tests
```bash
./gradlew connectedAndroidTest
```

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

- [ ] Implement user authentication
- [ ] Add search functionality
- [ ] Implement push notifications
- [ ] Add dark mode toggle
- [ ] Implement sharing functionality
- [ ] Add more unit and integration tests
- [ ] Implement offline-first architecture improvements
- [ ] Add analytics integration

## 📸 Screenshots

_Add screenshots of your app here_

## 🙏 Acknowledgments

- Material Design 3 Guidelines
- Android Developers Documentation
- Jetpack Compose Community
