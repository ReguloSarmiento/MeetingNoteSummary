package com.example.meetingnotesummary.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * The main Room database configuration for the application.
 * Persists meeting intelligence data including metadata, transcripts, and speaker turns.
 */
@Database(
    entities = [MeetingEntity::class, TranscriptTurnEntity::class],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    /**
     * Provides access to the meeting and transcript data access object.
     * 
     * @return The [MeetingDao] instance.
     */
    abstract fun meetingDao(): MeetingDao
}
