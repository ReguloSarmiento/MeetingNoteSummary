package com.example.meetingnotesummary.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object (DAO) for managing meetings and their corresponding transcript turns in the local database.
 */
@Dao
interface MeetingDao {
    /**
     * Inserts a new meeting or replaces an existing one if a conflict occurs.
     * 
     * @param meeting The [MeetingEntity] to be inserted.
     * @return The auto-generated row ID of the inserted meeting.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeeting(meeting: MeetingEntity): Long

    /**
     * Inserts a list of transcript speaker turns into the database.
     * 
     * @param turns The list of [TranscriptTurnEntity] objects to be inserted.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTranscriptTurns(turns: List<TranscriptTurnEntity>)

    /**
     * Atomically inserts a meeting entity and its associated transcript speaker turns in a single database transaction.
     * 
     * @param meeting The [MeetingEntity] to insert.
     * @param turnsProvider Closure providing the list of [TranscriptTurnEntity] instances initialized with the meeting ID.
     * @return The generated meeting row ID.
     */
    @Transaction
    suspend fun insertMeetingWithTurns(
        meeting: MeetingEntity,
        turnsProvider: (Long) -> List<TranscriptTurnEntity>
    ): Long {
        val meetingId = insertMeeting(meeting)
        val turns = turnsProvider(meetingId)
        if (turns.isNotEmpty()) {
            insertTranscriptTurns(turns)
        }
        return meetingId
    }

    /**
     * Retrieves all recorded meetings ordered by their creation timestamp in descending order.
     * 
     * @return A [Flow] emitting the list of all [MeetingEntity] records.
     */
    @Query("SELECT * FROM meetings ORDER BY timestamp DESC")
    fun getAllMeetings(): Flow<List<MeetingEntity>>

    /**
     * Retrieves a specific meeting along with all its related speaker turns as a single transaction.
     * 
     * @param meetingId The ID of the meeting to fetch.
     * @return The [MeetingWithTurns] relation, or null if no meeting matches the ID.
     */
    @Transaction
    @Query("SELECT * FROM meetings WHERE id = :meetingId")
    suspend fun getMeetingWithTurns(meetingId: Long): MeetingWithTurns?

    /**
     * Deletes a specific meeting record from the database. Corresponding transcript turns
     * are deleted automatically due to the cascade foreign key constraint.
     * 
     * @param meetingId The ID of the meeting to delete.
     */
    @Query("DELETE FROM meetings WHERE id = :meetingId")
    suspend fun deleteMeeting(meetingId: Long)

    /**
     * Updates the title of a specific meeting.
     * 
     * @param meetingId The ID of the meeting to update.
     * @param newTitle The new title string.
     */
    @Query("UPDATE meetings SET title = :newTitle WHERE id = :meetingId")
    suspend fun updateMeetingTitle(meetingId: Long, newTitle: String)

    /**
     * Retrieves all meetings matching a specific status.
     */
    @Query("SELECT * FROM meetings WHERE status = :status ORDER BY timestamp DESC")
    suspend fun getMeetingsByStatus(status: MeetingStatus): List<MeetingEntity>

    /**
     * Updates the analysis result and status of a specific meeting record.
     */
    @Query("UPDATE meetings SET status = :status, transcript = :transcript, summary = :summary, topics = :topics, intents = :intents, audioFilePath = :audioFilePath WHERE id = :id")
    suspend fun updateMeetingAnalysis(
        id: Long,
        status: MeetingStatus,
        transcript: String,
        summary: String?,
        topics: List<String>,
        intents: List<String>,
        audioFilePath: String?
    )
}
