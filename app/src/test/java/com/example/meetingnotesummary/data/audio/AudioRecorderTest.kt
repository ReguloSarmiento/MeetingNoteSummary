package com.example.meetingnotesummary.data.audio

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AudioRecorderTest {

    @Test
    fun testInitialState() {
        val recorder = AudioRecorder()
        assertFalse(recorder.isRecording())
        assertFalse(recorder.isPaused())
    }

    @Test
    fun testPauseAndResumeWhenNotRecording() {
        val recorder = AudioRecorder()

        // Calling pause/resume when not recording should not change states
        recorder.pauseRecording()
        assertFalse(recorder.isRecording())
        assertFalse(recorder.isPaused())

        recorder.resumeRecording()
        assertFalse(recorder.isRecording())
        assertFalse(recorder.isPaused())

        recorder.stopRecording()
        assertFalse(recorder.isRecording())
        assertFalse(recorder.isPaused())
    }
}
