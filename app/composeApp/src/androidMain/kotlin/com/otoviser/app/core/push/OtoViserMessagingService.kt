package com.otoviser.app.core.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.otoviser.app.MainActivity
import com.otoviser.app.OtoViserApplication
import com.otoviser.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Receives pushes. In the background Android shows them itself (on [CHANNEL_ID]); while the app is open this class
 * shows them, so they are not lost. A new token is sent to the backend if someone is signed in.
 */
class OtoViserMessagingService : FirebaseMessagingService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        val container = (application as OtoViserApplication).container
        if (container.sessionManager.accessToken != null) {
            scope.launch { container.pushRegistrar.register(token) }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val notification = message.notification ?: return
        show(this, notification.title.orEmpty(), notification.body.orEmpty(), message.data["bookingId"]?.toLongOrNull(),
            message.data["campaignId"]?.toLongOrNull(), message.data["tagMessageId"]?.toLongOrNull())
    }

    companion object {
        const val CHANNEL_ID = "otoviser"
        const val EXTRA_BOOKING_ID = "bookingId"
        const val EXTRA_CAMPAIGN_ID = "campaignId"
        const val EXTRA_TAG_MESSAGE_ID = "tagMessageId"

        fun createChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(CHANNEL_ID, "Randevu ve mesajlar", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Randevu durumları, hatırlatmalar ve mesajlar"
                }
                context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
            }
        }

        private fun show(context: Context, title: String, body: String, bookingId: Long?, campaignId: Long?, tagMessageId: Long? = null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                bookingId?.let { putExtra(EXTRA_BOOKING_ID, it.toString()) }
                campaignId?.let { putExtra(EXTRA_CAMPAIGN_ID, it.toString()) }
                tagMessageId?.let { putExtra(EXTRA_TAG_MESSAGE_ID, it.toString()) }
            }
            val pending = PendingIntent.getActivity(
                context, (bookingId ?: campaignId?.let { -it } ?: tagMessageId?.let { 1_000_000 + it } ?: 0L).toInt(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setContentIntent(pending)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()
            NotificationManagerCompat.from(context).notify(System.currentTimeMillis().toInt(), notification)
        }
    }
}
