package com.example.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.Trip
import com.example.data.model.TripStatus
import com.example.ui.components.ClayButton
import com.example.ui.components.ClayCard
import com.example.ui.components.MonochromePill
import com.example.ui.components.MonolithBanner
import com.example.ui.components.MonolithTextField
import com.example.ui.components.SpatialGlassPanel
import com.example.ui.theme.AshInk
import com.example.ui.theme.ChalkInk
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverInk
import com.example.ui.theme.SlateClay
import com.example.viewmodel.TripHubViewModel
import com.example.viewmodel.TripsUiState

@Composable
fun TripHubScreen(
    viewModel: TripHubViewModel,
    currentUserName: String,
    currentUserId: String,
    onOpenTrip: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val tripsState by viewModel.tripsState.collectAsStateWithLifecycle()
    val actionLoading by viewModel.actionLoading.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var showCreateDialog by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = ObsidianVoid,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianVoid)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MONOLITH TRIPS",
                            style = MaterialTheme.typography.headlineLarge,
                            color = PureWhite
                        )
                        Text(
                            text = "Signed in as $currentUserName",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .testTag("sign_out_button")
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(SlateClay)
                            .border(1.dp, HairlineBorder, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Sign out",
                            tint = ChalkInk
                        )
                    }
                }

                // Primary Multi-Trip Actions (Create & Join)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ClayButton(
                        text = "New Trip",
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.weight(1f),
                        tag = "create_trip_button",
                        icon = Icons.Rounded.Add,
                        primary = true
                    )
                    ClayButton(
                        text = "Join Code",
                        onClick = { showJoinDialog = true },
                        modifier = Modifier.weight(1f),
                        tag = "join_trip_button",
                        icon = Icons.Rounded.Key,
                        primary = false
                    )
                }

                if (statusMessage != null) {
                    MonolithBanner(
                        message = statusMessage!!,
                        actionLabel = "OK",
                        onAction = { viewModel.clearStatusMessage() },
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }

                when (val state = tripsState) {
                    is TripsUiState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = PureWhite, strokeWidth = 2.dp)
                        }
                    }

                    is TripsUiState.Error -> {
                        MonolithBanner(
                            message = state.message,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }

                    is TripsUiState.Success -> {
                        if (state.trips.isEmpty()) {
                            EmptyTripsCard(
                                onCreateClick = { showCreateDialog = true },
                                onJoinClick = { showJoinDialog = true }
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentPadding = PaddingValues(bottom = 28.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                item {
                                    Text(
                                        text = "ACTIVE & ARCHIVED ROOMS (${state.trips.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AshInk
                                    )
                                }
                                items(state.trips, key = { it.id }) { trip ->
                                    TripHubCard(
                                        trip = trip,
                                        isAdmin = trip.adminUid == currentUserId,
                                        onClick = { onOpenTrip(trip.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateTripDialog(
            loading = actionLoading,
            onDismiss = { showCreateDialog = false },
            onCreate = { title, destination, startDate, endDate, prefs ->
                viewModel.createTrip(title, destination, startDate, endDate, prefs) { tripId ->
                    showCreateDialog = false
                    onOpenTrip(tripId)
                }
            }
        )
    }

    if (showJoinDialog) {
        JoinTripDialog(
            loading = actionLoading,
            onDismiss = { showJoinDialog = false },
            onJoin = { code ->
                viewModel.joinTripByCode(code) { tripId ->
                    showJoinDialog = false
                    onOpenTrip(tripId)
                }
            }
        )
    }
}

@Composable
private fun TripHubCard(
    trip: Trip,
    isAdmin: Boolean,
    onClick: () -> Unit
) {
    val decodedBitmap = remember(trip.coverImageBase64) {
        trip.coverImageBase64?.let { b64 ->
            try {
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        }
    }

    ClayCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("trip_card_${trip.id}"),
        cornerRadius = 26.dp,
        elevated = trip.parsedStatus == TripStatus.ACTIVE,
        onClick = onClick,
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
        ) {
            if (decodedBitmap != null) {
                Image(
                    bitmap = decodedBitmap,
                    contentDescription = "${trip.title} cover art",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_trip_cover_default_1797032648447),
                    contentDescription = "${trip.title} monochrome travel cover",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0x40000000),
                            1.0f to Color(0xE8141414)
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MonochromePill(
                    label = trip.status,
                    inverted = trip.parsedStatus == TripStatus.ACTIVE
                )
                if (isAdmin) {
                    MonochromePill(label = "ADMIN", inverted = false)
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp)
            ) {
                Text(
                    text = trip.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Place,
                        contentDescription = null,
                        tint = SilverInk,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${trip.destination} • ${trip.startDate} – ${trip.endDate}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MonochromePill(
                    label = "${trip.memberUids.size} MEMBERS",
                    icon = Icons.Rounded.Group
                )
                MonochromePill(label = "CODE ${trip.inviteCode}")
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Enter trip room",
                tint = PureWhite,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun EmptyTripsCard(
    onCreateClick: () -> Unit,
    onJoinClick: () -> Unit
) {
    ClayCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        cornerRadius = 28.dp,
        contentPadding = PaddingValues(20.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_trips_1797032649088),
            contentDescription = "Sculptural monochrome globe and compass",
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(RoundedCornerShape(20.dp)),
            contentScale = ContentScale.Crop
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "No Trip Rooms Yet",
            style = MaterialTheme.typography.headlineMedium,
            color = PureWhite
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Create an isolated monochrome trip room for your group—or enter a 6-character invite code to sync chat, AI plans, live GPS, split bills, and shared music.",
            style = MaterialTheme.typography.bodyMedium,
            color = SilverInk
        )
        Spacer(modifier = Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ClayButton(
                text = "Create First Trip",
                onClick = onCreateClick,
                modifier = Modifier.weight(1f),
                primary = true
            )
            ClayButton(
                text = "Join Code",
                onClick = onJoinClick,
                modifier = Modifier.weight(1f),
                primary = false
            )
        }
    }
}

@Composable
private fun CreateTripDialog(
    loading: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, String, String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var startDate by remember { mutableStateOf("Dec 20") }
    var endDate by remember { mutableStateOf("Dec 24") }
    var preferences by remember { mutableStateOf("Modern architecture, specialty coffee, scenic night walks") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SpatialGlassPanel(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .testTag("create_trip_dialog"),
            cornerRadius = 28.dp,
            bright = true,
            contentPadding = PaddingValues(22.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Create Trip Room", style = MaterialTheme.typography.headlineMedium, color = PureWhite)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = SilverInk)
                    }
                }
                MonolithTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "Trip Title",
                    placeholder = "e.g., Tokyo Winter Loop"
                )
                MonolithTextField(
                    value = destination,
                    onValueChange = { destination = it },
                    label = "Destination City / Region",
                    placeholder = "e.g., Tokyo, Japan"
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MonolithTextField(
                        value = startDate,
                        onValueChange = { startDate = it },
                        label = "Start Date",
                        modifier = Modifier.weight(1f)
                    )
                    MonolithTextField(
                        value = endDate,
                        onValueChange = { endDate = it },
                        label = "End Date",
                        modifier = Modifier.weight(1f)
                    )
                }
                MonolithTextField(
                    value = preferences,
                    onValueChange = { preferences = it },
                    label = "Group Preferences (for Gemini Planner)",
                    singleLine = false,
                    maxLines = 3
                )
                Spacer(modifier = Modifier.height(4.dp))
                ClayButton(
                    text = "Launch Trip Room",
                    onClick = { onCreate(title, destination, startDate, endDate, preferences) },
                    modifier = Modifier.fillMaxWidth(),
                    tag = "confirm_create_trip_button",
                    primary = true,
                    enabled = title.isNotBlank() && destination.isNotBlank(),
                    loading = loading
                )
            }
        }
    }
}

@Composable
private fun JoinTripDialog(
    loading: Boolean,
    onDismiss: () -> Unit,
    onJoin: (String) -> Unit
) {
    var code by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SpatialGlassPanel(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("join_trip_dialog"),
            cornerRadius = 28.dp,
            bright = true,
            contentPadding = PaddingValues(22.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Join Trip Room", style = MaterialTheme.typography.headlineMedium, color = PureWhite)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = SilverInk)
                    }
                }
                Text(
                    text = "Enter the 6-character invite code shared by your trip admin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverInk
                )
                MonolithTextField(
                    value = code,
                    onValueChange = { code = it.uppercase().take(12) },
                    label = "Invite Code",
                    placeholder = "e.g., K7X92M"
                )
                ClayButton(
                    text = "Join Room",
                    onClick = { onJoin(code) },
                    modifier = Modifier.fillMaxWidth(),
                    tag = "confirm_join_trip_button",
                    primary = true,
                    enabled = code.trim().length >= 6,
                    loading = loading
                )
            }
        }
    }
}
