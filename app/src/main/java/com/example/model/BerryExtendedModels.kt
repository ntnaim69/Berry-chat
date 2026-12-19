package com.example.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

object ChatThemeId {
    const val CLASSIC = "CLASSIC"
    const val VIOLET = "VIOLET"
    const val ROSE = "ROSE"
    const val EMERALD = "EMERALD"
    const val SUNSET = "SUNSET"
    const val OCEAN = "OCEAN"
    const val CRIMSON = "CRIMSON"
    const val MIDNIGHT = "MIDNIGHT"
}

data class ChatThemePreset(
    val id: String,
    val label: String,
    val startColor: Color,
    val endColor: Color,
    val accentColor: Color,
)

val ChatThemes: List<ChatThemePreset> = listOf(
    ChatThemePreset(
        id = ChatThemeId.CLASSIC,
        label = "Berry",
        startColor = Color(0xFF0084FF),
        endColor = Color(0xFF00C6FF),
        accentColor = Color(0xFF0084FF),
    ),
    ChatThemePreset(
        id = ChatThemeId.VIOLET,
        label = "Violet",
        startColor = Color(0xFF6D28D9),
        endColor = Color(0xFFA855F7),
        accentColor = Color(0xFF8B5CF6),
    ),
    ChatThemePreset(
        id = ChatThemeId.ROSE,
        label = "Rose",
        startColor = Color(0xFFE11D48),
        endColor = Color(0xFFFB7185),
        accentColor = Color(0xFFF43F5E),
    ),
    ChatThemePreset(
        id = ChatThemeId.EMERALD,
        label = "Emerald",
        startColor = Color(0xFF059669),
        endColor = Color(0xFF34D399),
        accentColor = Color(0xFF10B981),
    ),
    ChatThemePreset(
        id = ChatThemeId.SUNSET,
        label = "Sunset",
        startColor = Color(0xFFEA580C),
        endColor = Color(0xFFF59E0B),
        accentColor = Color(0xFFF97316),
    ),
    ChatThemePreset(
        id = ChatThemeId.OCEAN,
        label = "Ocean",
        startColor = Color(0xFF0284C7),
        endColor = Color(0xFF06B6D4),
        accentColor = Color(0xFF0EA5E9),
    ),
    ChatThemePreset(
        id = ChatThemeId.CRIMSON,
        label = "Crimson",
        startColor = Color(0xFF991B1B),
        endColor = Color(0xFFEF4444),
        accentColor = Color(0xFFDC2626),
    ),
    ChatThemePreset(
        id = ChatThemeId.MIDNIGHT,
        label = "Midnight",
        startColor = Color(0xFF1E3A8A),
        endColor = Color(0xFF3B82F6),
        accentColor = Color(0xFF2563EB),
    ),
)

fun chatThemeById(id: String?): ChatThemePreset =
    ChatThemes.firstOrNull { it.id == id } ?: ChatThemes.first()

object ChatWallpaperId {
    const val DEFAULT = "DEFAULT"
    const val MIDNIGHT_STARS = "MIDNIGHT_STARS"
    const val OCEAN_DEPTH = "OCEAN_DEPTH"
    const val AURORA = "AURORA"
    const val ROSE_DUSK = "ROSE_DUSK"
    const val FOREST_MIST = "FOREST_MIST"
    const val WARM_SAND = "WARM_SAND"
    const val AMOLED = "AMOLED"
    const val ANIME_SAKURA = "ANIME_SAKURA"
    const val ANIME_CYBER = "ANIME_CYBER"
    const val ANIME_STARLIGHT = "ANIME_STARLIGHT"
    const val ANIME_SUNSET = "ANIME_SUNSET"
    const val ANIME_SPIRIT = "ANIME_SPIRIT"
    const val CUSTOM = "CUSTOM"

    fun isAnime(id: String?): Boolean = id == ANIME_SAKURA ||
        id == ANIME_CYBER ||
        id == ANIME_STARLIGHT ||
        id == ANIME_SUNSET ||
        id == ANIME_SPIRIT
}

data class ChatWallpaperPreset(
    val id: String,
    val label: String,
    val colors: List<Color>,
    val isDark: Boolean,
    val isAnimated: Boolean = false,
)

val ChatWallpapers: List<ChatWallpaperPreset> = listOf(
    ChatWallpaperPreset(
        id = ChatWallpaperId.DEFAULT,
        label = "Default",
        colors = listOf(Color(0xFFF4F7FB), Color(0xFFEAF1FB)),
        isDark = false,
    ),
    ChatWallpaperPreset(
        id = ChatWallpaperId.ANIME_SAKURA,
        label = "Sakura ✨",
        colors = listOf(Color(0xFF1E1336), Color(0xFF4A204E), Color(0xFF8C3B69)),
        isDark = true,
        isAnimated = true,
    ),
    ChatWallpaperPreset(
        id = ChatWallpaperId.ANIME_CYBER,
        label = "Tokyo Neon",
        colors = listOf(Color(0xFF07071E), Color(0xFF1B0F47), Color(0xFF092A4A)),
        isDark = true,
        isAnimated = true,
    ),
    ChatWallpaperPreset(
        id = ChatWallpaperId.ANIME_STARLIGHT,
        label = "Moonlit",
        colors = listOf(Color(0xFF04091E), Color(0xFF0F2152), Color(0xFF1A3A73)),
        isDark = true,
        isAnimated = true,
    ),
    ChatWallpaperPreset(
        id = ChatWallpaperId.ANIME_SUNSET,
        label = "Sky Dusk",
        colors = listOf(Color(0xFF28123D), Color(0xFF8A2F5A), Color(0xFFE07A47)),
        isDark = true,
        isAnimated = true,
    ),
    ChatWallpaperPreset(
        id = ChatWallpaperId.ANIME_SPIRIT,
        label = "Spirit",
        colors = listOf(Color(0xFF041A24), Color(0xFF0B3B4C), Color(0xFF146166)),
        isDark = true,
        isAnimated = true,
    ),
    ChatWallpaperPreset(
        id = ChatWallpaperId.MIDNIGHT_STARS,
        label = "Midnight",
        colors = listOf(Color(0xFF050B1A), Color(0xFF0F1D3D), Color(0xFF081226)),
        isDark = true,
    ),
    ChatWallpaperPreset(
        id = ChatWallpaperId.OCEAN_DEPTH,
        label = "Ocean",
        colors = listOf(Color(0xFF061E33), Color(0xFF0B3B5B), Color(0xFF08273D)),
        isDark = true,
    ),
    ChatWallpaperPreset(
        id = ChatWallpaperId.AURORA,
        label = "Aurora",
        colors = listOf(Color(0xFF09122C), Color(0xFF221A4C), Color(0xFF0B3340)),
        isDark = true,
    ),
    ChatWallpaperPreset(
        id = ChatWallpaperId.ROSE_DUSK,
        label = "Rose Dusk",
        colors = listOf(Color(0xFF2B1024), Color(0xFF4A1838), Color(0xFF1F0C1B)),
        isDark = true,
    ),
    ChatWallpaperPreset(
        id = ChatWallpaperId.FOREST_MIST,
        label = "Forest",
        colors = listOf(Color(0xFF081E17), Color(0xFF0F382B), Color(0xFF061611)),
        isDark = true,
    ),
    ChatWallpaperPreset(
        id = ChatWallpaperId.WARM_SAND,
        label = "Warm Sand",
        colors = listOf(Color(0xFFFBF3E4), Color(0xFFF3E2C7), Color(0xFFEED6B3)),
        isDark = false,
    ),
    ChatWallpaperPreset(
        id = ChatWallpaperId.AMOLED,
        label = "AMOLED",
        colors = listOf(Color(0xFF000000), Color(0xFF05070B)),
        isDark = true,
    ),
)

fun chatWallpaperById(id: String?): ChatWallpaperPreset =
    ChatWallpapers.firstOrNull { it.id == id } ?: ChatWallpapers.first()

object ProfileCoverId {
    const val DEFAULT = "DEFAULT"
    const val AURORA = "AURORA"
    const val OCEAN_GLOW = "OCEAN_GLOW"
    const val SUNSET_NEBULA = "SUNSET_NEBULA"
    const val VIOLET_COSMOS = "VIOLET_COSMOS"
    const val EMERALD_NIGHT = "EMERALD_NIGHT"
    const val ROSE_DUSK = "ROSE_DUSK"
    const val MIDNIGHT_GOLD = "MIDNIGHT_GOLD"
    const val CUSTOM = "CUSTOM"
}

data class ProfileCoverPreset(
    val id: String,
    val label: String,
    val colors: List<Color>,
)

val ProfileCovers: List<ProfileCoverPreset> = listOf(
    ProfileCoverPreset(
        id = ProfileCoverId.DEFAULT,
        label = "Starry Moon",
        colors = listOf(Color(0xFF04102B), Color(0xFF0B2F70), Color(0xFF195CC8)),
    ),
    ProfileCoverPreset(
        id = ProfileCoverId.AURORA,
        label = "Aurora",
        colors = listOf(Color(0xFF071B36), Color(0xFF0E6C8F), Color(0xFF39C6B8)),
    ),
    ProfileCoverPreset(
        id = ProfileCoverId.OCEAN_GLOW,
        label = "Ocean Glow",
        colors = listOf(Color(0xFF03152E), Color(0xFF0260A8), Color(0xFF06B6D4)),
    ),
    ProfileCoverPreset(
        id = ProfileCoverId.SUNSET_NEBULA,
        label = "Sunset",
        colors = listOf(Color(0xFF2B1037), Color(0xFFB83B5E), Color(0xFFF08A5D)),
    ),
    ProfileCoverPreset(
        id = ProfileCoverId.VIOLET_COSMOS,
        label = "Cosmos",
        colors = listOf(Color(0xFF0F0B2E), Color(0xFF4C1D95), Color(0xFF9333EA)),
    ),
    ProfileCoverPreset(
        id = ProfileCoverId.EMERALD_NIGHT,
        label = "Emerald",
        colors = listOf(Color(0xFF051C16), Color(0xFF047857), Color(0xFF34D399)),
    ),
    ProfileCoverPreset(
        id = ProfileCoverId.ROSE_DUSK,
        label = "Rose Dusk",
        colors = listOf(Color(0xFF24091B), Color(0xFF9D174D), Color(0xFFFB7185)),
    ),
    ProfileCoverPreset(
        id = ProfileCoverId.MIDNIGHT_GOLD,
        label = "Gold Night",
        colors = listOf(Color(0xFF071026), Color(0xFF1E3A8A), Color(0xFFD97706)),
    ),
)

fun profileCoverById(id: String?): ProfileCoverPreset =
    ProfileCovers.firstOrNull { it.id == id } ?: ProfileCovers.first()

object FriendStatus {
    const val PENDING = "PENDING"
    const val ACCEPTED = "ACCEPTED"
}

enum class FriendRelation {
    NONE,
    INCOMING,
    OUTGOING,
    FRIENDS,
}

@Keep
@IgnoreExtraProperties
data class FriendRequest(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val fromUid: String = "",
    val toUid: String = "",
    val status: String = FriendStatus.PENDING,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun otherUid(myUid: String): String =
        memberUids.firstOrNull { it != myUid }.orEmpty()
}

@Keep
@IgnoreExtraProperties
data class UserNote(
    @DocumentId val uid: String = "",
    val text: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun isActive(nowMs: Long = System.currentTimeMillis()): Boolean {
        val stamp = (updatedAt ?: createdAt)?.toDate()?.time ?: nowMs
        return text.isNotBlank() && (nowMs - stamp) < NOTE_TTL_MS
    }

    companion object {
        const val NOTE_TTL_MS = 24L * 60L * 60L * 1000L
        const val MAX_NOTE_LENGTH = 60
    }
}

@Keep
@IgnoreExtraProperties
data class GroupChat(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val photoData: String? = null,
    val creatorUid: String = "",
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val lastMessageText: String = "",
    val lastMessageType: String = MessageType.TEXT,
    val lastSenderUid: String = "",
    val lastSenderName: String? = null,
    val lastMessageAt: Timestamp? = null,
    val unreadBy: Map<String, Long> = emptyMap(),
    val themeId: String = ChatThemeId.CLASSIC,
    val wallpaperId: String = ChatWallpaperId.DEFAULT,
    val wallpaperData: String? = null,
    val nicknames: Map<String, String> = emptyMap(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun unreadCountFor(uid: String): Long = unreadBy[uid] ?: 0L

    fun isAdmin(uid: String): Boolean = uid == creatorUid || uid in adminUids

    fun displayNameFor(uid: String, fallback: String): String =
        nicknames[uid]?.trim()?.takeIf { it.isNotEmpty() } ?: fallback
}

object CallType {
    const val AUDIO = "AUDIO"
    const val VIDEO = "VIDEO"
}

object CallStatus {
    const val RINGING = "RINGING"
    const val ACTIVE = "ACTIVE"
    const val ENDED = "ENDED"
    const val DECLINED = "DECLINED"
    const val MISSED = "MISSED"

    fun isTerminal(status: String): Boolean =
        status == ENDED || status == DECLINED || status == MISSED
}

@Keep
@IgnoreExtraProperties
data class CallSession(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val callerUid: String = "",
    val calleeUid: String = "",
    val callType: String = CallType.AUDIO,
    val status: String = CallStatus.RINGING,
    val offer: String? = null,
    val answer: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun peerUid(myUid: String): String = if (callerUid == myUid) calleeUid else callerUid
    fun isCaller(myUid: String): Boolean = callerUid == myUid
    fun isVideo(): Boolean = callType == CallType.VIDEO
}

data class IceCandidateDoc(
    val id: String = "",
    val memberUids: List<String> = emptyList(),
    val senderUid: String = "",
    val candidate: String = "",
    val sdpMid: String = "",
    val sdpMLineIndex: Int = 0,
)

@Keep
@IgnoreExtraProperties
data class AiChatMessage(
    @DocumentId val id: String = "",
    val role: String = "user",
    val text: String = "",
    val imageData: String? = null,
    val createdAt: Timestamp? = null,
)

data class EncodedVideo(
    val inlineBase64: String?,
    val chunks: List<String>,
    val thumbBase64: String,
    val mimeType: String,
    val fileName: String,
    val sizeBytes: Long,
    val durationSec: Int,
) {
    val chunkCount: Int get() = chunks.size
}

@Keep
@IgnoreExtraProperties
data class StoryItem(
    @DocumentId val id: String = "",
    val uid: String = "",
    val mediaType: String = "TEXT",
    val text: String = "",
    val imageData: String? = null,
    val bgPreset: String = "AURORA",
    val viewerUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun isActive(nowMs: Long = System.currentTimeMillis()): Boolean {
        val stamp = (createdAt ?: updatedAt)?.toDate()?.time ?: nowMs
        return (nowMs - stamp) < STORY_TTL_MS
    }

    companion object {
        const val STORY_TTL_MS = 24L * 60L * 60L * 1000L
        const val MEDIA_TEXT = "TEXT"
        const val MEDIA_IMAGE = "IMAGE"
    }
}

@Keep
@IgnoreExtraProperties
data class UserReport(
    @DocumentId val id: String = "",
    val reporterUid: String = "",
    val targetUid: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "OPEN",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LoginSession(
    @DocumentId val id: String = "",
    val deviceName: String = "",
    val platform: String = "Android",
    val revoked: Boolean = false,
    val lastActiveAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
)
