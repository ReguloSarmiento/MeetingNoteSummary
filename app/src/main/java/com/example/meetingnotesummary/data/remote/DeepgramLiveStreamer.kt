package com.example.meetingnotesummary.data.remote

import android.util.Log
import com.deepgram.DeepgramClient
import com.deepgram.resources.listen.v1.types.ListenV1CloseStream
import com.deepgram.resources.listen.v1.types.ListenV1CloseStreamType
import com.deepgram.resources.listen.v1.websocket.V1ConnectOptions
import com.deepgram.resources.listen.v1.websocket.V1WebSocketClient
import com.deepgram.types.ListenV1InterimResults
import com.deepgram.types.ListenV1Model
import com.deepgram.types.ListenV1SmartFormat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okio.ByteString.Companion.toByteString
import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Data class representing a real-time transcript snippet result from Deepgram.
 * 
 * @property text Spoken transcript content.
 * @property isFinal True if Deepgram has finalized this utterance block, false if it's an in-progress interim hypothesis.
 */
data class LiveTranscriptResult(
    val text: String,
    val isFinal: Boolean
)

/**
 * Connection states for real-time live-streaming.
 */
sealed interface LiveStreamingState {
    object Idle : LiveStreamingState
    object Connecting : LiveStreamingState
    object Connected : LiveStreamingState
    data class Reconnecting(val attempt: Int) : LiveStreamingState
    data class Error(val throwable: Throwable) : LiveStreamingState
}

/**
 * Manages a live real-time audio streaming connection to Deepgram's WebSocket APIs.
 * Streams microphone PCM bytes, buffers audio chunks during brief drops,
 * and implements exponential backoff auto-reconnection for network resilience.
 */
@Singleton
class DeepgramLiveStreamer @Inject constructor() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()

    @Volatile
    private var wsClient: V1WebSocketClient? = null

    private val isStreamingActive = AtomicBoolean(false)
    private var reconnectAttempt = 0
    private var reconnectJob: Job? = null

    private var cachedApiKey: String = ""
    private var cachedLanguage: String? = null

    private val ringBuffer = ArrayDeque<ByteArray>()

    private val _transcriptFlow = MutableSharedFlow<LiveTranscriptResult>(
        replay = 0,
        extraBufferCapacity = 128,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val transcriptFlow: SharedFlow<LiveTranscriptResult> = _transcriptFlow.asSharedFlow()

    private val _streamingState = MutableStateFlow<LiveStreamingState>(LiveStreamingState.Idle)
    val streamingState: StateFlow<LiveStreamingState> = _streamingState.asStateFlow()

    fun startStreaming(apiKey: String, language: String? = null) {
        if (apiKey.isBlank()) {
            Log.e(TAG, "API Key is empty, cannot start streaming")
            _streamingState.value = LiveStreamingState.Error(IllegalArgumentException("Empty API key"))
            return
        }

        synchronized(lock) {
            cachedApiKey = apiKey
            cachedLanguage = language
            isStreamingActive.set(true)
            reconnectAttempt = 0
            ringBuffer.clear()
            stopStreamingInternal(isUserRequested = false)
            connectWebSocketInternal()
        }
    }

    private fun connectWebSocketInternal() {
        synchronized(lock) {
            _streamingState.value = if (reconnectAttempt > 0) {
                LiveStreamingState.Reconnecting(reconnectAttempt)
            } else {
                LiveStreamingState.Connecting
            }

            try {
                val client = DeepgramClient.builder()
                    .apiKey(cachedApiKey)
                    .build()

                val newClient = client.listen().v1().v1WebSocket()

                newClient.onConnected {
                    Log.d(TAG, "WebSocket opened successfully")
                    synchronized(lock) {
                        reconnectAttempt = 0
                        wsClient = newClient
                        _streamingState.value = LiveStreamingState.Connected
                        drainRingBufferLocked()
                    }
                }

                newClient.onResults { results ->
                    val transcriptText = results?.channel
                        ?.alternatives
                        ?.firstOrNull()
                        ?.transcript

                    val isFinal = results?.isFinal?.orElse(false) ?: false

                    if (!transcriptText.isNullOrBlank()) {
                        _transcriptFlow.tryEmit(LiveTranscriptResult(transcriptText, isFinal))
                    }
                }

                newClient.onError { error ->
                    Log.e(TAG, "WebSocket error: ${error?.message}", error)
                    handleConnectionFailure(error ?: Exception("WebSocket streaming error"))
                }

                newClient.onDisconnected {
                    Log.d(TAG, "WebSocket disconnected")
                    synchronized(lock) {
                        wsClient = null
                    }
                    if (isStreamingActive.get()) {
                        handleConnectionFailure(Exception("WebSocket disconnected unexpectedly"))
                    } else {
                        _streamingState.value = LiveStreamingState.Idle
                    }
                }

                val optionsBuilder = V1ConnectOptions.builder()
                    .model(ListenV1Model.NOVA3)
                    .encoding(com.deepgram.types.ListenV1Encoding.LINEAR16)
                    .sampleRate(com.deepgram.types.ListenV1SampleRate.of(16000))
                    .channels(com.deepgram.types.ListenV1Channels.of(1))
                    .diarize(com.deepgram.types.ListenV1Diarize.TRUE)
                    .smartFormat(ListenV1SmartFormat.TRUE)
                    .interimResults(ListenV1InterimResults.TRUE)

                if (!cachedLanguage.isNullOrBlank()) {
                    optionsBuilder.language(com.deepgram.types.ListenV1Language.of(cachedLanguage))
                }

                val options = optionsBuilder.build()
                wsClient = newClient
                newClient.connect(options)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize WebSocket client", e)
                handleConnectionFailure(e)
            }
        }
    }

    private fun handleConnectionFailure(cause: Throwable) {
        synchronized(lock) {
            if (!isStreamingActive.get()) return

            if (reconnectAttempt < MAX_RECONNECT_ATTEMPTS) {
                reconnectAttempt++
                val backoffDelayMs = (1000L * (1 shl (reconnectAttempt - 1))).coerceAtMost(8000L)
                Log.w(TAG, "Connection lost. Scheduling reconnect attempt #$reconnectAttempt in ${backoffDelayMs}ms")
                _streamingState.value = LiveStreamingState.Reconnecting(reconnectAttempt)

                reconnectJob?.cancel()
                reconnectJob = scope.launch {
                    delay(backoffDelayMs)
                    if (isStreamingActive.get()) {
                        connectWebSocketInternal()
                    }
                }
            } else {
                Log.e(TAG, "Max reconnect attempts reached. Moving to Error state.")
                _streamingState.value = LiveStreamingState.Error(cause)
            }
        }
    }

    fun sendAudioChunk(chunk: ByteArray) {
        if (chunk.isEmpty() || !isStreamingActive.get()) return

        synchronized(lock) {
            // Buffer audio chunk in ring buffer to prevent dialogue loss during brief disconnections
            if (ringBuffer.size >= MAX_RING_BUFFER_CAPACITY) {
                ringBuffer.removeFirst()
            }
            ringBuffer.addLast(chunk.copyOf())

            if (_streamingState.value == LiveStreamingState.Connected && wsClient != null) {
                drainRingBufferLocked()
            }
        }
    }

    private fun drainRingBufferLocked() {
        val client = wsClient ?: return
        while (ringBuffer.isNotEmpty()) {
            val chunk = ringBuffer.removeFirst()
            try {
                val byteString = chunk.toByteString(0, chunk.size)
                client.sendMedia(byteString)
            } catch (e: Exception) {
                Log.e(TAG, "Error sending buffered audio chunk", e)
                break
            }
        }
    }

    fun stopStreaming() {
        synchronized(lock) {
            isStreamingActive.set(false)
            reconnectJob?.cancel()
            reconnectJob = null
            stopStreamingInternal(isUserRequested = true)
        }
    }

    private fun stopStreamingInternal(isUserRequested: Boolean = false) {
        val client = wsClient
        wsClient = null

        if (client != null && isUserRequested) {
            try {
                // Send Deepgram close stream frame to ensure final transcript flush
                val closeStreamMsg = ListenV1CloseStream.builder()
                    .type(ListenV1CloseStreamType.CLOSE_STREAM)
                    .build()
                client.sendCloseStream(closeStreamMsg)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to send CloseStream signal", e)
            } finally {
                try {
                    client.disconnect()
                } catch (e: Exception) {
                    Log.e(TAG, "Error during WebSocket disconnect", e)
                }
            }
        }
        _streamingState.value = LiveStreamingState.Idle
        Log.d(TAG, "Streaming session cleanly stopped")
    }

    companion object {
        private const val TAG = "DeepgramLiveStreamer"
        private const val MAX_RECONNECT_ATTEMPTS = 3
        private const val MAX_RING_BUFFER_CAPACITY = 60 // ~3-5 seconds of audio buffer
    }
}
