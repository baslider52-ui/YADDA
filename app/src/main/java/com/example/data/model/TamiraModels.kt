package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class CurrencyCode(val code: String, val symbol: String, val label: String) {
    TRY("TRY", "₺", "Türk Lirası (₺)"),
    USD("USD", "$", "ABD Doları ($)"),
    EUR("EUR", "€", "Euro (€)");

    companion object {
        fun fromRaw(raw: String?): CurrencyCode =
            entries.firstOrNull { it.name == raw || it.code == raw } ?: TRY
    }
}

enum class ThemePreference(val label: String) {
    SYSTEM("Sistem Varsayılanı"),
    LIGHT("Açık Tema"),
    DARK("Koyu Tema");

    companion object {
        fun fromRaw(raw: String?): ThemePreference =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class WarrantyStatus(val label: String) {
    ACTIVE("Aktif"),
    EXPIRING_30_DAYS("30 Gün Kaldı"),
    EXPIRING_7_DAYS("7 Gün Kaldı"),
    EXPIRED("Süresi Doldu")
}

enum class SubscriptionFrequency(val label: String, val shortLabel: String) {
    WEEKLY("Haftalık", "Hafta"),
    MONTHLY("Aylık", "Ay"),
    QUARTERLY("3 Aylık", "3 Ay"),
    SEMI_ANNUAL("6 Aylık", "6 Ay"),
    YEARLY("Yıllık", "Yıl"),
    CUSTOM("Özel Dönem", "Özel");

    companion object {
        fun fromRaw(raw: String?): SubscriptionFrequency =
            entries.firstOrNull { it.name == raw } ?: MONTHLY
    }
}

enum class SubscriptionStatus(val label: String) {
    ACTIVE("Aktif"),
    CANCELLED("İptal Edildi");

    companion object {
        fun fromRaw(raw: String?): SubscriptionStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class ExpiryStatus(val label: String) {
    NORMAL("Normal"),
    EXPIRING_7_DAYS("7 Gün İçinde"),
    EXPIRING_3_DAYS("3 Gün İçinde"),
    EXPIRES_TOMORROW("Yarın Dolacak"),
    EXPIRES_TODAY("Bugün Son Gün"),
    EXPIRED("Tarihi Geçmiş"),
    CONSUMED("Tüketildi")
}

enum class ProductStatus(val label: String) {
    ACTIVE("Aktif"),
    CONSUMED("Tüketildi");

    companion object {
        fun fromRaw(raw: String?): ProductStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class NotificationCategory(val label: String) {
    WARRANTY("Garanti"),
    SUBSCRIPTION("Abonelik"),
    EXPIRY("Son Kullanma"),
    APP_UPDATE("Güncelleme");

    companion object {
        fun fromRaw(raw: String?): NotificationCategory =
            entries.firstOrNull { it.name == raw } ?: WARRANTY
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val fcmToken: String? = null,
    val currency: String = "TRY",
    val themeMode: String = "SYSTEM",
    val timezone: String = "Europe/Istanbul",
    val notificationsEnabled: Boolean = true,
    val warrantyAlertsEnabled: Boolean = true,
    val subscriptionAlertsEnabled: Boolean = true,
    val expiryAlertsEnabled: Boolean = true,
    val notificationHour: Long = 9L,
    val notificationMinute: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WarrantyItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productName: String = "",
    val brand: String = "",
    val model: String = "",
    val category: String = "Elektronik",
    val purchaseDateMillis: Long = 0L,
    val warrantyMonths: Long = 24L,
    val warrantyEndDateMillis: Long = 0L,
    val price: Double = 0.0,
    val currency: String = "TRY",
    val storeName: String = "",
    val invoiceNumber: String = "",
    val serialNumber: String = "",
    val barcode: String = "",
    val invoiceUri: String = "",
    val productImageUri: String = "",
    val notes: String = "",
    val historyEntries: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubscriptionItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val provider: String = "",
    val planName: String = "",
    val iconKey: String = "default",
    val amount: Double = 0.0,
    val currency: String = "TRY",
    val frequency: String = "MONTHLY",
    val customIntervalDays: Long = 30L,
    val lastPaymentDateMillis: Long = 0L,
    val nextPaymentDateMillis: Long = 0L,
    val startDateMillis: Long = 0L,
    val trialEndDateMillis: Long = 0L,
    val paymentMethodLabel: String = "",
    val category: String = "Eğlence",
    val notes: String = "",
    val status: String = "ACTIVE",
    val paymentHistory: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExpiryProduct(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val brand: String = "",
    val category: String = "Gıda",
    val imageUri: String = "",
    val expiryDateMillis: Long = 0L,
    val productionDateMillis: Long = 0L,
    val lotNumber: String = "",
    val quantity: Long = 1L,
    val notes: String = "",
    val barcode: String = "",
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotificationItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = "WARRANTY",
    val relatedItemId: String = "",
    val dedupeKey: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object TamiraCategories {
    val warrantyCategories = listOf(
        "Elektronik", "Telefon & Tablet", "Bilgisayar", "Beyaz Eşya", "Küçük Ev Aletleri", "Ev & Yaşam", "Diğer"
    )
    val subscriptionCategories = listOf(
        "Eğlence", "Müzik", "Bulut & Depolama", "Yazılım & Üretkenlik", "Spor & Sağlık", "Eğitim", "Diğer"
    )
    val expiryCategories = listOf(
        "Gıda", "İçecek", "Kozmetik", "Temizlik", "İlaç ve Sağlık", "Diğer"
    )
    val subscriptionPresets = listOf(
        Triple("Netflix", "Netflix", "netflix"),
        Triple("Spotify", "Spotify", "spotify"),
        Triple("YouTube Premium", "Google", "youtube"),
        Triple("Google One", "Google", "google_one"),
        Triple("iCloud+", "Apple", "icloud"),
        Triple("Diğer Hizmet", "", "default")
    )
}
