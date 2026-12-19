package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Receives Firebase Cloud Messaging pushes so Berry Chat can deliver alerts
 * even while the app is backgrounded or closed (requires server-side FCM sender
 * configured in Firebase Cloud Functions or Firebase Console).
 */
class BerryMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = Firebase.auth.currentUser?.uid ?: return
        if (token.isBlank()) return
        serviceScope.launch {
            runCatching {
                BerryRepository.create(applicationContext).addFcmToken(uid, token)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val type = data["type"].orEmpty()

        when (type) {
            "CALL" -> {
                val callId = data["callId"].orEmpty()
                val callerName = data["callerName"] ?: message.notification?.title ?: "Berry Chat"
                val isVideo = data["callType"] == "VIDEO"
                if (callId.isNotBlank()) {
                    ChatNotificationHelper.showIncomingCallNotification(
                        context = applicationContext,
                        callId = callId,
                        callerName = callerName,
                        isVideo = isVideo,
                    )
                }
            }

            "GROUP" -> {
                val groupId = data["groupId"].orEmpty()
                val groupName = data["groupName"] ?: message.notification?.title ?: "Group Chat"
                val senderName = data["senderName"].orEmpty()
                val body = data["body"] ?: message.notification?.body ?: "New message"
                if (groupId.isNotBlank()) {
                    ChatNotificationHelper.showGroupMessageNotification(
                        context = applicationContext,
                        groupId = groupId,
                        groupName = groupName,
                        senderName = senderName,
                        preview = body,
                    )
                }
            }

            else -> {
                val partnerUid = data["partnerUid"].orEmpty()
                val convId = data["conversationId"].orEmpty().ifBlank { partnerUid.ifBlank { "berry_push" } }
                val title = data["senderName"] ?: message.notification?.title ?: "Berry Chat"
                val body = data["body"] ?: message.notification?.body ?: "New message"
                ChatNotificationHelper.showMessageNotification(
                    context = applicationContext,
                    conversationId = convId,
                    partnerUid = partnerUid,
                    senderName = title,
                    preview = body,
                )
            }
        }
    }
}
