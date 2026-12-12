package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.model.ExpenseCalculator
import com.example.data.model.GeoMath
import com.example.data.model.ItineraryItem
import com.example.data.model.MemberLocation
import com.example.data.model.SettlementTransfer
import com.example.data.model.Trip
import com.example.data.model.TripExpense
import com.example.data.repository.PlaceInsight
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
import java.util.Locale

@Composable
fun MapAndExpensesTab(
    trip: Trip,
    currentUserId: String,
    locations: List<MemberLocation>,
    itinerary: List<ItineraryItem>,
    sharingLocation: Boolean,
    placeInsights: List<PlaceInsight>,
    placesLoading: Boolean,
    expenses: List<TripExpense>,
    balances: Map<String, Long>,
    settlements: List<SettlementTransfer>,
    onStartLocationSharing: () -> Unit,
    onStopLocationSharing: () -> Unit,
    onFetchPlaceInsights: (String) -> Unit,
    onAddExpense: (title: String, category: String, amountDollars: String, splitUids: List<String>) -> Unit,
    onToggleExpenseSettled: (TripExpense) -> Unit,
    bottomSpacerHeight: Dp
) {
    val context = LocalContext.current
    var segment by remember { mutableIntStateOf(0) } // 0 = Spatial Map, 1 = Expenses
    var focusQuery by remember { mutableStateOf("") }
    var showAddExpense by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) onStartLocationSharing()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(BasaltClay)
                .border(1.dp, HairlineBorder, RoundedCornerShape(18.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SegmentTabButton(
                label = "Spatial Map",
                icon = Icons.Rounded.Explore,
                selected = segment == 0,
                onClick = { segment = 0 },
                modifier = Modifier.weight(1f),
                tag = "segment_spatial_map"
            )
            SegmentTabButton(
                label = "Split Ledger (${expenses.size})",
                icon = Icons.Rounded.Payments,
                selected = segment == 1,
                onClick = { segment = 1 },
                modifier = Modifier.weight(1f),
                tag = "segment_expenses"
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (segment == 0) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = bottomSpacerHeight + 16.dp)
            ) {
                // Live GPS Broadcast Switch
                item {
                    ClayCard(
                        modifier = Modifier.fillMaxWidth(),
                        elevated = sharingLocation,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = PureWhite)
                                Column {
                                    Text("Live GPS Broadcast", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                                    Text(
                                        text = if (sharingLocation) "Streaming real GPS coordinates to trip room" else "Share your live position during active travel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SilverInk
                                    )
                                }
                            }
                            Switch(
                                checked = sharingLocation,
                                onCheckedChange = { enable ->
                                    if (enable) {
                                        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                        if (fine || coarse) {
                                            onStartLocationSharing()
                                        } else {
                                            locationPermissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                                )
                                            )
                                        }
                                    } else {
                                        onStopLocationSharing()
                                    }
                                },
                                modifier = Modifier.testTag("live_location_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianVoid,
                                    checkedTrackColor = PureWhite,
                                    uncheckedThumbColor = SilverInk,
                                    uncheckedTrackColor = BasaltClay
                                )
                            )
                        }
                    }
                }

                // Interactive Strict Monochrome Spatial Coordinate Map Canvas
                item {
                    MonochromeSpatialMapCard(
                        destination = trip.destination,
                        locations = locations.filter { it.sharingActive },
                        waypoints = itinerary.filter { it.latitude != 0.0 || it.longitude != 0.0 },
                        placeInsights = placeInsights,
                        currentUserId = currentUserId
                    )
                }

                // Live Member Telemetry Rows
                if (locations.isNotEmpty()) {
                    item {
                        Text(
                            text = "LIVE MEMBER TELEMETRY",
                            style = MaterialTheme.typography.labelMedium,
                            color = AshInk
                        )
                    }
                    val myLoc = locations.firstOrNull { it.userId == currentUserId && it.sharingActive }
                    items(locations, key = { it.userId }) { loc ->
                        ClayCard(contentPadding = PaddingValues(14.dp)) {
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
                                        Text(loc.displayName, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                                        MonochromePill(
                                            label = if (loc.sharingActive) "LIVE" else "PAUSED",
                                            inverted = loc.sharingActive
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    val distLabel = if (myLoc != null && loc.userId != currentUserId && loc.sharingActive) {
                                        val km = GeoMath.distanceKm(myLoc.latitude, myLoc.longitude, loc.latitude, loc.longitude)
                                        " • ${String.format(Locale.US, "%.2f km away", km)}"
                                    } else ""
                                    Text(
                                        text = "${String.format(Locale.US, "%.4f, %.4f", loc.latitude, loc.longitude)}$distLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SilverInk
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val uri = Uri.parse("geo:${loc.latitude},${loc.longitude}?q=${loc.latitude},${loc.longitude}(${Uri.encode(loc.displayName)})")
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                    }
                                ) {
                                    Icon(Icons.Rounded.OpenInNew, contentDescription = "Open member pin in Google Maps", tint = ChalkInk)
                                }
                            }
                        }
                    }
                }

                // Gemini Place Insights & Google Maps Deep Links
                item {
                    ClayCard(contentPadding = PaddingValues(16.dp)) {
                        Text("Gemini Place Insights", style = MaterialTheme.typography.titleLarge, color = PureWhite)
                        Text(
                            text = "Discover curated spots in ${trip.destination} with spatial pins & Google Maps links.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverInk
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        MonolithTextField(
                            value = focusQuery,
                            onValueChange = { focusQuery = it },
                            label = "What is the group looking for?",
                            placeholder = "e.g., Late-night ramen, quiet architecture, viewpoints"
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        ClayButton(
                            text = if (placesLoading) "Scanning Places..." else "Find Places with Gemini",
                            onClick = { onFetchPlaceInsights(focusQuery) },
                            modifier = Modifier.fillMaxWidth(),
                            tag = "fetch_place_insights_button",
                            icon = Icons.Rounded.AutoAwesome,
                            primary = true,
                            loading = placesLoading
                        )
                    }
                }

                items(placeInsights) { place ->
                    ClayCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                MonochromePill(label = place.category)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(place.name, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(place.summary, style = MaterialTheme.typography.bodySmall, color = SilverInk)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = String.format(Locale.US, "%.4f, %.4f", place.latitude, place.longitude),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AshInk
                                )
                            }
                            IconButton(
                                onClick = {
                                    val q = Uri.encode("${place.name} ${trip.destination}")
                                    val uri = Uri.parse("geo:${place.latitude},${place.longitude}?q=$q")
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                }
                            ) {
                                Icon(Icons.Rounded.OpenInNew, contentDescription = "Open in Google Maps", tint = PureWhite)
                            }
                        }
                    }
                }
            }
        } else {
            // SHARED EXPENSE SPLITTER
            val totalUnsettled = expenses.filter { !it.settled }.sumOf { it.amountCents }
            val myNet = balances[currentUserId] ?: 0L

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = bottomSpacerHeight + 16.dp)
            ) {
                item {
                    ClayCard(elevated = true, contentPadding = PaddingValues(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("OPEN GROUP SPEND", style = MaterialTheme.typography.labelSmall, color = SilverInk)
                                Text(
                                    text = ExpenseCalculator.formatCents(totalUnsettled),
                                    style = MaterialTheme.typography.displayMedium,
                                    color = PureWhite
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("YOUR NET BALANCE", style = MaterialTheme.typography.labelSmall, color = SilverInk)
                                MonochromePill(
                                    label = if (myNet >= 0) "+${ExpenseCalculator.formatCents(myNet)}" else ExpenseCalculator.formatCents(myNet),
                                    inverted = myNet >= 0
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        ClayButton(
                            text = "Log Shared Expense",
                            onClick = { showAddExpense = true },
                            modifier = Modifier.fillMaxWidth(),
                            tag = "log_expense_button",
                            icon = Icons.Rounded.Add,
                            primary = true
                        )
                    }
                }

                if (settlements.isNotEmpty()) {
                    item {
                        Text("AUTOMATIC SPLIT BALANCES", style = MaterialTheme.typography.labelMedium, color = AshInk)
                    }
                    items(settlements) { transfer ->
                        ClayCard(contentPadding = PaddingValues(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${transfer.fromName}  →  ${transfer.toName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ChalkInk
                                )
                                MonochromePill(
                                    label = ExpenseCalculator.formatCents(transfer.amountCents),
                                    inverted = true
                                )
                            }
                        }
                    }
                }

                item {
                    Text("EXPENSE LEDGER", style = MaterialTheme.typography.labelMedium, color = AshInk)
                }

                if (expenses.isEmpty()) {
                    item {
                        ClayCard {
                            Text("No expenses logged yet", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                            Text(
                                text = "Add meals, hotels, or transit costs and Monolith Trips automatically computes simplified group splits.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverInk
                            )
                        }
                    }
                } else {
                    items(expenses, key = { it.id }) { exp ->
                        ClayCard(contentPadding = PaddingValues(14.dp)) {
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
                                        Text(exp.title, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                                        MonochromePill(label = exp.category)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Paid by ${exp.paidByName} • Split ${exp.splitBetweenUids.size} ways",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SilverInk
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = ExpenseCalculator.formatCents(exp.amountCents),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PureWhite
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (exp.settled) PureWhite else SlateClay)
                                            .border(1.dp, HairlineBorder, CircleShape)
                                            .clickable { onToggleExpenseSettled(exp) }
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = if (exp.settled) ObsidianVoid else ChalkInk,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = if (exp.settled) "SETTLED" else "SETTLE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (exp.settled) ObsidianVoid else ChalkInk
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddExpense) {
        AddExpenseDialog(
            trip = trip,
            onDismiss = { showAddExpense = false },
            onSave = { title, category, amount, splitUids ->
                onAddExpense(title, category, amount, splitUids)
                showAddExpense = false
            }
        )
    }
}

@Composable
private fun MonochromeSpatialMapCard(
    destination: String,
    locations: List<MemberLocation>,
    waypoints: List<ItineraryItem>,
    placeInsights: List<PlaceInsight>,
    currentUserId: String
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    // Collect all real coordinates to auto-frame the spatial grid
    val allPoints = buildList {
        locations.forEach { add(it.latitude to it.longitude) }
        waypoints.forEach { add(it.latitude to it.longitude) }
        placeInsights.forEach { add(it.latitude to it.longitude) }
    }
    val centerLat = if (allPoints.isNotEmpty()) allPoints.map { it.first }.average() else 35.6762
    val centerLng = if (allPoints.isNotEmpty()) allPoints.map { it.second }.average() else 139.6503
    val latSpan = (allPoints.maxOfOrNull { kotlin.math.abs(it.first - centerLat) } ?: 0.04).coerceAtLeast(0.015) * 2.4
    val lngSpan = (allPoints.maxOfOrNull { kotlin.math.abs(it.second - centerLng) } ?: 0.04).coerceAtLeast(0.015) * 2.4

    ClayCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 26.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SPATIAL RADAR // ${destination.uppercase()}",
                style = MaterialTheme.typography.labelMedium,
                color = SilverInk
            )
            MonochromePill(label = "${locations.size} LIVE • ${waypoints.size + placeInsights.size} PINS")
        }
        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF070707))
                .border(1.dp, HairlineBorder, RoundedCornerShape(18.dp))
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(0.6f, 3.2f)
                        panOffset = Offset(
                            (panOffset.x + pan.x).coerceIn(-180f, 180f),
                            (panOffset.y + pan.y).coerceIn(-140f, 140f)
                        )
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f + panOffset.x
                val cy = size.height / 2f + panOffset.y

                // Monochrome topographic coordinate grid & concentric distance rings
                val gridStep = 36.dp.toPx()
                var gx = (cx % gridStep)
                while (gx < size.width) {
                    drawLine(Color(0xFF191919), Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                    gx += gridStep
                }
                var gy = (cy % gridStep)
                while (gy < size.height) {
                    drawLine(Color(0xFF191919), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                    gy += gridStep
                }

                listOf(0.18f, 0.34f, 0.50f).forEach { frac ->
                    drawCircle(
                        color = Color(0xFF282828),
                        radius = size.minDimension * frac * scale,
                        center = Offset(cx, cy),
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                        )
                    )
                }

                fun project(lat: Double, lng: Double): Offset {
                    val nx = ((lng - centerLng) / lngSpan).toFloat()
                    val ny = (-(lat - centerLat) / latSpan).toFloat()
                    return Offset(
                        x = cx + nx * size.width * 0.72f * scale,
                        y = cy + ny * size.height * 0.72f * scale
                    )
                }

                // Plot Itinerary Waypoints (hollow silver squares/circles)
                waypoints.forEach { stop ->
                    val pt = project(stop.latitude, stop.longitude)
                    drawCircle(color = Color(0xFF888888), radius = 6.dp.toPx(), center = pt, style = Stroke(width = 2.dp.toPx()))
                    drawCircle(color = Color(0xFF141414), radius = 4.dp.toPx(), center = pt)
                }

                // Plot Gemini Place Insights (diamond/double-ring)
                placeInsights.forEach { place ->
                    val pt = project(place.latitude, place.longitude)
                    drawCircle(color = Color(0xFFD0D0D0), radius = 7.dp.toPx(), center = pt, style = Stroke(width = 1.5.dp.toPx()))
                    drawCircle(color = PureWhite, radius = 3.dp.toPx(), center = pt)
                }

                // Plot Live Members (high-contrast white halo beacon)
                locations.forEach { loc ->
                    val pt = project(loc.latitude, loc.longitude)
                    val isMe = loc.userId == currentUserId
                    drawCircle(color = PureWhite.copy(alpha = 0.20f), radius = if (isMe) 16.dp.toPx() else 12.dp.toPx(), center = pt)
                    drawCircle(color = PureWhite, radius = if (isMe) 7.dp.toPx() else 5.5.dp.toPx(), center = pt)
                    if (isMe) {
                        drawCircle(color = ObsidianVoid, radius = 2.5.dp.toPx(), center = pt)
                    }
                }
            }

            // Legend overlay
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MonochromePill(label = "● MEMBER", inverted = true)
                MonochromePill(label = "○ WAYPOINT")
            }
            Text(
                text = "PINCH / DRAG",
                style = MaterialTheme.typography.labelSmall,
                color = AshInk,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            )
        }
    }
}

@Composable
private fun AddExpenseDialog(
    trip: Trip,
    onDismiss: () -> Unit,
    onSave: (String, String, String, List<String>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Dining") }
    var selectedUids by remember { mutableStateOf(trip.memberUids.toSet()) }
    val categories = listOf("Dining", "Transit", "Stay", "Tickets")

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
                    Text("Log Shared Expense", style = MaterialTheme.typography.headlineMedium, color = PureWhite)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = SilverInk)
                    }
                }
                MonolithTextField(value = title, onValueChange = { title = it }, label = "Description", placeholder = "e.g., Shinkansen Tickets")
                MonolithTextField(value = amount, onValueChange = { amount = it }, label = "Amount (USD)", placeholder = "e.g., 124.50")

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.forEach { cat ->
                        val active = category == cat
                        Text(
                            text = cat,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) ObsidianVoid else ChalkInk,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) PureWhite else SlateClay)
                                .border(1.dp, if (active) PureWhite else HairlineBorder, CircleShape)
                                .clickable { category = cat }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                Text("SPLIT BETWEEN", style = MaterialTheme.typography.labelSmall, color = SilverInk)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    trip.memberUids.forEach { uid ->
                        val included = uid in selectedUids
                        val name = trip.memberNames[uid] ?: "Member"
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (included) ObsidianVoid else ChalkInk,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (included) PureWhite else SlateClay)
                                .border(1.dp, if (included) PureWhite else HairlineBorder, CircleShape)
                                .clickable {
                                    selectedUids = if (included && selectedUids.size > 1) selectedUids - uid else selectedUids + uid
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                ClayButton(
                    text = "Add & Split Expense",
                    onClick = { onSave(title, category, amount, selectedUids.toList()) },
                    modifier = Modifier.fillMaxWidth(),
                    tag = "confirm_add_expense_button",
                    enabled = title.isNotBlank() && (amount.toDoubleOrNull() ?: 0.0) > 0.0
                )
            }
        }
    }
}
