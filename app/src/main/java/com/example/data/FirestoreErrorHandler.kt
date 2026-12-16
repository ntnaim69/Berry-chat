package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val wire: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?,
): String {
    val user = runCatching { Firebase.auth.currentUser }.getOrNull()
    val payload = runCatching {
        val providerArray = JSONArray()
        user?.providerData?.forEach { info ->
            providerArray.put(
                JSONObject().apply {
                    put("providerId", info.providerId)
                    put("displayName", info.displayName ?: JSONObject.NULL)
                    put("email", info.email ?: JSONObject.NULL)
                },
            )
        }
        val authInfo = JSONObject().apply {
            put("userId", user?.uid ?: JSONObject.NULL)
            put("email", user?.email ?: JSONObject.NULL)
            put("emailVerified", user?.isEmailVerified ?: false)
            put("providerInfo", providerArray)
        }
        JSONObject().apply {
            put("error", error.message ?: error.javaClass.simpleName)
            put("code", (error as? FirebaseFirestoreException)?.code?.name ?: JSONObject.NULL)
            put("operationType", operationType.wire)
            put("path", path ?: JSONObject.NULL)
            put("authInfo", authInfo)
        }.toString()
    }.getOrElse { error.message ?: "Firestore error" }

    Log.e("FirestoreError", payload, error)

    return when ((error as? FirebaseFirestoreException)?.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Permission denied. Please verify you are signed in and try again."
        FirebaseFirestoreException.Code.UNAVAILABLE ->
            "Service temporarily unavailable. Check your connection and retry."
        FirebaseFirestoreException.Code.NOT_FOUND ->
            "The requested record could not be found."
        FirebaseFirestoreException.Code.ALREADY_EXISTS ->
            "That item already exists. Please choose another."
        FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
            "Unable to complete request right now. Please refresh."
        else -> error.message?.takeIf { it.isNotBlank() } ?: "Something went wrong. Please try again."
    }
}
