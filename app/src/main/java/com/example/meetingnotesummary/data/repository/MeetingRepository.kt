package com.example.meetingnotesummary.data.repository

import android.util.Log
import com.example.meetingnotesummary.data.audio.WavConverter
import com.example.meetingnotesummary.data.local.MeetingDao
import com.example.meetingnotesummary.data.local.MeetingEntity
import com.example.meetingnotesummary.data.local.MeetingStatus
import com.example.meetingnotesummary.data.local.MeetingWithTurns
import com.example.meetingnotesummary.data.local.TranscriptTurnEntity
import com.example.meetingnotesummary.domain.engine.VoiceIntelligenceEngine
import com.example.meetingnotesummary.domain.model.MeetingIntelligence
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repository class that acts as the single source of truth for meeting and transcript data.
 * Coordinates interaction between vendor-agnostic [VoiceIntelligenceEngine] and local Room persistence.
 * Manages physical audio file life-cycles to prevent storage leaks.
 */
@Singleton
class MeetingRepository @Inject constructor(
    private val voiceEngine: VoiceIntelligenceEngine,
    private val meetingDao: MeetingDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    /**
     * A flow of all saved meetings from the database ordered by time descending.
     */
    val allMeetings: Flow<List<MeetingEntity>> = meetingDao.getAllMeetings()

    /**
     * Retrieves a saved meeting along with all its segmented diarized speaker turns.
     * 
     * @param meetingId The identifier of the desired meeting record.
     * @return The [MeetingWithTurns] relation mapping metadata and speaker turns, or null if not found.
     */
    suspend fun getMeeting(meetingId: Long) = meetingDao.getMeetingWithTurns(meetingId)

    /**
     * Invokes voice intelligence analysis on a recorded audio file using the bound [VoiceIntelligenceEngine].
     * Converts the PCM audio recording into a playable WAV file, deletes the raw source PCM file to prevent disk leaks,
     * and persists the results to the local database with a meaningful derived title.
     * 
     * @param audioFile The local PCM audio file to be uploaded and analyzed.
     * @param durationSeconds Total duration of the recording session in seconds.
     * @return A [Result] containing the complete parsed [MeetingIntelligence] or failure.
     */
    suspend fun analyzeMeeting(audioFile: File, durationSeconds: Long = 0L): Result<MeetingIntelligence> {
        return withContext(ioDispatcher) {
            voiceEngine.analyzeAudio(audioFile).map { result ->
                var wavFilePath: String? = null
                try {
                    val wavFile = File(audioFile.parentFile, audioFile.nameWithoutExtension + ".wav")
                    WavConverter.convertPcmToWav(audioFile, wavFile)
                    if (wavFile.exists() && wavFile.length() > 44) {
                        wavFilePath = wavFile.absolutePath
                        // Clean up temporary raw source PCM file to prevent disk space leaks
                        try {
                            if (audioFile.exists()) {
                                audioFile.delete()
                            }
                        } catch (e: Exception) {
                            Log.w("MeetingRepository", "Failed to delete temporary PCM file: ${audioFile.absolutePath}", e)
                        }
                    }
                } catch (e: Exception) {
                    Log.e("MeetingRepository", "Error converting PCM to WAV", e)
                }

                val finalAudioPath = wavFilePath ?: audioFile.absolutePath
                val enrichedResult = result.copy(
                    audioFilePath = finalAudioPath,
                    durationSeconds = durationSeconds
                )

                // Derive a meaningful title from the first detected topic, falling back to a formatted date timestamp
                val dateStr = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date())
                val derivedTitle = result.topics.firstOrNull()?.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
                    ?: "Meeting - $dateStr"

                saveMeetingResult(
                    result = enrichedResult,
                    title = derivedTitle,
                    audioFilePath = finalAudioPath,
                    durationSeconds = durationSeconds
                )

                enrichedResult
            }
        }
    }

    /**
     * Saves a recorded meeting locally with status [MeetingStatus.PENDING_ANALYSIS]
     * so it can be safely uploaded and analyzed asynchronously or via background WorkManager sync.
     */
    suspend fun savePendingMeeting(audioFile: File, durationSeconds: Long = 0L): Long = withContext(ioDispatcher) {
        var wavFilePath: String? = null
        try {
            val wavFile = File(audioFile.parentFile, audioFile.nameWithoutExtension + ".wav")
            WavConverter.convertPcmToWav(audioFile, wavFile)
            if (wavFile.exists() && wavFile.length() > 44) {
                wavFilePath = wavFile.absolutePath
                try {
                    if (audioFile.exists()) {
                        audioFile.delete()
                    }
                } catch (e: Exception) {
                    Log.w("MeetingRepository", "Failed to delete temporary PCM file", e)
                }
            }
        } catch (e: Exception) {
            Log.e("MeetingRepository", "Error converting PCM to WAV", e)
        }

        val finalAudioPath = wavFilePath ?: audioFile.absolutePath
        val dateStr = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date())

        val pendingEntity = MeetingEntity(
            title = "Meeting - $dateStr",
            timestamp = System.currentTimeMillis(),
            transcript = "",
            summary = "Analysis pending...",
            topics = emptyList(),
            intents = emptyList(),
            audioFilePath = finalAudioPath,
            durationSeconds = durationSeconds,
            status = MeetingStatus.PENDING_ANALYSIS
        )

        meetingDao.insertMeeting(pendingEntity)
    }

    /**
     * Processes a pending meeting analysis by meeting ID.
     */
    suspend fun processPendingMeeting(meetingId: Long): Result<MeetingIntelligence> = withContext(ioDispatcher) {
        val meetingWithTurns = meetingDao.getMeetingWithTurns(meetingId)
            ?: return@withContext Result.failure(IllegalArgumentException("Meeting $meetingId not found"))

        val audioPath = meetingWithTurns.meeting.audioFilePath
            ?: return@withContext Result.failure(IllegalArgumentException("No audio file path for meeting $meetingId"))

        val audioFile = File(audioPath)
        if (!audioFile.exists()) {
            meetingDao.updateMeetingAnalysis(
                id = meetingId,
                status = MeetingStatus.FAILED,
                transcript = "",
                summary = "Audio file missing",
                topics = emptyList(),
                intents = emptyList(),
                audioFilePath = audioPath
            )
            return@withContext Result.failure(IllegalStateException("Audio file missing"))
        }

        val analysisResult = voiceEngine.analyzeAudio(audioFile)
        analysisResult.fold(
            onSuccess = { result ->
                val dateStr = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date(meetingWithTurns.meeting.timestamp))
                val derivedTitle = result.topics.firstOrNull()?.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
                    ?: "Meeting - $dateStr"

                meetingDao.updateMeetingTitle(meetingId, derivedTitle)
                meetingDao.updateMeetingAnalysis(
                    id = meetingId,
                    status = MeetingStatus.COMPLETED,
                    transcript = result.transcript,
                    summary = result.summary,
                    topics = result.topics,
                    intents = result.intents,
                    audioFilePath = audioPath
                )

                if (result.speakerTurns.isNotEmpty()) {
                    val turnEntities = result.speakerTurns.map { turn ->
                        TranscriptTurnEntity(
                            meetingId = meetingId,
                            speakerId = turn.speakerId,
                            text = turn.text,
                            startSecs = turn.startSecs,
                            endSecs = turn.endSecs
                        )
                    }
                    meetingDao.insertTranscriptTurns(turnEntities)
                }

                Result.success(result.copy(audioFilePath = audioPath, durationSeconds = meetingWithTurns.meeting.durationSeconds))
            },
            onFailure = { error ->
                Log.e("MeetingRepository", "Failed to process pending meeting $meetingId", error)
                Result.failure(error)
            }
        )
    }

    /**
     * Saves a [MeetingIntelligence] domain model into the local SQLite database as a [MeetingEntity]
     * along with a collection of associated [TranscriptTurnEntity] instances.
     * 
     * @param result The intelligence data result to persist.
     * @param title The custom title to assign to this meeting log.
     * @param audioFilePath Local absolute file path to the saved audio file.
     * @param durationSeconds Duration of the meeting in seconds.
     */
    suspend fun saveMeetingResult(
        result: MeetingIntelligence,
        title: String,
        audioFilePath: String? = null,
        durationSeconds: Long = 0L
    ) {
        withContext(ioDispatcher) {
            val meetingEntity = MeetingEntity(
                title = title,
                timestamp = System.currentTimeMillis(),
                transcript = result.transcript,
                summary = result.summary,
                topics = result.topics,
                intents = result.intents,
                audioFilePath = audioFilePath,
                durationSeconds = durationSeconds
            )
            
            meetingDao.insertMeetingWithTurns(meetingEntity) { meetingId ->
                result.speakerTurns.map { turn ->
                    TranscriptTurnEntity(
                        meetingId = meetingId,
                        speakerId = turn.speakerId,
                        text = turn.text,
                        startSecs = turn.startSecs,
                        endSecs = turn.endSecs
                    )
                }
            }
        }
    }

    /**
     * Updates the title of an existing meeting record.
     * 
     * @param meetingId The ID of the meeting.
     * @param newTitle The new meeting title.
     */
    suspend fun updateMeetingTitle(meetingId: Long, newTitle: String) = withContext(ioDispatcher) {
        meetingDao.updateMeetingTitle(meetingId, newTitle)
    }

    /**
     * Deletes a meeting and its associated transcript turns from the local database,
     * and deletes the corresponding audio file from internal disk storage.
     * 
     * @param meetingId The identifier of the meeting record to delete.
     */
    suspend fun deleteMeeting(meetingId: Long) = withContext(ioDispatcher) {
        val meetingWithTurns = meetingDao.getMeetingWithTurns(meetingId)
        meetingWithTurns?.meeting?.audioFilePath?.let { path ->
            try {
                val file = File(path)
                if (file.exists()) {
                    file.delete()
                }
            } catch (e: Exception) {
                Log.w("MeetingRepository", "Failed to delete audio file on disk for meeting $meetingId: $path", e)
            }
        }
        meetingDao.deleteMeeting(meetingId)
    }
}
