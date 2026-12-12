package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AudioSyncState
import com.example.data.model.ChatMessage
import com.example.data.model.ItineraryItem
import com.example.data.model.MemberLocation
import com.example.data.model.ModerationReport
import com.example.data.model.ReportStatus
import com.example.data.model.ReportTargetType
import com.example.data.model.Trip
import com.example.data.model.TripExpense
import com.example.data.model.TripRating
import com.example.data.model.TripStatus
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class TripFirestoreRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun currentDisplayName(): String {
        val user = auth.currentUser
        return user?.displayName?.takeIf { it.isNotBlank() }
            ?: user?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: "Traveler"
    }

    private fun <T> Flow<T>.wrapFirestoreFlow(path: String, uid: String): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
        throw error
    }

    // --- USER PROFILE ---

    suspend fun syncCurrentUserProfile(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            val displayName = currentDisplayName().take(60)
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any?>(
                    "displayName" to displayName,
                    "email" to user.email?.take(120),
                    "photoUrl" to user.photoUrl?.toString()?.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to user.email?.take(120),
                    "photoUrl" to user.photoUrl?.toString()?.take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- TRIPS (MULTI-TRIP ONE-TO-MANY) ---

    fun observeMyTrips(): Flow<List<Trip>> = flow {
        val uid = requireUserId()
        val path = "trips"
        emitAll(
            db.collection("trips")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Trip::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .wrapFirestoreFlow(path, uid)
        )
    }

    fun observeTrip(tripId: String): Flow<Trip?> = flow {
        val uid = requireUserId()
        val path = "trips/$tripId"
        emitAll(
            db.collection("trips").document(tripId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(Trip::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .wrapFirestoreFlow(path, uid)
        )
    }

    suspend fun createTrip(
        title: String,
        destination: String,
        startDate: String,
        endDate: String,
        preferences: String
    ): Result<String> {
        var path = "trips"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            val cleanDest = destination.trim().take(100)
            val cleanStart = startDate.trim().ifBlank { "Upcoming" }.take(32)
            val cleanEnd = endDate.trim().ifBlank { "Flexible" }.take(32)
            val cleanPrefs = preferences.trim().take(400)
            require(cleanTitle.isNotBlank()) { "Trip title is required." }
            require(cleanDest.isNotBlank()) { "Destination is required." }

            val inviteCode = generateInviteCode()
            val tripRef = db.collection("trips").document()
            val inviteRef = db.collection("tripInvites").document(inviteCode)
            path = tripRef.path

            val tripPayload = mapOf(
                "title" to cleanTitle,
                "destination" to cleanDest,
                "startDate" to cleanStart,
                "endDate" to cleanEnd,
                "preferences" to cleanPrefs,
                "inviteCode" to inviteCode,
                "status" to TripStatus.ACTIVE.name,
                "adminUid" to uid,
                "memberUids" to listOf(uid),
                "memberNames" to mapOf(uid to currentDisplayName().take(60)),
                "coverPreset" to "coastal_fog",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val invitePayload = mapOf(
                "tripId" to tripRef.id,
                "title" to cleanTitle,
                "destination" to cleanDest,
                "adminUid" to uid,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(tripRef, tripPayload)
            batch.set(inviteRef, invitePayload)
            batch.commit().await()
            Result.success(tripRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinTripByCode(rawCode: String): Result<String> {
        val code = rawCode.trim().uppercase()
        var path = "tripInvites/$code"
        return try {
            val uid = requireUserId()
            require(code.length in 6..12 && code.matches(Regex("^[A-Z0-9]+$"))) {
                "Enter a valid 6-character uppercase invite code."
            }
            val inviteSnap = db.collection("tripInvites").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("No trip found for invite code $code."))
            }
            val tripId = inviteSnap.getString("tripId")
                ?: return Result.failure(IllegalStateException("Invite record is incomplete."))
            path = "trips/$tripId"

            db.collection("trips").document(tripId).update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "memberNames.$uid" to currentDisplayName().take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(tripId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTripStatus(tripId: String, newStatus: TripStatus): Result<Unit> {
        val path = "trips/$tripId"
        return try {
            requireUserId()
            db.collection("trips").document(tripId).update(
                mapOf(
                    "status" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTripCover(tripId: String, base64Thumbnail: String): Result<Unit> {
        val path = "trips/$tripId"
        return try {
            requireUserId()
            require(base64Thumbnail.length <= 220_000) { "Cover thumbnail exceeds size limit." }
            db.collection("trips").document(tripId).update(
                mapOf(
                    "coverImageBase64" to base64Thumbnail,
                    "coverPreset" to "ai_generated",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- GROUP CHAT ---

    fun observeMessages(tripId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "trips/$tripId/messages"
        emitAll(
            db.collection("trips").document(tripId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .wrapFirestoreFlow(path, uid)
        )
    }

    suspend fun sendMessage(trip: Trip, text: String): Result<Unit> {
        val path = "trips/${trip.id}/messages"
        return try {
            val uid = requireUserId()
            val clean = text.trim().take(1000)
            require(clean.isNotBlank()) { "Message cannot be empty." }
            val members = (trip.memberUids + uid).distinct().take(50)
            val payload = mapOf(
                "tripId" to trip.id,
                "senderUid" to uid,
                "senderName" to currentDisplayName().take(60),
                "text" to clean,
                "flagged" to false,
                "memberUids" to members,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("trips").document(trip.id).collection("messages").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun flagMessage(tripId: String, messageId: String): Result<Unit> {
        val path = "trips/$tripId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("trips").document(tripId).collection("messages").document(messageId)
                .update("flagged", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- ITINERARY ---

    fun observeItinerary(tripId: String): Flow<List<ItineraryItem>> = flow {
        val uid = requireUserId()
        val path = "trips/$tripId/itinerary"
        emitAll(
            db.collection("trips").document(tripId).collection("itinerary")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ItineraryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<ItineraryItem> { it.dayNumber }.thenBy { it.timeSlot })
                }
                .wrapFirestoreFlow(path, uid)
        )
    }

    suspend fun addItineraryItems(trip: Trip, items: List<ItineraryItem>): Result<Unit> {
        val path = "trips/${trip.id}/itinerary"
        return try {
            val uid = requireUserId()
            val members = (trip.memberUids + uid).distinct().take(50)
            val batch = db.batch()
            items.take(30).forEach { item ->
                val ref = db.collection("trips").document(trip.id).collection("itinerary").document()
                val payload = mapOf(
                    "tripId" to trip.id,
                    "dayNumber" to item.dayNumber.coerceIn(1, 60),
                    "timeSlot" to item.timeSlot.ifBlank { "09:00" }.take(32),
                    "title" to item.title.ifBlank { "Stop" }.take(120),
                    "locationName" to item.locationName.ifBlank { trip.destination }.take(140),
                    "notes" to item.notes.take(500),
                    "latitude" to item.latitude.coerceIn(-90.0, 90.0),
                    "longitude" to item.longitude.coerceIn(-180.0, 180.0),
                    "aiGenerated" to item.aiGenerated,
                    "createdByUid" to uid,
                    "memberUids" to members,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                batch.set(ref, payload)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteItineraryItem(tripId: String, itemId: String): Result<Unit> {
        val path = "trips/$tripId/itinerary/$itemId"
        return try {
            requireUserId()
            db.collection("trips").document(tripId).collection("itinerary").document(itemId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- LIVE LOCATIONS ---

    fun observeLocations(tripId: String): Flow<List<MemberLocation>> = flow {
        val uid = requireUserId()
        val path = "trips/$tripId/locations"
        emitAll(
            db.collection("trips").document(tripId).collection("locations")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MemberLocation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .wrapFirestoreFlow(path, uid)
        )
    }

    suspend fun publishMyLocation(
        trip: Trip,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Double,
        sharingActive: Boolean
    ): Result<Unit> {
        var path = "trips/${trip.id}/locations"
        return try {
            val uid = requireUserId()
            path = "trips/${trip.id}/locations/$uid"
            val members = (trip.memberUids + uid).distinct().take(50)
            val payload = mapOf(
                "tripId" to trip.id,
                "userId" to uid,
                "displayName" to currentDisplayName().take(60),
                "latitude" to latitude.coerceIn(-90.0, 90.0),
                "longitude" to longitude.coerceIn(-180.0, 180.0),
                "accuracyMeters" to accuracyMeters.coerceIn(0.0, 50000.0),
                "sharingActive" to sharingActive,
                "memberUids" to members,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("trips").document(trip.id).collection("locations").document(uid)
                .set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- SHARED EXPENSES ---

    fun observeExpenses(tripId: String): Flow<List<TripExpense>> = flow {
        val uid = requireUserId()
        val path = "trips/$tripId/expenses"
        emitAll(
            db.collection("trips").document(tripId).collection("expenses")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TripExpense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .wrapFirestoreFlow(path, uid)
        )
    }

    suspend fun addExpense(
        trip: Trip,
        title: String,
        category: String,
        amountCents: Long,
        splitBetweenUids: List<String>
    ): Result<Unit> {
        val path = "trips/${trip.id}/expenses"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(100)
            require(cleanTitle.isNotBlank()) { "Expense title is required." }
            require(amountCents in 1L..100_000_000L) { "Enter a valid positive amount." }
            val members = (trip.memberUids + uid).distinct().take(50)
            val splitTargets = splitBetweenUids.ifEmpty { members }.distinct().take(50)
            val payload = mapOf(
                "tripId" to trip.id,
                "title" to cleanTitle,
                "category" to category.trim().ifBlank { "General" }.take(40),
                "amountCents" to amountCents,
                "paidByUid" to uid,
                "paidByName" to currentDisplayName().take(60),
                "splitBetweenUids" to splitTargets,
                "settled" to false,
                "memberUids" to members,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("trips").document(trip.id).collection("expenses").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleExpenseSettled(tripId: String, expenseId: String, settled: Boolean): Result<Unit> {
        val path = "trips/$tripId/expenses/$expenseId"
        return try {
            requireUserId()
            db.collection("trips").document(tripId).collection("expenses").document(expenseId)
                .update("settled", settled).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- SYNCHRONIZED AUDIO BROADCAST ---

    fun observeAudioSync(tripId: String): Flow<AudioSyncState?> = flow {
        val uid = requireUserId()
        val path = "trips/$tripId/sync/audio"
        emitAll(
            db.collection("trips").document(tripId).collection("sync").document("audio")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(AudioSyncState::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .wrapFirestoreFlow(path, uid)
        )
    }

    suspend fun publishAudioSync(
        trip: Trip,
        trackId: String,
        trackTitle: String,
        artist: String,
        durationMs: Long,
        playing: Boolean,
        positionMs: Long,
        customTrackLabel: String = ""
    ): Result<Unit> {
        val path = "trips/${trip.id}/sync/audio"
        return try {
            val uid = requireUserId()
            require(trip.adminUid == uid) { "Only the trip admin can broadcast synchronized audio." }
            val payload = mapOf(
                "tripId" to trip.id,
                "adminUid" to uid,
                "trackId" to trackId.take(64),
                "trackTitle" to trackTitle.take(120),
                "artist" to artist.take(80),
                "durationMs" to durationMs.coerceIn(1000L, 36_000_000L),
                "playing" to playing,
                "positionMs" to positionMs.coerceIn(0L, 36_000_000L),
                "customTrackLabel" to customTrackLabel.take(120),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("trips").document(trip.id).collection("sync").document("audio")
                .set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- MODERATION & SUPPORT REPORTS ---

    fun observeReports(trip: Trip): Flow<List<ModerationReport>> = flow {
        val uid = requireUserId()
        val path = "trips/${trip.id}/reports"
        val query = if (trip.adminUid == uid) {
            db.collection("trips").document(trip.id).collection("reports")
                .whereEqualTo("adminUid", uid)
        } else {
            db.collection("trips").document(trip.id).collection("reports")
                .whereEqualTo("reporterUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(ModerationReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .wrapFirestoreFlow(path, uid)
        )
    }

    suspend fun submitReport(
        trip: Trip,
        targetType: ReportTargetType,
        targetLabel: String,
        reason: String,
        details: String
    ): Result<Unit> {
        val path = "trips/${trip.id}/reports"
        return try {
            val uid = requireUserId()
            val cleanTarget = targetLabel.trim().ifBlank { "Trip Issue" }.take(120)
            val cleanReason = reason.trim().take(120)
            require(cleanReason.isNotBlank()) { "Please select or enter a report reason." }
            val members = (trip.memberUids + uid).distinct().take(50)
            val payload = mapOf(
                "tripId" to trip.id,
                "reporterUid" to uid,
                "reporterName" to currentDisplayName().take(60),
                "targetType" to targetType.name,
                "targetLabel" to cleanTarget,
                "reason" to cleanReason,
                "details" to details.trim().take(1000),
                "status" to ReportStatus.OPEN.name,
                "adminResponse" to "",
                "adminUid" to trip.adminUid,
                "memberUids" to members,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("trips").document(trip.id).collection("reports").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateReportStatus(
        tripId: String,
        reportId: String,
        status: ReportStatus,
        adminResponse: String
    ): Result<Unit> {
        val path = "trips/$tripId/reports/$reportId"
        return try {
            requireUserId()
            db.collection("trips").document(tripId).collection("reports").document(reportId).update(
                mapOf(
                    "status" to status.name,
                    "adminResponse" to adminResponse.trim().take(600),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- POST-TRIP DUAL RATINGS ---

    fun observeRatings(tripId: String): Flow<List<TripRating>> = flow {
        val uid = requireUserId()
        val path = "trips/$tripId/ratings"
        emitAll(
            db.collection("trips").document(tripId).collection("ratings")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TripRating::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .wrapFirestoreFlow(path, uid)
        )
    }

    suspend fun submitDualRating(
        trip: Trip,
        tripRating: Int,
        tripReview: String,
        appRating: Int,
        appReview: String
    ): Result<Unit> {
        var path = "trips/${trip.id}/ratings"
        return try {
            val uid = requireUserId()
            path = "trips/${trip.id}/ratings/$uid"
            val members = (trip.memberUids + uid).distinct().take(50)
            val payload = mapOf(
                "tripId" to trip.id,
                "userId" to uid,
                "userName" to currentDisplayName().take(60),
                "tripRating" to tripRating.coerceIn(1, 5),
                "tripReview" to tripReview.trim().take(600),
                "appRating" to appRating.coerceIn(1, 5),
                "appReview" to appReview.trim().take(600),
                "memberUids" to members,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("trips").document(trip.id).collection("ratings").document(uid)
                .set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(chars[Random.nextInt(chars.length)]) }
        }
    }
}
