package com.fajrchampions.notifications

import com.fajrchampions.data.repository.FajrRepository
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.random.Random

class FajrFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        serviceScope.launch {
            runCatching {
                FajrRepository().updateMyPreferences(fcmToken = token)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title
            ?: message.data["title"]
            ?: "Al-Fajr Squad"
        val body = message.notification?.body
            ?: message.data["body"]
            ?: return

        NotificationHelper.showNotification(
            context = applicationContext,
            title = title,
            body = body,
            notificationId = Random.nextInt(1000, Int.MAX_VALUE)
        )
    }
}
