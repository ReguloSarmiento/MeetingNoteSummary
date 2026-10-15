package com.example.meetingnotesummary.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Type-safe, serializable destination routes used to drive state-based Jetpack Navigation 3 screen transactions.
 */
@Serializable
sealed interface AppRoute : NavKey

/**
 * Route representing the main home directory view with recorded meetings list and New Summary button.
 */
@Serializable
data object MeetingHome : AppRoute

/**
 * Route representing the active live audio capture and streaming workspace.
 */
@Serializable
data object LiveRecording : AppRoute

/**
 * Route representing the post-recording AI-extracted batch insights view.
 */
@Serializable
data object MeetingSummary : AppRoute

/**
 * Route representing the detailed drill-down card summary view for a specific historical meeting entry.
 * 
 * @property meetingId The unique row ID of the cached meeting to render.
 */
@Serializable
data class MeetingHistoryDetail(val meetingId: Long) : AppRoute
