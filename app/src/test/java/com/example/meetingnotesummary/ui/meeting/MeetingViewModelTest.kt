package com.example.meetingnotesummary.ui.meeting

import android.app.Application
import com.example.meetingnotesummary.data.audio.AudioRecorder
import com.example.meetingnotesummary.data.config.ApiKeyProvider
import com.example.meetingnotesummary.data.local.MeetingDao
import com.example.meetingnotesummary.data.local.MeetingEntity
import com.example.meetingnotesummary.data.local.MeetingWithTurns
import com.example.meetingnotesummary.data.local.TranscriptTurnEntity
import com.example.meetingnotesummary.data.remote.DeepgramLiveStreamer
import com.example.meetingnotesummary.data.repository.MeetingRepository
import com.example.meetingnotesummary.domain.engine.VoiceIntelligenceEngine
import com.example.meetingnotesummary.domain.model.MeetingIntelligence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class MeetingViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class TestApplication(private val filesDirectory: File) : Application() {
        override fun getFilesDir(): File = filesDirectory
    }

    @Test
    fun testInitialState() {
        val fakeDao = object : MeetingDao {
            override suspend fun insertMeeting(meeting: MeetingEntity): Long = 1L
            override suspend fun insertTranscriptTurns(turns: List<TranscriptTurnEntity>) {}
            override fun getAllMeetings(): Flow<List<MeetingEntity>> = flowOf(emptyList())
            override suspend fun getMeetingWithTurns(meetingId: Long): MeetingWithTurns? = null
            override suspend fun deleteMeeting(meetingId: Long) {}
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
            override suspend fun analyzeAudio(audioFile: File, encoding: String?, sampleRate: Int?): Result<MeetingIntelligence> {
                return Result.failure(UnsupportedOperationException())
            }
        }
        val repository = MeetingRepository(fakeEngine, fakeDao, testDispatcher)
        val audioRecorder = AudioRecorder()
        val streamer = DeepgramLiveStreamer()
        val apiKeyProvider = ApiKeyProvider()
        val app = TestApplication(tempFolder.root)

        val viewModel = MeetingViewModel(
            audioRecorder = audioRecorder,
            deepgramLiveStreamer = streamer,
            apiKeyProvider = apiKeyProvider,
            meetingRepository = repository,
            application = app
        )

        val state = viewModel.uiState.value
        assertFalse(state.isRecording)
        assertFalse(state.isPaused)
        assertFalse(state.isStreaming)
        assertFalse(state.isAnalyzing)
        assertEquals(0L, state.recordingSeconds)
        assertEquals(0f, state.audioLevel)
        assertTrue(state.transcripts.isEmpty())
        assertEquals("", state.interimTranscript)
        assertNull(state.errorMessage)
        assertNull(state.intelligenceResult)
    }

    @Test
    fun testPauseAndResumeMeetingState() = runTest {
        val fakeDao = object : MeetingDao {
            override suspend fun insertMeeting(meeting: MeetingEntity): Long = 1L
            override suspend fun insertTranscriptTurns(turns: List<TranscriptTurnEntity>) {}
            override fun getAllMeetings(): Flow<List<MeetingEntity>> = flowOf(emptyList())
            override suspend fun getMeetingWithTurns(meetingId: Long): MeetingWithTurns? = null
            override suspend fun deleteMeeting(meetingId: Long) {}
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
            override suspend fun analyzeAudio(audioFile: File, encoding: String?, sampleRate: Int?): Result<MeetingIntelligence> {
                return Result.failure(UnsupportedOperationException())
            }
        }
        val repository = MeetingRepository(fakeEngine, fakeDao, testDispatcher)
        val audioRecorder = AudioRecorder()
        val streamer = DeepgramLiveStreamer()
        val apiKeyProvider = ApiKeyProvider()
        val app = TestApplication(tempFolder.root)

        val viewModel = MeetingViewModel(
            audioRecorder = audioRecorder,
            deepgramLiveStreamer = streamer,
            apiKeyProvider = apiKeyProvider,
            meetingRepository = repository,
            application = app
        )

        // Pause when not recording has no effect
        viewModel.pauseMeeting()
        assertFalse(viewModel.uiState.value.isPaused)

        // Cancel resets state cleanly
        viewModel.cancelMeeting()
        assertFalse(viewModel.uiState.value.isRecording)
        assertFalse(viewModel.uiState.value.isPaused)

        // Reset state
        viewModel.resetMeetingState()
        assertEquals(MeetingUiState(), viewModel.uiState.value)
    }
}
