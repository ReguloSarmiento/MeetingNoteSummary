package com.example.meetingnotesummary.data.local

import androidx.room.TypeConverter
import kotlinx.serialization.json.Json

/**
 * Type converters for Room to handle mapping complex types like [List] of strings to and from plain text JSON strings.
 */
class Converters {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Converts a list of strings into a single JSON array string representation.
     * 
     * @param value The list of strings to convert.
     * @return A JSON string representing the list.
     */
    @TypeConverter
    fun fromStringList(value: List<String>): String {
        return try {
            json.encodeToString<List<String>>(value)
        } catch (_: Exception) {
            "[]"
        }
    }

    /**
     * Converts a JSON array string back into a list of strings.
     * 
     * @param value The JSON string to parse.
     * @return A list of strings parsed from the JSON array.
     */
    @TypeConverter
    fun toStringList(value: String): List<String> {
        if (value.isBlank()) return emptyList()
        return try {
            json.decodeFromString<List<String>>(value)
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Converts a [MeetingStatus] enum into its string representation for database storage.
     */
    @TypeConverter
    fun fromMeetingStatus(value: MeetingStatus): String = value.name

    /**
     * Converts a string back into a [MeetingStatus] enum.
     */
    @TypeConverter
    fun toMeetingStatus(value: String): MeetingStatus {
        return try {
            MeetingStatus.valueOf(value)
        } catch (_: Exception) {
            MeetingStatus.COMPLETED
        }
    }
}
