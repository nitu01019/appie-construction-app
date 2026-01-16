package com.relo.appie.di

import android.content.Context
import com.relo.appie.BuildConfig
import androidx.room.Room
import com.relo.appie.data.local.database.AppDatabase
import com.relo.appie.data.local.preferences.UserPreferences
import com.relo.appie.data.remote.api.ContentApi
import com.relo.appie.data.repository.ContentRepositoryImpl
import com.relo.appie.data.repository.UserRepositoryImpl
import com.relo.appie.domain.repository.ContentRepository
import com.relo.appie.domain.repository.UserRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import com.relo.appie.data.cache.CacheManager

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = if (com.relo.appie.BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BODY
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }

        return OkHttpClient.Builder()
            .addInterceptor(loggingInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient): Retrofit {
        return Retrofit.Builder()
            .baseUrl("https://api.example.com/") // Replace with your actual API URL
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    @Provides
    @Singleton
    fun provideContentApi(retrofit: Retrofit): ContentApi {
        return retrofit.create(ContentApi::class.java)
    }

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "construction_manager_database"
        )
        .fallbackToDestructiveMigration()
        .build()
    }

    @Provides
    @Singleton
    fun provideContentDao(database: AppDatabase) = database.contentDao()

    @Provides
    @Singleton
    fun provideMessageDao(database: AppDatabase) = database.messageDao()


    @Provides
    @Singleton
    fun provideUserPreferences(@ApplicationContext context: Context): UserPreferences {
        return UserPreferences(context)
    }

    @Provides
    @Singleton
    fun provideContentRepository(
        contentApi: ContentApi,
        contentDao: com.relo.appie.data.local.dao.ContentDao
    ): ContentRepository {
        return ContentRepositoryImpl(contentApi, contentDao)
    }

    @Provides
    @Singleton
    fun provideUserRepository(
        userPreferences: UserPreferences,
        firestore: com.google.firebase.firestore.FirebaseFirestore
    ): UserRepository {
        return UserRepositoryImpl(userPreferences, firestore)
    }

    @Provides
    @Singleton
    fun provideAttendancePreferences(@ApplicationContext context: Context): com.relo.appie.data.local.preferences.AttendancePreferences {
        return com.relo.appie.data.local.preferences.AttendancePreferences(context)
    }

    @Provides
    @Singleton
    fun provideFirebaseAuth(): com.google.firebase.auth.FirebaseAuth {
        return com.google.firebase.auth.FirebaseAuth.getInstance()
    }

    @Provides
    @Singleton
    fun provideFirebaseFirestore(): com.google.firebase.firestore.FirebaseFirestore {
        val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
        
        // Force enable network to avoid offline mode issues
        firestore.enableNetwork()
        
        android.util.Log.d("AppModule", "✅ Firestore initialized with network enabled")
        
        return firestore
    }

    @Provides
    @Singleton
    fun provideFirebaseStorage(): com.google.firebase.storage.FirebaseStorage {
        // Use default bucket as configured in google-services.json
        return com.google.firebase.storage.FirebaseStorage.getInstance()
    }
    
    @Provides
    @Singleton
    fun provideFirebasePhoneAuthService(
        firebaseAuth: com.google.firebase.auth.FirebaseAuth
    ): com.relo.appie.data.remote.firebase.FirebasePhoneAuthService {
        return com.relo.appie.data.remote.firebase.FirebasePhoneAuthService(firebaseAuth)
    }

    @Provides
    @Singleton
    fun provideAuthRepository(
        auth: com.google.firebase.auth.FirebaseAuth,
        firestore: com.google.firebase.firestore.FirebaseFirestore,
        storage: com.google.firebase.storage.FirebaseStorage,
        @ApplicationContext context: Context
    ): com.relo.appie.domain.repository.AuthRepository {
        return com.relo.appie.data.repository.AuthRepositoryImpl(auth, firestore, storage, context)
    }

    @Provides
    @Singleton
    fun provideCacheManager(
        @ApplicationContext context: Context
    ): CacheManager {
        return CacheManager(context)
    }
    
    @Provides
    @Singleton
    fun provideOtpDeliveryService(
        firestore: com.google.firebase.firestore.FirebaseFirestore
    ): com.relo.appie.data.remote.otp.OtpDeliveryService {
        return com.relo.appie.data.remote.otp.OtpDeliveryService(firestore)
    }

    @Provides
    @Singleton
    fun provideDashboardRepository(
        firestore: com.google.firebase.firestore.FirebaseFirestore,
        cacheManager: CacheManager
    ): com.relo.appie.domain.repository.DashboardRepository {
        return com.relo.appie.data.repository.DashboardRepositoryImpl(firestore, cacheManager)
    }

    @Provides
    @Singleton
    fun provideProjectRepository(
        firestore: com.google.firebase.firestore.FirebaseFirestore,
        cacheManager: CacheManager
    ): com.relo.appie.domain.repository.ProjectRepository {
        return com.relo.appie.data.repository.ProjectRepositoryImpl(firestore, cacheManager)
    }

    @Provides
    @Singleton
    fun provideExpenseRepository(
        firestore: com.google.firebase.firestore.FirebaseFirestore,
        storage: com.google.firebase.storage.FirebaseStorage,
        cacheManager: CacheManager
    ): com.relo.appie.domain.repository.ExpenseRepository {
        return com.relo.appie.data.repository.ExpenseRepositoryImpl(firestore, storage, cacheManager)
    }

    @Provides
    @Singleton
    fun provideIncomeRepository(
        firestore: com.google.firebase.firestore.FirebaseFirestore,
        storage: com.google.firebase.storage.FirebaseStorage,
        cacheManager: CacheManager
    ): com.relo.appie.domain.repository.IncomeRepository {
        return com.relo.appie.data.repository.IncomeRepositoryImpl(firestore, storage, cacheManager)
    }
    
    @Provides
    @Singleton
    fun provideCompanionSessionManager(
        @ApplicationContext context: Context
    ): com.relo.appie.data.session.CompanionSessionManager {
        return com.relo.appie.data.session.CompanionSessionManager(context)
    }

    @Provides
    @Singleton
    fun provideWorkerRepository(
        firestore: com.google.firebase.firestore.FirebaseFirestore,
        storage: com.google.firebase.storage.FirebaseStorage,
        cacheManager: CacheManager,
        otpDeliveryService: com.relo.appie.data.remote.otp.OtpDeliveryService,
        sessionManager: com.relo.appie.data.session.CompanionSessionManager
    ): com.relo.appie.domain.repository.WorkerRepository {
        return com.relo.appie.data.repository.WorkerRepositoryImpl(firestore, storage, cacheManager, otpDeliveryService, sessionManager)
    }

    @Provides
    @Singleton
    fun provideAttendanceRepository(
        firestore: com.google.firebase.firestore.FirebaseFirestore
    ): com.relo.appie.domain.repository.AttendanceRepository {
        return com.relo.appie.data.repository.AttendanceRepositoryImpl(firestore)
    }

    @Provides
    @Singleton
    fun provideDailyWorkerCountRepository(
        firestore: com.google.firebase.firestore.FirebaseFirestore
    ): com.relo.appie.domain.repository.DailyWorkerCountRepository {
        return com.relo.appie.data.repository.DailyWorkerCountRepositoryImpl(firestore)
    }

    @Provides
    @Singleton
    fun provideDailyAccountingRepository(
        firestore: com.google.firebase.firestore.FirebaseFirestore
    ): com.relo.appie.domain.repository.DailyAccountingRepository {
        return com.relo.appie.data.repository.DailyAccountingRepositoryImpl(firestore)
    }

    @Provides
    @Singleton
    fun provideCompanionRepository(
        firestore: com.google.firebase.firestore.FirebaseFirestore,
        storage: com.google.firebase.storage.FirebaseStorage,
        @ApplicationContext context: Context
    ): com.relo.appie.domain.repository.CompanionRepository {
        return com.relo.appie.data.repository.CompanionRepositoryImpl(firestore, storage, context)
    }

    @Provides
    @Singleton
    fun provideFindWorkRepository(
        firestore: com.google.firebase.firestore.FirebaseFirestore
    ): com.relo.appie.domain.repository.FindWorkRepository {
        return com.relo.appie.data.repository.FindWorkRepositoryImpl(firestore)
    }

    @Provides
    @Singleton
    fun provideLocationService(
        @ApplicationContext context: Context
    ): com.relo.appie.features.contractor_location.LocationService {
        return com.relo.appie.features.contractor_location.LocationService(context as android.app.Application)
    }

    @Provides
    @Singleton
    fun provideLocationPersistenceService(
        firestore: com.google.firebase.firestore.FirebaseFirestore
    ): com.relo.appie.features.contractor_location.LocationPersistenceService {
        return com.relo.appie.features.contractor_location.LocationPersistenceService(firestore)
    }
    @Provides
    @Singleton
    fun provideThemePreferences(@ApplicationContext context: Context): com.relo.appie.data.local.ThemePreferences {
         return com.relo.appie.data.local.ThemePreferences(context)
     }

    @Provides
    @Singleton
    fun provideUIStylePreferences(@ApplicationContext context: Context): com.relo.appie.data.local.preferences.UIStylePreferences {
        return com.relo.appie.data.local.preferences.UIStylePreferences(context)
    }

    // ═══════════════════════════════════════════════════════════════════════
    // REAL-TIME CHAT COMPONENTS
    // ═══════════════════════════════════════════════════════════════════════

    @Provides
    @Singleton
    fun provideFirestoreChatDataSource(
        firestore: com.google.firebase.firestore.FirebaseFirestore
    ): com.relo.appie.data.remote.FirestoreChatDataSource {
        return com.relo.appie.data.remote.FirestoreChatDataSource(firestore)
    }

    @Provides
    @Singleton
    fun providePresenceService(
        chatDataSource: com.relo.appie.data.remote.FirestoreChatDataSource,
        @ApplicationContext context: Context
    ): com.relo.appie.data.service.PresenceService {
        return com.relo.appie.data.service.PresenceService(chatDataSource, context as android.app.Application)
    }

    @Provides
    @Singleton
    fun provideReadReceiptService(
        firestore: com.google.firebase.firestore.FirebaseFirestore
    ): com.relo.appie.data.service.ReadReceiptService {
        return com.relo.appie.data.service.ReadReceiptService(firestore)
    }

    @Provides
    @Singleton
    fun provideChatRepository(
        messageDao: com.relo.appie.data.local.dao.MessageDao,
        firestoreDataSource: com.relo.appie.data.remote.FirestoreChatDataSource,
        presenceService: com.relo.appie.data.service.PresenceService,
        auth: com.google.firebase.auth.FirebaseAuth,
        companionSessionManager: com.relo.appie.data.session.CompanionSessionManager
    ): com.relo.appie.domain.repository.ChatRepository {
        return com.relo.appie.data.repository.ChatRepositoryImpl(
            messageDao,
            firestoreDataSource,
            presenceService,
            auth,
            companionSessionManager
        )
    }

    @Provides
    @Singleton
    fun provideSendTextMessageUseCase(repository: com.relo.appie.domain.repository.ChatRepository): com.relo.appie.domain.use_case.SendTextMessageUseCase {
        return com.relo.appie.domain.use_case.SendTextMessageUseCase(repository)
    }

    @Provides
    @Singleton
    fun provideSendProjectMessageUseCase(repository: com.relo.appie.domain.repository.ChatRepository): com.relo.appie.domain.use_case.SendProjectMessageUseCase {
        return com.relo.appie.domain.use_case.SendProjectMessageUseCase(repository)
    }

    @Provides
    @Singleton
    fun provideSendVoiceNoteUseCase(repository: com.relo.appie.domain.repository.ChatRepository): com.relo.appie.domain.use_case.SendVoiceNoteUseCase {
        return com.relo.appie.domain.use_case.SendVoiceNoteUseCase(repository)
    }

    @Provides
    @Singleton
    fun provideSendProjectVoiceNoteUseCase(repository: com.relo.appie.domain.repository.ChatRepository): com.relo.appie.domain.use_case.SendProjectVoiceNoteUseCase {
        return com.relo.appie.domain.use_case.SendProjectVoiceNoteUseCase(repository)
    }

    // ═══════════════════════════════════════════════════════════════════════
    // MEDIA & MESSAGE QUEUE MANAGERS
    // ═══════════════════════════════════════════════════════════════════════

    @Provides
    @Singleton
    fun provideMediaManager(
        @ApplicationContext context: Context,
        storage: com.google.firebase.storage.FirebaseStorage
    ): com.relo.appie.data.media.MediaManager {
        return com.relo.appie.data.media.MediaManager(context, storage)
    }

    @Provides
    @Singleton
    fun provideMessageQueueManager(
        @ApplicationContext context: Context,
        messageDao: com.relo.appie.data.local.dao.MessageDao,
        mediaManager: com.relo.appie.data.media.MediaManager,
        firestore: com.google.firebase.firestore.FirebaseFirestore
    ): com.relo.appie.data.messaging.MessageQueueManager {
        return com.relo.appie.data.messaging.MessageQueueManager(context, messageDao, mediaManager, firestore)
    }

    @Provides
    @Singleton
    fun provideDisappearingMessagesManager(
        messageDao: com.relo.appie.data.local.dao.MessageDao,
        firestore: com.google.firebase.firestore.FirebaseFirestore
    ): com.relo.appie.data.messaging.DisappearingMessagesManager {
        return com.relo.appie.data.messaging.DisappearingMessagesManager(messageDao, firestore)
    }

    @Provides
    @Singleton
    fun provideChatService(
        firestore: com.google.firebase.firestore.FirebaseFirestore,
        auth: com.google.firebase.auth.FirebaseAuth
    ): com.relo.appie.data.messaging.ChatService {
        return com.relo.appie.data.messaging.ChatService(firestore, auth)
    }

    // ═══════════════════════════════════════════════════════════════════════
    // HIRE MODULE COMPONENTS
    // ═══════════════════════════════════════════════════════════════════════

    @Provides
    @Singleton
    fun provideHirerRepository(
        firestore: com.google.firebase.firestore.FirebaseFirestore
    ): com.relo.appie.domain.repository.HirerRepository {
        return com.relo.appie.data.repository.HirerRepositoryImpl(firestore)
    }
    
    // ═══════════════════════════════════════════════════════════════════════
    // WORKER NETWORK MODULE
    // ═══════════════════════════════════════════════════════════════════════
    
    @Provides
    @Singleton
    fun provideWorkerNetworkRepository(
        firestore: com.google.firebase.firestore.FirebaseFirestore,
        storage: com.google.firebase.storage.FirebaseStorage,
        @dagger.hilt.android.qualifiers.ApplicationContext context: android.content.Context
    ): com.relo.appie.domain.repository.WorkerNetworkRepository {
        return com.relo.appie.data.repository.WorkerNetworkRepositoryImpl(firestore, storage, context)
    }
    
    // ═══════════════════════════════════════════════════════════════════════
    // WORKER DASHBOARD MODULE
    // ═══════════════════════════════════════════════════════════════════════
    
    @Provides
    @Singleton
    fun provideWorkerDashboardRepository(
        firestore: com.google.firebase.firestore.FirebaseFirestore
    ): com.relo.appie.domain.repository.WorkerDashboardRepository {
        return com.relo.appie.data.repository.WorkerDashboardRepositoryImpl(firestore)
    }
    
    // ═══════════════════════════════════════════════════════════════════════
    // COMPANION LOCATION TRACKING MODULE
    // ═══════════════════════════════════════════════════════════════════════
    
    @Provides
    @Singleton
    fun provideCompanionLocationRepository(
        firestore: com.google.firebase.firestore.FirebaseFirestore
    ): com.relo.appie.domain.repository.CompanionLocationRepository {
        return com.relo.appie.data.repository.CompanionLocationRepositoryImpl(firestore)
    }
    
    @Provides
    @Singleton
    fun provideLocationProvider(
        @dagger.hilt.android.qualifiers.ApplicationContext context: android.content.Context
    ): com.relo.appie.data.location.LocationProvider {
        return com.relo.appie.data.location.LocationProvider(context)
    }
    
    @Provides
    @Singleton
    fun provideLocationUploader(
        @dagger.hilt.android.qualifiers.ApplicationContext context: android.content.Context,
        firestore: com.google.firebase.firestore.FirebaseFirestore,
        auth: com.google.firebase.auth.FirebaseAuth
    ): com.relo.appie.data.location.LocationUploader {
        return com.relo.appie.data.location.LocationUploader(context, firestore, auth)
    }
    
    @Provides
    @Singleton
    fun provideAggressiveLocationProvider(
        @dagger.hilt.android.qualifiers.ApplicationContext context: android.content.Context,
        firestore: com.google.firebase.firestore.FirebaseFirestore
    ): com.relo.appie.data.location.AggressiveLocationProvider {
        return com.relo.appie.data.location.AggressiveLocationProvider(context, firestore)
    }
    
    @Provides
    @Singleton
    fun provideAutoLocationService(
        @dagger.hilt.android.qualifiers.ApplicationContext context: android.content.Context,
        aggressiveLocationProvider: com.relo.appie.data.location.AggressiveLocationProvider,
        firestore: com.google.firebase.firestore.FirebaseFirestore,
        auth: com.google.firebase.auth.FirebaseAuth
    ): com.relo.appie.data.location.AutoLocationService {
        return com.relo.appie.data.location.AutoLocationService(context, aggressiveLocationProvider, firestore, auth)
    }
}



