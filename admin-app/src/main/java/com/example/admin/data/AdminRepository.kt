package com.example.admin.data

import android.content.Context
import android.util.Log
import com.example.admin.R
import com.example.admin.model.AdminAppConfig
import com.example.admin.model.AdminUserProfile
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class AdminRepository(private val db: FirebaseFirestore) {

    companion object {
        private const val TAG = "AdminRepo"
        private const val COL_PUBLIC = "publicProfiles"
        private const val COL_APP_CONFIG = "appConfig"
        private const val DOC_PUBLIC_CONFIG = "public"

        fun create(context: Context): AdminRepository {
            val databaseId = context.getString(R.string.firestore_database_id)
            return AdminRepository(FirebaseFirestore.getInstance(databaseId))
        }
    }

    fun observeAppConfig(): Flow<AdminAppConfig> = callbackFlow {
        val reg = db.collection(COL_APP_CONFIG).document(DOC_PUBLIC_CONFIG)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "observeAppConfig failed: ${error.code}", error)
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snap?.takeIf { it.exists() }?.toAdminAppConfig() ?: AdminAppConfig.Default)
            }
        awaitClose { reg.remove() }
    }

    suspend fun fetchAppConfig(): Result<AdminAppConfig> = runCatching {
        val snap = db.collection(COL_APP_CONFIG).document(DOC_PUBLIC_CONFIG).get().await()
        snap.takeIf { it.exists() }?.toAdminAppConfig() ?: AdminAppConfig.Default
    }.mapFailure()

    suspend fun saveAppConfig(adminUid: String, config: AdminAppConfig): Result<Unit> = runCatching {
        val ref = db.collection(COL_APP_CONFIG).document(DOC_PUBLIC_CONFIG)
        val snap = ref.get().await()
        val payload = hashMapOf<String, Any>(
            "facebookUrl" to config.facebookUrl.trim().take(300),
            "instagramUrl" to config.instagramUrl.trim().take(300),
            "tiktokUrl" to config.tiktokUrl.trim().take(300),
            "youtubeUrl" to config.youtubeUrl.trim().take(300),
            "telegramUrl" to config.telegramUrl.trim().take(300),
            "whatsappNumber" to config.whatsappNumber.trim().take(24),
            "messengerUrl" to config.messengerUrl.trim().take(300),
            "apkDownloadUrl" to config.apkDownloadUrl.trim().take(300),
            "announcement" to config.announcement.trim().take(240),
            "updatedBy" to adminUid,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (snap.exists()) {
            ref.update(payload).await()
        } else {
            payload["createdAt"] = FieldValue.serverTimestamp()
            ref.set(payload).await()
        }
        Unit
    }.mapFailure()

    suspend fun fetchUsers(): Result<List<AdminUserProfile>> = runCatching {
        // firestore.rules enforces request.query.limit <= 100 for admin list
        val snap = db.collection(COL_PUBLIC).limit(100).get().await()
        snap.documents
            .mapNotNull { it.toAdminUserProfile() }
            .sortedWith(
                compareByDescending<AdminUserProfile> { it.online }
                    .thenBy { it.fullNameLower.ifBlank { it.username } },
            )
    }.mapFailure()

    suspend fun setUserDiscoverable(uid: String, discoverable: Boolean): Result<Unit> = runCatching {
        db.collection(COL_PUBLIC).document(uid)
            .update(
                mapOf(
                    "discoverable" to discoverable,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            .await()
        Unit
    }.mapFailure()

    suspend fun setUserBanned(uid: String, banned: Boolean, reason: String?): Result<Unit> = runCatching {
        val updates = hashMapOf<String, Any>(
            "banned" to banned,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (banned) {
            updates["bannedAt"] = FieldValue.serverTimestamp()
            val cleanReason = reason?.trim()?.take(200).orEmpty()
            updates["banReason"] = cleanReason.ifEmpty { FieldValue.delete() }
        } else {
            updates["banReason"] = FieldValue.delete()
            updates["bannedAt"] = FieldValue.delete()
        }
        db.collection(COL_PUBLIC).document(uid).update(updates).await()
        Unit
    }.mapFailure()

    private fun DocumentSnapshot.toAdminAppConfig(): AdminAppConfig {
        val d = AdminAppConfig.Default
        return AdminAppConfig(
            facebookUrl = getString("facebookUrl") ?: d.facebookUrl,
            instagramUrl = getString("instagramUrl") ?: d.instagramUrl,
            tiktokUrl = getString("tiktokUrl") ?: d.tiktokUrl,
            youtubeUrl = getString("youtubeUrl") ?: d.youtubeUrl,
            telegramUrl = getString("telegramUrl") ?: d.telegramUrl,
            whatsappNumber = getString("whatsappNumber") ?: d.whatsappNumber,
            messengerUrl = getString("messengerUrl") ?: d.messengerUrl,
            apkDownloadUrl = getString("apkDownloadUrl") ?: d.apkDownloadUrl,
            announcement = getString("announcement") ?: d.announcement,
            updatedAt = getTimestamp("updatedAt", ServerTimestampBehavior.ESTIMATE),
            existsInCloud = true,
        )
    }

    private fun DocumentSnapshot.toAdminUserProfile(): AdminUserProfile? {
        val uid = getString("uid")?.takeIf { it.isNotBlank() } ?: id
        val fullName = getString("fullName").orEmpty()
        return AdminUserProfile(
            uid = uid,
            fullName = fullName.ifBlank { "Berry Member" },
            fullNameLower = getString("fullNameLower").orEmpty().ifBlank { fullName.lowercase() },
            username = getString("username").orEmpty(),
            bio = getString("bio").orEmpty(),
            photoData = getString("photoData"),
            online = getBoolean("online") ?: false,
            lastSeen = getTimestamp("lastSeen", ServerTimestampBehavior.ESTIMATE),
            showOnlineStatus = getBoolean("showOnlineStatus") ?: true,
            discoverable = getBoolean("discoverable") ?: true,
            banned = getBoolean("banned") ?: false,
            banReason = getString("banReason")?.takeIf { it.isNotBlank() },
        )
    }

    private fun <T> Result<T>.mapFailure(): Result<T> {
        val err = exceptionOrNull() ?: return this
        if (err is CancellationException) throw err
        Log.w(TAG, "Firestore operation failed", err)
        val friendly = when (err) {
            is FirebaseFirestoreException -> when (err.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "Permission denied. Make sure you are signed in with the verified admin Gmail account."
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    "Unable to reach Firebase. Check your internet connection and retry."
                else -> err.message ?: "Database error occurred."
            }
            else -> err.message ?: "Unexpected error occurred."
        }
        return Result.failure(IllegalStateException(friendly, err))
    }
}
