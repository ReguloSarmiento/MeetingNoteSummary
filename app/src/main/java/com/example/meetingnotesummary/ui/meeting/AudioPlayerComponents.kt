package com.example.meetingnotesummary.ui.meeting

import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

/**
 * State manager for driving audio playback and position updates using Jetpack Media3 ExoPlayer.
 * Asynchronous, non-blocking on the UI thread, and avoids ANRs when loading large audio files.
 */
@Composable
fun rememberAudioPlayerState(audioFilePath: String?): AudioPlayerState {
    val context = LocalContext.current.applicationContext
    val playerState = remember(audioFilePath) { AudioPlayerState(context, audioFilePath) }

    DisposableEffect(playerState) {
        playerState.initPlayer()
        onDispose {
            playerState.release()
        }
    }

    LaunchedEffect(playerState.isPlaying) {
        while (playerState.isPlaying) {
            playerState.updatePosition()
            delay(250)
        }
    }

    return playerState
}

class AudioPlayerState(
    private val context: Context,
    val audioFilePath: String?
) {
    private var exoPlayer: ExoPlayer? = null

    var isPlaying by mutableStateOf(false)
        private set

    var currentPositionMs by mutableLongStateOf(0L)
        private set

    var totalDurationMs by mutableLongStateOf(0L)
        private set

    var playbackSpeed by mutableFloatStateOf(1.0f)
        private set

    fun initPlayer() {
        if (audioFilePath.isNullOrBlank()) return
        val file = File(audioFilePath)
        if (!file.exists()) {
            Log.w(TAG, "Audio file does not exist: ${file.absolutePath}")
            return
        }

        try {
            release()
            val mediaItem = MediaItem.fromUri(file.toURI().toString())
            exoPlayer = ExoPlayer.Builder(context).build().apply {
                setMediaItem(mediaItem)
                playbackParameters = PlaybackParameters(playbackSpeed)
                prepare()
                addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(playing: Boolean) {
                        this@AudioPlayerState.isPlaying = playing
                    }

                    override fun onPlaybackStateChanged(state: Int) {
                        if (state == Player.STATE_READY) {
                            this@AudioPlayerState.totalDurationMs = duration.coerceAtLeast(0L)
                        } else if (state == Player.STATE_ENDED) {
                            this@AudioPlayerState.isPlaying = false
                            this@AudioPlayerState.currentPositionMs = 0L
                            seekTo(0L)
                            pause()
                        }
                    }
                })
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize ExoPlayer", e)
        }
    }

    fun play() {
        try {
            if (exoPlayer == null) {
                initPlayer()
            }
            exoPlayer?.let { player ->
                player.playbackParameters = PlaybackParameters(playbackSpeed)
                player.play()
                isPlaying = true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error playing audio", e)
        }
    }

    fun pause() {
        try {
            exoPlayer?.pause()
            isPlaying = false
        } catch (e: Exception) {
            Log.e(TAG, "Error pausing audio", e)
        }
    }

    fun togglePlayPause() {
        if (isPlaying) pause() else play()
    }

    fun seekTo(positionMs: Long) {
        try {
            exoPlayer?.seekTo(positionMs)
            currentPositionMs = positionMs
        } catch (e: Exception) {
            Log.e(TAG, "Error seeking audio", e)
        }
    }

    fun seekRelative(deltaMs: Long) {
        val maxDuration = if (totalDurationMs > 0) totalDurationMs else 60000L
        val newPos = (currentPositionMs + deltaMs).coerceIn(0L, maxDuration)
        seekTo(newPos)
    }

    fun cycleSpeed() {
        playbackSpeed = when (playbackSpeed) {
            1.0f -> 1.25f
            1.25f -> 1.5f
            1.5f -> 2.0f
            else -> 1.0f
        }
        try {
            exoPlayer?.playbackParameters = PlaybackParameters(playbackSpeed)
        } catch (e: Exception) {
            Log.e(TAG, "Error setting playback speed", e)
        }
    }

    fun updatePosition() {
        exoPlayer?.let { player ->
            currentPositionMs = player.currentPosition.coerceAtLeast(0L)
            if (totalDurationMs <= 0L && player.duration > 0L) {
                totalDurationMs = player.duration
            }
        }
    }

    fun release() {
        try {
            exoPlayer?.stop()
            exoPlayer?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing ExoPlayer", e)
        } finally {
            exoPlayer = null
            isPlaying = false
        }
    }

    companion object {
        private const val TAG = "AudioPlayerState"
    }
}

/**
 * Floating Audio Player Control Card matching compact design specifications.
 */
@Composable
fun AudioPlayerBar(
    playerState: AudioPlayerState,
    modifier: Modifier = Modifier
) {
    if (playerState.audioFilePath.isNullOrBlank()) return

    Card(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Progress Slider with scrubbing support
            var isScrubbing by remember { mutableStateOf(false) }
            var scrubPositionMs by remember { mutableLongStateOf(0L) }

            val totalMs = if (playerState.totalDurationMs > 0) playerState.totalDurationMs else 1L
            val displayPositionMs = if (isScrubbing) scrubPositionMs else playerState.currentPositionMs
            val sliderValue = (displayPositionMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)

            Slider(
                value = sliderValue,
                onValueChange = { frac ->
                    isScrubbing = true
                    scrubPositionMs = (frac * totalMs).toLong().coerceIn(0L, totalMs)
                },
                onValueChangeFinished = {
                    playerState.seekTo(scrubPositionMs.coerceIn(0L, totalMs))
                    isScrubbing = false
                },
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
            )

            // Current Position & Duration Label Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatMs(displayPositionMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatMs(playerState.totalDurationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Playback Controls Row (Speed, Rewind -15s, Play/Pause, Forward +15s, Share)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Speed Toggle Button
                TextButton(
                    onClick = { playerState.cycleSpeed() },
                    contentPadding = PaddingValues(4.dp)
                ) {
                    Text(
                        text = "${playerState.playbackSpeed}x",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Rewind 15s
                IconButton(onClick = { playerState.seekRelative(-15000L) }) {
                    Icon(
                        imageVector = Icons.Default.Replay10,
                        contentDescription = "Rewind 15s",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Play / Pause Circle
                Surface(
                    onClick = { playerState.togglePlayPause() },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (playerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Fast Forward 15s
                IconButton(onClick = { playerState.seekRelative(15000L) }) {
                    Icon(
                        imageVector = Icons.Default.Forward10,
                        contentDescription = "Forward 15s",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Share Button
                IconButton(onClick = { }) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Segmented Pill Tab Bar Switcher containing only Summary and Transcript tabs.
 */
@Composable
fun MeetingSegmentedTabs(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            val tabs = listOf(
                Triple(0, "Summary", Icons.AutoMirrored.Filled.List),
                Triple(1, "Transcript", Icons.AutoMirrored.Filled.Comment)
            )

            tabs.forEach { (index, title, icon) ->
                val isSelected = selectedTab == index
                Surface(
                    onClick = { onTabSelected(index) },
                    shape = CircleShape,
                    color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    shadowElevation = if (isSelected) 2.dp else 0.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
}
