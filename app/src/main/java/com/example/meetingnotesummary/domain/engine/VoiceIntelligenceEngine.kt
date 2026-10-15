package com.example.meetingnotesummary.domain.engine

import com.example.meetingnotesummary.domain.model.MeetingIntelligence
import java.io.File

/**
 * Abstraction for AI Voice/Audio processing providers (e.g., Deepgram, Whisper, AssemblyAI).
 */
interface VoiceIntelligenceEngine {
    /**
     * Analyzes a recorded audio file and returns unified meeting insights.
     * 
     * @param audioFile The local audio file to analyze.
     * @param encoding Optional audio encoding configuration override.
     * @param sampleRate Optional audio sample rate configuration override.
     * @return A [Result] containing the [MeetingIntelligence] or failure.
     */
    suspend fun analyzeAudio(
        audioFile: File,
        encoding: String? = null,
        sampleRate: Int? = null
    ): Result<MeetingIntelligence>
}
