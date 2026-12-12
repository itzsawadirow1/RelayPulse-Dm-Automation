package com.example.data

import android.content.Context
import com.example.R
import com.example.model.ChatTarget
import com.example.model.ChatType
import com.example.model.ConnectionMode
import com.example.model.DeliveryLog
import com.example.model.PlatformConnection
import com.example.model.PlatformType
import com.example.model.SentStatus
import com.example.model.TriggerType
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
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

class RelayRepository(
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

    private fun sanitizeDocId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(128)
        return cleaned.ifBlank { "doc_${System.currentTimeMillis()}" }
    }

    fun observePlatforms(userId: String): Flow<List<PlatformConnection>> = flow {
        val path = "users/$userId/platforms"
        if (userId.isBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("users").document(userId).collection("platforms")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PlatformConnection::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.platformType }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeChats(userId: String): Flow<List<ChatTarget>> = flow {
        val path = "users/$userId/chats"
        if (userId.isBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("users").document(userId).collection("chats")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatTarget::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<ChatTarget> { it.autoSendEnabled }
                            .thenByDescending { it.updatedAt?.seconds ?: 0L }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeLogs(userId: String): Flow<List<DeliveryLog>> = flow {
        val path = "users/$userId/deliveryLogs"
        if (userId.isBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("users").document(userId).collection("deliveryLogs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DeliveryLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun fetchPlatformsOnce(userId: String): Result<List<PlatformConnection>> {
        val path = "users/$userId/platforms"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val snap = db.collection("users").document(uid).collection("platforms").get().await()
            val list = snap.toObjects(
                PlatformConnection::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchChatsOnce(userId: String): Result<List<ChatTarget>> {
        val path = "users/$userId/chats"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val snap = db.collection("users").document(uid).collection("chats").get().await()
            val list = snap.toObjects(
                ChatTarget::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun addPlatformConnection(
        platformType: PlatformType,
        connectionMode: ConnectionMode,
        label: String,
        credentialToken: String,
        secondaryConfig: String,
        connectedHandle: String,
        preferredDocId: String? = null
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/platforms"
        return try {
            val uid = requireUserId()
            val cleanLabel = label.trim().take(60)
            require(cleanLabel.isNotEmpty()) { "Platform label cannot be empty" }
            val cleanToken = credentialToken.trim().take(1000)
            val cleanSecondary = secondaryConfig.trim().take(500)
            val cleanHandle = connectedHandle.trim().take(120)

            val docRef = if (!preferredDocId.isNullOrBlank()) {
                db.collection("users").document(uid).collection("platforms")
                    .document(sanitizeDocId(preferredDocId))
            } else {
                db.collection("users").document(uid).collection("platforms").document()
            }
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "platformType" to platformType.name,
                "connectionMode" to connectionMode.name,
                "label" to cleanLabel,
                "credentialToken" to cleanToken,
                "secondaryConfig" to cleanSecondary,
                "connectedHandle" to cleanHandle,
                "active" to true,
                "lastSyncedAtEpochMs" to System.currentTimeMillis(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePlatformSync(
        platformId: String,
        active: Boolean,
        connectedHandle: String? = null,
        lastSyncedAtEpochMs: Long = System.currentTimeMillis()
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/platforms/$platformId"
        return try {
            val uid = requireUserId()
            require(platformId.isNotBlank()) { "Platform ID cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("platforms").document(platformId)
            docPath = docRef.path
            val updates = buildMap<String, Any> {
                put("active", active)
                put("lastSyncedAtEpochMs", lastSyncedAtEpochMs.coerceAtLeast(0L))
                if (connectedHandle != null) {
                    put("connectedHandle", connectedHandle.trim().take(120))
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePlatformConnection(platformId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/platforms/$platformId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("platforms").document(platformId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setPrimaryPlatform(platformId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/platforms/$platformId"
        return try {
            val uid = requireUserId()
            require(platformId.isNotBlank()) { "Platform ID cannot be blank" }
            val collection = db.collection("users").document(uid).collection("platforms")
            val targetRef = collection.document(platformId)
            docPath = targetRef.path
            val targetSnap = targetRef.get().await()
            if (!targetSnap.exists()) throw IllegalArgumentException("Platform account not found")
            val targetPlatform = targetSnap.getString("platformType")
                ?: throw IllegalArgumentException("Platform account type is missing")

            val matching = collection
                .whereEqualTo("platformType", targetPlatform)
                .get()
                .await()
            val batch = db.batch()
            for (doc in matching.documents) {
                batch.update(
                    doc.reference,
                    mapOf(
                        "isPrimary" to (doc.id == platformId),
                        "active" to (doc.id == platformId),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createOrUpdateChatTarget(
        platformId: String,
        platformType: PlatformType,
        externalChatId: String,
        title: String,
        chatType: ChatType,
        handleOrSubtitle: String,
        lastMessagePreview: String,
        autoSendEnabled: Boolean = false,
        messageTemplate: String = "",
        intervalHours: Long = 8L,
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chats"
        return try {
            val uid = requireUserId()
            val cleanPlatformId = sanitizeDocId(platformId)
            val cleanExternalId = externalChatId.trim().take(200)
            require(cleanExternalId.isNotEmpty()) { "Chat external ID cannot be empty" }
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Chat title cannot be empty" }
            val boundedInterval = intervalHours.coerceIn(1L, 168L)
            val docId = sanitizeDocId("${platformType.shortTag}_${cleanPlatformId}_${cleanExternalId}")

            val docRef = db.collection("users").document(uid).collection("chats").document(docId)
            docPath = docRef.path

            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updates = mapOf(
                    "title" to cleanTitle,
                    "chatType" to chatType.name,
                    "handleOrSubtitle" to handleOrSubtitle.trim().take(120),
                    "lastMessagePreview" to lastMessagePreview.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updates).await()
            } else {
                val nextSend = if (autoSendEnabled) {
                    System.currentTimeMillis() + boundedInterval * 3_600_000L
                } else {
                    0L
                }
                val payload = mapOf(
                    "userId" to uid,
                    "platformId" to cleanPlatformId,
                    "platformType" to platformType.name,
                    "externalChatId" to cleanExternalId,
                    "title" to cleanTitle,
                    "chatType" to chatType.name,
                    "handleOrSubtitle" to handleOrSubtitle.trim().take(120),
                    "lastMessagePreview" to lastMessagePreview.trim().take(500),
                    "autoSendEnabled" to autoSendEnabled,
                    "messageTemplate" to messageTemplate.trim().take(2000),
                    "intervalHours" to boundedInterval,
                    "lastSentStatus" to SentStatus.NEVER.name,
                    "lastSentEpochMs" to 0L,
                    "nextSendEpochMs" to nextSend,
                    "totalSentCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateChatAutomation(
        chatId: String,
        autoSendEnabled: Boolean,
        messageTemplate: String,
        intervalHours: Long = 8L,
        nextSendEpochMs: Long? = null,
        chatType: ChatType? = null,
        title: String? = null,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chats/$chatId"
        return try {
            val uid = requireUserId()
            require(chatId.isNotBlank()) { "Chat ID cannot be blank" }
            val boundedInterval = intervalHours.coerceIn(1L, 168L)
            val computedNextSend = nextSendEpochMs ?: if (autoSendEnabled) {
                System.currentTimeMillis() + boundedInterval * 3_600_000L
            } else {
                0L
            }

            val docRef = db.collection("users").document(uid).collection("chats").document(chatId)
            docPath = docRef.path

            val updates = buildMap<String, Any> {
                put("autoSendEnabled", autoSendEnabled)
                put("messageTemplate", messageTemplate.trim().take(2000))
                put("intervalHours", boundedInterval)
                put("nextSendEpochMs", computedNextSend.coerceAtLeast(0L))
                if (chatType != null) put("chatType", chatType.name)
                if (!title.isNullOrBlank()) put("title", title.trim().take(120))
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordChatDispatch(
        chat: ChatTarget,
        sentMessage: String,
        status: SentStatus,
        detailMessage: String,
        triggerType: TriggerType,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chats/${chat.id}"
        return try {
            val uid = requireUserId()
            val now = System.currentTimeMillis()
            val nextEpoch = if (chat.autoSendEnabled) {
                now + chat.intervalHours.coerceIn(1L, 168L) * 3_600_000L
            } else {
                chat.nextSendEpochMs
            }

            val chatRef = db.collection("users").document(uid).collection("chats").document(chat.id)
            docPath = chatRef.path
            val logRef = db.collection("users").document(uid).collection("deliveryLogs").document()
            docPath = logRef.path

            val chatUpdates = buildMap<String, Any> {
                put("lastMessagePreview", sentMessage.trim().take(500))
                put("lastSentStatus", status.name)
                put("lastSentEpochMs", now)
                put("nextSendEpochMs", nextEpoch.coerceAtLeast(0L))
                if (status.countsTowardSentTotal()) {
                    put("totalSentCount", FieldValue.increment(1L))
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            val logEntry = mapOf(
                "userId" to uid,
                "chatId" to chat.id,
                "chatTitle" to chat.title.take(120).ifBlank { "Chat" },
                "platformType" to chat.platformType,
                "chatType" to chat.chatType,
                "messageBody" to sentMessage.trim().take(2000).ifBlank { "(empty)" },
                "status" to status.name,
                "detailMessage" to detailMessage.trim().take(500),
                "triggerType" to triggerType.name,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            db.batch()
                .update(chatRef, chatUpdates)
                .set(logRef, logEntry)
                .commit()
                .await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteChatTarget(chatId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chats/$chatId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("chats").document(chatId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(): Result<Unit> {
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val subcollections = listOf("platforms", "chats", "deliveryLogs")

            for (name in subcollections) {
                val documents = userRef.collection(name).get().await().documents
                documents.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { snapshot -> batch.delete(snapshot.reference) }
                    batch.commit().await()
                }
            }
            userRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid ?: "unauthenticated"}")
            Result.failure(e)
        }
    }

    suspend fun deleteDeliveryLogs(): Result<Unit> {
        return try {
            val uid = requireUserId()
            val logsRef = db.collection("users").document(uid).collection("deliveryLogs")
            val documents = logsRef.get().await().documents
            documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { snapshot -> batch.delete(snapshot.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid ?: "unauthenticated"}/deliveryLogs")
            Result.failure(e)
        }
    }

    suspend fun setAllChatAutomation(enabled: Boolean): Result<Int> {
        return try {
            val uid = requireUserId()
            val chatsRef = db.collection("users").document(uid).collection("chats")
            val documents = chatsRef.get().await().documents
            val now = System.currentTimeMillis()
            var updated = 0

            documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { snapshot ->
                    val interval = (snapshot.getLong("intervalHours") ?: 8L).coerceIn(1L, 168L)
                    val nextSend = if (enabled) now + interval * 3_600_000L else 0L
                    batch.update(
                        snapshot.reference,
                        mapOf(
                            "autoSendEnabled" to enabled,
                            "nextSendEpochMs" to nextSend,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                    updated++
                }
                batch.commit().await()
            }
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid ?: "unauthenticated"}/chats")
            Result.failure(e)
        }
    }
}
