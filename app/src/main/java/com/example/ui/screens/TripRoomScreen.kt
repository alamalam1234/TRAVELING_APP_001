package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.FlagAndReportDialog
import com.example.ui.components.FloatingSpatialAudioPlayer
import com.example.ui.components.MonochromePill
import com.example.ui.components.MonolithBanner
import com.example.ui.components.PostTripDualRatingDialog
import com.example.ui.theme.BasaltClay
import com.example.ui.theme.ChalkInk
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverInk
import com.example.ui.theme.SlateClay
import com.example.viewmodel.TripRoomViewModel

private data class RoomNavDest(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val ROOM_DESTINATIONS = listOf(
    RoomNavDest("Chat", Icons.Rounded.Forum, Icons.Outlined.Forum, "nav_chat"),
    RoomNavDest("Plan", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_plan"),
    RoomNavDest("Map", Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_map"),
    RoomNavDest("Studio", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_studio"),
    RoomNavDest("Sync", Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq, "nav_sync")
)

@Composable
fun TripRoomScreen(
    viewModel: TripRoomViewModel,
    currentUserId: String,
    onBackToHub: () -> Unit
) {
    BackHandler { onBackToHub() }

    val context = LocalContext.current
    val trip by viewModel.trip.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val itinerary by viewModel.itinerary.collectAsStateWithLifecycle()
    val locations by viewModel.locations.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val expenseSummary by viewModel.expenseSummary.collectAsStateWithLifecycle()
    val audioSync by viewModel.audioSync.collectAsStateWithLifecycle()
    val playback by viewModel.playbackSnapshot.collectAsStateWithLifecycle()
    val reports by viewModel.reports.collectAsStateWithLifecycle()
    val ratings by viewModel.ratings.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()

    val sharingLocation by viewModel.sharingLocation.collectAsStateWithLifecycle()
    val itineraryGenerating by viewModel.itineraryGenerating.collectAsStateWithLifecycle()
    val placeInsights by viewModel.placeInsights.collectAsStateWithLifecycle()
    val placesLoading by viewModel.placesLoading.collectAsStateWithLifecycle()
    val conciergeMessages by viewModel.conciergeMessages.collectAsStateWithLifecycle()
    val conciergeStreaming by viewModel.conciergeStreaming.collectAsStateWithLifecycle()
    val mediaAnalysisState by viewModel.mediaAnalysisState.collectAsStateWithLifecycle()
    val coverGenState by viewModel.coverGenState.collectAsStateWithLifecycle()
    val savingCover by viewModel.savingCover.collectAsStateWithLifecycle()
    val shouldShowDualRatingModal by viewModel.shouldShowDualRatingModal.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showFlagDialog by remember { mutableStateOf(false) }
    var manualRatingModal by remember { mutableStateOf(false) }
    var copiedNotice by remember { mutableStateOf(false) }

    val currentTrip = trip
    val isAdmin = currentTrip?.adminUid == currentUserId
    val showFloatingPlayer = audioSync != null

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = Color(0xFF0A0A0A),
                        tonalElevation = 0.dp,
                        modifier = Modifier
                            .border(0.5.dp, HairlineBorder)
                            .navigationBarsPadding()
                    ) {
                        ROOM_DESTINATIONS.forEachIndexed { idx, dest ->
                            val selected = selectedTab == idx
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = idx },
                                modifier = Modifier.testTag(dest.tag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    Text(dest.label, style = MaterialTheme.typography.labelSmall)
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ObsidianVoid,
                                    selectedTextColor = PureWhite,
                                    indicatorColor = PureWhite,
                                    unselectedIconColor = SilverInk,
                                    unselectedTextColor = SilverInk
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = Color(0xFF0A0A0A),
                        modifier = Modifier
                            .fillMaxHeight()
                            .border(0.5.dp, HairlineBorder)
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        ROOM_DESTINATIONS.forEachIndexed { idx, dest ->
                            val selected = selectedTab == idx
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = idx },
                                modifier = Modifier.testTag(dest.tag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ObsidianVoid,
                                    selectedTextColor = PureWhite,
                                    indicatorColor = PureWhite,
                                    unselectedIconColor = SilverInk,
                                    unselectedTextColor = SilverInk
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    if (currentTrip == null) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = PureWhite, strokeWidth = 2.dp)
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 820.dp)
                        ) {
                            // Top Trip Room Header
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                IconButton(
                                    onClick = onBackToHub,
                                    modifier = Modifier
                                        .testTag("back_to_hub_button")
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(BasaltClay)
                                        .border(1.dp, HairlineBorder, CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back to trips",
                                        tint = PureWhite
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = currentTrip.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = PureWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${currentTrip.destination} • ${currentTrip.memberUids.size} members",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SilverInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                MonochromePill(
                                    label = if (copiedNotice) "COPIED" else currentTrip.inviteCode,
                                    icon = Icons.Rounded.ContentCopy,
                                    modifier = Modifier.clickable {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Invite Code", currentTrip.inviteCode))
                                        copiedNotice = true
                                    }
                                )

                                IconButton(
                                    onClick = { showFlagDialog = true },
                                    modifier = Modifier
                                        .testTag("header_flag_button")
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(SlateClay)
                                        .border(1.dp, HairlineBorder, CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Flag,
                                        contentDescription = "Report issue or member",
                                        tint = ChalkInk,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            if (bannerMessage != null) {
                                MonolithBanner(
                                    message = bannerMessage!!,
                                    actionLabel = "OK",
                                    onAction = { viewModel.clearBanner() },
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                )
                            }

                            val playerReserve = if (showFloatingPlayer) 128.dp else 12.dp

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                when (selectedTab) {
                                    0 -> ChatAndConciergeTab(
                                        trip = currentTrip,
                                        currentUserId = currentUserId,
                                        groupMessages = messages,
                                        conciergeMessages = conciergeMessages,
                                        conciergeStreaming = conciergeStreaming,
                                        onSendGroupMessage = viewModel::sendGroupMessage,
                                        onFlagMessage = viewModel::flagMessageAndReport,
                                        onSendConciergeMessage = viewModel::sendConciergeMessage,
                                        bottomSpacerHeight = playerReserve
                                    )

                                    1 -> ItineraryTab(
                                        trip = currentTrip,
                                        items = itinerary,
                                        generating = itineraryGenerating,
                                        onGenerateAiItinerary = viewModel::generateAiItinerary,
                                        onAddManualStop = viewModel::addManualStop,
                                        onDeleteItem = viewModel::deleteItineraryItem,
                                        bottomSpacerHeight = playerReserve
                                    )

                                    2 -> MapAndExpensesTab(
                                        trip = currentTrip,
                                        currentUserId = currentUserId,
                                        locations = locations,
                                        itinerary = itinerary,
                                        sharingLocation = sharingLocation,
                                        placeInsights = placeInsights,
                                        placesLoading = placesLoading,
                                        expenses = expenses,
                                        balances = expenseSummary.first,
                                        settlements = expenseSummary.second,
                                        onStartLocationSharing = viewModel::startLiveLocationSharing,
                                        onStopLocationSharing = viewModel::stopLiveLocationSharing,
                                        onFetchPlaceInsights = viewModel::fetchNearbyPlaceInsights,
                                        onAddExpense = viewModel::addExpense,
                                        onToggleExpenseSettled = viewModel::toggleExpenseSettled,
                                        bottomSpacerHeight = playerReserve
                                    )

                                    3 -> AiMediaStudioTab(
                                        trip = currentTrip,
                                        analysisState = mediaAnalysisState,
                                        coverGenState = coverGenState,
                                        savingCover = savingCover,
                                        onAnalyzePhoto = viewModel::analyzePhoto,
                                        onAnalyzeVideo = viewModel::analyzeVideo,
                                        onGenerateCover = viewModel::generateTripCoverArt,
                                        onApplyCoverToTrip = viewModel::applyGeneratedCoverToTrip,
                                        bottomSpacerHeight = playerReserve
                                    )

                                    4 -> AdminAndAudioTab(
                                        trip = currentTrip,
                                        isAdmin = isAdmin,
                                        playback = playback,
                                        reports = reports,
                                        ratings = ratings,
                                        onBroadcastBundledTrack = { viewModel.broadcastBundledTrack(it, autoPlay = true) },
                                        onBroadcastCustomAudio = viewModel::broadcastCustomAudioFile,
                                        onTogglePlayPause = viewModel::toggleAudioBroadcastPlayPause,
                                        onOpenFlagDialog = { showFlagDialog = true },
                                        onUpdateReportStatus = viewModel::updateReportStatus,
                                        onCompleteTrip = viewModel::markTripCompleted,
                                        onOpenRatingModal = { manualRatingModal = true },
                                        bottomSpacerHeight = playerReserve
                                    )
                                }

                                // Persistent Floating Glassmorphic Spatial Audio Player
                                if (showFloatingPlayer) {
                                    FloatingSpatialAudioPlayer(
                                        snapshot = playback,
                                        isAdmin = isAdmin,
                                        onTogglePlayPause = viewModel::toggleAudioBroadcastPlayPause,
                                        onSeek = viewModel::seekAudioBroadcast,
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFlagDialog && currentTrip != null) {
        FlagAndReportDialog(
            memberNames = currentTrip.memberNames.values.toList(),
            onSubmit = { type, target, reason, details ->
                viewModel.submitReport(type, target, reason, details)
                showFlagDialog = false
            },
            onDismiss = { showFlagDialog = false }
        )
    }

    if ((shouldShowDualRatingModal || manualRatingModal) && currentTrip != null) {
        PostTripDualRatingDialog(
            tripTitle = currentTrip.title,
            onSubmit = { tripStars, tripReview, appStars, appReview ->
                viewModel.submitDualRating(tripStars, tripReview, appStars, appReview)
                manualRatingModal = false
            },
            onDismiss = {
                viewModel.dismissRatingModal()
                manualRatingModal = false
            }
        )
    }
}
