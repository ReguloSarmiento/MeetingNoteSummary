package com.example.meetingnotesummary.ui.history

import android.content.Context
import android.content.Intent
import com.example.meetingnotesummary.ui.theme.MeetingNoteSummaryTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.meetingnotesummary.data.local.MeetingEntity
import com.example.meetingnotesummary.domain.model.SpeakerTurn
import com.example.meetingnotesummary.ui.meeting.MeetingDetailPane
import java.text.SimpleDateFormat
import java.util.*

/**
 * Main Home screen displaying the directory list of recorded meetings, live search filter, and a prominent "New Summary" action button.
 */
@Composable
fun MeetingHistoryScreen(
    viewModel: MeetingHistoryViewModel,
    onSelectMeeting: (Long) -> Unit,
    onStartNewSummary: () -> Unit,
    modifier: Modifier = Modifier
) {
    val meetings by viewModel.meetings.collectAsStateWithLifecycle()
    MeetingHistoryContent(
        meetings = meetings,
        onSelectMeeting = onSelectMeeting,
        onStartNewSummary = onStartNewSummary,
        onDeleteMeeting = { viewModel.deleteMeeting(it) },
        modifier = modifier
    )
}

/**
 * Stateless UI container for the Meeting History screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeetingHistoryContent(
    meetings: List<MeetingEntity>,
    onSelectMeeting: (Long) -> Unit,
    onStartNewSummary: () -> Unit,
    onDeleteMeeting: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var meetingToDelete by remember { mutableStateOf<MeetingEntity?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredMeetings = remember(meetings, searchQuery) {
        if (searchQuery.isBlank()) {
            meetings
        } else {
            val query = searchQuery.trim().lowercase()
            meetings.filter { meeting ->
                meeting.title.lowercase().contains(query) ||
                        meeting.summary?.lowercase()?.contains(query) == true ||
                        meeting.topics.any { it.lowercase().contains(query) }
            }
        }
    }

    if (meetingToDelete != null) {
        val meeting = meetingToDelete!!
        AlertDialog(
            onDismissRequest = { meetingToDelete = null },
            title = { Text("Delete Meeting") },
            text = { Text("Are you sure you want to delete \"${meeting.title}\"? This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteMeeting(meeting.id)
                        meetingToDelete = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { meetingToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Meeting Notes & Summaries", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Button(
                    onClick = onStartNewSummary,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Text(
                        text = "New Summary",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        if (meetings.isEmpty()) {
            Box(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "No recorded meetings yet.",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tap 'New Summary' below to record a conversation and generate AI insights.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
            ) {
                // Live Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search meetings, topics, or notes...") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Search, contentDescription = "Search")
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(imageVector = Icons.Default.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )

                if (filteredMeetings.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No meetings match \"$searchQuery\"",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredMeetings, key = { it.id }) { meeting ->
                            MeetingHistoryItem(
                                meeting = meeting,
                                onClick = { onSelectMeeting(meeting.id) },
                                onDeleteClick = { meetingToDelete = meeting }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Rich card component representing a single historical meeting summary row item.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MeetingHistoryItem(
    meeting: MeetingEntity,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val dateText = remember(meeting.timestamp) {
        SimpleDateFormat("MMM dd • HH:mm", Locale.getDefault()).format(Date(meeting.timestamp))
    }

    val durationText = remember(meeting.durationSeconds) {
        if (meeting.durationSeconds > 0) {
            val mins = meeting.durationSeconds / 60
            val secs = meeting.durationSeconds % 60
            String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
        } else null
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = meeting.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = dateText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (durationText != null) {
                                Text(
                                    text = "  •  $durationText",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                IconButton(onClick = onDeleteClick) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete meeting",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }

            // Short summary preview if available
            if (!meeting.summary.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = meeting.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Topic chip tags preview if present
            if (meeting.topics.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    maxItemsInEachRow = 3
                ) {
                    meeting.topics.take(3).forEach { topic ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = topic,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Composable screen displaying deep AI insights for a selected historical meeting.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeetingHistoryDetailScreen(
    viewModel: MeetingHistoryViewModel,
    meetingId: Long,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameText by remember(uiState.selectedMeeting) {
        mutableStateOf(uiState.selectedMeeting?.meeting?.title ?: "")
    }

    LaunchedEffect(meetingId) {
        viewModel.selectMeeting(meetingId)
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Meeting") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("Meeting Title") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameMeeting(meetingId, renameText)
                        showRenameDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Meeting") },
            text = { Text("Are you sure you want to delete this meeting? This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteMeeting(meetingId)
                        showDeleteDialog = false
                        onBack()
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(uiState.selectedMeeting?.meeting?.title ?: "Meeting Details", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    val activeMeeting = uiState.selectedMeeting
                    if (activeMeeting != null) {
                        IconButton(onClick = {
                            shareMeetingDetails(
                                context = context,
                                title = activeMeeting.meeting.title,
                                summary = activeMeeting.meeting.summary,
                                topics = activeMeeting.meeting.topics,
                                transcript = activeMeeting.meeting.transcript
                            )
                        }) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Share summary"
                            )
                        }
                        IconButton(onClick = { showRenameDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Rename meeting"
                            )
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete meeting",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        if (uiState.isLoadingDetail) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            val meetingWithTurns = uiState.selectedMeeting
            if (meetingWithTurns == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Meeting not found.")
                }
            } else {
                val turns = remember(meetingWithTurns) {
                    meetingWithTurns.turns.map { turnEntity ->
                        SpeakerTurn(
                            speakerId = turnEntity.speakerId,
                            text = turnEntity.text
                        )
                    }
                }

                MeetingDetailPane(
                    summary = meetingWithTurns.meeting.summary,
                    topics = meetingWithTurns.meeting.topics,
                    intents = meetingWithTurns.meeting.intents,
                    speakerTurns = turns,
                    audioFilePath = meetingWithTurns.meeting.audioFilePath,
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }
}

private fun shareMeetingDetails(
    context: Context,
    title: String,
    summary: String?,
    topics: List<String>,
    transcript: String?
) {
    val shareBody = buildString {
        appendLine("Meeting: $title")
        if (!summary.isNullOrBlank()) {
            appendLine("\n--- SUMMARY ---")
            appendLine(summary)
        }
        if (topics.isNotEmpty()) {
            appendLine("\n--- KEY TOPICS ---")
            appendLine(topics.joinToString(", "))
        }
        if (!transcript.isNullOrBlank()) {
            appendLine("\n--- TRANSCRIPT ---")
            appendLine(transcript)
        }
    }
    val sendIntent = Intent().apply {
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, shareBody)
        type = "text/plain"
    }
    val shareIntent = Intent.createChooser(sendIntent, "Share Meeting Summary")
    context.startActivity(shareIntent)
}

/**
 * Fake sample data for Compose Previews.
 */
private val sampleFakeMeetings = listOf(
    MeetingEntity(
        id = 1L,
        title = "Product Strategy & Q3 Roadmap",
        timestamp = System.currentTimeMillis() - 3600000,
        transcript = "Good morning everyone. Let's begin by reviewing the Q3 roadmap deliverables. I've finalized the API client integration with Deepgram for live streaming. Great! Make sure we also handle edge cases for offline caching.",
        summary = "Aligned on Q3 feature deliverables including real-time AI transcription, offline storage caching, and export integrations.",
        topics = listOf("Product Strategy", "Q3 Roadmap", "AI Integration"),
        intents = listOf("Finalize PRD by Friday", "Schedule design review with UX team"),
        durationSeconds = 874L,
        audioFilePath = "/fake/path/audio.wav"
    ),
    MeetingEntity(
        id = 2L,
        title = "Sprint Planning - Mobile Engineering",
        timestamp = System.currentTimeMillis() - 86400000,
        transcript = "Reviewed active Kotlin coroutine refactoring tickets, Room database migrations, and Jetpack Navigation 3 scene setup.",
        summary = "Reviewed active Kotlin coroutine refactoring tickets, Room database migrations, and Jetpack Navigation 3 scene setup.",
        topics = listOf("Sprint 42", "Coroutines", "Room Migration"),
        intents = listOf("Update Room schema to version 2", "Refactor AudioRecorder scope"),
        durationSeconds = 1420L,
        audioFilePath = "/fake/path/audio.wav"
    ),
    MeetingEntity(
        id = 3L,
        title = "Design System & Theme Review",
        timestamp = System.currentTimeMillis() - 172800000,
        transcript = "Approved Material 3 adaptive layout guidelines and dark mode color token mappings.",
        summary = "Approved Material 3 adaptive layout guidelines and dark mode color token mappings.",
        topics = listOf("Material 3", "Design Tokens", "Adaptive Layouts"),
        intents = listOf("Audit contrast ratios for dark theme"),
        durationSeconds = 615L,
        audioFilePath = "/fake/path/audio.wav"
    )
)

private val sampleSpeakerTurns = listOf(
    SpeakerTurn(speakerId = 0, text = "Good morning everyone. Let's begin by reviewing the Q3 roadmap deliverables.", startSecs = 0.0, endSecs = 5.2),
    SpeakerTurn(speakerId = 1, text = "I've finalized the API client integration with Deepgram for live streaming.", startSecs = 5.5, endSecs = 12.1),
    SpeakerTurn(speakerId = 0, text = "Great! Make sure we also handle edge cases for offline caching.", startSecs = 12.5, endSecs = 18.0)
)

@Preview(name = "Populated History (Dark)", device = "spec:width=411dp,height=891dp", showBackground = true)
@Composable
fun MeetingHistoryPopulatedDarkPreview() {
    MeetingNoteSummaryTheme(darkTheme = true) {
        MeetingHistoryContent(
            meetings = sampleFakeMeetings,
            onSelectMeeting = {},
            onStartNewSummary = {},
            onDeleteMeeting = {}
        )
    }
}

@Preview(name = "Populated History (Light)", device = "spec:width=411dp,height=891dp", showBackground = true)
@Composable
fun MeetingHistoryPopulatedLightPreview() {
    MeetingNoteSummaryTheme(darkTheme = false) {
        MeetingHistoryContent(
            meetings = sampleFakeMeetings,
            onSelectMeeting = {},
            onStartNewSummary = {},
            onDeleteMeeting = {}
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "Meeting Details Preview (Dark)", device = "spec:width=411dp,height=891dp", showBackground = true)
@Composable
fun MeetingHistoryDetailDarkPreview() {
    MeetingNoteSummaryTheme(darkTheme = true) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(sampleFakeMeetings.first().title, fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = {}) {
                            Icon(imageVector = Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = {}) { Icon(imageVector = Icons.Default.Share, contentDescription = "Share") }
                        IconButton(onClick = {}) { Icon(imageVector = Icons.Default.Edit, contentDescription = "Rename") }
                        IconButton(onClick = {}) { Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error) }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        ) { innerPadding ->
            MeetingDetailPane(
                summary = sampleFakeMeetings.first().summary,
                topics = sampleFakeMeetings.first().topics,
                intents = sampleFakeMeetings.first().intents,
                speakerTurns = sampleSpeakerTurns,
                audioFilePath = sampleFakeMeetings.first().audioFilePath,
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}
