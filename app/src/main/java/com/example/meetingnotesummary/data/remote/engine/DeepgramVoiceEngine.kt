package com.example.meetingnotesummary.data.remote.engine

import com.example.meetingnotesummary.data.remote.DeepgramIntelligenceClient
import com.example.meetingnotesummary.domain.engine.VoiceIntelligenceEngine
import com.example.meetingnotesummary.domain.model.MeetingIntelligence
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [VoiceIntelligenceEngine] implementation wrapping [DeepgramIntelligenceClient].
 */
@Singleton
class DeepgramVoiceEngine @Inject constructor(
    private val client: DeepgramIntelligenceClient
) : VoiceIntelligenceEngine {

    override suspend fun analyzeAudio(
        audioFile: File,
        encoding: String?,
        sampleRate: Int?
    ): Result<MeetingIntelligence> {
        return client.analyzeAudio(audioFile, encoding, sampleRate)
    }
}
