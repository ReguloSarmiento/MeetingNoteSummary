package com.example.meetingnotesummary.data.repository

import com.example.meetingnotesummary.data.local.MeetingDao
import com.example.meetingnotesummary.data.local.MeetingEntity
import com.example.meetingnotesummary.data.local.MeetingWithTurns
import com.example.meetingnotesummary.data.local.TranscriptTurnEntity
import com.example.meetingnotesummary.domain.engine.VoiceIntelligenceEngine
import com.example.meetingnotesummary.domain.model.MeetingIntelligence
import com.example.meetingnotesummary.domain.model.SpeakerTurn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class MeetingRepositoryTest {

    @Test
    fun testSaveMeetingResult() = runBlocking {
        val insertedMeetings = mutableListOf<MeetingEntity>()
        val insertedTurns = mutableListOf<TranscriptTurnEntity>()

        val fakeDao = object : MeetingDao {
            override suspend fun insertMeeting(meeting: MeetingEntity): Long {
                insertedMeetings.add(meeting)
                return 42L
            }

            override suspend fun insertTranscriptTurns(turns: List<TranscriptTurnEntity>) {
                insertedTurns.addAll(turns)
            }

            override fun getAllMeetings(): Flow<List<MeetingEntity>> {
                return flowOf(insertedMeetings)
            }

            override suspend fun getMeetingWithTurns(meetingId: Long): MeetingWithTurns? {
                return null
            }

            override suspend fun deleteMeeting(meetingId: Long) {
            }

            override suspend fun updateMeetingTitle(meetingId: Long, newTitle: String) {
            }

            override suspend fun getMeetingsByStatus(status: com.example.meetingnotesummary.data.local.MeetingStatus): List<MeetingEntity> {
                return insertedMeetings.filter { it.status == status }
            }

            override suspend fun updateMeetingAnalysis(
                id: Long,
                status: com.example.meetingnotesummary.data.local.MeetingStatus,
                transcript: String,
                summary: String?,
                topics: List<String>,
                intents: List<String>,
                audioFilePath: String?
            ) {
            }
        }

        val fakeEngine = object : VoiceIntelligenceEngine {
            override suspend fun analyzeAudio(
                audioFile: File,
                encoding: String?,
                sampleRate: Int?
            ): Result<MeetingIntelligence> {
                return Result.success(
                    MeetingIntelligence(
                        transcript = "Hello world",
                        summary = "A friendly summary",
                        topics = listOf("Tech", "AI"),
                        intents = listOf("Greeting"),
                        speakerTurns = listOf(SpeakerTurn(1, "Hello world", 0.0, 2.5))
                    )
                )
            }
        }

        val repository = MeetingRepository(fakeEngine, fakeDao)

        val result = MeetingIntelligence(
            transcript = "Hello world",
            summary = "A friendly summary",
            topics = listOf("Tech", "AI"),
            intents = listOf("Greeting"),
            speakerTurns = listOf(SpeakerTurn(1, "Hello world", 0.0, 2.5))
        )

        repository.saveMeetingResult(result, "Test Title")

        assertEquals(1, insertedMeetings.size)
        assertEquals("Test Title", insertedMeetings[0].title)
        assertEquals("Hello world", insertedMeetings[0].transcript)
        assertEquals("A friendly summary", insertedMeetings[0].summary)
        assertEquals(listOf("Tech", "AI"), insertedMeetings[0].topics)
        assertEquals(listOf("Greeting"), insertedMeetings[0].intents)

        assertEquals(1, insertedTurns.size)
        assertEquals(42L, insertedTurns[0].meetingId)
        assertEquals(1, insertedTurns[0].speakerId)
        assertEquals("Hello world", insertedTurns[0].text)
        assertEquals(0.0, insertedTurns[0].startSecs, 0.001)
        assertEquals(2.5, insertedTurns[0].endSecs, 0.001)
    }

    @Test
    fun testDeleteMeeting() = runBlocking {
        val deletedIds = mutableListOf<Long>()

        val fakeDao = object : MeetingDao {
            override suspend fun insertMeeting(meeting: MeetingEntity): Long = 0L
            override suspend fun insertTranscriptTurns(turns: List<TranscriptTurnEntity>) {}
            override fun getAllMeetings(): Flow<List<MeetingEntity>> = flowOf(emptyList())
            override suspend fun getMeetingWithTurns(meetingId: Long): MeetingWithTurns? = null

            override suspend fun deleteMeeting(meetingId: Long) {
                deletedIds.add(meetingId)
            }

            override suspend fun updateMeetingTitle(meetingId: Long, newTitle: String) {}
            override suspend fun getMeetingsByStatus(status: com.example.meetingnotesummary.data.local.MeetingStatus): List<MeetingEntity> = emptyList()
            override suspend fun updateMeetingAnalysis(
                id: Long,
                status: com.example.meetingnotesummary.data.local.MeetingStatus,
                transcript: String,
                summary: String?,
                topics: List<String>,
                intents: List<String>,
                audioFilePath: String?
            ) {}
        }

        val fakeEngine = object : VoiceIntelligenceEngine {
            override suspend fun analyzeAudio(
                audioFile: File,
                encoding: String?,
                sampleRate: Int?
            ): Result<MeetingIntelligence> {
                return Result.failure(NotImplementedError())
            }
        }

        val repository = MeetingRepository(fakeEngine, fakeDao)

        repository.deleteMeeting(123L)

        assertEquals(1, deletedIds.size)
        assertEquals(123L, deletedIds[0])
    }
}
