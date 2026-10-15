package com.example.meetingnotesummary.data.config

import com.example.meetingnotesummary.BuildConfig
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Configuration manager responsible for resolving the Deepgram API authentication credential key.
 * Inspects BuildConfig constants generated from local.properties.
 */
@Singleton
class ApiKeyProvider @Inject constructor() {

    /**
     * Resolves the configured Deepgram API key token from build properties.
     * 
     * @return A [Result.success] containing the secret API key string if found, or [Result.failure] with [IllegalStateException].
     */
    fun getDeepgramApiKey(): Result<String> {
        val apiKey = BuildConfig.DEEPGRAM_API_KEY
        if (apiKey.isNotBlank()) {
            return Result.success(apiKey)
        }

        return Result.failure(
            IllegalStateException("Deepgram API Key is missing. Please set DEEPGRAM_API_KEY in local.properties.")
        )
    }
}
