package com.example.data.model

import androidx.annotation.Keep
import androidx.annotation.RawRes
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class TripStatus {
    PLANNING,
    ACTIVE,
    COMPLETED;

    companion object {
        fun fromRaw(raw: String?): TripStatus =
            entries.firstOrNull { it.name == raw } ?: PLANNING
    }
}

enum class ReportTargetType {
    USER,
    MESSAGE,
    ISSUE;

    companion object {
        fun fromRaw(raw: String?): ReportTargetType =
            entries.firstOrNull { it.name == raw } ?: ISSUE
    }
}

enum class ReportStatus {
    OPEN,
    IN_REVIEW,
    RESOLVED;

    companion object {
        fun fromRaw(raw: String?): ReportStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Trip(
    @DocumentId val id: String = "",
    val title: String = "",
    val destination: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val preferences: String = "",
    val inviteCode: String = "",
    val status: String = TripStatus.PLANNING.name,
    val adminUid: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val coverPreset: String = "coastal_fog",
    val coverImageBase64: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: TripStatus get() = TripStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    val flagged: Boolean = false,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ItineraryItem(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val dayNumber: Int = 1,
    val timeSlot: String = "",
    val title: String = "",
    val locationName: String = "",
    val notes: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val aiGenerated: Boolean = false,
    val createdByUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemberLocation(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val userId: String = "",
    val displayName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Double = 0.0,
    val sharingActive: Boolean = false,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TripExpense(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val title: String = "",
    val category: String = "General",
    val amountCents: Long = 0L,
    val paidByUid: String = "",
    val paidByName: String = "",
    val splitBetweenUids: List<String> = emptyList(),
    val settled: Boolean = false,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AudioSyncState(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val adminUid: String = "",
    val trackId: String = "obsidian_horizon",
    val trackTitle: String = "Obsidian Horizon",
    val artist: String = "Monolith Audio",
    val durationMs: Long = 16000L,
    val playing: Boolean = false,
    val positionMs: Long = 0L,
    val customTrackLabel: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ModerationReport(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val reporterUid: String = "",
    val reporterName: String = "",
    val targetType: String = ReportTargetType.ISSUE.name,
    val targetLabel: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = ReportStatus.OPEN.name,
    val adminResponse: String = "",
    val adminUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedTargetType: ReportTargetType get() = ReportTargetType.fromRaw(targetType)
    val parsedStatus: ReportStatus get() = ReportStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class TripRating(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val userId: String = "",
    val userName: String = "",
    val tripRating: Int = 5,
    val tripReview: String = "",
    val appRating: Int = 5,
    val appReview: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class BundledAudioTrack(
    val id: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    @RawRes val rawResId: Int,
    val bpmLabel: String
)

object BundledTracks {
    val catalog: List<BundledAudioTrack> = listOf(
        BundledAudioTrack(
            id = "obsidian_horizon",
            title = "Obsidian Horizon",
            artist = "Monolith Audio • 01",
            durationMs = 16_000L,
            rawResId = R.raw.track_obsidian_horizon,
            bpmLabel = "90 BPM • PULSE"
        ),
        BundledAudioTrack(
            id = "silver_transit",
            title = "Silver Transit",
            artist = "Monolith Audio • 02",
            durationMs = 16_000L,
            rawResId = R.raw.track_silver_transit,
            bpmLabel = "105 BPM • ARPEGGIO"
        ),
        BundledAudioTrack(
            id = "lunar_drift",
            title = "Lunar Drift",
            artist = "Monolith Audio • 03",
            durationMs = 16_000L,
            rawResId = R.raw.track_lunar_drift,
            bpmLabel = "76 BPM • AMBIENT"
        )
    )

    fun findById(id: String): BundledAudioTrack? = catalog.firstOrNull { it.id == id }
}

data class SettlementTransfer(
    val fromUid: String,
    val fromName: String,
    val toUid: String,
    val toName: String,
    val amountCents: Long
)

/**
 * Computes net per-member balances and minimal settlement transfers for unsettled trip expenses.
 */
object ExpenseCalculator {
    fun computeBalances(
        expenses: List<TripExpense>,
        memberNames: Map<String, String>
    ): Pair<Map<String, Long>, List<SettlementTransfer>> {
        val net = mutableMapOf<String, Long>()
        memberNames.keys.forEach { net[it] = 0L }

        expenses.filter { !it.settled }.forEach { expense ->
            val participants = expense.splitBetweenUids.ifEmpty { listOf(expense.paidByUid) }
            val count = participants.size.coerceAtLeast(1)
            val share = expense.amountCents / count
            val remainder = expense.amountCents % count
            net[expense.paidByUid] = (net[expense.paidByUid] ?: 0L) + expense.amountCents
            participants.forEachIndexed { idx, uid ->
                val owed = share + if (idx < remainder) 1L else 0L
                net[uid] = (net[uid] ?: 0L) - owed
            }
        }

        val debtors = net.entries
            .filter { it.value < -1L }
            .map { it.key to -it.value }
            .sortedByDescending { it.second }
            .toMutableList()
        val creditors = net.entries
            .filter { it.value > 1L }
            .map { it.key to it.value }
            .sortedByDescending { it.second }
            .toMutableList()

        val transfers = mutableListOf<SettlementTransfer>()
        var di = 0
        var ci = 0
        while (di < debtors.size && ci < creditors.size) {
            val (dUid, dAmt) = debtors[di]
            val (cUid, cAmt) = creditors[ci]
            val transfer = minOf(dAmt, cAmt)
            if (transfer > 0L) {
                transfers.add(
                    SettlementTransfer(
                        fromUid = dUid,
                        fromName = memberNames[dUid] ?: "Traveler",
                        toUid = cUid,
                        toName = memberNames[cUid] ?: "Traveler",
                        amountCents = transfer
                    )
                )
            }
            if (dAmt - transfer <= 0L) di++ else debtors[di] = dUid to (dAmt - transfer)
            if (cAmt - transfer <= 0L) ci++ else creditors[ci] = cUid to (cAmt - transfer)
        }
        return net to transfers
    }

    fun formatCents(cents: Long): String {
        val sign = if (cents < 0) "-" else ""
        val abs = kotlin.math.abs(cents)
        return "$sign$${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
    }
}

object GeoMath {
    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }
}
