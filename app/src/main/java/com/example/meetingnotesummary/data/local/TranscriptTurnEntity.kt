package com.example.meetingnotesummary.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Database entity representing a specific speaker turn or utterance during a meeting.
 * Linked to a parent [MeetingEntity] via a foreign key constraint.
 * 
 * @property id Unique auto-generated identifier for this specific turn.
 * @property meetingId The unique identifier of the meeting this turn belongs to.
 * @property speakerId The numerical identifier of the detected speaker (e.g., 0, 1, 2).
 * @property text The actual spoken text or dialogue utterance associated with this speaker turn.
 * @property startSecs Exact start timestamp offset in seconds.
 * @property endSecs Exact end timestamp offset in seconds.
 */
@Entity(
    tableName = "transcript_turns",
    foreignKeys = [
        ForeignKey(
            entity = MeetingEntity::class,
            parentColumns = ["id"],
            childColumns = ["meetingId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["meetingId"])]
)
data class TranscriptTurnEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val meetingId: Long,
    val speakerId: Int,
    val text: String,
    val startSecs: Double = 0.0,
    val endSecs: Double = 0.0
)
