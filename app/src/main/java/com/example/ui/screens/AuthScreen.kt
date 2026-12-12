package com.example.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.onGoogleSignInClicked
import com.example.ui.components.ClayButton
import com.example.ui.components.MonochromePill
import com.example.ui.components.MonolithBanner
import com.example.ui.components.SpatialGlassPanel
import com.example.ui.theme.ChalkInk
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverInk

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = { /* User can tap interactive Google Sign-In button */ },
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        // Dramatic full-bleed monochrome editorial backdrop
        Image(
            painter = painterResource(id = R.drawable.img_auth_hero_1797032648301),
            contentDescription = "Monolith Trips monochrome mountain architecture backdrop",
            modifier = Modifier
                .fillMaxWidth()
                .height(440.dp)
                .align(Alignment.TopCenter),
            contentScale = ContentScale.Crop
        )

        // Seamless pitch-black atmospheric vignette
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0x55000000),
                        0.38f to Color(0xCC000000),
                        0.60f to ObsidianVoid,
                        1.0f to ObsidianVoid
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(max = 560.dp)
                .align(Alignment.Center),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MonochromePill(label = "MONOLITH OS // SYNC", inverted = false)
                MonochromePill(label = "REAL-TIME", inverted = true)
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Text(
                    text = "MONOLITH\nTRIPS",
                    style = MaterialTheme.typography.displayLarge,
                    color = PureWhite
                )
                Text(
                    text = "Real-time group travel coordination, Gemini AI itinerary & vision studio, live spatial GPS, expense splits, and synchronized shared audio.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = SilverInk
                )

                // Feature capability pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FeatureChip(icon = Icons.Rounded.AutoAwesome, label = "Gemini AI", modifier = Modifier.weight(1f))
                    FeatureChip(icon = Icons.Rounded.LocationOn, label = "Live GPS", modifier = Modifier.weight(1f))
                    FeatureChip(icon = Icons.Rounded.GraphicEq, label = "Audio Sync", modifier = Modifier.weight(1f))
                }

                SpatialGlassPanel(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 28.dp,
                    bright = true,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            text = "Sign in to sync your trip rooms",
                            style = MaterialTheme.typography.titleMedium,
                            color = ChalkInk
                        )
                        Text(
                            text = "Every trip room, chat message, live location, and shared track is encrypted and scoped strictly to authenticated group members.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverInk
                        )

                        if (authError != null) {
                            MonolithBanner(
                                message = authError!!,
                                actionLabel = "Dismiss",
                                onAction = { authError = null }
                            )
                        }

                        ClayButton(
                            text = if (isSigningIn) "Authenticating..." else "Sign in with Google",
                            onClick = {
                                authError = null
                                isSigningIn = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isSigningIn = false
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        isSigningIn = false
                                        authError = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = {
                                        isSigningIn = false
                                    }
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            tag = "google_sign_in_button",
                            icon = Icons.Rounded.Login,
                            primary = true,
                            loading = isSigningIn
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(Color(0xFF151515))
            .border(1.dp, HairlineBorder, CircleShape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = PureWhite,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.size(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ChalkInk,
            maxLines = 1
        )
    }
}
