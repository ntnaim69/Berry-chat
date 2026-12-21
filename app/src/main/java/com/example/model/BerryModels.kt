package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val fullName: String = "",
    val fullNameLower: String = "",
    val username: String = "",
    val bio: String = "",
    val photoData: String? = null,
    val coverPreset: String? = null,
    val coverData: String? = null,
    val coverOffsetX: Float = 0f,
    val coverOffsetY: Float = 0f,
    val coverScale: Float = 1f,
    val online: Boolean = false,
    val lastSeen: Timestamp? = null,
    val showOnlineStatus: Boolean = true,
    val showLastSeen: Boolean = true,
    val profileVisibility: String = ProfileVisibility.EVERYONE,
    val discoverable: Boolean = true,
    val banned: Boolean = false,
    val banReason: String? = null,
    val bannedAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

object ProfileVisibility {
    const val EVERYONE = "EVERYONE"
    const val FRIENDS = "FRIENDS"
    const val NOBODY = "NOBODY"
}

@Keep
@IgnoreExtraProperties
data class PrivateUser(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val phone: String? = null,
    val notifyMessages: Boolean = true,
    val readReceipts: Boolean = true,
    val darkMode: Boolean = false,
    val rememberSession: Boolean = true,
    val blockedUids: List<String> = emptyList(),
    val fcmTokens: List<String> = emptyList(),
    val pinnedChatIds: List<String> = emptyList(),
    val archivedChatIds: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val lastMessageText: String = "",
    val lastMessageType: String = MessageType.TEXT,
    val lastSenderUid: String = "",
    val lastMessageAt: Timestamp? = null,
    val unreadBy: Map<String, Long> = emptyMap(),
    val typingBy: Map<String, Boolean> = emptyMap(),
    val blockedBy: Map<String, Boolean> = emptyMap(),
    val themeId: String = ChatThemeId.CLASSIC,
    val wallpaperId: String = ChatWallpaperId.DEFAULT,
    val wallpaperData: String? = null,
    val nicknames: Map<String, String> = emptyMap(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun partnerUid(myUid: String): String =
        memberUids.firstOrNull { it != myUid }.orEmpty()

    fun unreadCountFor(uid: String): Long = unreadBy[uid] ?: 0L

    fun partnerTyping(myUid: String): Boolean {
        val partner = partnerUid(myUid)
        return partner.isNotEmpty() && typingBy[partner] == true
    }

    fun blockedByUid(uid: String): Boolean = blockedBy[uid] == true

    fun displayNameFor(uid: String, fallback: String): String =
        nicknames[uid]?.trim()?.takeIf { it.isNotEmpty() } ?: fallback
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val memberUids: List<String> = emptyList(),
    val senderUid: String = "",
    val senderName: String? = null,
    val messageType: String = MessageType.TEXT,
    val text: String = "",
    val mediaData: String? = null,
    val mediaMime: String? = null,
    val fileName: String? = null,
    val fileSizeBytes: Long? = null,
    val voiceDurationSec: Int? = null,
    val thumbData: String? = null,
    val videoDurationSec: Int? = null,
    val chunkCount: Int = 0,
    val replyToId: String? = null,
    val replyToText: String? = null,
    val replyToSender: String? = null,
    val forwarded: Boolean = false,
    val edited: Boolean = false,
    val deleted: Boolean = false,
    val reactions: Map<String, String> = emptyMap(),
    val deliveredTo: List<String> = emptyList(),
    val seenBy: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
    val isPending: Boolean = false,
)

object MessageType {
    const val TEXT = "TEXT"
    const val IMAGE = "IMAGE"
    const val VIDEO = "VIDEO"
    const val VOICE = "VOICE"
    const val FILE = "FILE"
    const val DELETED = "DELETED"
    const val CALL = "CALL"
}

data class ChatListItem(
    val conversation: Conversation,
    val partner: PublicProfile?,
    val partnerUid: String,
)

data class PendingSignUpDraft(
    val fullName: String = "",
    val username: String = "",
    val phone: String = "",
    val bio: String = "",
    val photoData: String? = null,
)

data class LocalPrefs(
    val darkMode: Boolean = false,
    val rememberSession: Boolean = true,
    val notifPrompted: Boolean = false,
    val sessionId: String = "",
)

data class EncodedMedia(
    val base64: String,
    val mimeType: String,
    val fileName: String,
    val sizeBytes: Long,
)

sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data class Success<T>(val data: T) : LoadState<T>
    data class Error(val message: String) : LoadState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class AppConfig(
    @DocumentId val id: String = "public",
    val facebookUrl: String = DEFAULT_FACEBOOK_URL,
    val instagramUrl: String = DEFAULT_INSTAGRAM_URL,
    val tiktokUrl: String = DEFAULT_TIKTOK_URL,
    val youtubeUrl: String = DEFAULT_YOUTUBE_URL,
    val telegramUrl: String = DEFAULT_TELEGRAM_URL,
    val whatsappNumber: String = DEFAULT_WHATSAPP_NUMBER,
    val messengerUrl: String = DEFAULT_MESSENGER_URL,
    val apkDownloadUrl: String = "",
    val announcement: String = "",
    val updatedBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    companion object {
        const val DEFAULT_FACEBOOK_URL = "https://www.facebook.com/NAIM.ALWAYS.ON.FIRE"
        const val DEFAULT_INSTAGRAM_URL = "https://www.instagram.com/naim2007nn"
        const val DEFAULT_TIKTOK_URL = "https://www.tiktok.com/@nobita_always_on_fire"
        const val DEFAULT_YOUTUBE_URL = "https://youtube.com/@nobitaincomezone"
        const val DEFAULT_TELEGRAM_URL = "https://t.me/NAIM2007N"
        const val DEFAULT_WHATSAPP_NUMBER = "+8801710498589"
        const val DEFAULT_MESSENGER_URL = "https://m.me/NAIM10N"
        val Default = AppConfig()
    }
}

fun buildWhatsAppUrl(rawNumber: String): String {
    val digits = rawNumber.filter { it.isDigit() }
    return if (digits.length >= 6) "https://wa.me/$digits" else ""
}

sealed interface BerryRoute {
    data object ChatList : BerryRoute
    data class PrivateChat(val partnerUid: String) : BerryRoute
    data class GroupChat(val groupId: String) : BerryRoute
    data object NaimAi : BerryRoute
    data class UserProfile(val userUid: String, val startInEdit: Boolean = false) : BerryRoute
    data object Settings : BerryRoute
    data object Novels : BerryRoute
}

sealed interface AuthRoute {
    data object Login : AuthRoute
    data object SignUp : AuthRoute
}

data class UserActionTarget(
    val uid: String,
    val profile: PublicProfile?,
    val hasConversation: Boolean,
)

fun buildConversationId(uidA: String, uidB: String): String =
    listOf(uidA, uidB).sorted().joinToString("_")

private val HANDLE_REGEX = Regex("^[a-z0-9._]{3,24}$")

fun normalizeUsername(raw: String): String =
    raw.trim().removePrefix("@").lowercase()

fun isValidUsernameFormat(raw: String): Boolean =
    HANDLE_REGEX.matches(normalizeUsername(raw))

fun suggestUsername(displayName: String?, email: String?): String {
    val base = (email?.substringBefore("@") ?: displayName ?: "berry")
        .lowercase()
        .replace(Regex("[^a-z0-9._]"), "")
        .trim('.')
        .take(18)
    return if (base.length >= 3) base else "berry${(100..999).random()}"
}
