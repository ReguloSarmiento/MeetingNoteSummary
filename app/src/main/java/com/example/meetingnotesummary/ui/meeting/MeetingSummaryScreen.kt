package com.example.meetingnotesummary.ui.meeting

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.meetingnotesummary.domain.model.SpeakerTurn
import com.example.meetingnotesummary.ui.theme.MeetingNoteSummaryTheme
import kotlinx.coroutines.delay

/**
 * Composable screen showing high-level AI-extracted insights for the newly finalized meeting recording.
 * Features segmented tabs for Summary and Transcript, plus a floating bottom audio player.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeetingSummaryScreen(
    viewModel: MeetingViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Meeting Insights", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Home"
                        )
                    }
                },
                actions = {
                    val result = uiState.intelligenceResult
                    if (result != null) {
                        IconButton(onClick = {
                            val shareBody = buildString {
                                appendLine("Meeting Summary")
                                if (!result.summary.isNullOrBlank()) {
                                    appendLine("\n--- SUMMARY ---")
                                    appendLine(result.summary)
                                }
                                if (result.topics.isNotEmpty()) {
                                    appendLine("\n--- KEY TOPICS ---")
                                    appendLine(result.topics.joinToString(", "))
                                }
                                if (result.transcript.isNotBlank()) {
                                    appendLine("\n--- TRANSCRIPT ---")
                                    appendLine(result.transcript)
                                }
                            }
                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_SUBJECT, "Meeting Summary")
                                putExtra(Intent.EXTRA_TEXT, shareBody)
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Summary"))
                        }) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Share summary"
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
        val result = uiState.intelligenceResult
        if (result == null) {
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
                        imageVector = Icons.Rounded.Assessment,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "No summary available yet.\nPlease complete a meeting recording to generate insights.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            MeetingDetailPane(
                summary = result.summary,
                topics = result.topics,
                intents = result.intents,
                speakerTurns = result.speakerTurns,
                audioFilePath = result.audioFilePath,
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

/**
 * Consolidated, reusable detail pane displaying meeting intelligence (Segmented Tabs, AI Summary Card,
 * Key Topics, Action Items, Speaker Turns, and Floating Audio Player Bar).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MeetingDetailPane(
    summary: String?,
    topics: List<String>,
    intents: List<String>,
    speakerTurns: List<SpeakerTurn>,
    audioFilePath: String?,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    var selectedTab by remember { mutableIntStateOf(0) }
    val playerState = rememberAudioPlayerState(audioFilePath)
    val context = LocalContext.current

    var summaryCopied by remember { mutableStateOf(false) }
    var intentsCopied by remember { mutableStateOf(false) }
    var checkedIntents by remember { mutableStateOf(setOf<Int>()) }

    LaunchedEffect(summaryCopied) {
        if (summaryCopied) {
            delay(1500)
            summaryCopied = false
        }
    }

    LaunchedEffect(intentsCopied) {
        if (intentsCopied) {
            delay(1500)
            intentsCopied = false
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Segmented Tab Switcher (Summary, Transcript)
        MeetingSegmentedTabs(
            selectedTab = selectedTab,
            onTabSelected = { selectedTab = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(220))
                },
                label = "tab_crossfade"
            ) { tabIndex ->
                when (tabIndex) {
                    0 -> {
                        // Summary Tab
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // AI Summary Card
                            if (!summary.isNullOrBlank()) {
                                ElevatedCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.Info,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "AI Summary",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            IconButton(onClick = {
                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                val clip = ClipData.newPlainText("Meeting Summary", summary)
                                                clipboard.setPrimaryClip(clip)
                                                summaryCopied = true
                                                Toast.makeText(context, "Summary copied to clipboard", Toast.LENGTH_SHORT).show()
                                            }) {
                                                Icon(
                                                    imageVector = if (summaryCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                                                    contentDescription = "Copy summary",
                                                    tint = if (summaryCopied) Color(0xFF10B981) else MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = summary,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            // Key Topics Section
                            if (topics.isNotEmpty()) {
                                ElevatedCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Key Topics",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(12.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            topics.forEach { topic ->
                                                SuggestionChip(
                                                    onClick = { },
                                                    label = { Text(topic, fontWeight = FontWeight.Medium) },
                                                    colors = SuggestionChipDefaults.suggestionChipColors(
                                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                        labelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Action Items & Intents Section (Interactive Checklist)
                            if (intents.isNotEmpty()) {
                                ElevatedCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.Stop,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.tertiary
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "Action Items & Tasks",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.tertiary
                                                )
                                            }
                                            IconButton(onClick = {
                                                val textToCopy = intents.joinToString("\n• ", prefix = "• ")
                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                val clip = ClipData.newPlainText("Action Items", textToCopy)
                                                clipboard.setPrimaryClip(clip)
                                                intentsCopied = true
                                                Toast.makeText(context, "Action items copied to clipboard", Toast.LENGTH_SHORT).show()
                                            }) {
                                                Icon(
                                                    imageVector = if (intentsCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                                                    contentDescription = "Copy action items",
                                                    tint = if (intentsCopied) Color(0xFF10B981) else MaterialTheme.colorScheme.tertiary
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            intents.forEachIndexed { index, intent ->
                                                val isChecked = checkedIntents.contains(index)
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .clickable {
                                                            checkedIntents = if (isChecked) {
                                                                checkedIntents - index
                                                            } else {
                                                                checkedIntents + index
                                                            }
                                                        }
                                                        .padding(vertical = 2.dp)
                                                ) {
                                                    Checkbox(
                                                        checked = isChecked,
                                                        onCheckedChange = { checked ->
                                                            checkedIntents = if (checked) {
                                                                checkedIntents + index
                                                            } else {
                                                                checkedIntents - index
                                                            }
                                                        },
                                                        colors = CheckboxDefaults.colors(
                                                            checkedColor = MaterialTheme.colorScheme.tertiary,
                                                            checkmarkColor = MaterialTheme.colorScheme.onTertiary
                                                        )
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = intent,
                                                        style = MaterialTheme.typography.bodyLarge.copy(
                                                            textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None
                                                        ),
                                                        color = if (isChecked) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f) else MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        // Transcript Tab with Audio Playback Highlighting
                        val currentPosSecs = playerState.currentPositionMs / 1000.0
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(
                                items = speakerTurns,
                                key = { index, turn -> "${turn.speakerId}_${turn.startSecs}_$index" }
                            ) { index, turn ->
                                val nextTurnStart = speakerTurns.getOrNull(index + 1)?.startSecs
                                val isTurnActive = playerState.isPlaying &&
                                        currentPosSecs >= turn.startSecs &&
                                        (nextTurnStart == null || currentPosSecs < nextTurnStart)

                                SpeakerTurnItem(
                                    turn = turn,
                                    isCurrent = isTurnActive,
                                    onClick = if (!audioFilePath.isNullOrBlank()) {
                                        {
                                            playerState.seekTo((turn.startSecs * 1000).toLong())
                                            playerState.play()
                                        }
                                    } else null
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating Bottom Audio Player Bar
        if (!audioFilePath.isNullOrBlank()) {
            AudioPlayerBar(playerState = playerState)
        }
    }
}

/**
 * Compose Previews for Meeting Summary & Insights screens.
 */
private val samplePreviewSummary = "Aligned on Q3 feature deliverables including real-time AI transcription, offline storage caching, and export integrations."
private val samplePreviewTopics = listOf("Product Strategy", "Q3 Roadmap", "AI Integration")
private val samplePreviewIntents = listOf("Finalize PRD by Friday", "Schedule design review with UX team")
private val samplePreviewSpeakerTurns = listOf(
    SpeakerTurn(speakerId = 0, text = "Good morning everyone. Let's begin by reviewing the Q3 roadmap deliverables.", startSecs = 0.0, endSecs = 5.2),
    SpeakerTurn(speakerId = 1, text = "I've finalized the API client integration with Deepgram for live streaming.", startSecs = 5.5, endSecs = 12.1),
    SpeakerTurn(speakerId = 0, text = "Great! Make sure we also handle edge cases for offline caching.", startSecs = 12.5, endSecs = 18.0)
)

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "Meeting Insights (Dark)", device = "spec:width=411dp,height=891dp", showBackground = true)
@Composable
fun MeetingSummaryInsightsDarkPreview() {
    MeetingNoteSummaryTheme(darkTheme = true) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Meeting Insights", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = {}) {
                            Icon(imageVector = Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = {}) {
                            Icon(imageVector = Icons.Default.Share, contentDescription = "Share")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        ) { innerPadding ->
            MeetingDetailPane(
                summary = samplePreviewSummary,
                topics = samplePreviewTopics,
                intents = samplePreviewIntents,
                speakerTurns = samplePreviewSpeakerTurns,
                audioFilePath = "/fake/path/audio.wav",
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "Meeting Insights (Light)", device = "spec:width=411dp,height=891dp", showBackground = true)
@Composable
fun MeetingSummaryInsightsLightPreview() {
    MeetingNoteSummaryTheme(darkTheme = false) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Meeting Insights", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = {}) {
                            Icon(imageVector = Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = {}) {
                            Icon(imageVector = Icons.Default.Share, contentDescription = "Share")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        ) { innerPadding ->
            MeetingDetailPane(
                summary = samplePreviewSummary,
                topics = samplePreviewTopics,
                intents = samplePreviewIntents,
                speakerTurns = samplePreviewSpeakerTurns,
                audioFilePath = "/fake/path/audio.wav",
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}
