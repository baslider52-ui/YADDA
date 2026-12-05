package com.example.notifications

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
import com.example.MainActivity
import com.example.R
import com.example.data.model.NotificationCategory

object NotificationHelper {
    const val CHANNEL_WARRANTY = "tamira_warranty"
    const val CHANNEL_SUBSCRIPTION = "tamira_subscription"
    const val CHANNEL_EXPIRY = "tamira_expiry"
    const val CHANNEL_UPDATES = "tamira_updates"

    const val EXTRA_NAV_CATEGORY = "extra_nav_category"
    const val EXTRA_NAV_ITEM_ID = "extra_nav_item_id"
    const val EXTRA_OPEN_UPDATE = "extra_open_update"

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channels = listOf(
            NotificationChannel(
                CHANNEL_WARRANTY,
                context.getString(R.string.channel_warranty_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Ürün garanti bitiş hatırlatıcıları"
            },
            NotificationChannel(
                CHANNEL_SUBSCRIPTION,
                context.getString(R.string.channel_subscription_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Yaklaşan abonelik ödeme uyarıları"
            },
            NotificationChannel(
                CHANNEL_EXPIRY,
                context.getString(R.string.channel_expiry_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Son kullanma tarihi yaklaşan veya dolan ürün uyarıları"
            },
            NotificationChannel(
                CHANNEL_UPDATES,
                context.getString(R.string.channel_updates_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Yeni YADDA sürüm bildirimleri"
            }
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun postLocalNotification(
        context: Context,
        title: String,
        message: String,
        category: NotificationCategory,
        relatedItemId: String,
        notificationId: Int = (category.name + relatedItemId + title).hashCode(),
        openUpdateDialog: Boolean = false
    ) {
        if (!hasNotificationPermission(context)) return
        createNotificationChannels(context)

        val channelId = when (category) {
            NotificationCategory.WARRANTY -> CHANNEL_WARRANTY
            NotificationCategory.SUBSCRIPTION -> CHANNEL_SUBSCRIPTION
            NotificationCategory.EXPIRY -> CHANNEL_EXPIRY
            NotificationCategory.APP_UPDATE -> CHANNEL_UPDATES
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NAV_CATEGORY, category.name)
            putExtra(EXTRA_NAV_ITEM_ID, relatedItemId)
            putExtra(EXTRA_OPEN_UPDATE, openUpdateDialog)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(
                if (category == NotificationCategory.EXPIRY) {
                    NotificationCompat.PRIORITY_HIGH
                } else {
                    NotificationCompat.PRIORITY_DEFAULT
                }
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
