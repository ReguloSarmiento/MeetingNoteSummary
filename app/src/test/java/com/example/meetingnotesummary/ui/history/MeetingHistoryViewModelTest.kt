package com.example.meetingnotesummary.ui.history

import com.example.meetingnotesummary.data.local.MeetingDao
import com.example.meetingnotesummary.data.local.MeetingEntity
import com.example.meetingnotesummary.data.local.MeetingWithTurns
import com.example.meetingnotesummary.data.local.TranscriptTurnEntity
import com.example.meetingnotesummary.data.repository.MeetingRepository
import com.example.meetingnotesummary.domain.engine.VoiceIntelligenceEngine
import com.example.meetingnotesummary.domain.model.MeetingIntelligence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class MeetingHistoryViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testSelectAndDeleteMeeting() = runTest {
        val meetingList = MutableStateFlow(
            listOf(
                MeetingEntity(
                    id = 100L,
                    title = "Test Meeting",
                    timestamp = 1000L,
                    transcript = "Sample",
                    summary = "Summary",
                    topics = emptyList(),
                    intents = emptyList()
                )
            )
        )

        val fakeDao = object : MeetingDao {
            override suspend fun insertMeeting(meeting: MeetingEntity): Long = 0L
            override suspend fun insertTranscriptTurns(turns: List<TranscriptTurnEntity>) {}
            override fun getAllMeetings(): Flow<List<MeetingEntity>> = meetingList
            override suspend fun getMeetingWithTurns(meetingId: Long): MeetingWithTurns? {
                val entity = meetingList.value.find { it.id == meetingId } ?: return null
                return MeetingWithTurns(meeting = entity, turns = emptyList())
            }

            override suspend fun deleteMeeting(meetingId: Long) {
                meetingList.value = meetingList.value.filterNot { it.id == meetingId }
            }

            override suspend fun updateMeetingTitle(meetingId: Long, newTitle: String) {
                meetingList.value = meetingList.value.map {
                    if (it.id == meetingId) it.copy(title = newTitle) else it
                }
            }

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

        val repository = MeetingRepository(fakeEngine, fakeDao, testDispatcher)
        val viewModel = MeetingHistoryViewModel(repository)

        // Select meeting 100L
        viewModel.selectMeeting(100L)
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(100L, viewModel.uiState.value.selectedMeeting?.meeting?.id)

        // Delete meeting 100L
        viewModel.deleteMeeting(100L)
        testDispatcher.scheduler.advanceUntilIdle()

        // Verify selected meeting was cleared and list updated
        assertNull(viewModel.uiState.value.selectedMeeting)
        assertEquals(0, viewModel.meetings.value.size)
    }
}
