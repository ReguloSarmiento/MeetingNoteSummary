package com.example.meetingnotesummary.ui.meeting

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.meetingnotesummary.data.audio.AudioRecorder
import com.example.meetingnotesummary.data.audio.AudioRecordingService
import com.example.meetingnotesummary.data.config.ApiKeyProvider
import com.example.meetingnotesummary.data.remote.DeepgramLiveStreamer
import com.example.meetingnotesummary.data.remote.LiveStreamingState
import com.example.meetingnotesummary.data.repository.MeetingRepository
import com.example.meetingnotesummary.domain.model.MeetingIntelligence
import dagger.hilt.android.lifecycle.HiltViewModel
import android.app.Application
import android.util.Log
import com.example.meetingnotesummary.data.worker.MeetingAnalysisWorker
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel managing the active live recording session state, real-time streaming text pipeline,
 * duration timer, audio waveform amplitude level, and controls (Start, Pause, Resume, Stop, Cancel).
 */
@HiltViewModel
class MeetingViewModel @Inject constructor(
    private val audioRecorder: AudioRecorder,
    private val deepgramLiveStreamer: DeepgramLiveStreamer,
    private val apiKeyProvider: ApiKeyProvider,
    private val meetingRepository: MeetingRepository,
    private val application: Application
) : ViewModel() {

    private val _uiState = MutableStateFlow(MeetingUiState())
    
    /**
     * Exposes the currently active stream/recording and intelligence response state metadata.
     */
    val uiState: StateFlow<MeetingUiState> = _uiState.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)

    /**
     * Dedicated high-frequency StateFlow exposing current peak audio amplitude (0.0f..1.0f) for the visualizer.
     * Separated from [uiState] to prevent high-frequency root screen recompositions.
     */
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private var currentRecordingFile: File? = null
    private var timerJob: Job? = null
    private var analysisJob: Job? = null

    init {
        // Collect live transcript results from DeepgramLiveStreamer
        viewModelScope.launch {
            deepgramLiveStreamer.transcriptFlow.collect { result ->
                _uiState.update { state ->
                    if (result.isFinal) {
                        state.copy(
                            transcripts = state.transcripts + result.text,
                            interimTranscript = ""
                        )
                    } else {
                        state.copy(
                            interimTranscript = result.text
                        )
                    }
                }
            }
        }

        // Collect streaming state
        viewModelScope.launch {
            deepgramLiveStreamer.streamingState.collect { state ->
                val isConnected = state is LiveStreamingState.Connected
                val isReconnecting = state is LiveStreamingState.Reconnecting
                val reconnectAttempt = if (state is LiveStreamingState.Reconnecting) state.attempt else 0
                val errorMsg = if (state is LiveStreamingState.Error) {
                    state.throwable.message ?: "Streaming connection error"
                } else null

                _uiState.update { current ->
                    current.copy(
                        isStreaming = isConnected,
                        isReconnecting = isReconnecting,
                        reconnectAttempt = reconnectAttempt,
                        errorMessage = errorMsg ?: current.errorMessage
                    )
                }
            }
        }

        // Collect audio chunks from AudioRecorder and forward to DeepgramLiveStreamer
        viewModelScope.launch {
            audioRecorder.audioChunkFlow.collect { chunk ->
                if (_uiState.value.isRecording && !_uiState.value.isPaused) {
                    deepgramLiveStreamer.sendAudioChunk(chunk)
                }
            }
        }

        // Collect audio level amplitude for live waveform visualizer (emitted to dedicated StateFlow)
        viewModelScope.launch {
            audioRecorder.audioLevelFlow.collect { level ->
                if (_uiState.value.isRecording && !_uiState.value.isPaused) {
                    _audioLevel.value = level
                } else {
                    _audioLevel.value = 0f
                }
            }
        }
    }

    /**
     * Initializes a new live meeting session. Validates the Deepgram API token, sets up a local cache file,
     * opens the WebSocket stream, and starts capturing raw audio data from the microphone.
     */
    fun startMeeting() {
        if (_uiState.value.isRecording) return

        val apiKey = apiKeyProvider.getDeepgramApiKey().getOrElse { error ->
            _uiState.update { current ->
                current.copy(
                    showApiKeyDialog = true,
                    errorMessage = error.message ?: "Deepgram API key is missing. Please configure your API key."
                )
            }
            return
        }

        _audioLevel.value = 0f
        _uiState.update { current ->
            current.copy(
                isRecording = true,
                isPaused = false,
                recordingSeconds = 0L,
                audioLevel = 0f,
                transcripts = emptyList(),
                interimTranscript = "",
                errorMessage = null,
                intelligenceResult = null
            )
        }

        // Generate local file for PCM recording
        val fileName = "meeting_${System.currentTimeMillis()}.pcm"
        currentRecordingFile = File(application.filesDir, fileName)

        // Start foreground service to maintain microphone capture if screen turns off or app backgrounded
        AudioRecordingService.startService(application)

        // Start Deepgram live streaming
        deepgramLiveStreamer.startStreaming(apiKey)

        // Start Audio recording and pipe chunks to Deepgram, also save to file
        audioRecorder.startRecording(currentRecordingFile)

        // Start duration ticker timer
        startTimer()
    }

    /**
     * Pauses the active recording session timer and audio capture.
     */
    fun pauseMeeting() {
        if (!_uiState.value.isRecording || _uiState.value.isPaused) return
        audioRecorder.pauseRecording()
        _audioLevel.value = 0f
        _uiState.update { it.copy(isPaused = true, audioLevel = 0f) }
    }

    /**
     * Resumes the paused recording session timer and audio capture.
     */
    fun resumeMeeting() {
        if (!_uiState.value.isRecording || !_uiState.value.isPaused) return
        audioRecorder.resumeRecording()
        _uiState.update { it.copy(isPaused = false) }
    }

    /**
     * Cancels the active recording session without saving or analyzing the audio file.
     */
    fun cancelMeeting() {
        stopTimer()
        analysisJob?.cancel()
        analysisJob = null
        audioRecorder.stopRecording()
        deepgramLiveStreamer.stopStreaming()
        AudioRecordingService.stopService(application)
        _audioLevel.value = 0f

        // Delete temporary PCM recording file if created
        currentRecordingFile?.let { file ->
            if (file.exists()) {
                file.delete()
            }
        }
        currentRecordingFile = null

        _uiState.update { MeetingUiState() }
    }

    /**
     * Resets active meeting recording state and intelligence results back to initial state.
     */
    fun resetMeetingState() {
        stopTimer()
        analysisJob?.cancel()
        analysisJob = null
        audioRecorder.stopRecording()
        deepgramLiveStreamer.stopStreaming()
        AudioRecordingService.stopService(application)
        currentRecordingFile = null
        _audioLevel.value = 0f
        _uiState.update { MeetingUiState() }
    }

    /**
     * Halts the active microphone audio capture and closes the Deepgram live WebSocket connection.
     * Subsequently initiates an asynchronous batch intelligence analysis request using the locally cached audio file.
     */
    fun stopMeeting() {
        if (!_uiState.value.isRecording) return

        stopTimer()
        analysisJob?.cancel()
        audioRecorder.stopRecording()
        deepgramLiveStreamer.stopStreaming()
        AudioRecordingService.stopService(application)
        _audioLevel.value = 0f

        _uiState.update {
            it.copy(
                isRecording = false,
                isStreaming = false,
                isPaused = false,
                isAnalyzing = true
            )
        }

        // Analyze meeting intelligence post-recording
        val recordedDuration = _uiState.value.recordingSeconds
        analysisJob = viewModelScope.launch {
            val file = currentRecordingFile
            if (file != null && file.exists()) {
                val pendingId = meetingRepository.savePendingMeeting(file, recordedDuration)
                meetingRepository.processPendingMeeting(pendingId)
                    .onSuccess { result ->
                        _uiState.update {
                            it.copy(
                                isAnalyzing = false,
                                intelligenceResult = result
                            )
                        }
                    }
                    .onFailure { error ->
                        Log.w("MeetingViewModel", "Online analysis failed, enqueueing WorkManager sync for pending ID: $pendingId", error)
                        MeetingAnalysisWorker.enqueue(application, pendingId)
                        _uiState.update {
                            it.copy(
                                isAnalyzing = false,
                                errorMessage = "Network offline or analysis failed. Meeting saved locally and scheduled for background sync."
                            )
                        }
                    }
            } else {
                _uiState.update {
                    it.copy(
                        isAnalyzing = false,
                        errorMessage = "Recording file not found for analysis"
                    )
                }
            }
        }
    }

    private fun startTimer() {
        stopTimer()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(TIMER_TICK_INTERVAL_MS)
                _uiState.update { current ->
                    if (current.isRecording && !current.isPaused) {
                        current.copy(recordingSeconds = current.recordingSeconds + 1)
                    } else {
                        current
                    }
                }
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    companion object {
        /** Duration ticker interval in milliseconds (1 second). */
        private const val TIMER_TICK_INTERVAL_MS = 1000L
    }

    /**
     * Cleans up resources, ensuring that recording and streaming are fully shut down when the ViewModel is destroyed.
     */
    override fun onCleared() {
        stopTimer()
        analysisJob?.cancel()
        analysisJob = null
        audioRecorder.stopRecording()
        deepgramLiveStreamer.stopStreaming()
    }
}

/**
 * Data state class representing the current state of a live meeting recording and its associated results.
 * 
 * @property isRecording True if the local audio microphone recorder is active.
 * @property isStreaming True if the WebSocket streamer connection to Deepgram is active.
 * @property isPaused True if the user has paused recording.
 * @property isAnalyzing True if the batch intelligence analysis process is running.
 * @property recordingSeconds Number of elapsed seconds recorded in current session.
 * @property audioLevel Current peak audio amplitude normalized between 0.0f and 1.0f for visualizer.
 * @property transcripts A running list of finalized text snippets received in real-time from live streaming.
 * @property interimTranscript Current in-progress hypothesis transcript snippet as the user is speaking.
 * @property intelligenceResult The comprehensive finalized intelligence insights from Deepgram.
 * @property errorMessage Present if any failure or configuration error occurs.
 */
data class MeetingUiState(
    val isRecording: Boolean = false,
    val isStreaming: Boolean = false,
    val isReconnecting: Boolean = false,
    val reconnectAttempt: Int = 0,
    val isPaused: Boolean = false,
    val isAnalyzing: Boolean = false,
    val recordingSeconds: Long = 0L,
    val audioLevel: Float = 0.0f,
    val transcripts: List<String> = emptyList(),
    val interimTranscript: String = "",
    val intelligenceResult: MeetingIntelligence? = null,
    val errorMessage: String? = null,
    val showApiKeyDialog: Boolean = false
)
