package com.example.admin.model

import com.google.firebase.Timestamp

const val ADMIN_EMAIL = "ntnaim34@gmail.com"
const val BERRY_CHAT_PACKAGE = "com.aistudio.nexuspanel.kxqvzt"
const val BERRY_ADMIN_PACKAGE = "com.aistudio.nexuspanel.admin.kxqvzt"
const val FIREBASE_SETTINGS_URL =
    "https://console.firebase.google.com/project/gen-lang-client-0923745394/settings/general"
const val ADMIN_WEB_URL = "https://ntnaim69.github.io/Berry-chat/"

fun isAuthorizedAdmin(email: String?, isEmailVerified: Boolean): Boolean {
    return isEmailVerified && email?.trim()?.equals(ADMIN_EMAIL, ignoreCase = true) == true
}

sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data class Success<T>(val data: T) : LoadState<T>
    data class Error(val message: String) : LoadState<Nothing>
}

data class AdminAppConfig(
    val facebookUrl: String = "https://www.facebook.com/NAIM.ALWAYS.ON.FIRE",
    val instagramUrl: String = "https://www.instagram.com/naim2007nn",
    val tiktokUrl: String = "https://www.tiktok.com/@nobita_always_on_fire",
    val youtubeUrl: String = "https://youtube.com/@nobitaincomezone",
    val telegramUrl: String = "https://t.me/NAIM2007N",
    val whatsappNumber: String = "+8801710498589",
    val messengerUrl: String = "https://m.me/NAIM10N",
    val apkDownloadUrl: String = "",
    val announcement: String = "",
    val updatedAt: Timestamp? = null,
    val existsInCloud: Boolean = false,
) {
    companion object {
        val Default = AdminAppConfig()
    }
}

data class AdminUserProfile(
    val uid: String = "",
    val fullName: String = "",
    val fullNameLower: String = "",
    val username: String = "",
    val bio: String = "",
    val photoData: String? = null,
    val online: Boolean = false,
    val lastSeen: Timestamp? = null,
    val showOnlineStatus: Boolean = true,
    val discoverable: Boolean = true,
    val banned: Boolean = false,
    val banReason: String? = null,
)

enum class AdminTab(val label: String) {
    Overview("Overview"),
    Config("Config"),
    Users("Users"),
    Account("Account"),
}

enum class UserFilter(val label: String) {
    All("All"),
    Online("Online"),
    Visible("Visible"),
    Hidden("Hidden"),
    Banned("Banned"),
}

private val HTTPS_REGEX = Regex("^https://[^\\s]+$")

fun normalizeHttpsOrEmpty(raw: String): Result<String> {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return Result.success("")
    if (trimmed.length > 300) return Result.failure(IllegalArgumentException("Must be 300 characters or fewer."))
    if (!HTTPS_REGEX.matches(trimmed)) {
        return Result.failure(IllegalArgumentException("Must start with https:// (no spaces)."))
    }
    return Result.success(trimmed)
}
