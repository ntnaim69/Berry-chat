package com.example.admin.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

sealed interface AdminSignInOutcome {
    data class Success(val user: FirebaseUser) : AdminSignInOutcome
    data object Cancelled : AdminSignInOutcome
    data class Failure(
        val message: String,
        val signingSha1: String? = null,
        val isConfigIssue: Boolean = false,
    ) : AdminSignInOutcome
}

object AdminGoogleAuthHelper {
    private const val TAG = "AdminAuth"

    fun resolveWebClientId(context: Context): String? {
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (resId == 0) return null
        return runCatching { context.getString(resId).trim() }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    fun isFirebaseConfigured(context: Context): Boolean {
        return runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false) &&
            resolveWebClientId(context) != null
    }

    fun getSigningSha1(context: Context): String? = runCatching {
        val pm = context.packageManager
        val pkg = context.packageName
        val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo ?: return null
            val sigs = if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
            sigs.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES)
            @Suppress("DEPRECATION")
            info.signatures?.firstOrNull()?.toByteArray()
        }
        val bytes = certBytes ?: return null
        val digest = MessageDigest.getInstance("SHA-1").digest(bytes)
        digest.joinToString(":") { "%02X".format(it) }
    }.getOrNull()

    suspend fun onGoogleSignInClicked(context: Context): AdminSignInOutcome {
        val activity = context.findActivity()
            ?: return AdminSignInOutcome.Failure("Unable to open Google sign-in from this screen.")
        val clientId = resolveWebClientId(context)
            ?: return AdminSignInOutcome.Failure(
                message = "Firebase google-services.json for Berry Admin is missing in this build.",
                signingSha1 = getSigningSha1(context),
                isConfigIssue = true,
            )

        val credentialManager = CredentialManager.create(activity)
        return try {
            val credential = requestGoogleCredential(credentialManager, activity, clientId)
            val user = exchangeGoogleCredential(credential)
                ?: return AdminSignInOutcome.Failure("Could not verify Google account credentials.")
            AdminSignInOutcome.Success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            val raw = listOfNotNull(e.errorMessage?.toString(), e.message)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .joinToString(" | ")
            Log.w(TAG, "Admin Google sign-in cancelled/closed: $raw", e)
            val suffix = if (raw.isNotBlank()) " ($raw)" else ""
            AdminSignInOutcome.Failure(
                message = "Sign-in closed before finishing$suffix. If you tapped an account and it returned here, copy this APK's SHA-1 below and add it in Firebase Console → Berry Admin → Add fingerprint.",
                signingSha1 = getSigningSha1(context),
                isConfigIssue = true,
            )
        } catch (e: NoCredentialException) {
            val raw = e.errorMessage?.toString()?.trim().orEmpty()
            val configLike = looksLikeShaOrConfigError(raw)
            AdminSignInOutcome.Failure(
                message = if (configLike) {
                    "Register Berry Admin's SHA-1 below in Firebase Console → Add fingerprint, wait 1 minute, and retry.\n($raw)"
                } else {
                    "No Gmail credential returned${if (raw.isNotBlank()) " ($raw)" else ""}. Add your admin Gmail account in phone Settings and verify SHA-1 below in Firebase Console."
                },
                signingSha1 = getSigningSha1(context),
                isConfigIssue = configLike,
            )
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Admin Google sign-in credential error", e)
            classifyCredentialError(context, e)
        } catch (e: Exception) {
            Log.e(TAG, "Admin Firebase sign-in failed", e)
            val raw = e.message.orEmpty()
            val configLike = looksLikeShaOrConfigError(raw)
            AdminSignInOutcome.Failure(
                message = if (configLike) {
                    "This Admin APK's SHA-1 is not registered in Firebase Console yet. Copy the SHA-1 below and add it under Project settings → Your apps → Berry Admin."
                } else {
                    raw.ifBlank { "Sign-in failed. Check your internet connection and try again." }
                },
                signingSha1 = if (configLike) getSigningSha1(context) else null,
                isConfigIssue = configLike,
            )
        }
    }

    private suspend fun requestGoogleCredential(
        credentialManager: CredentialManager,
        activity: Activity,
        clientId: String,
    ): Credential {
        return try {
            val buttonOption = GetSignInWithGoogleOption.Builder(clientId).build()
            val primaryRequest = GetCredentialRequest.Builder()
                .addCredentialOption(buttonOption)
                .build()
            credentialManager.getCredential(activity, primaryRequest).credential
        } catch (e: NoCredentialException) {
            val raw = listOfNotNull(e.errorMessage?.toString(), e.message).joinToString(" | ")
            if (looksLikeShaOrConfigError(raw)) throw e
            val idOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(false)
                .build()
            val fallbackRequest = GetCredentialRequest.Builder()
                .addCredentialOption(idOption)
                .build()
            credentialManager.getCredential(activity, fallbackRequest).credential
        }
    }

    private fun classifyCredentialError(
        context: Context,
        error: GetCredentialException,
    ): AdminSignInOutcome.Failure {
        val combined = listOfNotNull(error.errorMessage?.toString(), error.message, error.type)
            .joinToString(" | ")
        val isConfig = looksLikeShaOrConfigError(combined)
        val isNetwork = combined.contains("network", ignoreCase = true) ||
            combined.contains("timeout", ignoreCase = true) ||
            combined.contains("7:")

        val message = when {
            isConfig -> "Register Berry Admin (${context.packageName}) and its SHA-1 below in Firebase Console → Project settings → Your apps, then retry."
            isNetwork -> "Network error while contacting Google. Check your internet and try again."
            else -> error.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                ?: "Google sign-in failed. Ensure Google Play services is updated and try again."
        }
        return AdminSignInOutcome.Failure(
            message = message,
            signingSha1 = if (isConfig) getSigningSha1(context) else null,
            isConfigIssue = isConfig,
        )
    }

    private fun looksLikeShaOrConfigError(raw: String): Boolean {
        val lower = raw.lowercase()
        return lower.contains("28444") ||
            lower.contains("28442") ||
            lower.contains("28436") ||
            lower.contains("12500") ||
            lower.contains("12501") ||
            lower.contains("developer console") ||
            lower.contains("developer_error") ||
            lower.contains("reauth failed") ||
            lower.contains("cannot find a matching credential") ||
            lower.contains("caller is not authorized") ||
            lower.contains("not whitelisted") ||
            lower.contains("sha-1") ||
            lower.contains("sha1") ||
            lower.contains("misconfigured") ||
            lower.contains("[10]") ||
            lower.contains("[16]") ||
            lower.contains("16:") ||
            lower.contains("status code: 10")
    }

    private suspend fun exchangeGoogleCredential(credential: Credential): FirebaseUser? {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
            val firebaseCred = GoogleAuthProvider.getCredential(googleIdToken, null)
            val result = Firebase.auth.signInWithCredential(firebaseCred).await()
            return result.user
        }
        return null
    }

    suspend fun signOutGoogle(context: Context) {
        withContext(NonCancellable) {
            runCatching { Firebase.auth.signOut() }
                .onFailure { Log.w(TAG, "Firebase signOut warning", it) }
            runCatching {
                CredentialManager.create(context.applicationContext)
                    .clearCredentialState(ClearCredentialStateRequest())
            }.onFailure { Log.w(TAG, "ClearCredentialState warning", it) }
        }
    }
}
