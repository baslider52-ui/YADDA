package com.example.notifications

import android.util.Log
import com.example.core.brand.TamiraBrandConfig
import com.example.data.model.NotificationCategory
import com.example.data.remote.TamiraRepository
import com.google.firebase.Firebase
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.google.firebase.messaging.messaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TamiraMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "FCM token refreshed")
        serviceScope.launch {
            runCatching {
                TamiraRepository(applicationContext).updateFcmToken(token)
                Firebase.messaging.subscribeToTopic(TamiraBrandConfig.FCM_UPDATES_TOPIC)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val type = data["type"].orEmpty()
        val isAppUpdate = type == "app_update" || message.from == "/topics/${TamiraBrandConfig.FCM_UPDATES_TOPIC}"

        val title = message.notification?.title
            ?: data["title"]
            ?: if (isAppUpdate) "Yeni YADDA Güncellemesi" else "YADDA Bildirimi"
        val body = message.notification?.body
            ?: data["body"]
            ?: if (isAppUpdate) "Yeni sürüm yayınlandı. Güncellemek için dokunun." else ""

        if (body.isBlank()) return

        val category = if (isAppUpdate) {
            NotificationCategory.APP_UPDATE
        } else {
            NotificationCategory.fromRaw(data["category"])
        }
        val relatedId = data["relatedItemId"].orEmpty()

        NotificationHelper.postLocalNotification(
            context = applicationContext,
            title = title,
            message = body,
            category = category,
            relatedItemId = relatedId,
            openUpdateDialog = isAppUpdate
        )

        val dedupeKey = data["dedupeKey"] ?: "fcm_${category.name}_${data["versionName"] ?: System.currentTimeMillis()}"
        serviceScope.launch {
            runCatching {
                TamiraRepository(applicationContext).saveNotificationIfNew(
                    title = title,
                    message = body,
                    category = category,
                    relatedItemId = relatedId,
                    dedupeKey = dedupeKey
                )
            }
        }
    }

    companion object {
        private const val TAG = "TamiraFCM"

        fun subscribeToUpdateTopic() {
            runCatching {
                Firebase.messaging.subscribeToTopic(TamiraBrandConfig.FCM_UPDATES_TOPIC)
                    .addOnFailureListener { e ->
                        Log.w(TAG, "Failed to subscribe to app_updates topic: ${e.message}")
                    }
            }
        }
    }
}
