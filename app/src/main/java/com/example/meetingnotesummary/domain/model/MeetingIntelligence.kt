package com.example.meetingnotesummary.domain.model

/**
 * Generic domain representation of AI meeting intelligence analysis.
 * 
 * @property transcript Full unformatted or formatted meeting text.
 * @property summary Concise AI-generated meeting summary text.
 * @property topics List of key discussion topics detected during the meeting.
 * @property intents List of detected action items or user intents.
 * @property speakerTurns List of diarized [SpeakerTurn] utterances.
 * @property audioFilePath Local absolute file path to the saved playable audio file.
 * @property durationSeconds Duration of the meeting recording in seconds.
 */
data class MeetingIntelligence(
    val transcript: String,
    val summary: String?,
    val topics: List<String>,
    val intents: List<String>,
    val speakerTurns: List<SpeakerTurn>,
    val audioFilePath: String? = null,
    val durationSeconds: Long = 0L
)

/**
 * Generic domain representation of an individual speaker utterance turn.
 * 
 * @property speakerId Numerical identifier for the speaker.
 * @property text The spoken dialogue text.
 * @property startSecs Exact start timestamp offset in seconds from the beginning of the audio.
 * @property endSecs Exact end timestamp offset in seconds from the beginning of the audio.
 */
data class SpeakerTurn(
    val speakerId: Int,
    val text: String,
    val startSecs: Double = 0.0,
    val endSecs: Double = 0.0
)
