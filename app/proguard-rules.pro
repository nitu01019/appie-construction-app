# ================================================
# ProGuard Rules for Construction Manager Pro
# Optimized for smallest APK size
# ================================================

# === KEEP DATA MODELS ===
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.relo.appie.domain.model.** { *; }
-keep class com.relo.appie.data.model.** { *; }

# === FIREBASE ===
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**

# Firebase Firestore - keep model classes
-keepclassmembers class com.relo.appie.domain.model.** {
    *;
}

# === HILT/DAGGER ===
-keep class dagger.** { *; }
-keep class javax.inject.** { *; }
-keep class * extends dagger.hilt.android.internal.managers.ComponentSupplier { *; }
-keep class * extends dagger.hilt.android.internal.managers.ViewComponentManager$FragmentContextWrapper { *; }

# Keep Hilt-generated components
-keep class **_HiltModules* { *; }
-keep class **_Factory { *; }
-keep class **_MembersInjector { *; }
-keep class **_Impl { *; }
-keep class **Hilt_* { *; }

# Keep Application class
-keep class com.relo.appie.ConstructionManagerApp { *; }

# Keep all ViewModels
-keep class * extends androidx.lifecycle.ViewModel { *; }
-keep class com.relo.appie.presentation.ui.** { *; }

# Keep all Hilt entry points
-keep @dagger.hilt.android.HiltAndroidApp class * { *; }
-keep @dagger.hilt.android.AndroidEntryPoint class * { *; }
-keep @dagger.hilt.InstallIn class * { *; }
-keep @dagger.Module class * { *; }
-keep @dagger.Provides class * { *; }

-keepclassmembers,allowobfuscation class * {
    @dagger.* <fields>;
    @dagger.* <methods>;
    @javax.inject.* <fields>;
    @javax.inject.* <methods>;
    @dagger.hilt.* <fields>;
    @dagger.hilt.* <methods>;
}

# === RETROFIT ===
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn retrofit2.**
-keep class retrofit2.** { *; }

# === OKHTTP ===
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class okhttp3.** { *; }
-keep class okio.** { *; }

# === COROUTINES ===
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# === COMPOSE ===
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**

# === COIL IMAGE LOADING ===
-keep class coil.** { *; }
-dontwarn coil.**

# === KOTLIN SERIALIZATION ===
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.relo.appie.**$$serializer { *; }
-keepclassmembers class com.relo.appie.** {
    *** Companion;
}
-keepclasseswithmembers class com.relo.appie.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# === REMOVE LOGGING IN RELEASE ===
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# === OPTIMIZATION FLAGS ===
-optimizationpasses 5
-dontusemixedcaseclassnames
-dontskipnonpubliclibraryclasses
-verbose
-optimizations !code/simplification/arithmetic,!field/*,!class/merging/*

# === ROOM DATABASE ===
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# === VICO CHARTS ===
-keep class com.patrykandpatrick.vico.** { *; }
-dontwarn com.patrykandpatrick.vico.**

# === APACHE POI (Excel) ===
-dontwarn org.apache.poi.**
-keep class org.apache.poi.** { *; }
-dontwarn org.apache.xmlbeans.**
-dontwarn org.apache.commons.**
-dontwarn org.openxmlformats.**

# === ITEXT PDF ===
-dontwarn com.itextpdf.**
-keep class com.itextpdf.** { *; }

# === Missing Desktop/AWT Classes (not available on Android) ===
-dontwarn java.awt.**
-dontwarn javax.swing.**
-dontwarn com.graphbuilder.**
-dontwarn sun.misc.**

# === SLF4J Logger (optional dependency) ===
-dontwarn org.slf4j.**
-dontwarn org.slf4j.impl.StaticLoggerBinder
