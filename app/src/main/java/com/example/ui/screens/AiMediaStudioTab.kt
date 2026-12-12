package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.Trip
import com.example.data.repository.CoverResolution
import com.example.ui.components.ClayButton
import com.example.ui.components.ClayCard
import com.example.ui.components.MonochromePill
import com.example.ui.components.MonochromeShimmerBox
import com.example.ui.components.MonolithBanner
import com.example.ui.components.MonolithTextField
import com.example.ui.theme.BasaltClay
import com.example.ui.theme.ChalkInk
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverInk
import com.example.ui.theme.SlateClay
import com.example.viewmodel.CoverGenState
import com.example.viewmodel.MediaAnalysisState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AiMediaStudioTab(
    trip: Trip,
    analysisState: MediaAnalysisState,
    coverGenState: CoverGenState,
    savingCover: Boolean,
    onAnalyzePhoto: (Bitmap, String) -> Unit,
    onAnalyzeVideo: (ByteArray, String, String) -> Unit,
    onGenerateCover: (String, CoverResolution) -> Unit,
    onApplyCoverToTrip: () -> Unit,
    bottomSpacerHeight: Dp
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var segment by remember { mutableIntStateOf(0) } // 0 = Vision & Video Lab, 1 = Cover Art Generator
    var visionPrompt by remember { mutableStateOf("Identify landmarks, translate visible signs, and give travel notes.") }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selectedVideoInfo by remember { mutableStateOf<Triple<ByteArray, String, String>?>(null) } // bytes, mime, label
    var mediaPickError by remember { mutableStateOf<String?>(null) }

    var coverPrompt by remember {
        mutableStateOf("Dramatic minimalist skyline and quiet mist at twilight")
    }
    var selectedResolution by remember { mutableStateOf(CoverResolution.RES_1K) }

    // Play Policy Compliant: zero-permission Android Photo Picker for images & videos
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            mediaPickError = null
            scope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            val raw = BitmapFactory.decodeStream(stream)
                            raw?.let { downscaleForAi(it, maxDim = 1280) }
                        }
                    }.getOrNull()
                }
                if (bmp != null) {
                    selectedVideoInfo = null
                    selectedBitmap = bmp
                } else {
                    mediaPickError = "Unable to decode selected image."
                }
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            mediaPickError = null
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val mime = context.contentResolver.getType(uri) ?: "video/mp4"
                        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: error("Cannot read video stream")
                        if (bytes.size > 18 * 1024 * 1024) {
                            error("Video exceeds 18MB inline limit (${bytes.size / (1024 * 1024)}MB). Select a shorter clip.")
                        }
                        Triple(bytes, mime, "Video clip ready (${bytes.size / 1024} KB)")
                    }
                }
                result.onSuccess { info ->
                    selectedBitmap = null
                    selectedVideoInfo = info
                }.onFailure { err ->
                    mediaPickError = err.localizedMessage ?: "Could not load video."
                }
            }
        }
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
                label = "Photo & Video AI",
                icon = Icons.Rounded.DocumentScanner,
                selected = segment == 0,
                onClick = { segment = 0 },
                modifier = Modifier.weight(1f),
                tag = "segment_vision_lab"
            )
            SegmentTabButton(
                label = "Cover Art Studio",
                icon = Icons.Rounded.Image,
                selected = segment == 1,
                onClick = { segment = 1 },
                modifier = Modifier.weight(1f),
                tag = "segment_cover_gen"
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = bottomSpacerHeight + 16.dp)
        ) {
            if (segment == 0) {
                item {
                    ClayCard(elevated = true, contentPadding = PaddingValues(18.dp)) {
                        MonochromePill(label = "GEMINI MULTIMODAL", inverted = true, icon = Icons.Rounded.AutoAwesome)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Analyze Trip Photos & Videos", style = MaterialTheme.typography.headlineMedium, color = PureWhite)
                        Text(
                            text = "Upload a photo or short clip via Android Photo Picker to identify landmarks, translate signs/menus, or summarize trip highlights.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverInk
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ClayButton(
                                text = "Pick Photo",
                                onClick = {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.weight(1f),
                                tag = "pick_photo_button",
                                icon = Icons.Rounded.PhotoLibrary,
                                primary = false
                            )
                            ClayButton(
                                text = "Pick Video",
                                onClick = {
                                    videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                },
                                modifier = Modifier.weight(1f),
                                tag = "pick_video_button",
                                icon = Icons.Rounded.VideoLibrary,
                                primary = false
                            )
                        }

                        if (mediaPickError != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            MonolithBanner(
                                message = mediaPickError!!,
                                actionLabel = "OK",
                                onAction = { mediaPickError = null }
                            )
                        }

                        if (selectedBitmap != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Image(
                                bitmap = selectedBitmap!!.asImageBitmap(),
                                contentDescription = "Selected trip photo for Gemini analysis",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Crop
                            )
                        } else if (selectedVideoInfo != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(BasaltClay)
                                    .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = PureWhite)
                                Text(selectedVideoInfo!!.third, style = MaterialTheme.typography.bodyMedium, color = PureWhite)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        MonolithTextField(
                            value = visionPrompt,
                            onValueChange = { visionPrompt = it },
                            label = "Analysis Prompt",
                            singleLine = false,
                            maxLines = 3
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        val isRunning = analysisState is MediaAnalysisState.Loading || analysisState is MediaAnalysisState.Streaming
                        ClayButton(
                            text = if (isRunning) "Analyzing Media..." else "Analyze with Gemini",
                            onClick = {
                                selectedBitmap?.let { onAnalyzePhoto(it, visionPrompt) }
                                selectedVideoInfo?.let { (bytes, mime, _) ->
                                    onAnalyzeVideo(bytes, mime, visionPrompt)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            tag = "run_media_analysis_button",
                            icon = Icons.Rounded.AutoAwesome,
                            primary = true,
                            enabled = (selectedBitmap != null || selectedVideoInfo != null) && !isRunning,
                            loading = isRunning
                        )
                    }
                }

                item {
                    when (analysisState) {
                        is MediaAnalysisState.Idle -> Unit
                        is MediaAnalysisState.Loading -> {
                            ClayCard {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = PureWhite, strokeWidth = 2.dp)
                                    Text("Reading frames & context with Gemini...", style = MaterialTheme.typography.bodyMedium, color = SilverInk)
                                }
                            }
                        }
                        is MediaAnalysisState.Streaming -> {
                            ClayCard {
                                MonochromePill(label = "STREAMING ANALYSIS", inverted = true)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(analysisState.text, style = MaterialTheme.typography.bodyMedium, color = ChalkInk)
                            }
                        }
                        is MediaAnalysisState.Success -> {
                            ClayCard {
                                MonochromePill(label = "GEMINI INSIGHTS", inverted = true)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(analysisState.text, style = MaterialTheme.typography.bodyMedium, color = ChalkInk)
                            }
                        }
                        is MediaAnalysisState.Error -> {
                            MonolithBanner(message = analysisState.message)
                        }
                    }
                }
            } else {
                // AI COVER ART GENERATOR (gemini-nano-banana-2.1 with 1K / 2K / 4K selector)
                item {
                    ClayCard(elevated = true, contentPadding = PaddingValues(18.dp)) {
                        MonochromePill(label = "NANO BANANA 2.1", inverted = true, icon = Icons.Rounded.Image)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Monochrome Trip Cover Art", style = MaterialTheme.typography.headlineMedium, color = PureWhite)
                        Text(
                            text = "Generate bespoke fine-art grayscale architectural cover artwork for ${trip.destination} and sync it to your trip room.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverInk
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        MonolithTextField(
                            value = coverPrompt,
                            onValueChange = { coverPrompt = it },
                            label = "Scene Direction",
                            placeholder = "e.g., Brutalist concrete bridge in evening rain",
                            singleLine = false,
                            maxLines = 3
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text("OUTPUT RESOLUTION", style = MaterialTheme.typography.labelSmall, color = SilverInk)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CoverResolution.entries.forEach { res ->
                                val active = selectedResolution == res
                                Text(
                                    text = res.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) ObsidianVoid else ChalkInk,
                                    modifier = Modifier
                                        .testTag("resolution_${res.label}")
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (active) PureWhite else BasaltClay)
                                        .border(1.dp, if (active) PureWhite else HairlineBorder, RoundedCornerShape(12.dp))
                                        .clickable { selectedResolution = res }
                                        .padding(vertical = 10.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        ClayButton(
                            text = if (coverGenState is CoverGenState.Loading) "Synthesizing ${selectedResolution.label} Cover..." else "Generate ${selectedResolution.label} Cover",
                            onClick = { onGenerateCover(coverPrompt, selectedResolution) },
                            modifier = Modifier.fillMaxWidth(),
                            tag = "generate_cover_button",
                            icon = Icons.Rounded.AutoAwesome,
                            primary = true,
                            loading = coverGenState is CoverGenState.Loading
                        )
                    }
                }

                item {
                    when (coverGenState) {
                        is CoverGenState.Idle -> Unit
                        is CoverGenState.Loading -> {
                            ClayCard {
                                MonochromeShimmerBox(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Synthesizing high-resolution monochrome artwork (may take 30–60s)...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverInk
                                )
                            }
                        }
                        is CoverGenState.Success -> {
                            ClayCard {
                                Image(
                                    bitmap = coverGenState.bitmap.asImageBitmap(),
                                    contentDescription = "AI generated monochrome trip cover art",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(18.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                ClayButton(
                                    text = if (savingCover) "Syncing Cover..." else "Apply as Trip Cover",
                                    onClick = onApplyCoverToTrip,
                                    modifier = Modifier.fillMaxWidth(),
                                    tag = "apply_cover_button",
                                    icon = Icons.Rounded.Check,
                                    primary = true,
                                    loading = savingCover
                                )
                            }
                        }
                        is CoverGenState.Error -> {
                            MonolithBanner(message = coverGenState.message)
                        }
                    }
                }
            }
        }
    }
}

private fun downscaleForAi(bitmap: Bitmap, maxDim: Int): Bitmap {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= maxDim && h <= maxDim) return bitmap
    val ratio = maxDim.toFloat() / maxOf(w, h)
    return Bitmap.createScaledBitmap(bitmap, (w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1), true)
}
