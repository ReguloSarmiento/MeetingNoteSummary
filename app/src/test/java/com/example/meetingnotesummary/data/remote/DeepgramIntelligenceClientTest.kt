package com.example.meetingnotesummary.data.remote

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class DeepgramIntelligenceClientTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    @Test
    fun testDeepgramResponseParsingWithUtterances() {
        val jsonResponse = """
            {
              "results": {
                "channels": [
                  {
                    "alternatives": [
                      {
                        "transcript": "Hello world. How are you?",
                        "words": [
                          { "word": "Hello", "speaker": 0, "start": 0.0, "end": 0.5 },
                          { "word": "world.", "speaker": 0, "start": 0.6, "end": 1.0 },
                          { "word": "How", "speaker": 1, "start": 1.2, "end": 1.5 },
                          { "word": "are", "speaker": 1, "start": 1.6, "end": 1.8 },
                          { "word": "you?", "speaker": 1, "start": 1.9, "end": 2.2 }
                        ]
                      }
                    ]
                  }
                ],
                "utterances": [
                  { "speaker": 0, "transcript": "Hello world.", "start": 0.0, "end": 1.0 },
                  { "speaker": 1, "transcript": "How are you?", "start": 1.2, "end": 2.2 }
                ],
                "summary": {
                  "short": "A friendly greeting."
                },
                "topics": {
                  "segments": [
                    { "topics": [ { "topic": "Greetings" }, { "topic": "Conversation" } ] }
                  ]
                },
                "intents": {
                  "segments": [
                    { "intents": [ { "intent": "Greet" } ] }
                  ]
                }
              }
            }
        """.trimIndent()

        val responseData = json.decodeFromString<DeepgramResponse>(jsonResponse)
        assertNotNull(responseData.results)
        val results = responseData.results!!

        assertEquals("Hello world. How are you?", results.channels?.first()?.alternatives?.first()?.transcript)
        assertEquals("A friendly greeting.", results.summary?.short)
        assertEquals(2, results.utterances?.size)
        assertEquals(0, results.utterances?.get(0)?.speaker)
        assertEquals("Hello world.", results.utterances?.get(0)?.transcript)
        assertEquals(1, results.utterances?.get(1)?.speaker)
        assertEquals("How are you?", results.utterances?.get(1)?.transcript)
    }
}
