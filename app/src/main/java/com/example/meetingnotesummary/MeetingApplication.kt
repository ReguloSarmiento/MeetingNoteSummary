package com.example.meetingnotesummary

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * Base Application class for the Meeting Note Summary app.
 * Configured with Hilt's [@HiltAndroidApp] to trigger automated dependency injection graph code generation.
 */
@HiltAndroidApp
class MeetingApplication : Application()
