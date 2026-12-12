package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.BundledAudioTrack
import com.example.data.model.BundledTracks
import com.example.data.model.ModerationReport
import com.example.data.model.ReportStatus
import com.example.data.model.Trip
import com.example.data.model.TripRating
import com.example.data.model.TripStatus
import com.example.service.SpatialPlaybackSnapshot
import com.example.ui.components.ClayButton
import com.example.ui.components.ClayCard
import com.example.ui.components.MonochromePill
import com.example.ui.components.MonolithTextField
import com.example.ui.components.SpatialGlassPanel
import com.example.ui.theme.AshInk
import com.example.ui.theme.BasaltClay
import com.example.ui.theme.ChalkInk
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverInk
import com.example.ui.theme.SlateClay

@Composable
fun AdminAndAudioTab(
    trip: Trip,
    isAdmin: Boolean,
    playback: SpatialPlaybackSnapshot,
    reports: List<ModerationReport>,
    ratings: List<TripRating>,
    onBroadcastBundledTrack: (BundledAudioTrack) -> Unit,
    onBroadcastCustomAudio: (Uri, String) -> Unit,
    onTogglePlayPause: () -> Unit,
    onOpenFlagDialog: () -> Unit,
    onUpdateReportStatus: (reportId: String, status: ReportStatus, response: String) -> Unit,
    onCompleteTrip: () -> Unit,
    onOpenRatingModal: () -> Unit,
    bottomSpacerHeight: Dp
) {
    val context = LocalContext.current
    var reviewingReport by remember { mutableStateOf<ModerationReport?>(null) }

    // Play Policy compliant zero-permission Storage Access Framework audio picker
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val label = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull() ?: "Custom Audio Track"
            onBroadcastCustomAudio(uri, label)
        }
    }

    val openReportsCount = reports.count { it.parsedStatus != ReportStatus.RESOLVED }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = bottomSpacerHeight + 16.dp)
    ) {
        // 1. SYNCHRONIZED MEDIA BROADCAST CONSOLE
        item {
            ClayCard(elevated = true, contentPadding = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        MonochromePill(
                            label = if (isAdmin) "ADMIN AUDIO BROADCAST" else "SHARED SONG SYNC",
                            inverted = true,
                            icon = Icons.Rounded.GraphicEq
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Synchronized Spatial Audio", style = MaterialTheme.typography.headlineMedium, color = PureWhite)
                        Text(
                            text = if (isAdmin) {
                                "Select a bundled track or upload custom audio. Play/Pause/Seek syncs live across every connected member's device."
                            } else {
                                "Listening in real-time sync with the trip admin's broadcast deck."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverInk
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                BundledTracks.catalog.forEach { track ->
                    val isSelected = playback.activeTrackId == track.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isSelected) PureWhite else BasaltClay)
                            .border(1.dp, if (isSelected) PureWhite else HairlineBorder, RoundedCornerShape(16.dp))
                            .clickable(enabled = isAdmin) {
                                if (isSelected) onTogglePlayPause() else onBroadcastBundledTrack(track)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = if (isSelected) ObsidianVoid else PureWhite,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isSelected) ObsidianVoid else ChalkInk
                                )
                                Text(
                                    text = track.bpmLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) AshInk else SilverInk
                                )
                            }
                        }
                        if (isAdmin) {
                            Icon(
                                imageVector = if (isSelected && playback.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Broadcast ${track.title}",
                                tint = if (isSelected) ObsidianVoid else PureWhite
                            )
                        } else if (isSelected) {
                            MonochromePill(label = if (playback.playing) "PLAYING" else "SYNCED", inverted = false)
                        }
                    }
                }

                if (isAdmin) {
                    Spacer(modifier = Modifier.height(10.dp))
                    ClayButton(
                        text = "Upload Custom Audio Track",
                        onClick = { audioPicker.launch(arrayOf("audio/*")) },
                        modifier = Modifier.fillMaxWidth(),
                        tag = "upload_custom_audio_button",
                        icon = Icons.Rounded.AudioFile,
                        primary = false
                    )
                }
            }
        }

        // 2. MODERATION & SUPPORT DASHBOARD
        item {
            ClayCard(contentPadding = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MonochromePill(label = "MODERATION & SUPPORT", icon = Icons.Rounded.Security)
                            if (openReportsCount > 0) {
                                MonochromePill(label = "$openReportsCount OPEN ALERT", inverted = true)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (isAdmin) "Admin Support Queue" else "Safety & Issue Reports",
                            style = MaterialTheme.typography.headlineMedium,
                            color = PureWhite
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                ClayButton(
                    text = "Flag Issue or Member",
                    onClick = onOpenFlagDialog,
                    modifier = Modifier.fillMaxWidth(),
                    tag = "open_flag_dialog_button",
                    icon = Icons.Rounded.Flag,
                    primary = false
                )
            }
        }

        if (reports.isEmpty()) {
            item {
                ClayCard(contentPadding = PaddingValues(14.dp)) {
                    Text("All Clear — No Active Flags", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                    Text(
                        text = "Any flagged chat messages, member reports, or trip issues appear here in real time for admin review.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverInk
                    )
                }
            }
        } else {
            items(reports, key = { it.id }) { report ->
                ClayCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = if (isAdmin && report.parsedStatus != ReportStatus.RESOLVED) {
                        { reviewingReport = report }
                    } else null,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MonochromePill(
                            label = "${report.targetType} • ${report.status}",
                            inverted = report.parsedStatus == ReportStatus.OPEN
                        )
                        Text(
                            text = "By ${report.reporterName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AshInk
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(report.reason, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                    Text("Target: ${report.targetLabel}", style = MaterialTheme.typography.bodySmall, color = SilverInk)
                    if (report.details.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(report.details, style = MaterialTheme.typography.bodyMedium, color = ChalkInk)
                    }
                    if (report.adminResponse.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "SUPPORT UPDATE: ${report.adminResponse}",
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite
                        )
                    }
                    if (isAdmin && report.parsedStatus != ReportStatus.RESOLVED) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "TAP TO REVIEW & UPDATE CASE",
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverInk
                        )
                    }
                }
            }
        }

        // 3. TRIP COMPLETION & POST-TRIP DUAL RATINGS
        item {
            ClayCard(contentPadding = PaddingValues(18.dp)) {
                MonochromePill(label = "LIFECYCLE // ${trip.status}", inverted = trip.parsedStatus == TripStatus.COMPLETED)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Trip Completion & Dual Ratings", style = MaterialTheme.typography.headlineMedium, color = PureWhite)
                Text(
                    text = if (trip.parsedStatus == TripStatus.COMPLETED) {
                        "Trip is archived and locked. Dual ratings collect feedback on both the trip and the app."
                    } else {
                        "Completing the trip automatically prompts every group member with the post-trip Dual Rating modal."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverInk
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (isAdmin && trip.parsedStatus != TripStatus.COMPLETED) {
                    ClayButton(
                        text = "Complete Trip & Trigger Ratings",
                        onClick = onCompleteTrip,
                        modifier = Modifier.fillMaxWidth(),
                        tag = "complete_trip_button",
                        icon = Icons.Rounded.CheckCircle,
                        primary = true
                    )
                } else {
                    ClayButton(
                        text = "Open Dual Rating Modal",
                        onClick = onOpenRatingModal,
                        modifier = Modifier.fillMaxWidth(),
                        tag = "open_rating_modal_button",
                        icon = Icons.Rounded.Star,
                        primary = false
                    )
                }
            }
        }

        items(ratings, key = { it.userId }) { rating ->
            ClayCard(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(rating.userName, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MonochromePill(label = "TRIP ${rating.tripRating}★", inverted = true)
                        MonochromePill(label = "APP ${rating.appRating}★")
                    }
                }
                if (rating.tripReview.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Trip: ${rating.tripReview}", style = MaterialTheme.typography.bodySmall, color = ChalkInk)
                }
                if (rating.appReview.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("App: ${rating.appReview}", style = MaterialTheme.typography.bodySmall, color = SilverInk)
                }
            }
        }
    }

    if (reviewingReport != null) {
        AdminReviewCaseDialog(
            report = reviewingReport!!,
            onDismiss = { reviewingReport = null },
            onUpdate = { status, note ->
                onUpdateReportStatus(reviewingReport!!.id, status, note)
                reviewingReport = null
            }
        )
    }
}

@Composable
private fun AdminReviewCaseDialog(
    report: ModerationReport,
    onDismiss: () -> Unit,
    onUpdate: (ReportStatus, String) -> Unit
) {
    var status by remember { mutableStateOf(ReportStatus.IN_REVIEW) }
    var responseNote by remember { mutableStateOf(report.adminResponse) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SpatialGlassPanel(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            cornerRadius = 28.dp,
            bright = true,
            contentPadding = PaddingValues(22.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Review Support Case", style = MaterialTheme.typography.headlineMedium, color = PureWhite)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = SilverInk)
                    }
                }
                Text("Reporter: ${report.reporterName} • ${report.reason}", style = MaterialTheme.typography.bodySmall, color = SilverInk)
                if (report.details.isNotBlank()) {
                    Text(report.details, style = MaterialTheme.typography.bodyMedium, color = ChalkInk)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(ReportStatus.IN_REVIEW, ReportStatus.RESOLVED).forEach { st ->
                        val active = status == st
                        Text(
                            text = st.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) ObsidianVoid else ChalkInk,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) PureWhite else SlateClay)
                                .border(1.dp, if (active) PureWhite else HairlineBorder, CircleShape)
                                .clickable { status = st }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }

                MonolithTextField(
                    value = responseNote,
                    onValueChange = { responseNote = it },
                    label = "Status Update to Involved Users",
                    placeholder = "Explain action taken or next steps...",
                    singleLine = false,
                    maxLines = 3
                )

                ClayButton(
                    text = "Send Status Update",
                    onClick = { onUpdate(status, responseNote) },
                    modifier = Modifier.fillMaxWidth(),
                    primary = true
                )
            }
        }
    }
}
