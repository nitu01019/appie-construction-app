package com.relo.appie.di

import android.content.Context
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
            level = HttpLoggingInterceptor.Level.BODY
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
        ).build()
    }

    @Provides
    @Singleton
    fun provideContentDao(database: AppDatabase) = database.contentDao()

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
    fun provideFirebaseAuth(): com.google.firebase.auth.FirebaseAuth {
        return com.google.firebase.auth.FirebaseAuth.getInstance()
    }

    @Provides
    @Singleton
    fun provideFirebaseFirestore(): com.google.firebase.firestore.FirebaseFirestore {
        return com.google.firebase.firestore.FirebaseFirestore.getInstance()
    }

    @Provides
    @Singleton
    fun provideFirebaseStorage(): com.google.firebase.storage.FirebaseStorage {
        return com.google.firebase.storage.FirebaseStorage.getInstance()
    }

    @Provides
    @Singleton
    fun provideAuthRepository(
        auth: com.google.firebase.auth.FirebaseAuth,
        firestore: com.google.firebase.firestore.FirebaseFirestore,
        storage: com.google.firebase.storage.FirebaseStorage
    ): com.relo.appie.domain.repository.AuthRepository {
        return com.relo.appie.data.repository.AuthRepositoryImpl(auth, firestore, storage)
    }

    @Provides
    @Singleton
    fun provideCacheManager(): CacheManager {
        return CacheManager()
    }

    @Provides
    @Singleton
    fun provideDashboardRepository(
        firestore: com.google.firebase.firestore.FirebaseFirestore
    ): com.relo.appie.domain.repository.DashboardRepository {
        return com.relo.appie.data.repository.DashboardRepositoryImpl(firestore)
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
    fun provideWorkerRepository(
        firestore: com.google.firebase.firestore.FirebaseFirestore,
        storage: com.google.firebase.storage.FirebaseStorage,
        cacheManager: CacheManager
    ): com.relo.appie.domain.repository.WorkerRepository {
        return com.relo.appie.data.repository.WorkerRepositoryImpl(firestore, storage, cacheManager)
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
    fun provideDailyAccountingRepository(
        firestore: com.google.firebase.firestore.FirebaseFirestore
    ): com.relo.appie.domain.repository.DailyAccountingRepository {
        return com.relo.appie.data.repository.DailyAccountingRepositoryImpl(firestore)
    }

    @Provides
    @Singleton
    fun provideCompanionRepository(
        firestore: com.google.firebase.firestore.FirebaseFirestore
    ): com.relo.appie.domain.repository.CompanionRepository {
        return com.relo.appie.data.repository.CompanionRepositoryImpl(firestore)
    }

    @Provides
    @Singleton
    fun provideWorkRequestRepository(
        firestore: com.google.firebase.firestore.FirebaseFirestore
    ): com.relo.appie.domain.repository.WorkRequestRepository {
        return com.relo.appie.data.repository.WorkRequestRepositoryImpl(firestore)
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
}



