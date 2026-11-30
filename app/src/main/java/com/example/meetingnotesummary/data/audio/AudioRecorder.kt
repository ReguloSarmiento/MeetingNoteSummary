package com.example.meetingnotesummary.data.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * A production-grade singleton utility responsible for recording raw PCM audio from the device microphone.
 * Built with thread-safe atomic state management, non-blocking backpressure-safe SharedFlow streaming,
 * and zero-allocation hot-path amplitude calculations for real-time waveform visualizers.
 */
@Singleton
class AudioRecorder @Inject constructor() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var recordingJob: Job? = null

    private val isRecording = AtomicBoolean(false)
    private val isPaused = AtomicBoolean(false)

    /**
     * SharedFlow stream of raw PCM audio byte chunks emitted in real time.
     * Configured with a drop-oldest backpressure buffer strategy to guarantee real-time audio safety
     * without blocking the capture thread if downstream consumers (network/disk) lag.
     */
    private val _audioChunkFlow = MutableSharedFlow<ByteArray>(
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val audioChunkFlow: SharedFlow<ByteArray> = _audioChunkFlow.asSharedFlow()

    /**
     * SharedFlow stream of normalized peak audio amplitude levels (0.0f to 1.0f) for live UI visualizers.
     */
    private val _audioLevelFlow = MutableSharedFlow<Float>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val audioLevelFlow: SharedFlow<Float> = _audioLevelFlow.asSharedFlow()

    /**
     * Starts recording raw 16-bit mono PCM audio from the microphone asynchronously on Dispatchers.IO.
     * 
     * @param outputFile Optional file where captured audio chunks will be written buffered in PCM format.
     * @param onAudioChunk Optional callback triggered whenever a new chunk of audio bytes is captured.
     */
    @SuppressLint("MissingPermission")
    fun startRecording(
        outputFile: File? = null,
        onAudioChunk: ((ByteArray) -> Unit)? = null
    ) {
        // Atomically ensure we only start recording if not already active
        if (!isRecording.compareAndSet(false, true)) return
        isPaused.set(false)

        recordingJob = scope.launch {
            val currentJob = coroutineContext[Job]
            var audioRecord: AudioRecord? = null
            var outputStream: OutputStream? = null

            try {
                val sampleRate = SAMPLE_RATE_HZ
                val channelConfig = AudioFormat.CHANNEL_IN_MONO
                val audioFormat = AudioFormat.ENCODING_PCM_16BIT
                val minBufferSize = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)

                if (minBufferSize <= 0) {
                    Log.e(TAG, "Invalid audio buffer size: $minBufferSize")
                    return@launch
                }

                // Initialize AudioRecord hardware session
                audioRecord = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    channelConfig,
                    audioFormat,
                    minBufferSize
                )

                if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                    Log.e(TAG, "AudioRecord initialization failed")
                    return@launch
                }

                // Open buffered file output stream if output file is specified
                outputFile?.let { outputStream = FileOutputStream(it).buffered() }
                audioRecord.startRecording()

                val buffer = ByteArray(minBufferSize)

                // Main recording loop running safely on background IO dispatcher
                while (isActive && isRecording.get()) {
                    if (isPaused.get()) {
                        _audioLevelFlow.tryEmit(0f)
                        kotlinx.coroutines.delay(PAUSE_POLL_DELAY_MS)
                        continue
                    }

                    val read = audioRecord.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        outputStream?.write(buffer, 0, read)

                        val chunk = if (read == buffer.size) buffer.copyOf() else buffer.copyOf(read)
                        onAudioChunk?.invoke(chunk)

                        // Non-blocking emissions using tryEmit to prevent backpressure bottlenecks
                        _audioChunkFlow.tryEmit(chunk)
                        _audioLevelFlow.tryEmit(calculateMaxAmplitude(buffer, read))
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error during audio recording", e)
            } finally {
                // Ensure reliable resource cleanup and hardware release in finally block
                runCatching {
                    if (audioRecord?.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        audioRecord.stop()
                    }
                    audioRecord?.release()
                    outputStream?.flush()
                    outputStream?.close()
                }
                if (recordingJob === currentJob) {
                    isRecording.set(false)
                    isPaused.set(false)
                }
            }
        }
    }

    /**
     * Pauses the active recording session, muting audio amplitude levels without tearing down hardware capture.
     */
    fun pauseRecording() {
        if (isRecording.get()) {
            isPaused.set(true)
        }
    }

    /**
     * Resumes a paused recording session.
     */
    fun resumeRecording() {
        if (isRecording.get()) {
            isPaused.set(false)
        }
    }

    /**
     * Stops recording, cancels the background coroutine job immediately, and releases all resources.
     */
    fun stopRecording() {
        if (!isRecording.get()) return
        isRecording.set(false)
        isPaused.set(false)
        recordingJob?.cancel()
        recordingJob = null
    }

    /**
     * Returns true if audio recording is currently active.
     */
    fun isRecording(): Boolean = isRecording.get()

    /**
     * Returns true if audio recording is currently paused.
     */
    fun isPaused(): Boolean = isPaused.get()

    /**
     * Calculates normalized peak amplitude for 16-bit little-endian PCM audio samples
     * using direct bit-shifting (`(high shl 8) or low`) to avoid object allocations in the hot path.
     */
    private fun calculateMaxAmplitude(buffer: ByteArray, bytesRead: Int): Float {
        var max = 0
        var i = 0
        while (i < bytesRead - 1) {
            val low = buffer[i].toInt() and 0xFF
            val high = buffer[i + 1].toInt()
            val sample = abs((high shl 8) or low)
            if (sample > max) {
                max = sample
            }
            i += 2
        }
        return (max / MAX_16BIT_PCM_SAMPLE_VALUE).coerceIn(0.0f, 1.0f)
    }

    companion object {
        private const val TAG = "AudioRecorder"
        private const val SAMPLE_RATE_HZ = 16000
        private const val PAUSE_POLL_DELAY_MS = 100L
        private const val MAX_16BIT_PCM_SAMPLE_VALUE = 32768.0f
    }
}
