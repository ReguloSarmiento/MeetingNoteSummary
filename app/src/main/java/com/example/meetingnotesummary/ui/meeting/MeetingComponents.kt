package com.example.meetingnotesummary.ui.meeting

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.meetingnotesummary.domain.model.SpeakerTurn
import java.util.Locale

/**
 * Composable component displaying a clean, organized diarized speaker turn item.
 * Formats exact start timestamps (e.g. "00:05", "00:18"), speaker labels ("Speaker A", "Speaker B"),
 * and allows tapping a turn to seek audio playback to that exact time offset.
 * 
 * @param turn The [SpeakerTurn] data containing speaker identifier, dialogue text, and start/end timestamps.
 * @param onClick Optional callback triggered when tapping the turn to seek audio playback to its start timestamp.
 * @param modifier Layout modifier.
 */
@Composable
fun SpeakerTurnItem(
    turn: SpeakerTurn,
    modifier: Modifier = Modifier,
    isCurrent: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val speakerName = getSpeakerName(turn.speakerId)
    val dotColor = getSpeakerDotColor(turn.speakerId)

    val mins = (turn.startSecs / 60).toInt()
    val secs = (turn.startSecs % 60).toInt()
    val displayTime = String.format(Locale.getDefault(), "%02d:%02d", mins, secs)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .background(
                if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else Color.Transparent
            )
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
            .padding(horizontal = if (isCurrent) 12.dp else 0.dp, vertical = 8.dp)
    ) {
        // Header Row: 00:05 • Speaker A
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = displayTime,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
            )

            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )

            Text(
                text = speakerName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Spoken Dialogue Text
        Text(
            text = turn.text,
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * Maps numerical speaker IDs to clean letter labels (0 -> "Speaker A", 1 -> "Speaker B", etc.).
 */
fun getSpeakerName(speakerId: Int): String {
    val letter = ('A'.code + (speakerId % 26)).toChar()
    return "Speaker $letter"
}

/**
 * Generates an accent dot color for a specific speaker based on their numerical ID.
 */
fun getSpeakerDotColor(speakerId: Int): Color {
    return when (speakerId % 6) {
        0 -> Color(0xFF3B82F6) // Bright Blue
        1 -> Color(0xFF06B6D4) // Vibrant Cyan
        2 -> Color(0xFF6B7280) // Slate Grey
        3 -> Color(0xFF10B981) // Emerald Green
        4 -> Color(0xFF8B5CF6) // Purple
        5 -> Color(0xFFF59E0B) // Amber
        else -> Color(0xFF3B82F6)
    }
}
