package com.example.meetingnotesummary.data.config

import com.example.meetingnotesummary.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiKeyProviderTest {

    @Test
    fun testGetDeepgramApiKey() {
        val provider = ApiKeyProvider()
        val result = provider.getDeepgramApiKey()

        if (BuildConfig.DEEPGRAM_API_KEY.isNotBlank()) {
            assertTrue(result.isSuccess)
            assertEquals(BuildConfig.DEEPGRAM_API_KEY, result.getOrNull())
        } else {
            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is IllegalStateException)
        }
    }
}
