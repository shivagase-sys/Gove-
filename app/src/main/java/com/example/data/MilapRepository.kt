package com.example.data

import android.content.Context
import com.example.R
import com.example.model.BlockedUser
import com.example.model.CoinPack
import com.example.model.CoinTransaction
import com.example.model.MatchRoom
import com.example.model.RoomMessage
import com.example.model.SafetyReport
import com.example.model.UserProfile
import com.example.model.VirtualGift
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MilapRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Cross-user observation is prohibited." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        displayName: String,
        photoUrl: String?
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            val existing = userRef.get().await()
            if (!existing.exists()) {
                val safeName = displayName.trim().ifBlank { "Milap Friend" }.take(50)
                val safePhoto = photoUrl?.trim()?.take(500).takeIf { !it.isNullOrBlank() }
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "preferredLanguage" to "hinglish",
                    "ageConfirmed18Plus" to false,
                    "safetyPledgeClaimed" to false,
                    "coinBalance" to 150L,
                    "totalEarned" to 150L,
                    "totalSpent" to 0L,
                    "giftsSentCount" to 0L,
                    "giftsReceivedCount" to 0L,
                    "dailyStreak" to 0L,
                    "selectedFilter" to "GLOW",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safePhoto != null) {
                    payload["photoUrl"] = safePhoto
                }
                val txRef = userRef.collection("transactions").document()
                val txPayload = mapOf(
                    "userId" to uid,
                    "txType" to "WELCOME",
                    "direction" to "CREDIT",
                    "coins" to 150L,
                    "title" to "Welcome Bonus Coins",
                    "createdAt" to FieldValue.serverTimestamp()
                )
                val batch = db.batch()
                batch.set(userRef, payload)
                batch.set(txRef, txPayload)
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(
        displayName: String,
        bio: String,
        preferredLanguage: String,
        ageConfirmed18Plus: Boolean,
        selectedFilter: String
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().ifBlank { "Milap Friend" }.take(50)
            val safeBio = bio.trim().take(200)
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            val updates = mapOf(
                "displayName" to safeName,
                "bio" to safeBio,
                "preferredLanguage" to preferredLanguage,
                "ageConfirmed18Plus" to ageConfirmed18Plus,
                "selectedFilter" to selectedFilter,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            userRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun claimDailyBonus(): Result<Long> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            val txRef = userRef.collection("transactions").document()
            val newBalance = db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val lastClaim = snap.getTimestamp("lastDailyClaimAt")
                val nowMillis = System.currentTimeMillis()
                if (lastClaim != null) {
                    val elapsed = nowMillis - lastClaim.toDate().time
                    if (elapsed < 20L * 60L * 60L * 1000L) {
                        throw IllegalStateException("Daily bonus already claimed today. Come back tomorrow!")
                    }
                }
                val currentBalance = snap.getLong("coinBalance") ?: 0L
                val currentEarned = snap.getLong("totalEarned") ?: 0L
                val currentStreak = snap.getLong("dailyStreak") ?: 0L
                val updatedBalance = currentBalance + 50L
                tx.update(
                    userRef,
                    mapOf(
                        "coinBalance" to updatedBalance,
                        "totalEarned" to currentEarned + 50L,
                        "dailyStreak" to currentStreak + 1L,
                        "lastDailyClaimAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "txType" to "DAILY_BONUS",
                        "direction" to "CREDIT",
                        "coins" to 50L,
                        "title" to "Daily Check-In Streak #${currentStreak + 1L}",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                updatedBalance
            }.await()
            Result.success(newBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun claimSafetyPledge(): Result<Long> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            val txRef = userRef.collection("transactions").document()
            val newBalance = db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val alreadyClaimed = snap.getBoolean("safetyPledgeClaimed") == true
                if (alreadyClaimed) {
                    throw IllegalStateException("18+ Safety Pledge reward already claimed.")
                }
                val currentBalance = snap.getLong("coinBalance") ?: 0L
                val currentEarned = snap.getLong("totalEarned") ?: 0L
                val updatedBalance = currentBalance + 75L
                tx.update(
                    userRef,
                    mapOf(
                        "coinBalance" to updatedBalance,
                        "totalEarned" to currentEarned + 75L,
                        "safetyPledgeClaimed" to true,
                        "ageConfirmed18Plus" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "txType" to "SAFETY_PLEDGE",
                        "direction" to "CREDIT",
                        "coins" to 75L,
                        "title" to "18+ Community Safety Pledge",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                updatedBalance
            }.await()
            Result.success(newBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun creditCoins(
        coins: Long,
        txType: String,
        title: String
    ): Result<Long> {
        var docPath = "users/unknown"
        return try {
            require(coins in 1L..2000L) { "Coin credit must be between 1 and 2000" }
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            val txRef = userRef.collection("transactions").document()
            val safeTitle = title.trim().take(80).ifBlank { "Milap Coins Credit" }
            val newBalance = db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val currentBalance = snap.getLong("coinBalance") ?: 0L
                val currentEarned = snap.getLong("totalEarned") ?: 0L
                val updatedBalance = currentBalance + coins
                tx.update(
                    userRef,
                    mapOf(
                        "coinBalance" to updatedBalance,
                        "totalEarned" to currentEarned + coins,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "txType" to txType,
                        "direction" to "CREDIT",
                        "coins" to coins,
                        "title" to safeTitle,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                updatedBalance
            }.await()
            Result.success(newBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun purchaseDemoCoinPack(pack: CoinPack): Result<Long> =
        creditCoins(
            coins = pack.coins,
            txType = "PURCHASE_DEMO",
            title = "${pack.title} (${pack.priceDisplay})"
        )

    fun observeTransactions(userId: String): Flow<List<CoinTransaction>> = flow {
        val uid = requireUserId()
        require(uid == userId)
        val path = "users/$uid/transactions"
        emitAll(
            db.collection("users").document(uid).collection("transactions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CoinTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBlockedUsers(userId: String): Flow<List<BlockedUser>> = flow {
        val uid = requireUserId()
        require(uid == userId)
        val path = "users/$uid/blocked_users"
        emitAll(
            db.collection("users").document(uid).collection("blocked_users")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(BlockedUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSafetyReports(userId: String): Flow<List<SafetyReport>> = flow {
        val uid = requireUserId()
        require(uid == userId)
        val path = "safety_reports"
        emitAll(
            db.collection("safety_reports")
                .whereEqualTo("reporterId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SafetyReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMatchHistory(userId: String): Flow<List<MatchRoom>> = flow {
        val uid = requireUserId()
        require(uid == userId)
        val path = "match_rooms"
        emitAll(
            db.collection("match_rooms")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                        .take(15)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoom(roomId: String): Flow<MatchRoom?> = flow {
        val uid = requireUserId()
        val path = "match_rooms/$roomId"
        emitAll(
            db.collection("match_rooms").document(roomId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoomMessages(roomId: String, userId: String): Flow<List<RoomMessage>> = flow {
        val uid = requireUserId()
        require(uid == userId)
        val path = "match_rooms/$roomId/messages"
        emitAll(
            db.collection("match_rooms").document(roomId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(RoomMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun findOrCreateRandomMatch(
        displayName: String,
        language: String,
        blockedUids: Set<String>
    ): Result<MatchRoom> {
        var path = "match_rooms"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().ifBlank { "Milap Friend" }.take(50)
            val waitingSnap = db.collection("match_rooms")
                .whereEqualTo("status", "waiting")
                .whereEqualTo("mode", "RANDOM_MATCH")
                .limit(10)
                .get()
                .await()

            val candidate = waitingSnap.documents
                .mapNotNull { it.toObject(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .firstOrNull { room ->
                    room.hostUid != uid &&
                        room.hostUid !in blockedUids &&
                        room.memberUids.size == 1
                }

            if (candidate != null) {
                val roomRef = db.collection("match_rooms").document(candidate.id)
                path = roomRef.path
                val updatedMembers = listOf(candidate.hostUid, uid)
                roomRef.update(
                    mapOf(
                        "guestUid" to uid,
                        "guestName" to safeName,
                        "memberUids" to updatedMembers,
                        "status" to "active",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(
                    candidate.copy(
                        guestUid = uid,
                        guestName = safeName,
                        memberUids = updatedMembers,
                        status = "active"
                    )
                )
            } else {
                val roomRef = db.collection("match_rooms").document()
                path = roomRef.path
                val payload = mapOf(
                    "hostUid" to uid,
                    "hostName" to safeName,
                    "hostLanguage" to language,
                    "memberUids" to listOf(uid),
                    "status" to "waiting",
                    "mode" to "RANDOM_MATCH",
                    "totalGiftsCoins" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                roomRef.set(payload).await()
                Result.success(
                    MatchRoom(
                        id = roomRef.id,
                        hostUid = uid,
                        hostName = safeName,
                        hostLanguage = language,
                        memberUids = listOf(uid),
                        status = "waiting",
                        mode = "RANDOM_MATCH",
                        totalGiftsCoins = 0L
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createAiLoungeRoom(
        displayName: String,
        language: String,
        welcomeGreeting: String
    ): Result<MatchRoom> {
        var path = "match_rooms"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().ifBlank { "Milap Friend" }.take(50)
            val roomRef = db.collection("match_rooms").document()
            path = roomRef.path
            val members = listOf(uid)
            val roomPayload = mapOf(
                "hostUid" to uid,
                "hostName" to safeName,
                "hostLanguage" to language,
                "memberUids" to members,
                "status" to "active",
                "mode" to "AI_LOUNGE",
                "totalGiftsCoins" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val msgRef = roomRef.collection("messages").document()
            val msgPayload = mapOf(
                "roomId" to roomRef.id,
                "authorUid" to uid,
                "senderRole" to "AI_HOST",
                "senderName" to "Aanya (AI Host)",
                "memberUids" to members,
                "messageType" to "TEXT",
                "text" to welcomeGreeting.take(500),
                "moderationStatus" to "CLEAN",
                "createdAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            batch.set(roomRef, roomPayload)
            batch.set(msgRef, msgPayload)
            batch.commit().await()
            Result.success(
                MatchRoom(
                    id = roomRef.id,
                    hostUid = uid,
                    hostName = safeName,
                    hostLanguage = language,
                    memberUids = members,
                    status = "active",
                    mode = "AI_LOUNGE",
                    totalGiftsCoins = 0L
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendRoomMessage(
        room: MatchRoom,
        senderName: String,
        senderRole: String,
        messageType: String,
        text: String,
        stickerId: String? = null,
        moderationStatus: String = "CLEAN"
    ): Result<Unit> {
        var path = "match_rooms/${room.id}/messages"
        return try {
            val uid = requireUserId()
            require(room.id.isNotBlank()) { "Room ID cannot be blank" }
            val msgRef = db.collection("match_rooms").document(room.id).collection("messages").document()
            path = msgRef.path
            val payload = mapOf(
                "roomId" to room.id,
                "authorUid" to uid,
                "senderRole" to senderRole,
                "senderName" to senderName.trim().ifBlank { "Friend" }.take(50),
                "memberUids" to room.memberUids,
                "messageType" to messageType,
                "text" to text.trim().take(500).ifBlank { "✨" },
                "stickerId" to stickerId?.take(40),
                "moderationStatus" to moderationStatus,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            msgRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMessageTranslation(
        roomId: String,
        messageId: String,
        translatedText: String
    ): Result<Unit> {
        val path = "match_rooms/$roomId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("match_rooms").document(roomId)
                .collection("messages").document(messageId)
                .update("translatedText", translatedText.trim().take(500))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendVirtualGift(
        room: MatchRoom,
        senderName: String,
        gift: VirtualGift
    ): Result<Long> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            require(room.id.isNotBlank()) { "Room ID cannot be blank" }
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            val txRef = userRef.collection("transactions").document()
            val roomRef = db.collection("match_rooms").document(room.id)
            val msgRef = roomRef.collection("messages").document()

            val remainingCoins = db.runTransaction { tx ->
                val userSnap = tx.get(userRef)
                val roomSnap = tx.get(roomRef)
                val roomStatus = roomSnap.getString("status") ?: "ended"
                if (roomStatus == "ended") {
                    throw IllegalStateException("This live session has already ended.")
                }
                val currentBalance = userSnap.getLong("coinBalance") ?: 0L
                if (currentBalance < gift.coins) {
                    throw IllegalStateException("Not enough Milap Coins! Need ${gift.coins} coins.")
                }
                val currentSpent = userSnap.getLong("totalSpent") ?: 0L
                val currentGiftsSent = userSnap.getLong("giftsSentCount") ?: 0L
                val currentRoomCoins = roomSnap.getLong("totalGiftsCoins") ?: 0L
                val memberUidsRaw = roomSnap.get("memberUids") as? List<*>
                val memberUids = memberUidsRaw?.mapNotNull { it as? String } ?: listOf(uid)

                val newBalance = currentBalance - gift.coins
                tx.update(
                    userRef,
                    mapOf(
                        "coinBalance" to newBalance,
                        "totalSpent" to currentSpent + gift.coins,
                        "giftsSentCount" to currentGiftsSent + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "txType" to "GIFT_SENT",
                        "direction" to "DEBIT",
                        "coins" to gift.coins,
                        "title" to "Sent ${gift.name} ${gift.emoji}",
                        "giftId" to gift.id,
                        "roomId" to room.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    roomRef,
                    mapOf(
                        "totalGiftsCoins" to currentRoomCoins + gift.coins,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    msgRef,
                    mapOf(
                        "roomId" to room.id,
                        "authorUid" to uid,
                        "senderRole" to "SYSTEM_GIFT",
                        "senderName" to senderName.trim().ifBlank { "Friend" }.take(50),
                        "memberUids" to memberUids,
                        "messageType" to "GIFT",
                        "text" to "Sent ${gift.emoji} ${gift.name} (${gift.coins} Coins)",
                        "giftId" to gift.id,
                        "giftName" to gift.name,
                        "giftCoins" to gift.coins,
                        "moderationStatus" to "CLEAN",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                newBalance
            }.await()
            Result.success(remainingCoins)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun endMatchRoom(roomId: String): Result<Unit> {
        val path = "match_rooms/$roomId"
        return try {
            requireUserId()
            if (roomId.isBlank()) return Result.success(Unit)
            val roomRef = db.collection("match_rooms").document(roomId)
            val snap = roomRef.get().await()
            if (snap.exists() && snap.getString("status") != "ended") {
                roomRef.update(
                    mapOf(
                        "status" to "ended",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun reportAndBlockUser(
        reportedUid: String,
        reportedName: String,
        roomId: String?,
        reason: String,
        details: String,
        aiSeverity: String
    ): Result<Unit> {
        var path = "safety_reports"
        return try {
            val uid = requireUserId()
            val targetId = reportedUid.trim().take(128).ifBlank { "participant_unknown" }
            val batch = db.batch()
            val reportRef = db.collection("safety_reports").document()
            path = reportRef.path
            val reportPayload = mapOf(
                "reporterId" to uid,
                "reportedUserId" to targetId,
                "roomId" to roomId?.take(128),
                "reason" to reason.trim().take(100).ifBlank { "Community Safety Concern" },
                "details" to details.trim().take(500),
                "aiSeverity" to aiSeverity,
                "status" to if (aiSeverity == "HIGH") "ACTION_TAKEN" else "SUBMITTED",
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            batch.set(reportRef, reportPayload)

            if (targetId != uid && Regex("^[a-zA-Z0-9_\\-]+$").matches(targetId)) {
                val blockRef = db.collection("users").document(uid)
                    .collection("blocked_users").document(targetId)
                batch.set(
                    blockRef,
                    mapOf(
                        "userId" to uid,
                        "blockedUserId" to targetId,
                        "blockedName" to reportedName.trim().take(60).ifBlank { "Blocked User" },
                        "reason" to reason.trim().take(200).ifBlank { "Reported during live chat" },
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun unblockUser(blockedUid: String): Result<Unit> {
        var path = "users/unknown/blocked_users/$blockedUid"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("blocked_users").document(blockedUid)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
