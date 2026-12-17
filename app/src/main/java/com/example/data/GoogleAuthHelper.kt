package com.example.data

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
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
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

sealed interface GoogleSignInOutcome {
    data class Success(val user: FirebaseUser) : GoogleSignInOutcome
    data object Cancelled : GoogleSignInOutcome
    data class Failure(
        val message: String,
        val signingSha1: String? = null,
        val isConfigIssue: Boolean = false,
    ) : GoogleSignInOutcome
}

object GoogleAuthHelper {
    private const val TAG = "Auth"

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

    suspend fun attemptAutoSignIn(context: Context): FirebaseUser? {
        val existing = Firebase.auth.currentUser
        if (existing != null) return existing
        val activity = context.findActivity() ?: return null
        val clientId = context.getString(R.string.default_web_client_id).trim()
        if (clientId.isEmpty()) return null

        return try {
            val credentialManager = CredentialManager.create(activity)
            val option = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val response = credentialManager.getCredential(activity, request)
            exchangeGoogleCredential(response.credential)
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.d(TAG, "No authorized Google account for silent sign-in")
            null
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Silent Google sign-in cancelled", e)
            null
        } catch (e: GetCredentialException) {
            Log.w(TAG, "Silent Google sign-in skipped: ${e.message}")
            null
        } catch (e: Exception) {
            Log.w(TAG, "Silent Google sign-in error: ${e.message}")
            null
        }
    }

    suspend fun onGoogleSignInClicked(context: Context): GoogleSignInOutcome {
        Firebase.auth.currentUser?.let { return GoogleSignInOutcome.Success(it) }

        val activity = context.findActivity()
            ?: return GoogleSignInOutcome.Failure("Unable to open Google sign-in from this screen.")
        val clientId = context.getString(R.string.default_web_client_id).trim()
        if (clientId.isEmpty()) {
            return GoogleSignInOutcome.Failure(
                message = "Google Sign-In configuration is missing in this build.",
                signingSha1 = getSigningSha1(context),
                isConfigIssue = true,
            )
        }

        val credentialManager = CredentialManager.create(activity)
        return try {
            val credential = requestGoogleCredential(credentialManager, activity, clientId)
            val user = exchangeGoogleCredential(credential)
                ?: return GoogleSignInOutcome.Failure("Could not verify Google account credentials.")
            GoogleSignInOutcome.Success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            val raw = listOfNotNull(e.errorMessage?.toString(), e.message)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .joinToString(" | ")
            Log.w(TAG, "Google sign-in cancelled/closed: $raw", e)
            val configLike = looksLikeShaOrConfigError(raw)
            val msg = if (configLike) {
                "Google Sign-In was rejected because this APK's SHA-1 is not registered in Firebase Console. Tap Copy SHA-1 below and add it under Project settings → Your apps → Add fingerprint.\n($raw)"
            } else {
                val suffix = if (raw.isNotBlank()) " ($raw)" else ""
                "Sign-in closed before finishing$suffix. If you tapped an account and it returned here, copy this APK's SHA-1 below and add it to Firebase Console → Add fingerprint, wait 1 minute, and retry."
            }
            GoogleSignInOutcome.Failure(
                message = msg,
                signingSha1 = getSigningSha1(context),
                isConfigIssue = true,
            )
        } catch (e: NoCredentialException) {
            val raw = e.errorMessage?.toString()?.trim().orEmpty()
            Log.w(TAG, "No Google accounts / credentials available: $raw", e)
            val configLike = looksLikeShaOrConfigError(raw)
            GoogleSignInOutcome.Failure(
                message = if (configLike) {
                    "Google Sign-In needs this APK's SHA-1 registered in Firebase Console. Copy the SHA-1 below and add it under Project settings → Your apps → Add fingerprint.\n($raw)"
                } else {
                    "No Google (Gmail) credential returned${if (raw.isNotBlank()) " ($raw)" else ""}. Make sure a Gmail account is added on this phone and this APK's SHA-1 is added in Firebase Console."
                },
                signingSha1 = getSigningSha1(context),
                isConfigIssue = configLike,
            )
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Google sign-in credential error", e)
            classifyCredentialError(context, e)
        } catch (e: Exception) {
            Log.e(TAG, "Firebase Google sign-in failed", e)
            val raw = e.message.orEmpty()
            val configLike = looksLikeShaOrConfigError(raw)
            GoogleSignInOutcome.Failure(
                message = if (configLike) {
                    "This APK's signing fingerprint (SHA-1) is not yet registered in Firebase Console. Copy the SHA-1 below and add it under Project settings → Your apps → Add fingerprint."
                } else {
                    raw.ifBlank { "Sign-in failed. Please check your internet and try again." }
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
    ): GoogleSignInOutcome.Failure {
        val combined = listOfNotNull(error.errorMessage?.toString(), error.message, error.type)
            .joinToString(" | ")
        val isConfig = looksLikeShaOrConfigError(combined)
        val isNetwork = combined.contains("network", ignoreCase = true) ||
            combined.contains("timeout", ignoreCase = true) ||
            combined.contains("7:")

        val message = when {
            isConfig -> "Google Sign-In needs this APK's SHA-1 registered in Firebase Console. Tap Copy SHA-1 below, open Firebase Console → Project settings → Your apps → Add fingerprint, save, and retry."
            isNetwork -> "Network error while contacting Google. Please check your internet connection and retry."
            else -> error.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                ?: "Google sign-in failed. Make sure Google Play services is up to date and try again."
        }
        return GoogleSignInOutcome.Failure(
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
