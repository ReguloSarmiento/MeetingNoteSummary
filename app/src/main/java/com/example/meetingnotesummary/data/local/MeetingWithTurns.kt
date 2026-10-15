package com.example.meetingnotesummary.data.local

import androidx.room.Embedded
import androidx.room.Relation

/**
 * A data class that models a one-to-many relationship between a [MeetingEntity]
 * and its individual speaker turns ([TranscriptTurnEntity]).
 * 
 * @property meeting The core meeting metadata entity.
 * @property turns The associated list of chronologically ordered speaker turns.
 */
data class MeetingWithTurns(
    @Embedded val meeting: MeetingEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "meetingId"
    )
    val turns: List<TranscriptTurnEntity>
)
