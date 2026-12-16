package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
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

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

sealed interface GoogleSignInOutcome {
    data class Success(val user: FirebaseUser) : GoogleSignInOutcome
    data object Cancelled : GoogleSignInOutcome
    data class Failure(val message: String) : GoogleSignInOutcome
}

object GoogleAuthHelper {
    private const val TAG = "Auth"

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
        val activity = context.findActivity()
            ?: return GoogleSignInOutcome.Failure("Unable to open sign-in from this screen.")
        val clientId = context.getString(R.string.default_web_client_id).trim()
        if (clientId.isEmpty()) {
            return GoogleSignInOutcome.Failure("Google Sign-In client ID is missing.")
        }

        return try {
            val credentialManager = CredentialManager.create(activity)
            val option = GetSignInWithGoogleOption.Builder(clientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val response = credentialManager.getCredential(activity, request)
            val user = exchangeGoogleCredential(response.credential)
                ?: return GoogleSignInOutcome.Failure("Could not verify Google account credentials.")
            GoogleSignInOutcome.Success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google sign-in cancelled by user", e)
            GoogleSignInOutcome.Cancelled
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google accounts available on device", e)
            GoogleSignInOutcome.Failure("No Google account found. Add one in device settings and retry.")
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Google sign-in credential error", e)
            GoogleSignInOutcome.Failure(e.errorMessage?.toString() ?: "Google sign-in failed. Please try again.")
        } catch (e: Exception) {
            Log.e(TAG, "Firebase Google sign-in failed", e)
            GoogleSignInOutcome.Failure(e.message ?: "Sign-in failed. Please try again.")
        }
    }

    private suspend fun exchangeGoogleCredential(credential: androidx.credentials.Credential): FirebaseUser? {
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
