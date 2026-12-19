package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AppConfig
import com.example.model.ChatMessage
import com.example.model.ChatThemeId
import com.example.model.ChatWallpaperId
import com.example.model.Conversation
import com.example.model.EncodedMedia
import com.example.model.MessageType
import com.example.model.PrivateUser
import com.example.model.PublicProfile
import com.example.model.buildConversationId
import com.example.model.isValidUsernameFormat
import com.example.model.normalizeUsername
import com.example.ui.components.formatDurationSec
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class BerryRepository(private val db: FirebaseFirestore) {

    companion object {
        fun create(context: Context): BerryRepository {
            val databaseId = context.getString(R.string.firestore_database_id)
            return BerryRepository(FirebaseFirestore.getInstance(databaseId))
        }

        private const val COL_PUBLIC = "publicProfiles"
        private const val COL_USERS = "users"
        private const val COL_USERNAMES = "usernames"
        private const val COL_CONVERSATIONS = "conversations"
        private const val SUB_MESSAGES = "messages"
        private const val COL_APP_CONFIG = "appConfig"
        private const val DOC_PUBLIC_CONFIG = "public"
    }

    fun observePublicProfile(uid: String): Flow<PublicProfile?> = callbackFlow {
        val path = "$COL_PUBLIC/$uid"
        val reg = db.collection(COL_PUBLIC).document(uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.GET, path)
                    close(error)
                    return@addSnapshotListener
                }
                trySend(if (snap != null && snap.exists()) snap.toPublicProfile() else null)
            }
        awaitClose { reg.remove() }
    }

    fun observePrivateUser(uid: String): Flow<PrivateUser?> = callbackFlow {
        val path = "$COL_USERS/$uid"
        val reg = db.collection(COL_USERS).document(uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.GET, path)
                    close(error)
                    return@addSnapshotListener
                }
                trySend(if (snap != null && snap.exists()) snap.toPrivateUser() else null)
            }
        awaitClose { reg.remove() }
    }

    suspend fun getPublicProfileOnce(uid: String): PublicProfile? {
        val path = "$COL_PUBLIC/$uid"
        return try {
            val snap = db.collection(COL_PUBLIC).document(uid).get().await()
            if (snap.exists()) snap.toPublicProfile() else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            null
        }
    }

    suspend fun isUsernameAvailable(rawHandle: String, currentUid: String? = null): Result<Boolean> {
        val handle = normalizeUsername(rawHandle)
        if (!isValidUsernameFormat(handle)) return Result.success(false)
        val path = "$COL_USERNAMES/$handle"
        return try {
            val snap = db.collection(COL_USERNAMES).document(handle).get().await()
            val ownerUid = snap.getString("uid")
            Result.success(!snap.exists() || (currentUid != null && ownerUid == currentUid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.GET, path), e))
        }
    }

    suspend fun createUserProfileAtomic(
        uid: String,
        email: String,
        fullName: String,
        rawUsername: String,
        phone: String?,
        bio: String,
        photoData: String?,
        darkMode: Boolean,
        rememberSession: Boolean,
    ): Result<Unit> {
        val cleanName = fullName.trim().take(60)
        val handle = normalizeUsername(rawUsername)
        val cleanBio = bio.trim().take(160)
        val cleanPhone = phone?.trim()?.take(24)?.takeIf { it.isNotEmpty() }
        val cleanPhoto = photoData?.trim()?.take(120_000)?.takeIf { it.isNotEmpty() }

        if (cleanName.isEmpty()) return Result.failure(Exception("Full name is required."))
        if (!isValidUsernameFormat(handle)) {
            return Result.failure(Exception("Username must be 3–24 characters (a–z, 0–9, . or _)."))
        }

        val path = "$COL_USERNAMES/$handle"
        return try {
            val existingHandle = db.collection(COL_USERNAMES).document(handle).get().await()
            if (existingHandle.exists() && existingHandle.getString("uid") != uid) {
                return Result.failure(Exception("That @username is already taken."))
            }

            val now = FieldValue.serverTimestamp()
            val batch = db.batch()
            if (!existingHandle.exists()) {
                batch.set(
                    db.collection(COL_USERNAMES).document(handle),
                    mapOf("uid" to uid, "createdAt" to now),
                )
            }
            val publicMap = mapOf<String, Any?>(
                "uid" to uid,
                "fullName" to cleanName,
                "fullNameLower" to cleanName.lowercase(),
                "username" to handle,
                "bio" to cleanBio,
                "photoData" to cleanPhoto,
                "online" to true,
                "lastSeen" to now,
                "showOnlineStatus" to true,
                "discoverable" to true,
                "createdAt" to now,
                "updatedAt" to now,
            ).filterValues { it != null }
            batch.set(db.collection(COL_PUBLIC).document(uid), publicMap)

            val privateMap = mapOf<String, Any?>(
                "uid" to uid,
                "email" to email.trim().take(120),
                "phone" to cleanPhone,
                "notifyMessages" to true,
                "readReceipts" to true,
                "darkMode" to darkMode,
                "rememberSession" to rememberSession,
                "blockedUids" to emptyList<String>(),
                "createdAt" to now,
                "updatedAt" to now,
            ).filterValues { it != null }
            batch.set(db.collection(COL_USERS).document(uid), privateMap)

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                Result.failure(Exception("Could not save profile — the @username may already be taken."))
            } else {
                Result.failure(Exception(handleFirestoreError(e, OperationType.WRITE, path), e))
            }
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.WRITE, path), e))
        }
    }

    suspend fun updateProfile(
        uid: String,
        oldUsername: String,
        fullName: String,
        rawNewUsername: String,
        bio: String,
        phone: String?,
        photoChanged: Boolean,
        newPhotoData: String?,
    ): Result<Unit> {
        val cleanName = fullName.trim().take(60)
        val newHandle = normalizeUsername(rawNewUsername)
        val cleanBio = bio.trim().take(160)
        val cleanPhone = phone?.trim()?.take(24)

        if (cleanName.isEmpty()) return Result.failure(Exception("Full name is required."))
        if (!isValidUsernameFormat(newHandle)) {
            return Result.failure(Exception("Username must be 3–24 characters (a–z, 0–9, . or _)."))
        }

        val path = "$COL_PUBLIC/$uid"
        return try {
            val now = FieldValue.serverTimestamp()
            val batch = db.batch()

            if (newHandle != oldUsername) {
                val targetClaim = db.collection(COL_USERNAMES).document(newHandle).get().await()
                if (targetClaim.exists() && targetClaim.getString("uid") != uid) {
                    return Result.failure(Exception("That @username is already taken."))
                }
                if (!targetClaim.exists()) {
                    batch.set(
                        db.collection(COL_USERNAMES).document(newHandle),
                        mapOf("uid" to uid, "createdAt" to now),
                    )
                }
                if (oldUsername.isNotBlank()) {
                    val oldClaim = db.collection(COL_USERNAMES).document(oldUsername).get().await()
                    if (oldClaim.exists() && oldClaim.getString("uid") == uid) {
                        batch.delete(db.collection(COL_USERNAMES).document(oldUsername))
                    }
                }
            }

            val publicUpdates = mutableMapOf<String, Any>(
                "fullName" to cleanName,
                "fullNameLower" to cleanName.lowercase(),
                "username" to newHandle,
                "bio" to cleanBio,
                "updatedAt" to now,
            )
            if (photoChanged) {
                val trimmed = newPhotoData?.trim()?.take(120_000)
                publicUpdates["photoData"] = if (trimmed.isNullOrEmpty()) FieldValue.delete() else trimmed
            }
            batch.update(db.collection(COL_PUBLIC).document(uid), publicUpdates)

            val privateUpdates = mutableMapOf<String, Any>(
                "updatedAt" to now,
                "phone" to if (cleanPhone.isNullOrEmpty()) FieldValue.delete() else cleanPhone,
            )
            batch.update(db.collection(COL_USERS).document(uid), privateUpdates)

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun updateCoverBackground(
        uid: String,
        coverPreset: String,
        coverData: String?,
    ): Result<Unit> {
        val path = "$COL_PUBLIC/$uid"
        return try {
            val cleanPreset = coverPreset.trim().ifBlank { "DEFAULT" }
            val updates = mutableMapOf<String, Any>(
                "coverPreset" to cleanPreset,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (cleanPreset == "CUSTOM" && !coverData.isNullOrBlank()) {
                updates["coverData"] = coverData.trim().take(220_000)
            } else {
                updates["coverData"] = FieldValue.delete()
            }
            db.collection(COL_PUBLIC).document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun updatePresence(uid: String, online: Boolean) {
        val path = "$COL_PUBLIC/$uid"
        try {
            val now = FieldValue.serverTimestamp()
            db.collection(COL_PUBLIC).document(uid)
                .update(mapOf("online" to online, "lastSeen" to now, "updatedAt" to now))
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code != FirebaseFirestoreException.Code.NOT_FOUND) {
                handleFirestoreError(e, OperationType.UPDATE, path)
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    suspend fun updatePrivateSettings(
        uid: String,
        notifyMessages: Boolean? = null,
        readReceipts: Boolean? = null,
        darkMode: Boolean? = null,
        rememberSession: Boolean? = null,
    ): Result<Unit> {
        val path = "$COL_USERS/$uid"
        return try {
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            notifyMessages?.let { updates["notifyMessages"] = it }
            readReceipts?.let { updates["readReceipts"] = it }
            darkMode?.let { updates["darkMode"] = it }
            rememberSession?.let { updates["rememberSession"] = it }
            db.collection(COL_USERS).document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun updatePublicPrivacy(
        uid: String,
        showOnlineStatus: Boolean? = null,
        discoverable: Boolean? = null,
    ): Result<Unit> {
        val path = "$COL_PUBLIC/$uid"
        return try {
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            showOnlineStatus?.let { updates["showOnlineStatus"] = it }
            discoverable?.let { updates["discoverable"] = it }
            db.collection(COL_PUBLIC).document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun searchUsers(myUid: String, rawQuery: String): Result<List<PublicProfile>> {
        val query = rawQuery.trim().lowercase()
        val handle = normalizeUsername(rawQuery)
        if (query.isEmpty()) return Result.success(emptyList())

        return try {
            val found = linkedMapOf<String, PublicProfile>()

            if (isValidUsernameFormat(handle)) {
                val claim = db.collection(COL_USERNAMES).document(handle).get().await()
                val targetUid = claim.getString("uid")
                if (!targetUid.isNullOrBlank() && targetUid != myUid) {
                    val profileSnap = db.collection(COL_PUBLIC).document(targetUid).get().await()
                    if (profileSnap.exists()) {
                        val profile = profileSnap.toPublicProfile()
                        found[profile.uid] = profile
                    }
                }
            }

            val listSnap = db.collection(COL_PUBLIC)
                .whereEqualTo("discoverable", true)
                .limit(30)
                .get()
                .await()
            listSnap.documents.forEach { doc ->
                val profile = doc.toPublicProfile()
                if (profile.uid != myUid &&
                    (profile.fullNameLower.contains(query) || profile.username.contains(handle))
                ) {
                    found.putIfAbsent(profile.uid, profile)
                }
            }
            Result.success(found.values.toList())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.LIST, COL_PUBLIC), e))
        }
    }

    suspend fun loadDiscoverablePeople(myUid: String): List<PublicProfile> {
        return try {
            val snap = db.collection(COL_PUBLIC)
                .whereEqualTo("discoverable", true)
                .limit(30)
                .get()
                .await()
            snap.documents
                .map { it.toPublicProfile() }
                .filter { it.uid.isNotBlank() && it.uid != myUid }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, COL_PUBLIC)
            emptyList()
        }
    }

    fun observeAppConfig(): Flow<AppConfig> = callbackFlow {
        val path = "$COL_APP_CONFIG/$DOC_PUBLIC_CONFIG"
        val reg = db.collection(COL_APP_CONFIG).document(DOC_PUBLIC_CONFIG)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.GET, path)
                    trySend(AppConfig.Default)
                    return@addSnapshotListener
                }
                if (snap != null && snap.exists()) {
                    trySend(snap.toAppConfig())
                } else {
                    trySend(AppConfig.Default)
                }
            }
        awaitClose { reg.remove() }
    }

    fun observeConversations(myUid: String): Flow<List<Conversation>> = callbackFlow {
        val reg = db.collection(COL_CONVERSATIONS)
            .whereArrayContains("memberUids", myUid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, COL_CONVERSATIONS)
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.map { it.toConversation() }
                    ?.sortedByDescending { it.lastMessageAt?.toDate()?.time ?: 0L }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeMessages(myUid: String, conversationId: String): Flow<List<ChatMessage>> = callbackFlow {
        val path = "$COL_CONVERSATIONS/$conversationId/$SUB_MESSAGES"
        val reg = db.collection(COL_CONVERSATIONS)
            .document(conversationId)
            .collection(SUB_MESSAGES)
            .whereArrayContains("memberUids", myUid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, path)
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.map { it.toChatMessage() }
                    ?.sortedWith(
                        compareBy<ChatMessage> { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                            .thenBy { it.id },
                    )
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun sendMessage(
        myUid: String,
        partnerUid: String,
        messageType: String,
        text: String = "",
        media: EncodedMedia? = null,
        voiceDurationSec: Int? = null,
        replyTo: ChatMessage? = null,
        replySenderName: String? = null,
        forwarded: Boolean = false,
    ): Result<Unit> {
        if (myUid == partnerUid) return Result.failure(Exception("Cannot message yourself."))
        val convId = buildConversationId(myUid, partnerUid)
        val members = listOf(myUid, partnerUid).sorted()
        val convRef = db.collection(COL_CONVERSATIONS).document(convId)
        val msgRef = convRef.collection(SUB_MESSAGES).document()
        val cleanText = text.trim().take(2000)

        val preview = when (messageType) {
            MessageType.IMAGE -> if (cleanText.isNotEmpty()) "Photo: $cleanText" else "Sent a photo"
            MessageType.VIDEO -> if (cleanText.isNotEmpty()) "Video: $cleanText" else "Sent a video"
            MessageType.VOICE -> "Voice message (${formatDurationSec(voiceDurationSec ?: 1)})"
            MessageType.FILE -> "File: ${media?.fileName ?: "Attachment"}"
            else -> cleanText
        }.take(400)

        return try {
            val convSnap = try {
                convRef.get(Source.SERVER).await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                convRef.get().await()
            }
            val now = FieldValue.serverTimestamp()
            val batch = db.batch()

            if (!convSnap.exists()) {
                val convMap = mapOf<String, Any>(
                    "memberUids" to members,
                    "lastMessageText" to preview,
                    "lastMessageType" to messageType,
                    "lastSenderUid" to myUid,
                    "lastMessageAt" to now,
                    "unreadBy" to mapOf(myUid to 0L, partnerUid to 1L),
                    "typingBy" to mapOf(myUid to false, partnerUid to false),
                    "createdAt" to now,
                    "updatedAt" to now,
                )
                batch.set(convRef, convMap)
            } else {
                val existingConv = convSnap.toConversation()
                if (existingConv.blockedByUid(myUid)) {
                    return Result.failure(Exception("Unblock this user to send a message."))
                }
                if (existingConv.blockedByUid(partnerUid)) {
                    return Result.failure(Exception("You can't send messages to this conversation."))
                }
                val nextPartnerUnread = existingConv.unreadCountFor(partnerUid) + 1L
                val partnerTyping = existingConv.typingBy[partnerUid] == true
                batch.update(
                    convRef,
                    mapOf(
                        "lastMessageText" to preview,
                        "lastMessageType" to messageType,
                        "lastSenderUid" to myUid,
                        "lastMessageAt" to now,
                        "unreadBy" to mapOf(myUid to 0L, partnerUid to nextPartnerUnread),
                        "typingBy" to mapOf(myUid to false, partnerUid to partnerTyping),
                        "updatedAt" to now,
                    ),
                )
            }

            val replySnippet = replyTo?.let {
                when {
                    it.deleted -> "Unsent message"
                    it.text.isNotBlank() -> it.text
                    it.messageType == MessageType.IMAGE -> "Photo"
                    it.messageType == MessageType.VIDEO -> "Video"
                    it.messageType == MessageType.VOICE -> "Voice message"
                    it.messageType == MessageType.FILE -> it.fileName ?: "File"
                    else -> "Message"
                }.take(200)
            }

            val msgMap = mapOf<String, Any?>(
                "conversationId" to convId,
                "memberUids" to members,
                "senderUid" to myUid,
                "messageType" to messageType,
                "text" to cleanText,
                "mediaData" to media?.base64?.take(380_000),
                "mediaMime" to media?.mimeType?.take(80),
                "fileName" to media?.fileName?.take(120),
                "fileSizeBytes" to media?.sizeBytes?.coerceIn(0L, 3_500_000L),
                "voiceDurationSec" to voiceDurationSec?.coerceIn(0, 60),
                "replyToId" to replyTo?.id,
                "replyToText" to replySnippet,
                "replyToSender" to replySenderName?.take(60),
                "forwarded" to forwarded,
                "edited" to false,
                "deleted" to false,
                "reactions" to emptyMap<String, String>(),
                "deliveredTo" to listOf(myUid),
                "seenBy" to listOf(myUid),
                "createdAt" to now,
                "updatedAt" to now,
            ).filterValues { it != null }
            batch.set(msgRef, msgMap)

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                Exception(handleFirestoreError(e, OperationType.CREATE, "$COL_CONVERSATIONS/$convId/$SUB_MESSAGES"), e),
            )
        }
    }

    suspend fun editMessage(
        conversationId: String,
        messageId: String,
        newText: String,
        isLatest: Boolean,
    ): Result<Unit> {
        val clean = newText.trim().take(2000)
        if (clean.isEmpty()) return Result.failure(Exception("Message cannot be empty."))
        val path = "$COL_CONVERSATIONS/$conversationId/$SUB_MESSAGES/$messageId"
        return try {
            val now = FieldValue.serverTimestamp()
            val batch = db.batch()
            val convRef = db.collection(COL_CONVERSATIONS).document(conversationId)
            val msgRef = convRef.collection(SUB_MESSAGES).document(messageId)
            batch.update(
                msgRef,
                mapOf("text" to clean, "edited" to true, "updatedAt" to now),
            )
            if (isLatest) {
                batch.update(
                    convRef,
                    mapOf("lastMessageText" to clean.take(400), "updatedAt" to now),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun unsendMessage(
        conversationId: String,
        messageId: String,
        isLatest: Boolean,
    ): Result<Unit> {
        val path = "$COL_CONVERSATIONS/$conversationId/$SUB_MESSAGES/$messageId"
        return try {
            val now = FieldValue.serverTimestamp()
            val batch = db.batch()
            val convRef = db.collection(COL_CONVERSATIONS).document(conversationId)
            val msgRef = convRef.collection(SUB_MESSAGES).document(messageId)
            batch.update(
                msgRef,
                mapOf(
                    "text" to "",
                    "mediaData" to FieldValue.delete(),
                    "mediaMime" to FieldValue.delete(),
                    "fileName" to FieldValue.delete(),
                    "fileSizeBytes" to FieldValue.delete(),
                    "thumbData" to FieldValue.delete(),
                    "videoDurationSec" to FieldValue.delete(),
                    "chunkCount" to FieldValue.delete(),
                    "deleted" to true,
                    "updatedAt" to now,
                ),
            )
            if (isLatest) {
                batch.update(
                    convRef,
                    mapOf(
                        "lastMessageText" to "Message unsent",
                        "lastMessageType" to MessageType.DELETED,
                        "updatedAt" to now,
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun toggleReaction(
        conversationId: String,
        messageId: String,
        currentReactions: Map<String, String>,
        myUid: String,
        emoji: String,
    ): Result<Unit> {
        val path = "$COL_CONVERSATIONS/$conversationId/$SUB_MESSAGES/$messageId"
        return try {
            val updated = currentReactions.toMutableMap()
            if (updated[myUid] == emoji) {
                updated.remove(myUid)
            } else {
                updated[myUid] = emoji
            }
            db.collection(COL_CONVERSATIONS)
                .document(conversationId)
                .collection(SUB_MESSAGES)
                .document(messageId)
                .update(mapOf("reactions" to updated, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun markMessagesDeliveredAndSeen(
        conversationId: String,
        myUid: String,
        partnerUid: String,
        messages: List<ChatMessage>,
        sendReadReceipts: Boolean,
        hasUnread: Boolean,
    ) {
        val toUpdate = messages.filter { msg ->
            msg.conversationId == conversationId &&
                msg.senderUid != myUid && (
                !msg.deliveredTo.contains(myUid) ||
                    (sendReadReceipts && !msg.seenBy.contains(myUid))
                )
        }
        if (toUpdate.isEmpty() && !hasUnread) return

        val now = FieldValue.serverTimestamp()
        val convRef = db.collection(COL_CONVERSATIONS).document(conversationId)

        if (toUpdate.isNotEmpty()) {
            try {
                val batch = db.batch()
                toUpdate.takeLast(40).forEach { msg ->
                    val updates = mutableMapOf<String, Any>("updatedAt" to now)
                    if (!msg.deliveredTo.contains(myUid)) {
                        updates["deliveredTo"] = FieldValue.arrayUnion(myUid)
                    }
                    if (sendReadReceipts && !msg.seenBy.contains(myUid)) {
                        updates["seenBy"] = FieldValue.arrayUnion(myUid)
                    }
                    batch.update(convRef.collection(SUB_MESSAGES).document(msg.id), updates)
                }
                batch.commit().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseFirestoreException) {
                if (e.code != FirebaseFirestoreException.Code.NOT_FOUND) {
                    handleFirestoreError(e, OperationType.UPDATE, "$COL_CONVERSATIONS/$conversationId/$SUB_MESSAGES")
                }
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, "$COL_CONVERSATIONS/$conversationId/$SUB_MESSAGES")
            }
        }

        if (hasUnread) {
            try {
                convRef.update(mapOf("unreadBy.$myUid" to 0L, "updatedAt" to now)).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseFirestoreException) {
                if (e.code != FirebaseFirestoreException.Code.NOT_FOUND) {
                    handleFirestoreError(e, OperationType.UPDATE, "$COL_CONVERSATIONS/$conversationId")
                }
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, "$COL_CONVERSATIONS/$conversationId")
            }
        }
    }

    suspend fun setTyping(conversationId: String, myUid: String, typing: Boolean) {
        try {
            db.collection(COL_CONVERSATIONS).document(conversationId)
                .update(
                    mapOf(
                        "typingBy.$myUid" to typing,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: FirebaseFirestoreException) {
            // Conversation may not exist yet before first message
        } catch (_: Exception) {
        }
    }

    suspend fun setBlockedUser(myUid: String, targetUid: String, block: Boolean): Result<Unit> {
        val convId = buildConversationId(myUid, targetUid)
        val userPath = "$COL_USERS/$myUid"
        return try {
            val now = FieldValue.serverTimestamp()
            val userUpdate = if (block) FieldValue.arrayUnion(targetUid) else FieldValue.arrayRemove(targetUid)
            db.collection(COL_USERS).document(myUid)
                .update(mapOf("blockedUids" to userUpdate, "updatedAt" to now))
                .await()

            val convRef = db.collection(COL_CONVERSATIONS).document(convId)
            val convSnap = convRef.get().await()
            if (convSnap.exists()) {
                convRef.update(mapOf("blockedBy.$myUid" to block, "updatedAt" to now)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.UPDATE, userPath), e))
        }
    }

    suspend fun deleteConversation(conversationId: String, myUid: String): Result<Unit> {
        val path = "$COL_CONVERSATIONS/$conversationId"
        return try {
            val convRef = db.collection(COL_CONVERSATIONS).document(conversationId)
            val myMsgs = convRef.collection(SUB_MESSAGES)
                .whereArrayContains("memberUids", myUid)
                .get()
                .await()
                .documents
                .filter { it.getString("senderUid") == myUid }

            myMsgs.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            convRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.DELETE, path), e))
        }
    }

    suspend fun deleteAccountData(uid: String, username: String?): Result<Unit> {
        val path = "$COL_USERS/$uid"
        return try {
            val batch = db.batch()
            if (!username.isNullOrBlank()) {
                val claim = db.collection(COL_USERNAMES).document(username).get().await()
                if (claim.exists() && claim.getString("uid") == uid) {
                    batch.delete(db.collection(COL_USERNAMES).document(username))
                }
            }
            batch.delete(db.collection(COL_PUBLIC).document(uid))
            batch.delete(db.collection(COL_USERS).document(uid))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.DELETE, path), e))
        }
    }

    // --- Safe Manual Snapshot Parsers (ESTIMATE + numeric coercion) ---

    private fun DocumentSnapshot.toAppConfig(): AppConfig = AppConfig(
        id = id,
        facebookUrl = getString("facebookUrl") ?: AppConfig.DEFAULT_FACEBOOK_URL,
        instagramUrl = getString("instagramUrl") ?: AppConfig.DEFAULT_INSTAGRAM_URL,
        tiktokUrl = getString("tiktokUrl") ?: AppConfig.DEFAULT_TIKTOK_URL,
        youtubeUrl = getString("youtubeUrl") ?: AppConfig.DEFAULT_YOUTUBE_URL,
        telegramUrl = getString("telegramUrl") ?: AppConfig.DEFAULT_TELEGRAM_URL,
        whatsappNumber = getString("whatsappNumber") ?: AppConfig.DEFAULT_WHATSAPP_NUMBER,
        messengerUrl = getString("messengerUrl") ?: AppConfig.DEFAULT_MESSENGER_URL,
        apkDownloadUrl = getString("apkDownloadUrl").orEmpty(),
        announcement = getString("announcement").orEmpty(),
        updatedBy = getString("updatedBy").orEmpty(),
        createdAt = getTimestamp("createdAt", ServerTimestampBehavior.ESTIMATE),
        updatedAt = getTimestamp("updatedAt", ServerTimestampBehavior.ESTIMATE),
    )

    private fun DocumentSnapshot.toPublicProfile(): PublicProfile = PublicProfile(
        id = id,
        uid = getString("uid") ?: id,
        fullName = getString("fullName").orEmpty(),
        fullNameLower = getString("fullNameLower").orEmpty(),
        username = getString("username").orEmpty(),
        bio = getString("bio").orEmpty(),
        photoData = getString("photoData"),
        coverPreset = getString("coverPreset"),
        coverData = getString("coverData"),
        online = getBoolean("online") ?: false,
        lastSeen = getTimestamp("lastSeen", ServerTimestampBehavior.ESTIMATE),
        showOnlineStatus = getBoolean("showOnlineStatus") ?: true,
        discoverable = getBoolean("discoverable") ?: true,
        banned = getBoolean("banned") ?: false,
        banReason = getString("banReason"),
        bannedAt = getTimestamp("bannedAt", ServerTimestampBehavior.ESTIMATE),
        createdAt = getTimestamp("createdAt", ServerTimestampBehavior.ESTIMATE),
        updatedAt = getTimestamp("updatedAt", ServerTimestampBehavior.ESTIMATE),
    )

    private fun DocumentSnapshot.toPrivateUser(): PrivateUser {
        val rawBlocked = get("blockedUids") as? List<*>
        return PrivateUser(
            id = id,
            uid = getString("uid") ?: id,
            email = getString("email").orEmpty(),
            phone = getString("phone"),
            notifyMessages = getBoolean("notifyMessages") ?: true,
            readReceipts = getBoolean("readReceipts") ?: true,
            darkMode = getBoolean("darkMode") ?: false,
            rememberSession = getBoolean("rememberSession") ?: true,
            blockedUids = rawBlocked?.mapNotNull { it as? String }.orEmpty(),
            createdAt = getTimestamp("createdAt", ServerTimestampBehavior.ESTIMATE),
            updatedAt = getTimestamp("updatedAt", ServerTimestampBehavior.ESTIMATE),
        )
    }

    private fun DocumentSnapshot.toConversation(): Conversation {
        val members = (get("memberUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
        val unreadRaw = get("unreadBy") as? Map<*, *>
        val typingRaw = get("typingBy") as? Map<*, *>
        val blockedRaw = get("blockedBy") as? Map<*, *>
        return Conversation(
            id = id,
            memberUids = members,
            lastMessageText = getString("lastMessageText").orEmpty(),
            lastMessageType = getString("lastMessageType") ?: MessageType.TEXT,
            lastSenderUid = getString("lastSenderUid").orEmpty(),
            lastMessageAt = getTimestamp("lastMessageAt", ServerTimestampBehavior.ESTIMATE),
            unreadBy = unreadRaw?.entries?.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                key to ((v as? Number)?.toLong() ?: 0L)
            }?.toMap().orEmpty(),
            typingBy = typingRaw?.entries?.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                key to (v as? Boolean ?: false)
            }?.toMap().orEmpty(),
            blockedBy = blockedRaw?.entries?.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                key to (v as? Boolean ?: false)
            }?.toMap().orEmpty(),
            themeId = getString("themeId") ?: ChatThemeId.CLASSIC,
            wallpaperId = getString("wallpaperId") ?: ChatWallpaperId.DEFAULT,
            wallpaperData = getString("wallpaperData"),
            nicknames = (get("nicknames") as? Map<*, *>)?.entries?.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                val value = v as? String ?: return@mapNotNull null
                key to value
            }?.toMap().orEmpty(),
            createdAt = getTimestamp("createdAt", ServerTimestampBehavior.ESTIMATE),
            updatedAt = getTimestamp("updatedAt", ServerTimestampBehavior.ESTIMATE),
        )
    }

    private fun DocumentSnapshot.toChatMessage(): ChatMessage {
        val members = (get("memberUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
        val reactionsRaw = get("reactions") as? Map<*, *>
        val delivered = (get("deliveredTo") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
        val seen = (get("seenBy") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
        return ChatMessage(
            id = id,
            conversationId = getString("conversationId").orEmpty(),
            memberUids = members,
            senderUid = getString("senderUid").orEmpty(),
            senderName = getString("senderName"),
            messageType = getString("messageType") ?: MessageType.TEXT,
            text = getString("text").orEmpty(),
            mediaData = getString("mediaData"),
            mediaMime = getString("mediaMime"),
            fileName = getString("fileName"),
            fileSizeBytes = (get("fileSizeBytes") as? Number)?.toLong(),
            voiceDurationSec = (get("voiceDurationSec") as? Number)?.toInt(),
            thumbData = getString("thumbData"),
            videoDurationSec = (get("videoDurationSec") as? Number)?.toInt(),
            chunkCount = (get("chunkCount") as? Number)?.toInt() ?: 0,
            replyToId = getString("replyToId"),
            replyToText = getString("replyToText"),
            replyToSender = getString("replyToSender"),
            forwarded = getBoolean("forwarded") ?: false,
            edited = getBoolean("edited") ?: false,
            deleted = getBoolean("deleted") ?: false,
            reactions = reactionsRaw?.entries?.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                val value = v as? String ?: return@mapNotNull null
                key to value
            }?.toMap().orEmpty(),
            deliveredTo = delivered,
            seenBy = seen,
            createdAt = getTimestamp("createdAt", ServerTimestampBehavior.ESTIMATE),
            updatedAt = getTimestamp("updatedAt", ServerTimestampBehavior.ESTIMATE),
        )
    }
}
