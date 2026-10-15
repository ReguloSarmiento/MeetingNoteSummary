package com.example.meetingnotesummary.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConvertersTest {

    private val converters = Converters()

    @Test
    fun testStringListRoundTrip() {
        val original = listOf("Topic One", "Topic Two", "Action Item: Review PR")
        val jsonString = converters.fromStringList(original)
        val parsedList = converters.toStringList(jsonString)

        assertEquals(original.size, parsedList.size)
        assertEquals(original, parsedList)
    }

    @Test
    fun testEmptyListConversion() {
        val original = emptyList<String>()
        val jsonString = converters.fromStringList(original)
        assertEquals("[]", jsonString)

        val parsedList = converters.toStringList(jsonString)
        assertTrue(parsedList.isEmpty())
    }

    @Test
    fun testBlankAndMalformedJsonParsing() {
        assertTrue(converters.toStringList("").isEmpty())
        assertTrue(converters.toStringList("   ").isEmpty())
        assertTrue(converters.toStringList("invalid_json_string").isEmpty())
    }

    @Test
    fun testSpecialCharactersAndUnicode() {
        val original = listOf("Meeting #1: Q&A 🚀", "Café & Résumé", "\"Quoted\" string, with comma")
        val jsonString = converters.fromStringList(original)
        val parsedList = converters.toStringList(jsonString)

        assertEquals(original, parsedList)
    }
}
