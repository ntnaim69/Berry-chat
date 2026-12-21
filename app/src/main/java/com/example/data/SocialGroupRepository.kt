package com.example.data

import android.content.Context
import com.example.R
import com.example.model.ChatMessage
import com.example.model.ChatThemeId
import com.example.model.ChatWallpaperId
import com.example.model.EncodedMedia
import com.example.model.EncodedVideo
import com.example.model.FriendRequest
import com.example.model.FriendStatus
import com.example.model.GroupChat
import com.example.model.MessageType
import com.example.model.StoryItem
import com.example.model.UserNote
import com.example.model.buildConversationId
import com.example.ui.components.formatDurationSec
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class SocialGroupRepository(private val db: FirebaseFirestore) {

    companion object {
        private const val COL_CONVERSATIONS = "conversations"
        private const val COL_FRIENDS = "friendRequests"
        private const val COL_NOTES = "notes"
        private const val COL_GROUPS = "groups"
        private const val COL_STORIES = "stories"
        private const val SUB_MESSAGES = "messages"
        private const val SUB_CHUNKS = "chunks"

        fun create(context: Context): SocialGroupRepository {
            val databaseId = context.getString(R.string.firestore_database_id)
            return SocialGroupRepository(FirebaseFirestore.getInstance(databaseId))
        }
    }

    // --- Friends ---

    fun observeFriendRequests(myUid: String): Flow<List<FriendRequest>> = callbackFlow {
        val reg = db.collection(COL_FRIENDS)
            .whereArrayContains("memberUids", myUid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, COL_FRIENDS)
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.map { doc ->
                        FriendRequest(
                            id = doc.id,
                            memberUids = (doc.get("memberUids") as? List<*>)
                                ?.mapNotNull { it as? String }.orEmpty(),
                            fromUid = doc.getString("fromUid").orEmpty(),
                            toUid = doc.getString("toUid").orEmpty(),
                            status = doc.getString("status") ?: FriendStatus.PENDING,
                            createdAt = doc.getTimestamp("createdAt", ServerTimestampBehavior.ESTIMATE),
                            updatedAt = doc.getTimestamp("updatedAt", ServerTimestampBehavior.ESTIMATE),
                        )
                    }
                    ?.sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun sendFriendRequest(myUid: String, targetUid: String): Result<Unit> {
        if (myUid == targetUid) return Result.failure(Exception("Cannot add yourself."))
        val pairId = buildConversationId(myUid, targetUid)
        val path = "$COL_FRIENDS/$pairId"
        return try {
            val ref = db.collection(COL_FRIENDS).document(pairId)
            val existing = ref.get().await()
            if (existing.exists()) {
                val status = existing.getString("status")
                if (status == FriendStatus.ACCEPTED) {
                    return Result.success(Unit)
                }
                if (existing.getString("toUid") == myUid) {
                    return acceptFriendRequest(myUid, targetUid)
                }
                return Result.success(Unit)
            }
            val now = FieldValue.serverTimestamp()
            ref.set(
                mapOf(
                    "memberUids" to listOf(myUid, targetUid).sorted(),
                    "fromUid" to myUid,
                    "toUid" to targetUid,
                    "status" to FriendStatus.PENDING,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.CREATE, path), e))
        }
    }

    suspend fun acceptFriendRequest(myUid: String, otherUid: String): Result<Unit> {
        val pairId = buildConversationId(myUid, otherUid)
        val path = "$COL_FRIENDS/$pairId"
        return try {
            db.collection(COL_FRIENDS).document(pairId)
                .update(
                    mapOf(
                        "status" to FriendStatus.ACCEPTED,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun deleteFriendRequest(myUid: String, otherUid: String): Result<Unit> {
        val pairId = buildConversationId(myUid, otherUid)
        val path = "$COL_FRIENDS/$pairId"
        return try {
            db.collection(COL_FRIENDS).document(pairId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.DELETE, path), e))
        }
    }

    // --- 24h Status Notes ---

    fun observeRecentNotes(): Flow<Map<String, UserNote>> = callbackFlow {
        val reg = db.collection(COL_NOTES)
            .limit(50)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, COL_NOTES)
                    close(error)
                    return@addSnapshotListener
                }
                val now = System.currentTimeMillis()
                val map = snap?.documents
                    ?.map { doc ->
                        UserNote(
                            uid = doc.getString("uid") ?: doc.id,
                            text = doc.getString("text").orEmpty(),
                            createdAt = doc.getTimestamp("createdAt", ServerTimestampBehavior.ESTIMATE),
                            updatedAt = doc.getTimestamp("updatedAt", ServerTimestampBehavior.ESTIMATE),
                        )
                    }
                    ?.filter { it.isActive(now) }
                    ?.associateBy { it.uid }
                    .orEmpty()
                trySend(map)
            }
        awaitClose { reg.remove() }
    }

    suspend fun saveMyNote(myUid: String, text: String): Result<Unit> {
        val clean = text.trim().take(UserNote.MAX_NOTE_LENGTH)
        if (clean.isEmpty()) return Result.failure(Exception("Note cannot be empty."))
        val path = "$COL_NOTES/$myUid"
        return try {
            val ref = db.collection(COL_NOTES).document(myUid)
            val snap = ref.get().await()
            val now = FieldValue.serverTimestamp()
            if (snap.exists()) {
                ref.update(mapOf("text" to clean, "updatedAt" to now)).await()
            } else {
                ref.set(
                    mapOf(
                        "uid" to myUid,
                        "text" to clean,
                        "createdAt" to now,
                        "updatedAt" to now,
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.WRITE, path), e))
        }
    }

    suspend fun deleteMyNote(myUid: String): Result<Unit> {
        val path = "$COL_NOTES/$myUid"
        return try {
            db.collection(COL_NOTES).document(myUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.DELETE, path), e))
        }
    }

    // --- 24h Stories ---

    fun observeStories(): Flow<List<StoryItem>> = callbackFlow {
        val reg = db.collection(COL_STORIES)
            .limit(50)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, COL_STORIES)
                    close(error)
                    return@addSnapshotListener
                }
                val now = System.currentTimeMillis()
                val list = snap?.documents
                    ?.map { doc ->
                        StoryItem(
                            id = doc.id,
                            uid = doc.getString("uid").orEmpty(),
                            mediaType = doc.getString("mediaType") ?: "TEXT",
                            text = doc.getString("text").orEmpty(),
                            imageData = doc.getString("imageData"),
                            bgPreset = doc.getString("bgPreset") ?: "BERRY",
                            viewerUids = (doc.get("viewerUids") as? List<*>)
                                ?.mapNotNull { it as? String }.orEmpty(),
                            createdAt = doc.getTimestamp("createdAt", ServerTimestampBehavior.ESTIMATE),
                            updatedAt = doc.getTimestamp("updatedAt", ServerTimestampBehavior.ESTIMATE),
                        )
                    }
                    ?.filter { it.isActive(now) }
                    ?.sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun createStory(
        uid: String,
        mediaType: String,
        text: String,
        imageData: String?,
        bgPreset: String,
    ): Result<String> {
        val cleanType = if (mediaType == "IMAGE" && !imageData.isNullOrBlank()) "IMAGE" else "TEXT"
        val cleanText = text.trim().take(240)
        if (cleanType == "TEXT" && cleanText.isEmpty()) {
            return Result.failure(Exception("Write something or pick a photo for your story."))
        }
        return try {
            val now = FieldValue.serverTimestamp()
            val ref = db.collection(COL_STORIES).document()
            val payload = mutableMapOf<String, Any>(
                "uid" to uid,
                "mediaType" to cleanType,
                "text" to cleanText,
                "bgPreset" to bgPreset.trim().take(24).ifBlank { "BERRY" },
                "viewerUids" to emptyList<String>(),
                "createdAt" to now,
                "updatedAt" to now,
            )
            if (cleanType == "IMAGE" && !imageData.isNullOrBlank()) {
                payload["imageData"] = imageData.trim().take(260_000)
            }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.CREATE, COL_STORIES), e))
        }
    }

    suspend fun markStoryViewed(storyId: String, viewerUid: String): Result<Unit> {
        val path = "$COL_STORIES/$storyId"
        return try {
            db.collection(COL_STORIES).document(storyId)
                .update(
                    mapOf(
                        "viewerUids" to FieldValue.arrayUnion(viewerUid),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        val path = "$COL_STORIES/$storyId"
        return try {
            db.collection(COL_STORIES).document(storyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.DELETE, path), e))
        }
    }

    // --- DM Customization & Video ---

    suspend fun updateConversationCustomization(
        myUid: String,
        partnerUid: String,
        themeId: String,
        wallpaperId: String,
        wallpaperData: String?,
        clearWallpaperData: Boolean,
        nicknames: Map<String, String>,
    ): Result<Unit> {
        val convId = buildConversationId(myUid, partnerUid)
        val path = "$COL_CONVERSATIONS/$convId"
        val members = listOf(myUid, partnerUid).sorted()
        val cleanNicks = nicknames
            .filterKeys { it in members }
            .mapValues { it.value.trim().take(40) }
            .filterValues { it.isNotEmpty() }

        return try {
            val ref = db.collection(COL_CONVERSATIONS).document(convId)
            val snap = try {
                val cached = ref.get(Source.CACHE).await()
                if (cached.exists()) cached else ref.get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ref.get().await()
            }
            val now = FieldValue.serverTimestamp()
            if (!snap.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "memberUids" to members,
                    "lastMessageText" to "",
                    "lastMessageType" to MessageType.TEXT,
                    "lastSenderUid" to myUid,
                    "lastMessageAt" to now,
                    "unreadBy" to mapOf(myUid to 0L, partnerUid to 0L),
                    "typingBy" to mapOf(myUid to false, partnerUid to false),
                    "themeId" to themeId,
                    "wallpaperId" to wallpaperId,
                    "nicknames" to cleanNicks,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
                if (!wallpaperData.isNullOrBlank() && wallpaperId == ChatWallpaperId.CUSTOM) {
                    payload["wallpaperData"] = wallpaperData.take(260_000)
                }
                ref.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "themeId" to themeId,
                    "wallpaperId" to wallpaperId,
                    "nicknames" to cleanNicks,
                    "updatedAt" to now,
                )
                when {
                    clearWallpaperData || wallpaperId != ChatWallpaperId.CUSTOM -> {
                        updates["wallpaperData"] = FieldValue.delete()
                    }
                    !wallpaperData.isNullOrBlank() -> {
                        updates["wallpaperData"] = wallpaperData.take(260_000)
                    }
                }
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.WRITE, path), e))
        }
    }

    suspend fun sendDmVideo(
        myUid: String,
        partnerUid: String,
        video: EncodedVideo,
        caption: String = "",
        replyTo: ChatMessage? = null,
        replySenderName: String? = null,
    ): Result<Unit> {
        val convId = buildConversationId(myUid, partnerUid)
        val members = listOf(myUid, partnerUid).sorted()
        val convRef = db.collection(COL_CONVERSATIONS).document(convId)
        val msgRef = convRef.collection(SUB_MESSAGES).document()
        val cleanText = caption.trim().take(2000)
        val preview = if (cleanText.isNotEmpty()) {
            "Video: $cleanText"
        } else {
            "Video (${formatDurationSec(video.durationSec)})"
        }.take(400)

        return try {
            val convSnap = try {
                val cached = convRef.get(Source.CACHE).await()
                if (cached.exists()) cached else convRef.get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                convRef.get().await()
            }
            val now = FieldValue.serverTimestamp()
            val batch = db.batch()
            if (!convSnap.exists()) {
                batch.set(
                    convRef,
                    mapOf(
                        "memberUids" to members,
                        "lastMessageText" to preview,
                        "lastMessageType" to MessageType.VIDEO,
                        "lastSenderUid" to myUid,
                        "lastMessageAt" to now,
                        "unreadBy" to mapOf(myUid to 0L, partnerUid to 1L),
                        "typingBy" to mapOf(myUid to false, partnerUid to false),
                        "createdAt" to now,
                        "updatedAt" to now,
                    ),
                )
            } else {
                val blockedRaw = convSnap.get("blockedBy") as? Map<*, *>
                if (blockedRaw?.get(myUid) == true) {
                    return Result.failure(Exception("Unblock this user to send a message."))
                }
                if (blockedRaw?.get(partnerUid) == true) {
                    return Result.failure(Exception("You can't send messages to this conversation."))
                }
                batch.update(
                    convRef,
                    mapOf(
                        "lastMessageText" to preview,
                        "lastMessageType" to MessageType.VIDEO,
                        "lastSenderUid" to myUid,
                        "lastMessageAt" to now,
                        "unreadBy.$myUid" to 0L,
                        "unreadBy.$partnerUid" to FieldValue.increment(1L),
                        "typingBy.$myUid" to false,
                        "updatedAt" to now,
                    ),
                )
            }

            val msgMap = mapOf<String, Any?>(
                "conversationId" to convId,
                "memberUids" to members,
                "senderUid" to myUid,
                "messageType" to MessageType.VIDEO,
                "text" to cleanText,
                "mediaData" to video.inlineBase64?.take(380_000),
                "mediaMime" to video.mimeType.take(80),
                "fileName" to video.fileName.take(120),
                "fileSizeBytes" to video.sizeBytes.coerceIn(0L, 3_500_000L),
                "thumbData" to video.thumbBase64.takeIf { it.isNotEmpty() }?.take(60_000),
                "videoDurationSec" to video.durationSec.coerceIn(1, 600),
                "chunkCount" to video.chunkCount.coerceIn(0, 16),
                "replyToId" to replyTo?.id,
                "replyToText" to replyTo?.replySnippet(),
                "replyToSender" to replySenderName?.take(60),
                "forwarded" to false,
                "edited" to false,
                "deleted" to false,
                "reactions" to emptyMap<String, String>(),
                "deliveredTo" to listOf(myUid),
                "seenBy" to listOf(myUid),
                "createdAt" to now,
                "updatedAt" to now,
            ).filterValues { it != null }
            batch.set(msgRef, msgMap)

            video.chunks.forEachIndexed { idx, slice ->
                msgRef.collection(SUB_CHUNKS).document("c_$idx").let { chunkRef ->
                    batch.set(
                        chunkRef,
                        mapOf(
                            "memberUids" to members,
                            "senderUid" to myUid,
                            "index" to idx,
                            "data" to slice,
                        ),
                    )
                }
            }
            // Note: upload chunks in small sequential commits when total size > ~9 MB is not possible here (2.5 MB raw ~= 3.33 MB base64),
            // but Firestore batch payload cap is 10 MB, so committing chunks after message ensures reliability.
            if (video.chunks.size <= 4) {
                batch.commit().await()
            } else {
                // Commit conversation + message first, then chunks in batches of 4
                val headerBatch = db.batch()
                if (!convSnap.exists()) {
                    headerBatch.set(
                        convRef,
                        mapOf(
                            "memberUids" to members,
                            "lastMessageText" to preview,
                            "lastMessageType" to MessageType.VIDEO,
                            "lastSenderUid" to myUid,
                            "lastMessageAt" to now,
                            "unreadBy" to mapOf(myUid to 0L, partnerUid to 1L),
                            "typingBy" to mapOf(myUid to false, partnerUid to false),
                            "createdAt" to now,
                            "updatedAt" to now,
                        ),
                    )
                } else {
                    val unreadRaw = convSnap.get("unreadBy") as? Map<*, *>
                    val nextPartnerUnread = ((unreadRaw?.get(partnerUid) as? Number)?.toLong() ?: 0L) + 1L
                    val typingRaw = convSnap.get("typingBy") as? Map<*, *>
                    val partnerTyping = typingRaw?.get(partnerUid) == true
                    headerBatch.update(
                        convRef,
                        mapOf(
                            "lastMessageText" to preview,
                            "lastMessageType" to MessageType.VIDEO,
                            "lastSenderUid" to myUid,
                            "lastMessageAt" to now,
                            "unreadBy" to mapOf(myUid to 0L, partnerUid to nextPartnerUnread),
                            "typingBy" to mapOf(myUid to false, partnerUid to partnerTyping),
                            "updatedAt" to now,
                        ),
                    )
                }
                headerBatch.set(msgRef, msgMap)
                headerBatch.commit().await()

                video.chunks.withIndex().chunked(4).forEach { group ->
                    val chunkBatch = db.batch()
                    group.forEach { (idx, slice) ->
                        chunkBatch.set(
                            msgRef.collection(SUB_CHUNKS).document("c_$idx"),
                            mapOf(
                                "memberUids" to members,
                                "senderUid" to myUid,
                                "index" to idx,
                                "data" to slice,
                            ),
                        )
                    }
                    chunkBatch.commit().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                Exception(handleFirestoreError(e, OperationType.CREATE, "$COL_CONVERSATIONS/$convId/$SUB_MESSAGES"), e),
            )
        }
    }

    suspend fun loadMessageChunks(
        isGroup: Boolean,
        parentId: String,
        messageId: String,
        myUid: String,
    ): Result<List<String>> {
        val parentCol = if (isGroup) COL_GROUPS else COL_CONVERSATIONS
        val path = "$parentCol/$parentId/$SUB_MESSAGES/$messageId/$SUB_CHUNKS"
        return try {
            val snap = db.collection(parentCol)
                .document(parentId)
                .collection(SUB_MESSAGES)
                .document(messageId)
                .collection(SUB_CHUNKS)
                .whereArrayContains("memberUids", myUid)
                .get()
                .await()
            val ordered = snap.documents
                .mapNotNull { doc ->
                    val idx = (doc.get("index") as? Number)?.toInt() ?: return@mapNotNull null
                    val data = doc.getString("data") ?: return@mapNotNull null
                    idx to data
                }
                .sortedBy { it.first }
                .map { it.second }
            Result.success(ordered)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.LIST, path), e))
        }
    }

    // --- Groups ---

    fun observeGroups(myUid: String): Flow<List<GroupChat>> = callbackFlow {
        val reg = db.collection(COL_GROUPS)
            .whereArrayContains("memberUids", myUid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, COL_GROUPS)
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.map { it.toGroupChat() }
                    ?.sortedByDescending { it.lastMessageAt?.toDate()?.time ?: 0L }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeGroupMessages(myUid: String, groupId: String): Flow<List<ChatMessage>> = callbackFlow {
        val path = "$COL_GROUPS/$groupId/$SUB_MESSAGES"
        val reg = db.collection(COL_GROUPS)
            .document(groupId)
            .collection(SUB_MESSAGES)
            .whereArrayContains("memberUids", myUid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, path)
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.map { it.toChatMessage() }
                    ?.sortedWith(
                        compareBy<ChatMessage> { if (it.isPending) 1 else 0 }
                            .thenBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                            .thenBy { it.id },
                    )
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun createGroup(
        myUid: String,
        myName: String,
        name: String,
        memberUids: List<String>,
        photoData: String?,
    ): Result<String> {
        val cleanName = name.trim().take(60)
        if (cleanName.isEmpty()) return Result.failure(Exception("Group name is required."))
        val distinctMembers = (memberUids + myUid).distinct().take(30)
        if (distinctMembers.size < 2) {
            return Result.failure(Exception("Select at least one person to create a group."))
        }
        val cleanSender = myName.trim().ifEmpty { "Member" }.take(60)
        return try {
            val ref = db.collection(COL_GROUPS).document()
            val now = FieldValue.serverTimestamp()
            val unread = distinctMembers.associateWith { if (it == myUid) 0L else 1L }
            val payload = mutableMapOf<String, Any>(
                "name" to cleanName,
                "description" to "",
                "creatorUid" to myUid,
                "adminUids" to listOf(myUid),
                "memberUids" to distinctMembers,
                "lastMessageText" to "$cleanSender created the group",
                "lastMessageType" to MessageType.TEXT,
                "lastSenderUid" to myUid,
                "lastSenderName" to cleanSender,
                "lastMessageAt" to now,
                "unreadBy" to unread,
                "createdAt" to now,
                "updatedAt" to now,
            )
            val trimmedPhoto = photoData?.trim()?.take(120_000)
            if (!trimmedPhoto.isNullOrEmpty()) {
                payload["photoData"] = trimmedPhoto
            }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.CREATE, COL_GROUPS), e))
        }
    }

    suspend fun addGroupMembers(
        groupId: String,
        currentMembers: List<String>,
        newUids: List<String>,
    ): Result<Unit> {
        val merged = (currentMembers + newUids).distinct().take(30)
        if (merged.size == currentMembers.size) return Result.success(Unit)
        val path = "$COL_GROUPS/$groupId"
        return try {
            db.collection(COL_GROUPS).document(groupId)
                .update(mapOf("memberUids" to merged, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun removeGroupMember(
        groupId: String,
        currentMembers: List<String>,
        targetUid: String,
    ): Result<Boolean> {
        val path = "$COL_GROUPS/$groupId"
        val remaining = currentMembers.filter { it != targetUid }
        return try {
            if (remaining.isEmpty()) {
                db.collection(COL_GROUPS).document(groupId).delete().await()
                Result.success(true)
            } else {
                db.collection(COL_GROUPS).document(groupId)
                    .update(mapOf("memberUids" to remaining, "updatedAt" to FieldValue.serverTimestamp()))
                    .await()
                Result.success(false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun updateGroupInfo(
        groupId: String,
        name: String?,
        photoChanged: Boolean,
        photoData: String?,
    ): Result<Unit> {
        val path = "$COL_GROUPS/$groupId"
        return try {
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            val cleanName = name?.trim()?.take(60)
            if (!cleanName.isNullOrEmpty()) {
                updates["name"] = cleanName
            }
            if (photoChanged) {
                val trimmed = photoData?.trim()?.take(120_000)
                updates["photoData"] = if (trimmed.isNullOrEmpty()) FieldValue.delete() else trimmed
            }
            db.collection(COL_GROUPS).document(groupId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun updateGroupDescription(groupId: String, description: String): Result<Unit> {
        val path = "$COL_GROUPS/$groupId"
        val clean = description.trim().take(300)
        return try {
            db.collection(COL_GROUPS).document(groupId)
                .update(mapOf("description" to clean, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun setGroupAdmin(
        groupId: String,
        currentAdmins: List<String>,
        targetUid: String,
        makeAdmin: Boolean,
    ): Result<Unit> {
        val path = "$COL_GROUPS/$groupId"
        val next = if (makeAdmin) {
            (currentAdmins + targetUid).distinct().take(30)
        } else {
            currentAdmins.filter { it != targetUid }
        }
        return try {
            db.collection(COL_GROUPS).document(groupId)
                .update(mapOf("adminUids" to next, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun updateGroupCustomization(
        groupId: String,
        memberUids: List<String>,
        themeId: String,
        wallpaperId: String,
        wallpaperData: String?,
        clearWallpaperData: Boolean,
        nicknames: Map<String, String>,
    ): Result<Unit> {
        val path = "$COL_GROUPS/$groupId"
        val cleanNicks = nicknames
            .filterKeys { it in memberUids }
            .mapValues { it.value.trim().take(40) }
            .filterValues { it.isNotEmpty() }
        return try {
            val updates = mutableMapOf<String, Any>(
                "themeId" to themeId,
                "wallpaperId" to wallpaperId,
                "nicknames" to cleanNicks,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            when {
                clearWallpaperData || wallpaperId != ChatWallpaperId.CUSTOM -> {
                    updates["wallpaperData"] = FieldValue.delete()
                }
                !wallpaperData.isNullOrBlank() -> {
                    updates["wallpaperData"] = wallpaperData.take(260_000)
                }
            }
            db.collection(COL_GROUPS).document(groupId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun sendGroupMessage(
        myUid: String,
        myName: String,
        group: GroupChat,
        messageType: String,
        text: String = "",
        media: EncodedMedia? = null,
        voiceDurationSec: Int? = null,
        replyTo: ChatMessage? = null,
        replySenderName: String? = null,
    ): Result<Unit> {
        val groupRef = db.collection(COL_GROUPS).document(group.id)
        val msgRef = groupRef.collection(SUB_MESSAGES).document()
        val cleanText = text.trim().take(2000)
        val cleanSender = myName.trim().ifEmpty { "Member" }.take(60)
        val preview = when (messageType) {
            MessageType.IMAGE -> if (cleanText.isNotEmpty()) "Photo: $cleanText" else "Sent a photo"
            MessageType.VOICE -> "Voice message (${formatDurationSec(voiceDurationSec ?: 1)})"
            MessageType.FILE -> "File: ${media?.fileName ?: "Attachment"}"
            else -> cleanText
        }.take(400)

        return try {
            val now = FieldValue.serverTimestamp()
            val groupUpdates = mutableMapOf<String, Any>(
                "lastMessageText" to preview,
                "lastMessageType" to messageType,
                "lastSenderUid" to myUid,
                "lastSenderName" to cleanSender,
                "lastMessageAt" to now,
                "unreadBy.$myUid" to 0L,
                "updatedAt" to now,
            )
            group.memberUids.filter { it != myUid }.forEach { uid ->
                groupUpdates["unreadBy.$uid"] = FieldValue.increment(1L)
            }
            val batch = db.batch()
            batch.update(groupRef, groupUpdates)
            val msgMap = mapOf<String, Any?>(
                "conversationId" to group.id,
                "memberUids" to group.memberUids,
                "senderUid" to myUid,
                "senderName" to cleanSender,
                "messageType" to messageType,
                "text" to cleanText,
                "mediaData" to media?.base64?.take(380_000),
                "mediaMime" to media?.mimeType?.take(80),
                "fileName" to media?.fileName?.take(120),
                "fileSizeBytes" to media?.sizeBytes?.coerceIn(0L, 3_500_000L),
                "voiceDurationSec" to voiceDurationSec?.coerceIn(0, 60),
                "replyToId" to replyTo?.id,
                "replyToText" to replyTo?.replySnippet(),
                "replyToSender" to replySenderName?.take(60),
                "forwarded" to false,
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
                Exception(handleFirestoreError(e, OperationType.CREATE, "$COL_GROUPS/${group.id}/$SUB_MESSAGES"), e),
            )
        }
    }

    suspend fun sendGroupVideo(
        myUid: String,
        myName: String,
        group: GroupChat,
        video: EncodedVideo,
        caption: String = "",
        replyTo: ChatMessage? = null,
        replySenderName: String? = null,
    ): Result<Unit> {
        val groupRef = db.collection(COL_GROUPS).document(group.id)
        val msgRef = groupRef.collection(SUB_MESSAGES).document()
        val cleanText = caption.trim().take(2000)
        val cleanSender = myName.trim().ifEmpty { "Member" }.take(60)
        val preview = if (cleanText.isNotEmpty()) {
            "Video: $cleanText"
        } else {
            "Video (${formatDurationSec(video.durationSec)})"
        }.take(400)

        return try {
            val now = FieldValue.serverTimestamp()
            val nextUnread = group.memberUids.associateWith { uid ->
                if (uid == myUid) 0L else group.unreadCountFor(uid) + 1L
            }
            val headerBatch = db.batch()
            headerBatch.update(
                groupRef,
                mapOf(
                    "lastMessageText" to preview,
                    "lastMessageType" to MessageType.VIDEO,
                    "lastSenderUid" to myUid,
                    "lastSenderName" to cleanSender,
                    "lastMessageAt" to now,
                    "unreadBy" to nextUnread,
                    "updatedAt" to now,
                ),
            )
            val msgMap = mapOf<String, Any?>(
                "conversationId" to group.id,
                "memberUids" to group.memberUids,
                "senderUid" to myUid,
                "senderName" to cleanSender,
                "messageType" to MessageType.VIDEO,
                "text" to cleanText,
                "mediaData" to video.inlineBase64?.take(380_000),
                "mediaMime" to video.mimeType.take(80),
                "fileName" to video.fileName.take(120),
                "fileSizeBytes" to video.sizeBytes.coerceIn(0L, 3_500_000L),
                "thumbData" to video.thumbBase64.takeIf { it.isNotEmpty() }?.take(60_000),
                "videoDurationSec" to video.durationSec.coerceIn(1, 600),
                "chunkCount" to video.chunkCount.coerceIn(0, 16),
                "replyToId" to replyTo?.id,
                "replyToText" to replyTo?.replySnippet(),
                "replyToSender" to replySenderName?.take(60),
                "forwarded" to false,
                "edited" to false,
                "deleted" to false,
                "reactions" to emptyMap<String, String>(),
                "deliveredTo" to listOf(myUid),
                "seenBy" to listOf(myUid),
                "createdAt" to now,
                "updatedAt" to now,
            ).filterValues { it != null }
            headerBatch.set(msgRef, msgMap)
            headerBatch.commit().await()

            video.chunks.withIndex().chunked(4).forEach { sliceGroup ->
                val chunkBatch = db.batch()
                sliceGroup.forEach { (idx, slice) ->
                    chunkBatch.set(
                        msgRef.collection(SUB_CHUNKS).document("c_$idx"),
                        mapOf(
                            "memberUids" to group.memberUids,
                            "senderUid" to myUid,
                            "index" to idx,
                            "data" to slice,
                        ),
                    )
                }
                chunkBatch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                Exception(handleFirestoreError(e, OperationType.CREATE, "$COL_GROUPS/${group.id}/$SUB_MESSAGES"), e),
            )
        }
    }

    suspend fun editGroupMessage(
        groupId: String,
        messageId: String,
        newText: String,
        isLatest: Boolean,
    ): Result<Unit> {
        val clean = newText.trim().take(2000)
        if (clean.isEmpty()) return Result.failure(Exception("Message cannot be empty."))
        val path = "$COL_GROUPS/$groupId/$SUB_MESSAGES/$messageId"
        return try {
            val now = FieldValue.serverTimestamp()
            val batch = db.batch()
            val groupRef = db.collection(COL_GROUPS).document(groupId)
            batch.update(
                groupRef.collection(SUB_MESSAGES).document(messageId),
                mapOf("text" to clean, "edited" to true, "updatedAt" to now),
            )
            if (isLatest) {
                batch.update(groupRef, mapOf("lastMessageText" to clean.take(400), "updatedAt" to now))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun unsendGroupMessage(
        groupId: String,
        messageId: String,
        isLatest: Boolean,
    ): Result<Unit> {
        val path = "$COL_GROUPS/$groupId/$SUB_MESSAGES/$messageId"
        return try {
            val now = FieldValue.serverTimestamp()
            val batch = db.batch()
            val groupRef = db.collection(COL_GROUPS).document(groupId)
            batch.update(
                groupRef.collection(SUB_MESSAGES).document(messageId),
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
                    groupRef,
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

    suspend fun toggleGroupReaction(
        groupId: String,
        messageId: String,
        currentReactions: Map<String, String>,
        myUid: String,
        emoji: String,
    ): Result<Unit> {
        val path = "$COL_GROUPS/$groupId/$SUB_MESSAGES/$messageId"
        return try {
            val updated = currentReactions.toMutableMap()
            if (updated[myUid] == emoji) updated.remove(myUid) else updated[myUid] = emoji
            db.collection(COL_GROUPS).document(groupId)
                .collection(SUB_MESSAGES).document(messageId)
                .update(mapOf("reactions" to updated, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun markGroupRead(groupId: String, myUid: String) {
        try {
            db.collection(COL_GROUPS).document(groupId)
                .update(mapOf("unreadBy.$myUid" to 0L, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: FirebaseFirestoreException) {
        } catch (_: Exception) {
        }
    }

    // --- Helpers ---

    private fun ChatMessage.replySnippet(): String = when {
        deleted -> "Unsent message"
        text.isNotBlank() -> text
        messageType == MessageType.IMAGE -> "Photo"
        messageType == MessageType.VIDEO -> "Video"
        messageType == MessageType.VOICE -> "Voice message"
        messageType == MessageType.FILE -> fileName ?: "File"
        else -> "Message"
    }.take(200)

    private fun DocumentSnapshot.toGroupChat(): GroupChat = GroupChat(
        id = id,
        name = getString("name").orEmpty(),
        description = getString("description").orEmpty(),
        photoData = getString("photoData"),
        creatorUid = getString("creatorUid").orEmpty(),
        adminUids = (get("adminUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
        memberUids = (get("memberUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
        lastMessageText = getString("lastMessageText").orEmpty(),
        lastMessageType = getString("lastMessageType") ?: MessageType.TEXT,
        lastSenderUid = getString("lastSenderUid").orEmpty(),
        lastSenderName = getString("lastSenderName"),
        lastMessageAt = getTimestamp("lastMessageAt", ServerTimestampBehavior.ESTIMATE),
        unreadBy = (get("unreadBy") as? Map<*, *>)?.entries?.mapNotNull { (k, v) ->
            val key = k as? String ?: return@mapNotNull null
            key to ((v as? Number)?.toLong() ?: 0L)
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

    private fun DocumentSnapshot.toChatMessage(): ChatMessage = ChatMessage(
        id = id,
        conversationId = getString("conversationId").orEmpty(),
        memberUids = (get("memberUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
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
        reactions = (get("reactions") as? Map<*, *>)?.entries?.mapNotNull { (k, v) ->
            val key = k as? String ?: return@mapNotNull null
            val value = v as? String ?: return@mapNotNull null
            key to value
        }?.toMap().orEmpty(),
        deliveredTo = (get("deliveredTo") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
        seenBy = (get("seenBy") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
        createdAt = getTimestamp("createdAt", ServerTimestampBehavior.ESTIMATE),
        updatedAt = getTimestamp("updatedAt", ServerTimestampBehavior.ESTIMATE),
        isPending = metadata.hasPendingWrites(),
    )
}
