package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ReportTargetType
import com.example.ui.theme.ChalkInk
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverInk
import com.example.ui.theme.SlateClay

/**
 * Automated Post-Trip Dual Rating Modal allowing users to rate both the Trip Experience
 * and the Monolith Trips app upon trip completion.
 */
@Composable
fun PostTripDualRatingDialog(
    tripTitle: String,
    onSubmit: (tripStars: Int, tripReview: String, appStars: Int, appReview: String) -> Unit,
    onDismiss: () -> Unit
) {
    var tripStars by remember { mutableIntStateOf(5) }
    var tripReview by remember { mutableStateOf("") }
    var appStars by remember { mutableIntStateOf(5) }
    var appReview by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SpatialGlassPanel(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("dual_rating_modal"),
            cornerRadius = 28.dp,
            bright = true,
            contentPadding = PaddingValues(22.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        MonochromePill(label = "TRIP COMPLETED", inverted = true)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Rate Your Experience",
                            style = MaterialTheme.typography.headlineMedium,
                            color = ChalkInk
                        )
                        Text(
                            text = tripTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverInk
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close rating prompt",
                            tint = SilverInk
                        )
                    }
                }

                ClayCard(contentPadding = PaddingValues(14.dp)) {
                    Text(
                        text = "1. TRIP EXPERIENCE",
                        style = MaterialTheme.typography.labelMedium,
                        color = SilverInk
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    MonochromeStarRow(
                        rating = tripStars,
                        onSelect = { tripStars = it },
                        tagPrefix = "trip_star"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    MonolithTextField(
                        value = tripReview,
                        onValueChange = { tripReview = it },
                        label = "Trip highlights or notes",
                        placeholder = "Best stop, group pacing, logistics...",
                        singleLine = false,
                        maxLines = 3
                    )
                }

                ClayCard(contentPadding = PaddingValues(14.dp)) {
                    Text(
                        text = "2. MONOLITH TRIPS APP",
                        style = MaterialTheme.typography.labelMedium,
                        color = SilverInk
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    MonochromeStarRow(
                        rating = appStars,
                        onSelect = { appStars = it },
                        tagPrefix = "app_star"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    MonolithTextField(
                        value = appReview,
                        onValueChange = { appReview = it },
                        label = "App feedback",
                        placeholder = "Spatial audio sync, AI itinerary, split tracker...",
                        singleLine = false,
                        maxLines = 3
                    )
                }

                ClayButton(
                    text = "Submit Dual Rating",
                    onClick = { onSubmit(tripStars, tripReview, appStars, appReview) },
                    modifier = Modifier.fillMaxWidth(),
                    tag = "submit_dual_rating_button",
                    primary = true
                )
            }
        }
    }
}

@Composable
private fun MonochromeStarRow(
    rating: Int,
    onSelect: (Int) -> Unit,
    tagPrefix: String
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        (1..5).forEach { star ->
            val selected = star <= rating
            IconButton(
                onClick = { onSelect(star) },
                modifier = Modifier
                    .testTag("${tagPrefix}_$star")
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (selected) PureWhite else SlateClay)
                    .border(1.dp, if (selected) PureWhite else HairlineBorder, CircleShape)
            ) {
                Icon(
                    imageVector = if (selected) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                    contentDescription = "$star stars",
                    tint = if (selected) ObsidianVoid else SilverInk,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/**
 * In-app Flag & Moderation Report Modal triggering real-time alerts in the Admin Dashboard.
 */
@Composable
fun FlagAndReportDialog(
    memberNames: List<String>,
    onSubmit: (ReportTargetType, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var targetType by remember { mutableStateOf(ReportTargetType.ISSUE) }
    var targetLabel by remember { mutableStateOf("") }
    var selectedReason by remember { mutableStateOf("Safety / Conduct") }
    var details by remember { mutableStateOf("") }

    val reasons = listOf(
        "Safety / Conduct",
        "Expense Dispute",
        "Spam / Chat Issue",
        "Logistics Conflict"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SpatialGlassPanel(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("flag_report_dialog"),
            cornerRadius = 28.dp,
            bright = true,
            contentPadding = PaddingValues(22.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Flag, contentDescription = null, tint = PureWhite)
                        Text(
                            text = "Flag Issue or Member",
                            style = MaterialTheme.typography.headlineMedium,
                            color = ChalkInk
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close report dialog", tint = SilverInk)
                    }
                }

                Text(
                    text = "Submitted cases immediately alert the Admin Support Dashboard for review.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverInk
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportTargetType.entries.forEach { type ->
                        val active = targetType == type
                        Text(
                            text = type.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) ObsidianVoid else ChalkInk,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) PureWhite else SlateClay)
                                .border(1.dp, if (active) PureWhite else HairlineBorder, RoundedCornerShape(14.dp))
                                .clickable {
                                    targetType = type
                                    if (type == ReportTargetType.USER && memberNames.isNotEmpty() && targetLabel.isBlank()) {
                                        targetLabel = memberNames.first()
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                MonolithTextField(
                    value = targetLabel,
                    onValueChange = { targetLabel = it },
                    label = if (targetType == ReportTargetType.USER) "Member name" else "Subject / Reference",
                    placeholder = if (targetType == ReportTargetType.USER) "e.g., Traveler name" else "e.g., Hotel booking mismatch"
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "CATEGORY",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverInk
                    )
                    reasons.chunked(2).forEach { rowReasons ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowReasons.forEach { reason ->
                                val active = selectedReason == reason
                                Text(
                                    text = reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (active) ObsidianVoid else ChalkInk,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (active) PureWhite else SlateClay)
                                        .border(1.dp, if (active) PureWhite else HairlineBorder, RoundedCornerShape(12.dp))
                                        .clickable { selectedReason = reason }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }

                MonolithTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = "Details for Admin Support",
                    placeholder = "Describe what happened so support can help...",
                    singleLine = false,
                    maxLines = 4
                )

                ClayButton(
                    text = "Submit Alert to Admin",
                    onClick = {
                        onSubmit(
                            targetType,
                            targetLabel.ifBlank { selectedReason },
                            selectedReason,
                            details
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    tag = "submit_report_button",
                    icon = Icons.Rounded.Flag,
                    primary = true
                )
            }
        }
    }
}
