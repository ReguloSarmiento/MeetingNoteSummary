package com.example.meetingnotesummary.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class MeetingStatus {
    COMPLETED,
    PENDING_ANALYSIS,
    FAILED
}

/**
 * Database entity representing a completed meeting recording and its AI intelligence results.
 * 
 * @property id Unique auto-generated identifier for the meeting.
 * @property title The title or name assigned to the meeting session.
 * @property timestamp The epoch millisecond time when the meeting was recorded.
 * @property transcript The complete unformatted or full text transcript of the meeting.
 * @property summary An AI-generated concise summary text of the meeting discussion.
 * @property topics List of key topics detected in the meeting dialogue.
 * @property intents List of detected action items, next steps, or user intents.
 * @property audioFilePath Local absolute file path to the saved WAV audio recording file.
 * @property durationSeconds Total duration of the recording in seconds.
 * @property status Current analysis status (COMPLETED, PENDING_ANALYSIS, FAILED).
 */
@Entity(tableName = "meetings")
data class MeetingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val timestamp: Long,
    val transcript: String,
    val summary: String?,
    val topics: List<String>,
    val intents: List<String>,
    val audioFilePath: String? = null,
    val durationSeconds: Long = 0L,
    val status: MeetingStatus = MeetingStatus.COMPLETED
)
