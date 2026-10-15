package com.example.meetingnotesummary.di

import android.content.Context
import androidx.room.Room
import com.example.meetingnotesummary.data.config.ApiKeyProvider
import com.example.meetingnotesummary.data.local.AppDatabase
import com.example.meetingnotesummary.data.local.MeetingDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.Json
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

/**
 * Dagger Hilt module that provides singleton scope application-wide dependencies.
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    /**
     * Provides a singleton instance of [ApiKeyProvider] to manage credential lookups.
     */
    @Provides
    @Singleton
    fun provideApiKeyProvider(): ApiKeyProvider {
        return ApiKeyProvider()
    }

    /**
     * Provides the default IO CoroutineDispatcher for asynchronous background operations.
     */
    @Provides
    @Singleton
    fun provideIoDispatcher(): CoroutineDispatcher {
        return Dispatchers.IO
    }

    /**
     * Provides a singleton instance of [OkHttpClient] with optimized timeout configurations.
     */
    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .writeTimeout(180, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    /**
     * Provides a singleton initialized Room database instance configured with destructive migrations.
     */
    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "meeting_summary_db"
        )
            .fallbackToDestructiveMigration(true)
            .build()
    }

    /**
     * Provides a singleton configured instance of Kotlinx Serialization Json.
     */
    @Provides
    @Singleton
    fun provideJson(): Json {
        return Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            isLenient = true
        }
    }

    /**
     * Provides access to the local Room data access object [MeetingDao].
     */
    @Provides
    @Singleton
    fun provideMeetingDao(database: AppDatabase): MeetingDao {
        return database.meetingDao()
    }
}
