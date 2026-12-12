package com.example.data.repository

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.util.Base64
import android.util.Log
import com.example.data.model.ItineraryItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.ByteArrayOutputStream

private const val TAG = "GeminiAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val DEEP_THINK_TIMEOUT_MS = 45_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L
private const val MAX_INLINE_MEDIA_BYTES = 18 * 1024 * 1024 // < 20MB safety cap

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class CoverResolution(val label: String, val imageSize: ImageSize) {
    RES_1K("1K", ImageSize.SIZE_1K),
    RES_2K("2K", ImageSize.SIZE_2K),
    RES_4K("4K", ImageSize.SIZE_4K)
}

data class PlaceInsight(
    val name: String,
    val category: String,
    val summary: String,
    val latitude: Double,
    val longitude: Double
)

class GeminiAiRepository {

    private val itinerarySchema = Schema.obj(
        properties = mapOf(
            "stops" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "dayNumber" to Schema.integer(description = "Day index starting at 1"),
                        "timeSlot" to Schema.string(description = "24-hour time slot e.g. 09:30"),
                        "title" to Schema.string(description = "Concise stop title"),
                        "locationName" to Schema.string(description = "Specific real place or neighborhood name"),
                        "notes" to Schema.string(description = "Practical logistics tip for the group"),
                        "latitude" to Schema.double(description = "Approximate decimal latitude"),
                        "longitude" to Schema.double(description = "Approximate decimal longitude")
                    )
                ),
                description = "Ordered day-by-day group travel itinerary stops"
            )
        )
    )

    private val placeInsightsSchema = Schema.obj(
        properties = mapOf(
            "places" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Real landmark, restaurant, or viewpoint name"),
                        "category" to Schema.string(description = "Category like Architecture, Dining, Coffee, Viewpoint"),
                        "summary" to Schema.string(description = "Why it fits this travel group in 1-2 sentences"),
                        "latitude" to Schema.double(description = "Decimal latitude"),
                        "longitude" to Schema.double(description = "Decimal longitude")
                    )
                ),
                description = "Curated nearby places with accurate coordinates"
            )
        )
    )

    private fun itineraryModel(
        modelName: String,
        level: ThinkingLevel,
        capOutputTokens: Boolean
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = itinerarySchema
            if (capOutputTokens) {
                maxOutputTokens = 6144
            }
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val primaryItineraryModel by lazy {
        itineraryModel("gemini-4-hydrogen", ThinkingLevel.LOW, capOutputTokens = true)
    }

    private val deepItineraryModel by lazy {
        // High-thinking optimization mode omits maxOutputTokens so reasoning is not truncated
        itineraryModel("gemini-4-hydrogen", ThinkingLevel.HIGH, capOutputTokens = false)
    }

    private val fallbackItineraryModel by lazy {
        itineraryModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, capOutputTokens = true)
    }

    private val primaryPlacesModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = placeInsightsSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val fallbackPlacesModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = placeInsightsSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private val conciergeInstruction = content {
        text(
            "You are Monolith Concierge, a sharp, concise group travel coordinator. " +
                "Help groups plan routes, resolve logistics, recommend real places with practical timing, " +
                "and keep responses crisp, structured, and easy to scan on mobile."
        )
    }

    private val primaryChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            systemInstruction = conciergeInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val fastChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            systemInstruction = conciergeInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private val primaryVisionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val fallbackVisionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${primaryTimeoutMs}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    /**
     * Generates a structured day-by-day itinerary using streaming JSON accumulation.
     */
    suspend fun generateGroupItinerary(
        tripId: String,
        destination: String,
        startDate: String,
        endDate: String,
        preferences: String,
        memberCount: Int,
        daysCount: Int,
        deepOptimize: Boolean
    ): Result<List<ItineraryItem>> = try {
        val clampedDays = daysCount.coerceIn(1, 5)
        val prompt = buildString {
            appendLine("Create an optimized $clampedDays-day group travel itinerary for $destination.")
            appendLine("Dates: $startDate to $endDate. Group size: $memberCount travelers.")
            appendLine("Group preferences & constraints: ${preferences.ifBlank { "Balanced architecture, local food, scenic walks" }}.")
            appendLine("Include 3 distinct stops per day with realistic 24h timeSlot values, real place names, practical group logistics notes, and accurate decimal latitude/longitude coordinates.")
        }

        val primary = if (deepOptimize) deepItineraryModel else primaryItineraryModel
        val timeout = if (deepOptimize) DEEP_THINK_TIMEOUT_MS else PRIMARY_TIMEOUT_MS

        val rawJson = runWithFallback(primary, fallbackItineraryModel, timeout) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            Result.failure(IllegalStateException("Gemini returned an empty itinerary response."))
        } else {
            val root = JSONObject(rawJson)
            val stops = root.getJSONArray("stops")
            val parsed = (0 until stops.length()).map { i ->
                val obj = stops.getJSONObject(i)
                ItineraryItem(
                    tripId = tripId,
                    dayNumber = obj.optInt("dayNumber", 1).coerceIn(1, 60),
                    timeSlot = obj.optString("timeSlot", "10:00"),
                    title = obj.optString("title", "Waypoint"),
                    locationName = obj.optString("locationName", destination),
                    notes = obj.optString("notes", ""),
                    latitude = obj.optDouble("latitude", 0.0),
                    longitude = obj.optDouble("longitude", 0.0),
                    aiGenerated = true
                )
            }
            Result.success(parsed)
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Itinerary generation timed out", e)
        Result.failure(IllegalStateException("Itinerary generation timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Itinerary generation failed", e)
        Result.failure(e)
    }

    /**
     * Generates real-world nearby place insights with coordinates for the Monochrome Spatial Map.
     */
    suspend fun fetchPlaceInsights(
        destination: String,
        focusQuery: String,
        centerLat: Double?,
        centerLng: Double?
    ): Result<List<PlaceInsight>> = try {
        val coordHint = if (centerLat != null && centerLng != null) {
            "Near coordinates ($centerLat, $centerLng) in $destination."
        } else {
            "In $destination."
        }
        val prompt = "Recommend 4 real standout places for '$focusQuery'. $coordHint " +
            "Return accurate decimal latitude and longitude for each place."

        val rawJson = runWithFallback(primaryPlacesModel, fallbackPlacesModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }

        val root = JSONObject(rawJson)
        val arr = root.getJSONArray("places")
        val places = (0 until arr.length()).map { i ->
            val obj = arr.getJSONObject(i)
            PlaceInsight(
                name = obj.optString("name", "Landmark"),
                category = obj.optString("category", "Spot"),
                summary = obj.optString("summary", ""),
                latitude = obj.optDouble("latitude", centerLat ?: 0.0),
                longitude = obj.optDouble("longitude", centerLng ?: 0.0)
            )
        }
        Result.success(places)
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Place insights timed out", e)
        Result.failure(IllegalStateException("Place insights timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Place insights failed", e)
        Result.failure(e)
    }

    /**
     * Multi-turn streaming Gemini concierge chat (supports low-latency fast mode).
     */
    suspend fun streamConciergeReply(
        history: List<Content>,
        tripContext: String,
        userMessage: String,
        fastMode: Boolean,
        onPartialText: (String) -> Unit
    ): Result<String> = try {
        val contextualPrompt = if (history.isEmpty()) {
            "Trip context: $tripContext\n\nTraveler question: $userMessage"
        } else {
            userMessage
        }

        val reply = if (fastMode) {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val chat = fastChatModel.startChat(history = history)
                val acc = StringBuilder()
                chat.sendMessageStream(contextualPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        acc.append(delta)
                        onPartialText(acc.toString())
                    }
                }
                acc.toString()
            }
        } else {
            runWithFallback(primaryChatModel, fastChatModel) { model ->
                val chat = model.startChat(history = history)
                val acc = StringBuilder()
                chat.sendMessageStream(contextualPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        acc.append(delta)
                        onPartialText(acc.toString())
                    }
                }
                acc.toString()
            }
        }

        if (reply.isBlank()) {
            Result.failure(IllegalStateException("Concierge returned an empty reply."))
        } else {
            Result.success(reply)
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Concierge reply timed out", e)
        Result.failure(IllegalStateException("Assistant timed out. Try Fast Mode or retry."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Concierge reply failed", e)
        Result.failure(e)
    }

    /**
     * Multimodal photo analysis (landmark recognition, menu translation, architecture notes).
     */
    suspend fun analyzePhoto(
        bitmap: Bitmap,
        question: String,
        destination: String,
        onPartialText: (String) -> Unit
    ): Result<String> = try {
        val prompt = content {
            image(bitmap)
            text(
                "Context: Group trip in $destination. " +
                    question.ifBlank { "Identify what is in this photo, share concise travel insights, and suggest a nearby follow-up tip." }
            )
        }
        val text = runWithFallback(primaryVisionModel, fallbackVisionModel) { model ->
            val acc = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    acc.append(delta)
                    onPartialText(acc.toString())
                }
            }
            acc.toString()
        }
        if (text.isBlank()) Result.failure(IllegalStateException("Model returned empty photo analysis."))
        else Result.success(text)
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Photo analysis timed out", e)
        Result.failure(IllegalStateException("Photo analysis timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Photo analysis failed", e)
        Result.failure(e)
    }

    /**
     * Multimodal video understanding (keeping inline payloads safely under 20MB).
     */
    suspend fun analyzeVideo(
        videoBytes: ByteArray,
        mimeType: String,
        question: String,
        destination: String,
        onPartialText: (String) -> Unit
    ): Result<String> = try {
        if (videoBytes.size > MAX_INLINE_MEDIA_BYTES) {
            return Result.failure(
                IllegalArgumentException("Video clip exceeds 18MB inline limit. Pick a shorter clip.")
            )
        }
        val prompt = content {
            inlineData(videoBytes, mimeType)
            text(
                "Context: Group trip in $destination. " +
                    question.ifBlank { "Summarize the key moments, setting, and travel highlights in this video clip for our trip journal." }
            )
        }
        val text = runWithFallback(primaryVisionModel, fallbackVisionModel, primaryTimeoutMs = 30_000L) { model ->
            val acc = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    acc.append(delta)
                    onPartialText(acc.toString())
                }
            }
            acc.toString()
        }
        if (text.isBlank()) Result.failure(IllegalStateException("Model returned empty video analysis."))
        else Result.success(text)
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Video analysis timed out", e)
        Result.failure(IllegalStateException("Video analysis timed out. Try a shorter clip."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Video analysis failed", e)
        Result.failure(e)
    }

    /**
     * Generates a strict monochrome architectural trip cover via gemini-nano-banana-2.1 (1K / 2K / 4K).
     */
    suspend fun generateMonochromeCover(
        destination: String,
        scenePrompt: String,
        resolution: CoverResolution
    ): Result<Bitmap> = try {
        val model = Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(AspectRatio.LANDSCAPE_16x9)
                    .setImageSize(resolution.imageSize)
                    .build()
            }
        )
        val styledPrompt = "Minimalist fine-art black and white monochrome architectural travel photograph of $destination. " +
            "${scenePrompt.trim()}. Dramatic silver lighting, deep obsidian shadows, strict black white and grayscale only, zero color, no text."

        val bitmap = withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            val response = model.generateContent(styledPrompt)
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
                ?.image
        }

        if (bitmap != null) {
            Result.success(bitmap)
        } else {
            Result.failure(IllegalStateException("No image was returned by Gemini image generation."))
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Image generation timed out", e)
        Result.failure(IllegalStateException("Cover generation timed out after 60 seconds."))
    } catch (e: QuotaExceededException) {
        Log.e(TAG, "Image generation quota exceeded", e)
        Result.failure(IllegalStateException("Image generation quota reached. Ensure Firebase Blaze billing or retry later."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Cover generation failed", e)
        Result.failure(e)
    }

    /**
     * Converts a cover bitmap to strict monochrome grayscale and compresses to Base64 for Firestore sync.
     */
    suspend fun encodeMonochromeThumbnail(bitmap: Bitmap): String = withContext(Dispatchers.Default) {
        val targetW = 640
        val targetH = ((bitmap.height.toFloat() / bitmap.width.coerceAtLeast(1)) * targetW)
            .toInt().coerceIn(240, 480)
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        val mono = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(mono)
        val paint = Paint().apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
        }
        canvas.drawBitmap(scaled, 0f, 0f, paint)
        val out = ByteArrayOutputStream()
        mono.compress(Bitmap.CompressFormat.JPEG, 76, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
