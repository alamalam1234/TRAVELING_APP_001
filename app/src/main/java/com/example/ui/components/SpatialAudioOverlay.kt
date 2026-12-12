package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.service.SpatialPlaybackSnapshot
import com.example.ui.theme.AshInk
import com.example.ui.theme.ChalkInk
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverInk
import com.example.ui.theme.SlateClay

/**
 * Floating glassmorphic spatial media player hovering above the dark background
 * with a live monochrome sound-wave spectrum visualizer.
 */
@Composable
fun FloatingSpatialAudioPlayer(
    snapshot: SpatialPlaybackSnapshot,
    isAdmin: Boolean,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    SpatialGlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("spatial_audio_player"),
        cornerRadius = if (expanded) 28.dp else 22.dp,
        bright = true,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Sculpted circular status orb
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(if (snapshot.playing) PureWhite else SlateClay)
                        .border(1.dp, PureWhite.copy(alpha = 0.25f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = "Shared audio spectrum",
                        tint = if (snapshot.playing) ObsidianVoid else PureWhite,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = snapshot.trackTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = ChalkInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        MonochromePill(
                            label = if (snapshot.playing) "SYNC LIVE" else "PAUSED",
                            inverted = snapshot.playing
                        )
                    }
                    Text(
                        text = "${snapshot.artist} • Δ${snapshot.syncDriftMs}ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isAdmin) {
                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier
                            .testTag("spatial_player_play_pause")
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(PureWhite)
                    ) {
                        Icon(
                            imageVector = if (snapshot.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (snapshot.playing) "Pause synchronized audio" else "Play synchronized audio",
                            tint = ObsidianVoid
                        )
                    }
                }

                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                        contentDescription = if (expanded) "Collapse player" else "Expand spatial player",
                        tint = ChalkInk
                    )
                }
            }

            // Live Monochrome Sound-Wave Spectrum Visualizer
            MonochromeSpectrumVisualizer(
                bars = snapshot.spectrumBars,
                playing = snapshot.playing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (expanded) 56.dp else 26.dp)
            )

            if (expanded) {
                val duration = snapshot.durationMs.coerceAtLeast(1000L).toFloat()
                val progress = (snapshot.positionMs.toFloat() / duration).coerceIn(0f, 1f)

                Slider(
                    value = progress,
                    onValueChange = { frac ->
                        if (isAdmin) onSeek((frac * duration).toLong())
                    },
                    enabled = isAdmin,
                    modifier = Modifier.fillMaxWidth(),
                    colors = SliderDefaults.colors(
                        thumbColor = PureWhite,
                        activeTrackColor = PureWhite,
                        inactiveTrackColor = Color(0xFF383838),
                        disabledThumbColor = SilverInk,
                        disabledActiveTrackColor = SilverInk,
                        disabledInactiveTrackColor = Color(0xFF2B2B2B)
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatTimecode(snapshot.positionMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = SilverInk
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = null,
                            tint = SilverInk,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isAdmin) "ADMIN MASTER DECK" else "SYNCED TO ADMIN",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = AshInk
                        )
                    }
                    Text(
                        text = formatTimecode(snapshot.durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = SilverInk
                    )
                }
            }
        }
    }
}

@Composable
fun MonochromeSpectrumVisualizer(
    bars: List<Float>,
    playing: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0C0C0C))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        val count = bars.size.coerceAtLeast(1)
        val gap = 4.dp.toPx()
        val totalGap = gap * (count - 1)
        val barWidth = ((size.width - totalGap) / count).coerceAtLeast(2.dp.toPx())
        val midY = size.height / 2f

        bars.forEachIndexed { index, rawAmp ->
            val amp = rawAmp.coerceIn(0.08f, 1.0f)
            val barH = (size.height * amp).coerceAtLeast(4.dp.toPx())
            val x = index * (barWidth + gap)
            val top = midY - barH / 2f
            val alpha = if (playing) (0.45f + 0.55f * amp) else 0.28f

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        PureWhite.copy(alpha = alpha),
                        SilverInk.copy(alpha = alpha * 0.65f)
                    ),
                    startY = top,
                    endY = top + barH
                ),
                topLeft = Offset(x, top),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

private fun formatTimecode(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "${min.toString().padStart(2, '0')}:${sec.toString().padStart(2, '0')}"
}
