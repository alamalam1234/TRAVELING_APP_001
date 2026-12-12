package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.Trip
import com.example.data.repository.TripFirestoreRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface TripsUiState {
    data object Loading : TripsUiState
    data class Success(val trips: List<Trip>) : TripsUiState
    data class Error(val message: String) : TripsUiState
}

class TripHubViewModel(
    private val repository: TripFirestoreRepository
) : ViewModel() {

    val tripsState: StateFlow<TripsUiState> = repository.observeMyTrips()
        .map<List<Trip>, TripsUiState> { TripsUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(TripsUiState.Error(root.message ?: "Failed to load trips."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = TripsUiState.Loading
        )

    private val _actionLoading = MutableStateFlow(false)
    val actionLoading: StateFlow<Boolean> = _actionLoading.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.syncCurrentUserProfile()
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun createTrip(
        title: String,
        destination: String,
        startDate: String,
        endDate: String,
        preferences: String,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            _actionLoading.value = true
            val result = repository.createTrip(title, destination, startDate, endDate, preferences)
            _actionLoading.value = false
            result.onSuccess { tripId ->
                _statusMessage.value = "Trip room created and synced."
                onCreated(tripId)
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not create trip."
            }
        }
    }

    fun joinTripByCode(inviteCode: String, onJoined: (String) -> Unit) {
        viewModelScope.launch {
            _actionLoading.value = true
            val result = repository.joinTripByCode(inviteCode)
            _actionLoading.value = false
            result.onSuccess { tripId ->
                _statusMessage.value = "Joined trip room."
                onJoined(tripId)
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Invalid or expired invite code."
            }
        }
    }

    companion object {
        fun provideFactory(repository: TripFirestoreRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { TripHubViewModel(repository) }
            }
    }
}
