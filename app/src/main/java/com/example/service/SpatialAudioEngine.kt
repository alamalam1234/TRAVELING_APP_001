package com.example.service

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.util.Log
import com.example.data.model.AudioSyncState
import com.example.data.model.BundledTracks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

private const val TAG = "SpatialAudioEngine"
private const val DRIFT_TOLERANCE_MS = 650L
private const val SPECTRUM_BANDS = 28

data class SpatialPlaybackSnapshot(
    val activeTrackId: String = "obsidian_horizon",
    val trackTitle: String = "Obsidian Horizon",
    val artist: String = "Monolith Audio • 01",
    val playing: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 16_000L,
    val syncDriftMs: Long = 0L,
    val spectrumBars: List<Float> = List(SPECTRUM_BANDS) { 0.14f },
    val isCustomLocalAudio: Boolean = false,
    val customTrackLabel: String = ""
)

class SpatialAudioEngine(private val context: Context) {
    private var mediaPlayer: MediaPlayer? = null
    private var loadedTrackKey: String? = null
    private var customLocalUri: Uri? = null
    private var tickerJob: Job? = null

    private val _snapshot = MutableStateFlow(SpatialPlaybackSnapshot())
    val snapshot: StateFlow<SpatialPlaybackSnapshot> = _snapshot.asStateFlow()

    fun setLocalCustomAudio(uri: Uri?, label: String) {
        customLocalUri = uri
        if (uri != null) {
            loadLocalUri(uri, label)
        }
    }

    fun applyRemoteSyncState(state: AudioSyncState?, scope: CoroutineScope) {
        if (state == null) {
            stopAndReset()
            return
        }

        val duration = state.durationMs.coerceAtLeast(1000L)
        val serverMillis = state.updatedAt?.toDate()?.time
        val elapsedSinceSync = if (state.playing && serverMillis != null) {
            (System.currentTimeMillis() - serverMillis).coerceAtLeast(0L)
        } else {
            0L
        }
        val targetPos = (state.positionMs + elapsedSinceSync) % duration

        val isCustom = state.trackId == "custom_local"
        if (isCustom) {
            val uri = customLocalUri
            if (uri != null && loadedTrackKey != uri.toString()) {
                loadLocalUri(uri, state.customTrackLabel.ifBlank { state.trackTitle })
            } else if (uri == null) {
                // Other members receive live synchronized telemetry & visualizer even when custom file is local to Admin
                releasePlayerOnly()
            }
        } else {
            val bundled = BundledTracks.findById(state.trackId) ?: BundledTracks.catalog.first()
            if (loadedTrackKey != bundled.id) {
                loadBundledTrack(bundled.id, bundled.rawResId)
            }
        }

        val player = mediaPlayer
        var drift = 0L
        if (player != null) {
            try {
                val playerDuration = player.duration.toLong().coerceAtLeast(1000L)
                val clampedTarget = targetPos % playerDuration
                drift = abs(player.currentPosition.toLong() - clampedTarget)
                if (drift > DRIFT_TOLERANCE_MS || !state.playing) {
                    player.seekTo(clampedTarget.toInt())
                }
                if (state.playing && !player.isPlaying) {
                    player.start()
                } else if (!state.playing && player.isPlaying) {
                    player.pause()
                }
            } catch (e: Exception) {
                Log.w(TAG, "MediaPlayer sync transition warning: ${e.message}")
            }
        }

        _snapshot.value = _snapshot.value.copy(
            activeTrackId = state.trackId,
            trackTitle = state.trackTitle,
            artist = state.artist,
            playing = state.playing,
            positionMs = targetPos,
            durationMs = player?.duration?.toLong()?.coerceAtLeast(1000L) ?: duration,
            syncDriftMs = drift.coerceAtMost(999L),
            isCustomLocalAudio = isCustom,
            customTrackLabel = state.customTrackLabel
        )

        ensureTicker(scope)
    }

    private fun loadBundledTrack(trackId: String, rawResId: Int) {
        releasePlayerOnly()
        try {
            val mp = MediaPlayer.create(context.applicationContext, rawResId)
            if (mp != null) {
                mp.isLooping = true
                mediaPlayer = mp
                loadedTrackKey = trackId
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load bundled track $trackId", e)
        }
    }

    private fun loadLocalUri(uri: Uri, label: String) {
        releasePlayerOnly()
        try {
            val mp = MediaPlayer().apply {
                setDataSource(context.applicationContext, uri)
                isLooping = true
                prepare()
            }
            mediaPlayer = mp
            loadedTrackKey = uri.toString()
            _snapshot.value = _snapshot.value.copy(
                durationMs = mp.duration.toLong().coerceAtLeast(1000L),
                customTrackLabel = label
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load local custom audio URI", e)
        }
    }

    private fun ensureTicker(scope: CoroutineScope) {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive) {
                val cur = _snapshot.value
                val mp = mediaPlayer
                val pos = if (mp != null && cur.playing) {
                    try {
                        mp.currentPosition.toLong()
                    } catch (_: Exception) {
                        (cur.positionMs + 90L) % cur.durationMs.coerceAtLeast(1000L)
                    }
                } else if (cur.playing) {
                    (cur.positionMs + 90L) % cur.durationMs.coerceAtLeast(1000L)
                } else {
                    cur.positionMs
                }

                val bars = computeSpectrumBars(pos, cur.playing, cur.activeTrackId)
                _snapshot.value = cur.copy(
                    positionMs = pos,
                    spectrumBars = bars
                )
                delay(75L)
            }
        }
    }

    private fun computeSpectrumBars(positionMs: Long, playing: Boolean, trackId: String): List<Float> {
        if (!playing) return List(SPECTRUM_BANDS) { idx ->
            0.12f + 0.04f * sin(idx * 0.6f).let { abs(it) }
        }
        val t = positionMs / 1000.0
        val bpm = when (trackId) {
            "silver_transit" -> 105.0
            "lunar_drift" -> 76.0
            else -> 90.0
        }
        val beatPhase = ((t * bpm / 60.0) % 1.0)
        val beatKick = kotlin.math.exp(-beatPhase * 5.2)

        return List(SPECTRUM_BANDS) { i ->
            val norm = i.toDouble() / (SPECTRUM_BANDS - 1)
            val centerWeight = 1.0 - abs(norm - 0.45) * 0.72
            val wave1 = abs(sin(t * (2.8 + i * 0.27) + i * 0.42))
            val wave2 = abs(sin(t * (5.1 + (SPECTRUM_BANDS - i) * 0.19)))
            val bassBoost = if (i < 7) beatKick * 0.45 else beatKick * 0.16
            ((wave1 * 0.48 + wave2 * 0.26 + bassBoost) * centerWeight + 0.12)
                .toFloat()
                .coerceIn(0.10f, 1.0f)
        }
    }

    fun currentPlayerDurationMs(): Long {
        return try {
            mediaPlayer?.duration?.toLong()?.coerceAtLeast(1000L) ?: _snapshot.value.durationMs
        } catch (_: Exception) {
            _snapshot.value.durationMs
        }
    }

    private fun releasePlayerOnly() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        loadedTrackKey = null
    }

    fun stopAndReset() {
        tickerJob?.cancel()
        tickerJob = null
        releasePlayerOnly()
        _snapshot.value = SpatialPlaybackSnapshot()
    }

    fun release() {
        stopAndReset()
    }
}
