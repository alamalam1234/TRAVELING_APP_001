package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.AudioSyncState
import com.example.data.model.BundledAudioTrack
import com.example.data.model.BundledTracks
import com.example.data.model.ChatMessage
import com.example.data.model.ExpenseCalculator
import com.example.data.model.ItineraryItem
import com.example.data.model.MemberLocation
import com.example.data.model.ModerationReport
import com.example.data.model.ReportStatus
import com.example.data.model.ReportTargetType
import com.example.data.model.SettlementTransfer
import com.example.data.model.Trip
import com.example.data.model.TripExpense
import com.example.data.model.TripRating
import com.example.data.model.TripStatus
import com.example.data.repository.CoverResolution
import com.example.data.repository.GeminiAiRepository
import com.example.data.repository.PlaceInsight
import com.example.data.repository.TripFirestoreRepository
import com.example.service.DeviceLocationService
import com.example.service.SpatialAudioEngine
import com.example.service.SpatialPlaybackSnapshot
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ConciergeMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val fastMode: Boolean = false
)

sealed interface MediaAnalysisState {
    data object Idle : MediaAnalysisState
    data object Loading : MediaAnalysisState
    data class Streaming(val text: String) : MediaAnalysisState
    data class Success(val text: String) : MediaAnalysisState
    data class Error(val message: String) : MediaAnalysisState
}

sealed interface CoverGenState {
    data object Idle : CoverGenState
    data object Loading : CoverGenState
    data class Success(val bitmap: Bitmap, val resolution: CoverResolution) : CoverGenState
    data class Error(val message: String) : CoverGenState
}

@OptIn(ExperimentalCoroutinesApi::class)
class TripRoomViewModel(
    private val tripId: String,
    private val currentUserId: String,
    private val firestoreRepo: TripFirestoreRepository,
    private val aiRepo: GeminiAiRepository,
    private val locationService: DeviceLocationService,
    private val audioEngine: SpatialAudioEngine
) : ViewModel() {

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private fun <T> Flow<T>.safeRoomFlow(fallback: T, label: String): StateFlow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            _bannerMessage.value = "$label: ${root.message ?: "Sync error"}"
            emit(fallback)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = fallback
        )

    val trip: StateFlow<Trip?> = firestoreRepo.observeTrip(tripId)
        .safeRoomFlow(null, "Trip")

    val messages: StateFlow<List<ChatMessage>> = firestoreRepo.observeMessages(tripId)
        .safeRoomFlow(emptyList(), "Chat")

    val itinerary: StateFlow<List<ItineraryItem>> = firestoreRepo.observeItinerary(tripId)
        .safeRoomFlow(emptyList(), "Itinerary")

    val locations: StateFlow<List<MemberLocation>> = firestoreRepo.observeLocations(tripId)
        .safeRoomFlow(emptyList(), "Locations")

    val expenses: StateFlow<List<TripExpense>> = firestoreRepo.observeExpenses(tripId)
        .safeRoomFlow(emptyList(), "Expenses")

    val audioSync: StateFlow<AudioSyncState?> = firestoreRepo.observeAudioSync(tripId)
        .safeRoomFlow(null, "Audio Sync")

    val reports: StateFlow<List<ModerationReport>> = trip.flatMapLatest { t ->
        if (t == null) flowOf(emptyList()) else firestoreRepo.observeReports(t)
    }.safeRoomFlow(emptyList(), "Reports")

    val ratings: StateFlow<List<TripRating>> = firestoreRepo.observeRatings(tripId)
        .safeRoomFlow(emptyList(), "Ratings")

    val playbackSnapshot: StateFlow<SpatialPlaybackSnapshot> = audioEngine.snapshot

    val expenseSummary: StateFlow<Pair<Map<String, Long>, List<SettlementTransfer>>> =
        combine(expenses, trip) { expList, currentTrip ->
            ExpenseCalculator.computeBalances(expList, currentTrip?.memberNames.orEmpty())
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyMap<String, Long>() to emptyList()
        )

    private val _ratingPromptDismissed = MutableStateFlow(false)

    val shouldShowDualRatingModal: StateFlow<Boolean> =
        combine(trip, ratings, _ratingPromptDismissed) { t, ratingList, dismissed ->
            t != null &&
                t.parsedStatus == TripStatus.COMPLETED &&
                ratingList.none { it.userId == currentUserId } &&
                !dismissed
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = false
        )

    // --- LIVE LOCATION STATE ---
    private var locationJob: Job? = null
    private val _sharingLocation = MutableStateFlow(false)
    val sharingLocation: StateFlow<Boolean> = _sharingLocation.asStateFlow()

    // --- AI ITINERARY & PLACES STATE ---
    private val _itineraryGenerating = MutableStateFlow(false)
    val itineraryGenerating: StateFlow<Boolean> = _itineraryGenerating.asStateFlow()

    private val _placeInsights = MutableStateFlow<List<PlaceInsight>>(emptyList())
    val placeInsights: StateFlow<List<PlaceInsight>> = _placeInsights.asStateFlow()

    private val _placesLoading = MutableStateFlow(false)
    val placesLoading: StateFlow<Boolean> = _placesLoading.asStateFlow()

    // --- GEMINI CONCIERGE CHAT STATE ---
    private val conciergeHistory = mutableListOf<Content>()
    private val _conciergeMessages = MutableStateFlow<List<ConciergeMessage>>(
        listOf(
            ConciergeMessage(
                id = "welcome",
                fromUser = false,
                text = "Monolith Concierge online. Ask for route optimizations, transit timing, local dining, or toggle Fast Mode for instant replies."
            )
        )
    )
    val conciergeMessages: StateFlow<List<ConciergeMessage>> = _conciergeMessages.asStateFlow()

    private val _conciergeStreaming = MutableStateFlow(false)
    val conciergeStreaming: StateFlow<Boolean> = _conciergeStreaming.asStateFlow()

    // --- AI MEDIA STUDIO STATE ---
    private val _mediaAnalysisState = MutableStateFlow<MediaAnalysisState>(MediaAnalysisState.Idle)
    val mediaAnalysisState: StateFlow<MediaAnalysisState> = _mediaAnalysisState.asStateFlow()

    private val _coverGenState = MutableStateFlow<CoverGenState>(CoverGenState.Idle)
    val coverGenState: StateFlow<CoverGenState> = _coverGenState.asStateFlow()

    private val _savingCover = MutableStateFlow(false)
    val savingCover: StateFlow<Boolean> = _savingCover.asStateFlow()

    init {
        viewModelScope.launch {
            audioSync.collect { state ->
                audioEngine.applyRemoteSyncState(state, viewModelScope)
            }
        }
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun dismissRatingModal() {
        _ratingPromptDismissed.value = true
    }

    // --- GROUP CHAT ---

    fun sendGroupMessage(text: String) {
        val currentTrip = trip.value ?: return
        viewModelScope.launch {
            firestoreRepo.sendMessage(currentTrip, text).onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Failed to send message."
            }
        }
    }

    fun flagMessageAndReport(message: ChatMessage, reason: String) {
        val currentTrip = trip.value ?: return
        viewModelScope.launch {
            firestoreRepo.flagMessage(currentTrip.id, message.id)
            firestoreRepo.submitReport(
                trip = currentTrip,
                targetType = ReportTargetType.MESSAGE,
                targetLabel = "${message.senderName}: ${message.text.take(60)}",
                reason = reason,
                details = "Flagged message in group chat."
            ).onSuccess {
                _bannerMessage.value = "Message flagged and alerted to Admin Support Dashboard."
            }.onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Could not flag message."
            }
        }
    }

    // --- AI ITINERARY PLANNER ---

    fun generateAiItinerary(daysCount: Int, deepOptimize: Boolean) {
        val currentTrip = trip.value ?: return
        viewModelScope.launch {
            _itineraryGenerating.value = true
            _bannerMessage.value = null
            val aiResult = aiRepo.generateGroupItinerary(
                tripId = currentTrip.id,
                destination = currentTrip.destination,
                startDate = currentTrip.startDate,
                endDate = currentTrip.endDate,
                preferences = currentTrip.preferences,
                memberCount = currentTrip.memberUids.size.coerceAtLeast(1),
                daysCount = daysCount,
                deepOptimize = deepOptimize
            )
            aiResult.onSuccess { stops ->
                firestoreRepo.addItineraryItems(currentTrip, stops).onSuccess {
                    _bannerMessage.value = "Added ${stops.size} AI-planned stops synced for all members."
                }.onFailure { err ->
                    _bannerMessage.value = err.localizedMessage ?: "Failed to save generated itinerary."
                }
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "AI itinerary generation failed."
            }
            _itineraryGenerating.value = false
        }
    }

    fun addManualStop(
        dayNumber: Int,
        timeSlot: String,
        title: String,
        locationName: String,
        notes: String
    ) {
        val currentTrip = trip.value ?: return
        viewModelScope.launch {
            val existingCoord = itinerary.value.firstOrNull { it.latitude != 0.0 || it.longitude != 0.0 }
            val item = ItineraryItem(
                tripId = currentTrip.id,
                dayNumber = dayNumber,
                timeSlot = timeSlot,
                title = title,
                locationName = locationName,
                notes = notes,
                latitude = existingCoord?.latitude ?: 0.0,
                longitude = existingCoord?.longitude ?: 0.0,
                aiGenerated = false
            )
            firestoreRepo.addItineraryItems(currentTrip, listOf(item)).onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Failed to add itinerary stop."
            }
        }
    }

    fun deleteItineraryItem(itemId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteItineraryItem(tripId, itemId).onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Could not delete stop."
            }
        }
    }

    // --- LIVE GPS LOCATION & PLACE INSIGHTS ---

    fun startLiveLocationSharing() {
        if (locationJob?.isActive == true) return
        _sharingLocation.value = true
        locationJob = viewModelScope.launch {
            locationService.observeLocationUpdates()
                .catch { e ->
                    if (e is CancellationException) throw e
                    _sharingLocation.value = false
                    _bannerMessage.value = e.localizedMessage ?: "GPS updates unavailable."
                }
                .collect { loc ->
                    val currentTrip = trip.value ?: return@collect
                    firestoreRepo.publishMyLocation(
                        trip = currentTrip,
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        accuracyMeters = loc.accuracy.toDouble(),
                        sharingActive = true
                    )
                }
        }
    }

    fun stopLiveLocationSharing() {
        locationJob?.cancel()
        locationJob = null
        _sharingLocation.value = false
        val currentTrip = trip.value ?: return
        val lastMine = locations.value.firstOrNull { it.userId == currentUserId }
        if (lastMine != null) {
            viewModelScope.launch {
                firestoreRepo.publishMyLocation(
                    trip = currentTrip,
                    latitude = lastMine.latitude,
                    longitude = lastMine.longitude,
                    accuracyMeters = lastMine.accuracyMeters,
                    sharingActive = false
                )
            }
        }
    }

    fun fetchNearbyPlaceInsights(query: String) {
        val currentTrip = trip.value ?: return
        viewModelScope.launch {
            _placesLoading.value = true
            val anchor = locations.value.firstOrNull { it.sharingActive }
                ?: itinerary.value.firstOrNull { it.latitude != 0.0 || it.longitude != 0.0 }?.let {
                    MemberLocation(latitude = it.latitude, longitude = it.longitude)
                }
            aiRepo.fetchPlaceInsights(
                destination = currentTrip.destination,
                focusQuery = query.ifBlank { "Architecture, specialty coffee, viewpoints, and local dining" },
                centerLat = anchor?.latitude,
                centerLng = anchor?.longitude
            ).onSuccess { places ->
                _placeInsights.value = places
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "Could not fetch place insights."
            }
            _placesLoading.value = false
        }
    }

    // --- SHARED EXPENSES ---

    fun addExpense(
        title: String,
        category: String,
        amountDollars: String,
        splitBetweenUids: List<String>
    ) {
        val currentTrip = trip.value ?: return
        val cents = ((amountDollars.trim().toDoubleOrNull() ?: 0.0) * 100.0).toLong()
        if (cents <= 0L) {
            _bannerMessage.value = "Enter a valid positive amount."
            return
        }
        viewModelScope.launch {
            firestoreRepo.addExpense(currentTrip, title, category, cents, splitBetweenUids)
                .onSuccess { _bannerMessage.value = "Expense added & split balances updated." }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to add expense." }
        }
    }

    fun toggleExpenseSettled(expense: TripExpense) {
        viewModelScope.launch {
            firestoreRepo.toggleExpenseSettled(tripId, expense.id, !expense.settled).onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Could not update settlement status."
            }
        }
    }

    // --- GEMINI CONCIERGE CHAT ---

    fun sendConciergeMessage(text: String, fastMode: Boolean) {
        val clean = text.trim()
        val currentTrip = trip.value ?: return
        if (clean.isBlank() || _conciergeStreaming.value) return

        val userMsgId = "u_${System.currentTimeMillis()}"
        val modelMsgId = "m_${System.currentTimeMillis() + 1}"
        _conciergeMessages.value = _conciergeMessages.value +
            ConciergeMessage(id = userMsgId, fromUser = true, text = clean, fastMode = fastMode) +
            ConciergeMessage(id = modelMsgId, fromUser = false, text = "...", fastMode = fastMode)

        viewModelScope.launch {
            _conciergeStreaming.value = true
            val tripContext = "Trip '${currentTrip.title}' to ${currentTrip.destination} " +
                "(${currentTrip.startDate} to ${currentTrip.endDate}), ${currentTrip.memberUids.size} members, " +
                "preferences: ${currentTrip.preferences}."

            val result = aiRepo.streamConciergeReply(
                history = conciergeHistory.toList(),
                tripContext = tripContext,
                userMessage = clean,
                fastMode = fastMode,
                onPartialText = { partial ->
                    _conciergeMessages.value = _conciergeMessages.value.map { msg ->
                        if (msg.id == modelMsgId) msg.copy(text = partial) else msg
                    }
                }
            )
            result.onSuccess { finalReply ->
                conciergeHistory.add(content("user") { text(clean) })
                conciergeHistory.add(content("model") { text(finalReply) })
                _conciergeMessages.value = _conciergeMessages.value.map { msg ->
                    if (msg.id == modelMsgId) msg.copy(text = finalReply) else msg
                }
            }.onFailure { err ->
                val errorText = "Error: ${err.localizedMessage ?: "Failed to reach Gemini concierge."}"
                _conciergeMessages.value = _conciergeMessages.value.map { msg ->
                    if (msg.id == modelMsgId) msg.copy(text = errorText) else msg
                }
            }
            _conciergeStreaming.value = false
        }
    }

    // --- AI MEDIA STUDIO (VISION + VIDEO + COVER GEN) ---

    fun analyzePhoto(bitmap: Bitmap, question: String) {
        val destination = trip.value?.destination ?: "this trip"
        viewModelScope.launch {
            _mediaAnalysisState.value = MediaAnalysisState.Loading
            val res = aiRepo.analyzePhoto(
                bitmap = bitmap,
                question = question,
                destination = destination,
                onPartialText = { partial ->
                    _mediaAnalysisState.value = MediaAnalysisState.Streaming(partial)
                }
            )
            _mediaAnalysisState.value = res.fold(
                onSuccess = { MediaAnalysisState.Success(it) },
                onFailure = { MediaAnalysisState.Error(it.localizedMessage ?: "Photo analysis failed.") }
            )
        }
    }

    fun analyzeVideo(bytes: ByteArray, mimeType: String, question: String) {
        val destination = trip.value?.destination ?: "this trip"
        viewModelScope.launch {
            _mediaAnalysisState.value = MediaAnalysisState.Loading
            val res = aiRepo.analyzeVideo(
                videoBytes = bytes,
                mimeType = mimeType,
                question = question,
                destination = destination,
                onPartialText = { partial ->
                    _mediaAnalysisState.value = MediaAnalysisState.Streaming(partial)
                }
            )
            _mediaAnalysisState.value = res.fold(
                onSuccess = { MediaAnalysisState.Success(it) },
                onFailure = { MediaAnalysisState.Error(it.localizedMessage ?: "Video analysis failed.") }
            )
        }
    }

    fun generateTripCoverArt(scenePrompt: String, resolution: CoverResolution) {
        val destination = trip.value?.destination ?: "Brutalist Mountain Pass"
        viewModelScope.launch {
            _coverGenState.value = CoverGenState.Loading
            val res = aiRepo.generateMonochromeCover(destination, scenePrompt, resolution)
            _coverGenState.value = res.fold(
                onSuccess = { CoverGenState.Success(it, resolution) },
                onFailure = { CoverGenState.Error(it.localizedMessage ?: "Cover generation failed.") }
            )
        }
    }

    fun applyGeneratedCoverToTrip() {
        val success = _coverGenState.value as? CoverGenState.Success ?: return
        viewModelScope.launch {
            _savingCover.value = true
            try {
                val base64 = aiRepo.encodeMonochromeThumbnail(success.bitmap)
                firestoreRepo.updateTripCover(tripId, base64).onSuccess {
                    _bannerMessage.value = "Monochrome cover synced to trip room."
                }.onFailure {
                    _bannerMessage.value = it.localizedMessage ?: "Could not save cover art."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _bannerMessage.value = e.localizedMessage ?: "Failed to encode cover."
            }
            _savingCover.value = false
        }
    }

    // --- SYNCHRONIZED SPATIAL AUDIO (ADMIN BROADCAST) ---

    fun broadcastBundledTrack(track: BundledAudioTrack, autoPlay: Boolean = true) {
        val currentTrip = trip.value ?: return
        viewModelScope.launch {
            firestoreRepo.publishAudioSync(
                trip = currentTrip,
                trackId = track.id,
                trackTitle = track.title,
                artist = track.artist,
                durationMs = track.durationMs,
                playing = autoPlay,
                positionMs = 0L,
                customTrackLabel = ""
            ).onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Could not start synchronized broadcast."
            }
        }
    }

    fun broadcastCustomAudioFile(uri: Uri, displayLabel: String) {
        val currentTrip = trip.value ?: return
        audioEngine.setLocalCustomAudio(uri, displayLabel)
        val duration = audioEngine.currentPlayerDurationMs().coerceAtLeast(1000L)
        viewModelScope.launch {
            firestoreRepo.publishAudioSync(
                trip = currentTrip,
                trackId = "custom_local",
                trackTitle = displayLabel.take(100),
                artist = "Admin Broadcast • Custom Audio",
                durationMs = duration,
                playing = true,
                positionMs = 0L,
                customTrackLabel = displayLabel.take(100)
            ).onSuccess {
                _bannerMessage.value = "Broadcasting custom track state to group."
            }.onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Could not broadcast custom track."
            }
        }
    }

    fun toggleAudioBroadcastPlayPause() {
        val currentTrip = trip.value ?: return
        val currentSnap = playbackSnapshot.value
        val active = audioSync.value
        val track = BundledTracks.findById(active?.trackId ?: currentSnap.activeTrackId)
            ?: BundledTracks.catalog.first()
        viewModelScope.launch {
            firestoreRepo.publishAudioSync(
                trip = currentTrip,
                trackId = active?.trackId ?: track.id,
                trackTitle = active?.trackTitle ?: track.title,
                artist = active?.artist ?: track.artist,
                durationMs = currentSnap.durationMs.coerceAtLeast(1000L),
                playing = !currentSnap.playing,
                positionMs = currentSnap.positionMs,
                customTrackLabel = active?.customTrackLabel ?: ""
            ).onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Audio sync update failed."
            }
        }
    }

    fun seekAudioBroadcast(newPositionMs: Long) {
        val currentTrip = trip.value ?: return
        val currentSnap = playbackSnapshot.value
        val active = audioSync.value ?: return
        viewModelScope.launch {
            firestoreRepo.publishAudioSync(
                trip = currentTrip,
                trackId = active.trackId,
                trackTitle = active.trackTitle,
                artist = active.artist,
                durationMs = currentSnap.durationMs.coerceAtLeast(1000L),
                playing = currentSnap.playing,
                positionMs = newPositionMs.coerceIn(0L, currentSnap.durationMs),
                customTrackLabel = active.customTrackLabel
            ).onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Seek sync failed."
            }
        }
    }

    // --- MODERATION, TRIP COMPLETION & DUAL RATINGS ---

    fun submitReport(
        targetType: ReportTargetType,
        targetLabel: String,
        reason: String,
        details: String
    ) {
        val currentTrip = trip.value ?: return
        viewModelScope.launch {
            firestoreRepo.submitReport(currentTrip, targetType, targetLabel, reason, details)
                .onSuccess {
                    _bannerMessage.value = "Report submitted. Admin Dashboard alerted in real time."
                }.onFailure {
                    _bannerMessage.value = it.localizedMessage ?: "Failed to submit report."
                }
        }
    }

    fun updateReportStatus(reportId: String, status: ReportStatus, responseNote: String) {
        viewModelScope.launch {
            firestoreRepo.updateReportStatus(tripId, reportId, status, responseNote)
                .onSuccess { _bannerMessage.value = "Case updated & reporter notified." }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to update case." }
        }
    }

    fun markTripCompleted() {
        viewModelScope.launch {
            firestoreRepo.updateTripStatus(tripId, TripStatus.COMPLETED)
                .onSuccess {
                    _ratingPromptDismissed.value = false
                    _bannerMessage.value = "Trip completed. Post-trip dual rating triggered."
                }.onFailure {
                    _bannerMessage.value = it.localizedMessage ?: "Could not complete trip."
                }
        }
    }

    fun submitDualRating(
        tripStars: Int,
        tripReview: String,
        appStars: Int,
        appReview: String
    ) {
        val currentTrip = trip.value ?: return
        viewModelScope.launch {
            firestoreRepo.submitDualRating(currentTrip, tripStars, tripReview, appStars, appReview)
                .onSuccess {
                    _ratingPromptDismissed.value = true
                    _bannerMessage.value = "Thank you for rating the trip and Monolith Trips."
                }.onFailure {
                    _bannerMessage.value = it.localizedMessage ?: "Could not save your review."
                }
        }
    }

    override fun onCleared() {
        super.onCleared()
        locationJob?.cancel()
        audioEngine.release()
    }

    companion object {
        fun provideFactory(
            context: Context,
            tripId: String,
            currentUserId: String,
            firestoreRepo: TripFirestoreRepository
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                TripRoomViewModel(
                    tripId = tripId,
                    currentUserId = currentUserId,
                    firestoreRepo = firestoreRepo,
                    aiRepo = GeminiAiRepository(),
                    locationService = DeviceLocationService(context.applicationContext),
                    audioEngine = SpatialAudioEngine(context.applicationContext)
                )
            }
        }
    }
}
