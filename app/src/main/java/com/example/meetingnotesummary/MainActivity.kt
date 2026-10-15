package com.example.meetingnotesummary

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.example.meetingnotesummary.ui.history.MeetingHistoryDetailScreen
import com.example.meetingnotesummary.ui.history.MeetingHistoryScreen
import com.example.meetingnotesummary.ui.history.MeetingHistoryViewModel
import com.example.meetingnotesummary.ui.meeting.MeetingScreen
import com.example.meetingnotesummary.ui.meeting.MeetingSummaryScreen
import com.example.meetingnotesummary.ui.meeting.MeetingViewModel
import com.example.meetingnotesummary.ui.navigation.LiveRecording
import com.example.meetingnotesummary.ui.navigation.MeetingHistoryDetail
import com.example.meetingnotesummary.ui.navigation.MeetingHome
import com.example.meetingnotesummary.ui.navigation.MeetingSummary
import com.example.meetingnotesummary.ui.theme.MeetingNoteSummaryTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * The main entry-point Activity for the application. Sets up edge-to-edge layouts and configures
 * responsive state-driven multi-pane navigation using Jetpack Navigation 3 and Compose Material 3 Adaptive APIs.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val meetingViewModel: MeetingViewModel by viewModels()
    private val historyViewModel: MeetingHistoryViewModel by viewModels()

    /**
     * Called when the activity is starting. Configures window insets and the main state-based navigation flow display.
     */
    @OptIn(ExperimentalMaterial3AdaptiveApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MeetingNoteSummaryTheme {
                val backStack = rememberNavBackStack(MeetingHome)
                val windowAdaptiveInfo = currentWindowAdaptiveInfo()
                val directive = remember(windowAdaptiveInfo) {
                    calculatePaneScaffoldDirective(windowAdaptiveInfo)
                        .copy(horizontalPartitionSpacerSize = 0.dp)
                }
                val listDetailStrategy = rememberListDetailSceneStrategy<NavKey>(directive = directive)

                NavDisplay(
                    backStack = backStack,
                    onBack = {
                        if (backStack.size > 1) {
                            val currentRoute = backStack.lastOrNull()
                            if (currentRoute == MeetingSummary || currentRoute == LiveRecording) {
                                meetingViewModel.resetMeetingState()
                            }
                            backStack.removeAt(backStack.lastIndex)
                        }
                    },
                    sceneStrategy = listDetailStrategy,
                    entryProvider = entryProvider {
                        // Main Home Directory View (Recorded Meetings List + New Summary Button)
                        entry<MeetingHome>(
                            metadata = ListDetailSceneStrategy.listPane(
                                detailPlaceholder = {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(24.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Select a meeting from the list to view AI summary, topics, and diarized transcripts.",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            )
                        ) {
                            MeetingHistoryScreen(
                                viewModel = historyViewModel,
                                onSelectMeeting = { id ->
                                    val detail = MeetingHistoryDetail(id)
                                    if (!backStack.contains(detail)) {
                                        backStack.add(detail)
                                    }
                                },
                                onStartNewSummary = {
                                    if (!backStack.contains(LiveRecording)) {
                                        backStack.add(LiveRecording)
                                    }
                                }
                            )
                        }

                        // Active Live Recording Workspace View
                        entry<LiveRecording>(
                            metadata = ListDetailSceneStrategy.listPane()
                        ) {
                            MeetingScreen(
                                viewModel = meetingViewModel,
                                onNavigateToSummary = {
                                    val recordingIndex = backStack.indexOf(LiveRecording)
                                    if (recordingIndex >= 0) {
                                        backStack.removeAt(recordingIndex)
                                    }
                                    if (!backStack.contains(MeetingSummary)) {
                                        backStack.add(MeetingSummary)
                                    }
                                },
                                onCancel = {
                                    meetingViewModel.cancelMeeting()
                                    val recordingIndex = backStack.indexOf(LiveRecording)
                                    if (recordingIndex >= 0) {
                                        backStack.removeAt(recordingIndex)
                                    }
                                }
                            )
                        }

                        // AI Summary & Insights Detail Pane
                        entry<MeetingSummary>(
                            metadata = ListDetailSceneStrategy.detailPane()
                        ) {
                            MeetingSummaryScreen(
                                viewModel = meetingViewModel,
                                onBack = {
                                    meetingViewModel.resetMeetingState()
                                    val summaryIndex = backStack.indexOf(MeetingSummary)
                                    if (summaryIndex >= 0) {
                                        backStack.removeAt(summaryIndex)
                                    } else if (backStack.size > 1) {
                                        backStack.removeAt(backStack.lastIndex)
                                    }
                                }
                            )
                        }

                        // Historical Meeting Item Detailed View
                        entry<MeetingHistoryDetail>(
                            metadata = ListDetailSceneStrategy.detailPane()
                        ) { detailRoute ->
                            MeetingHistoryDetailScreen(
                                viewModel = historyViewModel,
                                meetingId = detailRoute.meetingId,
                                onBack = {
                                    if (backStack.size > 1) {
                                        backStack.removeAt(backStack.lastIndex)
                                    }
                                }
                            )
                        }
                    }
                )
            }
        }
    }
}
