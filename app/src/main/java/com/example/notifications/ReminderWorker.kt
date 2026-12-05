package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.core.brand.TamiraBrandConfig
import com.example.core.data.PreferencesStore
import com.example.core.util.DateUtils
import com.example.data.model.NotificationCategory
import com.example.data.remote.TamiraRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = PreferencesStore(applicationContext)
        val config = prefs.loadReminderConfig()
        if (!config.notificationsEnabled) return Result.success()

        val isManualImmediate = inputData.getBoolean(KEY_IMMEDIATE, false)
        if (!isManualImmediate) {
            val nowCal = Calendar.getInstance(TimeZone.getTimeZone(TamiraBrandConfig.DEFAULT_TIMEZONE))
            val currentHour = nowCal.get(Calendar.HOUR_OF_DAY)
            // Respect user's preferred notification hour window (fire at or after preferred hour)
            if (currentHour < config.notificationHour) {
                return Result.success()
            }
        }

        val currentUser = Firebase.auth.currentUser
        val repo = if (currentUser != null) TamiraRepository(applicationContext) else null
        val nowMillis = System.currentTimeMillis()

        if (config.warrantyAlertsEnabled) {
            for (item in config.warranties) {
                val days = DateUtils.daysUntil(item.targetMillis, nowMillis)
                val threshold = when {
                    days == 30L -> "30d"
                    days == 7L -> "7d"
                    days == 0L -> "0d"
                    days in 1..6 -> "7d"
                    days in 8..29 -> "30d"
                    else -> null
                } ?: continue

                val dedupeKey = "warranty_${item.id}_${threshold}_${DateUtils.formatIsoDate(item.targetMillis)}"
                if (!prefs.hasSentNotification(dedupeKey)) {
                    val msg = when {
                        days == 0L -> "${item.title} ürününün garanti süresi bugün doluyor."
                        days <= 7L -> "${item.title} ürününün garantisinin bitmesine $days gün kaldı."
                        else -> "${item.title} ürününün garantisinin bitmesine $days gün kaldı."
                    }
                    NotificationHelper.postLocalNotification(
                        context = applicationContext,
                        title = "Garanti Hatırlatması",
                        message = msg,
                        category = NotificationCategory.WARRANTY,
                        relatedItemId = item.id
                    )
                    prefs.markNotificationSent(dedupeKey)
                    repo?.saveNotificationIfNew(
                        title = "Garanti Hatırlatması",
                        message = msg,
                        category = NotificationCategory.WARRANTY,
                        relatedItemId = item.id,
                        dedupeKey = dedupeKey
                    )
                }
            }
        }

        if (config.subscriptionAlertsEnabled) {
            for (sub in config.subscriptions) {
                val days = DateUtils.daysUntil(sub.targetMillis, nowMillis)
                val threshold = when (days) {
                    3L -> "3d"
                    1L -> "1d"
                    0L -> "0d"
                    2L -> "3d"
                    else -> null
                } ?: continue

                val dedupeKey = "sub_${sub.id}_${threshold}_${DateUtils.formatIsoDate(sub.targetMillis)}"
                if (!prefs.hasSentNotification(dedupeKey)) {
                    val amountSuffix = if (sub.extraLabel.isNotBlank()) " (${sub.extraLabel})" else ""
                    val msg = when (days) {
                        0L -> "${sub.title}$amountSuffix aboneliğinizin ödeme günü bugün."
                        1L -> "${sub.title}$amountSuffix ödemesi yarın."
                        else -> "${sub.title}$amountSuffix ödemesine $days gün kaldı."
                    }
                    NotificationHelper.postLocalNotification(
                        context = applicationContext,
                        title = "Abonelik Ödeme Uyarısı",
                        message = msg,
                        category = NotificationCategory.SUBSCRIPTION,
                        relatedItemId = sub.id
                    )
                    prefs.markNotificationSent(dedupeKey)
                    repo?.saveNotificationIfNew(
                        title = "Abonelik Ödeme Uyarısı",
                        message = msg,
                        category = NotificationCategory.SUBSCRIPTION,
                        relatedItemId = sub.id,
                        dedupeKey = dedupeKey
                    )
                }
            }
        }

        if (config.expiryAlertsEnabled) {
            for (product in config.products) {
                val days = DateUtils.daysUntil(product.targetMillis, nowMillis)
                val threshold = when {
                    days < 0L -> "expired"
                    days == 0L -> "0d"
                    days == 1L -> "1d"
                    days in 2L..3L -> "3d"
                    days in 4L..7L -> "7d"
                    else -> null
                } ?: continue

                val dedupeKey = "expiry_${product.id}_${threshold}_${DateUtils.formatIsoDate(product.targetMillis)}"
                if (!prefs.hasSentNotification(dedupeKey)) {
                    val msg = when {
                        days < 0L -> "${product.title} ürününün son kullanma tarihi geçmiştir. Güvenlik için tüketmeyiniz."
                        days == 0L -> "${product.title} için bugün son kullanma günü!"
                        days == 1L -> "${product.title} ürününün son kullanma tarihi yarın doluyor."
                        else -> "${product.title} ürününün son kullanma tarihine $days gün kaldı."
                    }
                    NotificationHelper.postLocalNotification(
                        context = applicationContext,
                        title = "Son Kullanma Tarihi Uyarısı",
                        message = msg,
                        category = NotificationCategory.EXPIRY,
                        relatedItemId = product.id
                    )
                    prefs.markNotificationSent(dedupeKey)
                    repo?.saveNotificationIfNew(
                        title = "Son Kullanma Tarihi Uyarısı",
                        message = msg,
                        category = NotificationCategory.EXPIRY,
                        relatedItemId = product.id,
                        dedupeKey = dedupeKey
                    )
                }
            }
        }

        return Result.success()
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "tamira_periodic_reminders"
        private const val IMMEDIATE_WORK_NAME = "tamira_immediate_reminders"
        private const val KEY_IMMEDIATE = "immediate"

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(6, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun runImmediateCheck(context: Context) {
            val data = androidx.work.workDataOf(KEY_IMMEDIATE to true)
            val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInputData(data)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
