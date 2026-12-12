package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ItineraryItem
import com.example.data.model.Trip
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
fun ItineraryTab(
    trip: Trip,
    items: List<ItineraryItem>,
    generating: Boolean,
    onGenerateAiItinerary: (days: Int, deepOptimize: Boolean) -> Unit,
    onAddManualStop: (day: Int, timeSlot: String, title: String, locationName: String, notes: String) -> Unit,
    onDeleteItem: (String) -> Unit,
    bottomSpacerHeight: Dp
) {
    val context = LocalContext.current
    var selectedDays by remember { mutableIntStateOf(3) }
    var deepOptimize by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }

    val groupedByDay = remember(items) {
        items.groupBy { it.dayNumber }.toSortedMap()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = bottomSpacerHeight + 16.dp)
    ) {
        // AI Group Itinerary Planner Control Card
        item {
            ClayCard(
                modifier = Modifier.fillMaxWidth(),
                elevated = true,
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        MonochromePill(label = "GEMINI PLANNER", inverted = true, icon = Icons.Rounded.AutoAwesome)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "AI Group Itinerary",
                            style = MaterialTheme.typography.headlineMedium,
                            color = PureWhite
                        )
                        Text(
                            text = "Optimizes ${trip.destination} for ${trip.memberUids.size} travelers based on group preferences.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverInk
                        )
                    }
                    IconButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier
                            .testTag("add_manual_stop_button")
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(SlateClay)
                            .border(1.dp, HairlineBorder, CircleShape)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add manual itinerary stop", tint = PureWhite)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Day Selector Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (1..5).forEach { dayCount ->
                        val active = selectedDays == dayCount
                        Text(
                            text = "${dayCount}D",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) ObsidianVoid else ChalkInk,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) PureWhite else BasaltClay)
                                .border(1.dp, if (active) PureWhite else HairlineBorder, RoundedCornerShape(12.dp))
                                .clickable { selectedDays = dayCount }
                                .padding(vertical = 10.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // High Thinking Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(BasaltClay)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Psychology, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                        Column {
                            Text("Deep Route Optimization", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                            Text(
                                text = if (deepOptimize) "High thinking enabled for complex multi-stop pacing" else "Fast balanced schedule",
                                style = MaterialTheme.typography.labelSmall,
                                color = SilverInk
                            )
                        }
                    }
                    Switch(
                        checked = deepOptimize,
                        onCheckedChange = { deepOptimize = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianVoid,
                            checkedTrackColor = PureWhite,
                            uncheckedThumbColor = SilverInk,
                            uncheckedTrackColor = SlateClay
                        )
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                ClayButton(
                    text = if (generating) "Synthesizing Schedule..." else "Generate $selectedDays-Day AI Schedule",
                    onClick = { onGenerateAiItinerary(selectedDays, deepOptimize) },
                    modifier = Modifier.fillMaxWidth(),
                    tag = "generate_ai_itinerary_button",
                    icon = Icons.Rounded.AutoAwesome,
                    primary = true,
                    loading = generating
                )
            }
        }

        if (items.isEmpty()) {
            item {
                ClayCard(modifier = Modifier.fillMaxWidth()) {
                    Text("No Stops Scheduled", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tap Generate above to let Gemini assemble a coordinated day-by-day itinerary with coordinates for the spatial map.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverInk
                    )
                }
            }
        } else {
            groupedByDay.forEach { (dayNum, dayStops) ->
                item(key = "day_header_$dayNum") {
                    Text(
                        text = "DAY ${dayNum.toString().padStart(2, '0')} // ${dayStops.size} WAYPOINTS",
                        style = MaterialTheme.typography.labelMedium,
                        color = AshInk,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                items(dayStops, key = { it.id }) { stop ->
                    ClayCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MonochromePill(label = stop.timeSlot, inverted = true)
                                if (stop.aiGenerated) {
                                    MonochromePill(label = "AI", icon = Icons.Rounded.AutoAwesome)
                                }
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        val query = Uri.encode("${stop.locationName} ${trip.destination}")
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:${stop.latitude},${stop.longitude}?q=$query"))
                                        runCatching { context.startActivity(intent) }
                                    },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Icons.Rounded.Map, contentDescription = "Open waypoint in Maps", tint = ChalkInk, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { onDeleteItem(stop.id) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove stop", tint = AshInk, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = stop.title, style = MaterialTheme.typography.titleLarge, color = PureWhite)
                        Text(text = stop.locationName, style = MaterialTheme.typography.bodySmall, color = SilverInk)
                        if (stop.notes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(text = stop.notes, style = MaterialTheme.typography.bodyMedium, color = ChalkInk)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddManualStopDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { day, time, title, location, notes ->
                onAddManualStop(day, time, title, location, notes)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun AddManualStopDialog(
    onDismiss: () -> Unit,
    onAdd: (Int, String, String, String, String) -> Unit
) {
    var dayStr by remember { mutableStateOf("1") }
    var timeSlot by remember { mutableStateOf("14:00") }
    var title by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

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
                    Text("Add Waypoint", style = MaterialTheme.typography.headlineMedium, color = PureWhite)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = SilverInk)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MonolithTextField(value = dayStr, onValueChange = { dayStr = it }, label = "Day #", modifier = Modifier.weight(1f))
                    MonolithTextField(value = timeSlot, onValueChange = { timeSlot = it }, label = "Time", modifier = Modifier.weight(1f))
                }
                MonolithTextField(value = title, onValueChange = { title = it }, label = "Activity Title")
                MonolithTextField(value = location, onValueChange = { location = it }, label = "Place / Address")
                MonolithTextField(value = notes, onValueChange = { notes = it }, label = "Group Notes", singleLine = false, maxLines = 3)
                ClayButton(
                    text = "Save Waypoint",
                    onClick = { onAdd(dayStr.toIntOrNull() ?: 1, timeSlot, title, location, notes) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = title.isNotBlank() && location.isNotBlank()
                )
            }
        }
    }
}
