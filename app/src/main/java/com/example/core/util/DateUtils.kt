package com.example.core.util

import com.example.core.brand.TamiraBrandConfig
import com.example.data.model.CurrencyCode
import com.example.data.model.ExpiryStatus
import com.example.data.model.SubscriptionFrequency
import com.example.data.model.WarrantyStatus
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToLong

object DateUtils {
    private val trLocale = Locale("tr", "TR")
    private val istanbulTz: TimeZone
        get() = TimeZone.getTimeZone(TamiraBrandConfig.DEFAULT_TIMEZONE)

    fun startOfTodayMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance(istanbulTz).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun normalizeToStartOfDay(millis: Long): Long {
        val cal = Calendar.getInstance(istanbulTz).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    /**
     * Adds [months] calendar months in Europe/Istanbul timezone.
     * Example: Dec 5, 2026 + 24 months = Dec 5, 2028.
     */
    fun addMonthsToMillis(startMillis: Long, months: Int): Long {
        val cal = Calendar.getInstance(istanbulTz).apply {
            timeInMillis = normalizeToStartOfDay(startMillis)
            add(Calendar.MONTH, months)
        }
        return cal.timeInMillis
    }

    fun addDaysToMillis(startMillis: Long, days: Int): Long {
        val cal = Calendar.getInstance(istanbulTz).apply {
            timeInMillis = normalizeToStartOfDay(startMillis)
            add(Calendar.DAY_OF_YEAR, days)
        }
        return cal.timeInMillis
    }

    fun advancePaymentDate(
        currentPaymentMillis: Long,
        frequency: SubscriptionFrequency,
        customIntervalDays: Int
    ): Long {
        val cal = Calendar.getInstance(istanbulTz).apply {
            timeInMillis = normalizeToStartOfDay(currentPaymentMillis)
            when (frequency) {
                SubscriptionFrequency.WEEKLY -> add(Calendar.WEEK_OF_YEAR, 1)
                SubscriptionFrequency.MONTHLY -> add(Calendar.MONTH, 1)
                SubscriptionFrequency.QUARTERLY -> add(Calendar.MONTH, 3)
                SubscriptionFrequency.SEMI_ANNUAL -> add(Calendar.MONTH, 6)
                SubscriptionFrequency.YEARLY -> add(Calendar.YEAR, 1)
                SubscriptionFrequency.CUSTOM -> add(Calendar.DAY_OF_YEAR, customIntervalDays.coerceAtLeast(1))
            }
        }
        return cal.timeInMillis
    }

    fun daysUntil(targetMillis: Long, nowMillis: Long = System.currentTimeMillis()): Long {
        val todayStart = startOfTodayMillis(nowMillis)
        val targetStart = normalizeToStartOfDay(targetMillis)
        val diffMillis = targetStart - todayStart
        return (diffMillis.toDouble() / 86_400_000.0).roundToLong()
    }

    fun warrantyStatus(endMillis: Long, nowMillis: Long = System.currentTimeMillis()): WarrantyStatus {
        val days = daysUntil(endMillis, nowMillis)
        return when {
            days < 0L -> WarrantyStatus.EXPIRED
            days <= 7L -> WarrantyStatus.EXPIRING_7_DAYS
            days <= 30L -> WarrantyStatus.EXPIRING_30_DAYS
            else -> WarrantyStatus.ACTIVE
        }
    }

    fun expiryStatus(
        expiryMillis: Long,
        isConsumed: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): ExpiryStatus {
        if (isConsumed) return ExpiryStatus.CONSUMED
        val days = daysUntil(expiryMillis, nowMillis)
        return when {
            days < 0L -> ExpiryStatus.EXPIRED
            days == 0L -> ExpiryStatus.EXPIRES_TODAY
            days == 1L -> ExpiryStatus.EXPIRES_TOMORROW
            days <= 3L -> ExpiryStatus.EXPIRING_3_DAYS
            days <= 7L -> ExpiryStatus.EXPIRING_7_DAYS
            else -> ExpiryStatus.NORMAL
        }
    }

    fun monthlyEquivalent(
        amount: Double,
        frequency: SubscriptionFrequency,
        customIntervalDays: Int
    ): Double {
        return when (frequency) {
            SubscriptionFrequency.WEEKLY -> amount * 52.0 / 12.0
            SubscriptionFrequency.MONTHLY -> amount
            SubscriptionFrequency.QUARTERLY -> amount / 3.0
            SubscriptionFrequency.SEMI_ANNUAL -> amount / 6.0
            SubscriptionFrequency.YEARLY -> amount / 12.0
            SubscriptionFrequency.CUSTOM -> {
                val days = customIntervalDays.coerceAtLeast(1)
                amount * (365.0 / days) / 12.0
            }
        }
    }

    fun yearlyEquivalent(
        amount: Double,
        frequency: SubscriptionFrequency,
        customIntervalDays: Int
    ): Double {
        return when (frequency) {
            SubscriptionFrequency.WEEKLY -> amount * 52.0
            SubscriptionFrequency.MONTHLY -> amount * 12.0
            SubscriptionFrequency.QUARTERLY -> amount * 4.0
            SubscriptionFrequency.SEMI_ANNUAL -> amount * 2.0
            SubscriptionFrequency.YEARLY -> amount
            SubscriptionFrequency.CUSTOM -> {
                val days = customIntervalDays.coerceAtLeast(1)
                amount * (365.0 / days)
            }
        }
    }

    fun formatDateTr(millis: Long): String {
        if (millis <= 0L) return "—"
        val sdf = SimpleDateFormat("d MMMM yyyy", trLocale).apply {
            timeZone = istanbulTz
        }
        return sdf.format(Date(millis))
    }

    fun formatShortDateTr(millis: Long): String {
        if (millis <= 0L) return "—"
        val sdf = SimpleDateFormat("dd.MM.yyyy", trLocale).apply {
            timeZone = istanbulTz
        }
        return sdf.format(Date(millis))
    }

    fun formatIsoDate(millis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = istanbulTz
        }
        return sdf.format(Date(millis))
    }

    fun formatCurrency(amount: Double, currencyCode: String): String {
        val code = CurrencyCode.fromRaw(currencyCode)
        val formatter = NumberFormat.getNumberInstance(trLocale).apply {
            minimumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
            maximumFractionDigits = 2
        }
        return "${formatter.format(amount)} ${code.symbol}"
    }

    fun formatDaysRemainingTr(days: Long): String = when {
        days < 0L -> "${-days} gün geçti"
        days == 0L -> "Bugün son gün"
        days == 1L -> "Yarın"
        else -> "$days gün kaldı"
    }
}
