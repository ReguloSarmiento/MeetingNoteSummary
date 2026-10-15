package com.example.meetingnotesummary.data.remote

import android.util.Log
import com.example.meetingnotesummary.data.config.ApiKeyProvider
import com.example.meetingnotesummary.domain.model.MeetingIntelligence
import com.example.meetingnotesummary.domain.model.SpeakerTurn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class DeepgramResponse(
    val results: DeepgramResults? = null
)

@Serializable
data class DeepgramResults(
    val channels: List<DeepgramChannel>? = null,
    val utterances: List<DeepgramUtterance>? = null,
    val summary: DeepgramSummary? = null,
    val topics: DeepgramTopicsContainer? = null,
    val intents: DeepgramIntentsContainer? = null
)

@Serializable
data class DeepgramUtterance(
    val speaker: Int? = null,
    val transcript: String? = null,
    val start: Double? = null,
    val end: Double? = null
)

@Serializable
data class DeepgramChannel(
    val alternatives: List<DeepgramAlternative>? = null
)

@Serializable
data class DeepgramAlternative(
    val transcript: String? = null,
    val words: List<DeepgramWord>? = null
)

@Serializable
data class DeepgramWord(
    val word: String? = null,
    val speaker: Int? = null,
    val start: Double? = null,
    val end: Double? = null
)

@Serializable
data class DeepgramSummary(
    val short: String? = null
)

@Serializable
data class DeepgramTopicsContainer(
    val segments: List<DeepgramTopicSegment>? = null
)

@Serializable
data class DeepgramTopicSegment(
    val topics: List<DeepgramTopicItem>? = null
)

@Serializable
data class DeepgramTopicItem(
    val topic: String? = null
)

@Serializable
data class DeepgramIntentsContainer(
    val segments: List<DeepgramIntentSegment>? = null
)

@Serializable
data class DeepgramIntentSegment(
    val intents: List<DeepgramIntentItem>? = null
)

@Serializable
data class DeepgramIntentItem(
    val intent: String? = null
)

/**
 * REST client for communicating with Deepgram's audio listening and intelligence APIs.
 * Handles uploading local PCM audio files to extract full transcripts, diarized speaker turns, summaries, topics, and intents.
 */
@Singleton
class DeepgramIntelligenceClient @Inject constructor(
    private val client: OkHttpClient,
    private val apiKeyProvider: ApiKeyProvider,
    private val json: Json
) {

    private val batchPostClient: OkHttpClient = client.newBuilder()
        .protocols(listOf(okhttp3.Protocol.HTTP_1_1))
        .build()

    /**
     * Sends a recorded audio file to Deepgram Listening and Intelligence APIs for synchronous batch analysis.
     * Extracts full structured data including diarization, summary v2, topics, and intents.
     * Automatically falls back to pure transcription and diarization if intelligence features are unsupported for the language.
     * 
     * @param audioFile The local file containing audio data.
     * @param encoding Optional audio encoding configuration override.
     * @param sampleRate Optional audio sample rate configuration override.
     * @return A [Result] containing the [MeetingIntelligence] or failure.
     */
    suspend fun analyzeAudio(
        audioFile: File,
        encoding: String? = null,
        sampleRate: Int? = null
    ): Result<MeetingIntelligence> = withContext(Dispatchers.IO) {
        val apiKey = apiKeyProvider.getDeepgramApiKey().getOrElse { error ->
            Log.e("DeepgramIntelligence", "API Key resolution failed", error)
            return@withContext Result.failure(error)
        }

        if (!audioFile.exists()) {
            Log.e("DeepgramIntelligence", "Audio file does not exist: ${audioFile.absolutePath}")
            return@withContext Result.failure(IllegalArgumentException("Audio file does not exist"))
        }

        try {
            // First attempt: full intelligence analysis (summarize, topics, intents)
            val fullResult = executeAnalysisRequest(
                audioFile = audioFile,
                apiKey = apiKey,
                encoding = encoding,
                sampleRate = sampleRate,
                includeIntelligence = true
            )

            if (fullResult.isSuccess) {
                return@withContext fullResult
            }

            // Fallback attempt: if full intelligence failed (e.g. non-English audio where summarize/topics/intents is unsupported),
            // request transcription + diarization with auto-language detection!
            Log.w("DeepgramIntelligence", "Full intelligence request failed, trying fallback transcription + diarization...")
            executeAnalysisRequest(
                audioFile = audioFile,
                apiKey = apiKey,
                encoding = encoding,
                sampleRate = sampleRate,
                includeIntelligence = false
            )
        } catch (e: Exception) {
            Log.e("DeepgramIntelligence", "Error analyzing audio", e)
            Result.failure(e)
        }
    }

    private fun executeAnalysisRequest(
        audioFile: File,
        apiKey: String,
        encoding: String?,
        sampleRate: Int?,
        includeIntelligence: Boolean
    ): Result<MeetingIntelligence> {
        val isPcm = audioFile.name.endsWith(".pcm", ignoreCase = true)
        val mediaType = if (isPcm) "audio/raw".toMediaType() else "application/octet-stream".toMediaType()
        val requestBody = audioFile.asRequestBody(mediaType)

        val finalEncoding = encoding ?: if (isPcm) "linear16" else null
        val finalSampleRate = sampleRate ?: if (isPcm) 16000 else null

        val urlBuilder = "https://api.deepgram.com/v1/listen".toHttpUrl().newBuilder()
            .addQueryParameter("model", "nova-2")
            .addQueryParameter("detect_language", "true")
            .addQueryParameter("diarize", "true")
            .addQueryParameter("utterances", "true")
            .addQueryParameter("punctuate", "true")
            .addQueryParameter("smart_format", "true")

        if (includeIntelligence) {
            urlBuilder.addQueryParameter("summarize", "v2")
            urlBuilder.addQueryParameter("topics", "true")
            urlBuilder.addQueryParameter("intents", "true")
        }

        if (finalEncoding != null) {
            urlBuilder.addQueryParameter("encoding", finalEncoding)
        }
        if (finalSampleRate != null) {
            urlBuilder.addQueryParameter("sample_rate", finalSampleRate.toString())
            urlBuilder.addQueryParameter("channels", "1")
        }

        val request = Request.Builder()
            .url(urlBuilder.build())
            .addHeader("Authorization", "Token $apiKey")
            .post(requestBody)
            .build()

        batchPostClient.newCall(request).execute().use { response ->
            val responseBody = response.body?.string()
            if (!response.isSuccessful) {
                Log.e("DeepgramIntelligence", "API call failed (intelligence=$includeIntelligence) code: ${response.code}, body: $responseBody")
                val cleanMsg = if (responseBody?.contains("<html", ignoreCase = true) == true) {
                    "API error (${response.code}): Server rejected audio POST request."
                } else {
                    responseBody ?: "API error (${response.code}): ${response.message}"
                }
                return Result.failure(IOException(cleanMsg))
            }

            if (responseBody.isNullOrBlank()) {
                return Result.failure(IOException("Empty response body received from Deepgram"))
            }

            val responseData = json.decodeFromString<DeepgramResponse>(responseBody)
            val resultsObj = responseData.results
                ?: return Result.failure(IOException("Missing results object in Deepgram response"))

            val alternativeObj = resultsObj.channels?.firstOrNull()?.alternatives?.firstOrNull()
            val transcript = alternativeObj?.transcript ?: ""

            val speakerTurns = mutableListOf<SpeakerTurn>()

            // Prefer utterances array for diarized multi-speaker turns with precise timestamps
            val utterances = resultsObj.utterances
            if (!utterances.isNullOrEmpty()) {
                utterances.forEach { u ->
                    val text = u.transcript?.trim() ?: ""
                    if (text.isNotBlank()) {
                        speakerTurns.add(
                            SpeakerTurn(
                                speakerId = u.speaker ?: 0,
                                text = text,
                                startSecs = u.start ?: 0.0,
                                endSecs = u.end ?: 0.0
                            )
                        )
                    }
                }
            } else {
                // Fallback to word-level speaker clustering
                val words = alternativeObj?.words
                if (words != null) {
                    var currentSpeaker = -1
                    var turnStartSecs = 0.0
                    var turnEndSecs = 0.0
                    val currentText = StringBuilder()

                    for (wordObj in words) {
                        val word = wordObj.word ?: ""
                        val speaker = wordObj.speaker ?: 0
                        val wStart = wordObj.start ?: 0.0
                        val wEnd = wordObj.end ?: 0.0

                        if (speaker != currentSpeaker) {
                            if (currentText.isNotEmpty()) {
                                speakerTurns.add(
                                    SpeakerTurn(
                                        speakerId = currentSpeaker,
                                        text = currentText.toString().trim(),
                                        startSecs = turnStartSecs,
                                        endSecs = turnEndSecs
                                    )
                                )
                            }
                            currentSpeaker = speaker
                            turnStartSecs = wStart
                            turnEndSecs = wEnd
                            currentText.setLength(0)
                            currentText.append(word)
                        } else {
                            turnEndSecs = wEnd
                            if (currentText.isNotEmpty()) currentText.append(" ")
                            currentText.append(word)
                        }
                    }
                    if (currentText.isNotEmpty()) {
                        speakerTurns.add(
                            SpeakerTurn(
                                speakerId = currentSpeaker,
                                text = currentText.toString().trim(),
                                startSecs = turnStartSecs,
                                endSecs = turnEndSecs
                            )
                        )
                    }
                }
            }

            val summary = resultsObj.summary?.short?.takeIf { it.isNotBlank() }

            val topicsList = mutableListOf<String>()
            resultsObj.topics?.segments?.forEach { segment ->
                segment.topics?.forEach { tObj ->
                    val topicName = tObj.topic
                    if (!topicName.isNullOrBlank() && !topicsList.contains(topicName)) {
                        topicsList.add(topicName)
                    }
                }
            }

            val intentsList = mutableListOf<String>()
            resultsObj.intents?.segments?.forEach { segment ->
                segment.intents?.forEach { iObj ->
                    val intentName = iObj.intent
                    if (!intentName.isNullOrBlank() && !intentsList.contains(intentName)) {
                        intentsList.add(intentName)
                    }
                }
            }

            return Result.success(
                MeetingIntelligence(
                    transcript = transcript,
                    summary = summary,
                    topics = topicsList,
                    intents = intentsList,
                    speakerTurns = speakerTurns
                )
            )
        }
    }
}
