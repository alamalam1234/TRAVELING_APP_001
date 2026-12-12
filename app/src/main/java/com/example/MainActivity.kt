package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.repository.TripFirestoreRepository
import com.example.firebase.configureAppCheck
import com.example.firebase.signOutUser
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.TripHubScreen
import com.example.ui.screens.TripRoomScreen
import com.example.ui.theme.MonolithTripsTheme
import com.example.viewmodel.TripHubViewModel
import com.example.viewmodel.TripRoomViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE UI, ViewModels, or Firebase ops
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            MonolithTripsTheme {
                MonolithTripsApp()
            }
        }
    }
}

@Composable
private fun MonolithTripsApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        val displayName = user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
            ?: "Traveler"

        // Scope repository, navigation state, and all ViewModels strictly by authenticated UID
        key(uid) {
            val firestoreRepo = remember(uid) { TripFirestoreRepository(context.applicationContext) }
            var activeTripId by rememberSaveable(uid) { mutableStateOf<String?>(null) }

            if (activeTripId == null) {
                val hubVm: TripHubViewModel = viewModel(
                    key = "hub_$uid",
                    factory = TripHubViewModel.provideFactory(firestoreRepo)
                )
                TripHubScreen(
                    viewModel = hubVm,
                    currentUserName = displayName,
                    currentUserId = uid,
                    onOpenTrip = { tripId -> activeTripId = tripId },
                    onSignOut = {
                        signOutUser(credentialManager, scope) {
                            activeTripId = null
                        }
                    }
                )
            } else {
                val tripId = activeTripId!!
                key(tripId) {
                    val roomVm: TripRoomViewModel = viewModel(
                        key = "room_${uid}_$tripId",
                        factory = TripRoomViewModel.provideFactory(
                            context = context.applicationContext,
                            tripId = tripId,
                            currentUserId = uid,
                            firestoreRepo = firestoreRepo
                        )
                    )
                    TripRoomScreen(
                        viewModel = roomVm,
                        currentUserId = uid,
                        onBackToHub = { activeTripId = null }
                    )
                }
            }
        }
    }
}
