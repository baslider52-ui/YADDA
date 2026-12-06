package com.example.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.brand.TamiraBrandConfig
import com.example.data.model.ExpiryProduct
import com.example.data.model.SubscriptionItem
import com.example.data.model.ThemePreference
import com.example.data.model.UserProfile
import com.example.data.model.WarrantyItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.tamiraDataStore: DataStore<Preferences> by preferencesDataStore(name = "tamira_prefs")

data class ReminderSnapshotItem(
    val id: String,
    val title: String,
    val category: String,
    val targetMillis: Long,
    val extraLabel: String = ""
)

data class CachedReminderConfig(
    val notificationsEnabled: Boolean = true,
    val warrantyAlertsEnabled: Boolean = true,
    val subscriptionAlertsEnabled: Boolean = true,
    val expiryAlertsEnabled: Boolean = true,
    val notificationHour: Int = 9,
    val notificationMinute: Int = 0,
    val warranties: List<ReminderSnapshotItem> = emptyList(),
    val subscriptions: List<ReminderSnapshotItem> = emptyList(),
    val products: List<ReminderSnapshotItem> = emptyList()
)

class PreferencesStore(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val dismissedVersionKey = stringPreferencesKey("dismissed_update_tag")
    private val lastUpdateCheckKey = longPreferencesKey("last_update_check_millis")
    private val lastInstalledVersionCodeKey = intPreferencesKey("last_installed_version_code")
    private val sentNotificationKeysKey = stringSetPreferencesKey("sent_notification_keys")
    private val reminderSnapshotKey = stringPreferencesKey("reminder_snapshot_json")
    private val notifEnabledKey = booleanPreferencesKey("notif_enabled")
    private val warrantyNotifKey = booleanPreferencesKey("notif_warranty")
    private val subNotifKey = booleanPreferencesKey("notif_subscription")
    private val expiryNotifKey = booleanPreferencesKey("notif_expiry")
    private val notifHourKey = intPreferencesKey("notif_hour")
    private val notifMinuteKey = intPreferencesKey("notif_minute")

    val themePreferenceFlow: Flow<ThemePreference> = context.tamiraDataStore.data.map { prefs ->
        ThemePreference.fromRaw(prefs[themeKey])
    }

    suspend fun getThemePreference(): ThemePreference = themePreferenceFlow.first()

    suspend fun setThemePreference(pref: ThemePreference) {
        context.tamiraDataStore.edit { it[themeKey] = pref.name }
    }

    fun getFixedGithubRepo(): String = TamiraBrandConfig.defaultGithubRepo(context)

    suspend fun getDismissedUpdateTag(): String {
        return context.tamiraDataStore.data.first()[dismissedVersionKey].orEmpty()
    }

    suspend fun setDismissedUpdateTag(tag: String) {
        context.tamiraDataStore.edit { it[dismissedVersionKey] = tag }
    }

    suspend fun getLastUpdateCheckMillis(): Long {
        return context.tamiraDataStore.data.first()[lastUpdateCheckKey] ?: 0L
    }

    suspend fun setLastUpdateCheckMillis(millis: Long) {
        context.tamiraDataStore.edit { it[lastUpdateCheckKey] = millis }
    }

    suspend fun getLastInstalledVersionCode(): Int {
        return context.tamiraDataStore.data.first()[lastInstalledVersionCodeKey] ?: 0
    }

    suspend fun setLastInstalledVersionCode(versionCode: Int) {
        context.tamiraDataStore.edit { it[lastInstalledVersionCodeKey] = versionCode }
    }

    suspend fun clearUpdateCheckState() {
        context.tamiraDataStore.edit { prefs ->
            prefs.remove(lastUpdateCheckKey)
            prefs.remove(dismissedVersionKey)
        }
    }

    suspend fun hasSentNotification(dedupeKey: String): Boolean {
        val set = context.tamiraDataStore.data.first()[sentNotificationKeysKey].orEmpty()
        return dedupeKey in set
    }

    suspend fun markNotificationSent(dedupeKey: String) {
        context.tamiraDataStore.edit { prefs ->
            val current = prefs[sentNotificationKeysKey].orEmpty().toMutableSet()
            if (current.size > 500) {
                val trimmed = current.toList().takeLast(350).toMutableSet()
                trimmed.add(dedupeKey)
                prefs[sentNotificationKeysKey] = trimmed
            } else {
                current.add(dedupeKey)
                prefs[sentNotificationKeysKey] = current
            }
        }
    }

    suspend fun clearUserReminderCache() {
        context.tamiraDataStore.edit { prefs ->
            prefs.remove(reminderSnapshotKey)
        }
    }

    suspend fun saveReminderSnapshot(
        profile: UserProfile?,
        warranties: List<WarrantyItem>,
        subscriptions: List<SubscriptionItem>,
        products: List<ExpiryProduct>
    ) {
        val json = JSONObject().apply {
            put("warranties", JSONArray().apply {
                warranties.forEach { w ->
                    put(JSONObject().apply {
                        put("id", w.id)
                        put("title", w.productName)
                        put("category", w.category)
                        put("targetMillis", w.warrantyEndDateMillis)
                    })
                }
            })
            put("subscriptions", JSONArray().apply {
                subscriptions.filter { it.status == "ACTIVE" }.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("title", s.name)
                        put("category", s.category)
                        put("targetMillis", s.nextPaymentDateMillis)
                        put("extraLabel", "${s.amount} ${s.currency}")
                    })
                }
            })
            put("products", JSONArray().apply {
                products.filter { it.status == "ACTIVE" }.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("title", p.name)
                        put("category", p.category)
                        put("targetMillis", p.expiryDateMillis)
                    })
                }
            })
        }.toString()

        context.tamiraDataStore.edit { prefs ->
            prefs[reminderSnapshotKey] = json
            if (profile != null) {
                prefs[notifEnabledKey] = profile.notificationsEnabled
                prefs[warrantyNotifKey] = profile.warrantyAlertsEnabled
                prefs[subNotifKey] = profile.subscriptionAlertsEnabled
                prefs[expiryNotifKey] = profile.expiryAlertsEnabled
                prefs[notifHourKey] = profile.notificationHour.toInt()
                prefs[notifMinuteKey] = profile.notificationMinute.toInt()
                prefs[themeKey] = profile.themeMode
            }
        }
    }

    suspend fun loadReminderConfig(): CachedReminderConfig {
        val prefs = context.tamiraDataStore.data.first()
        val raw = prefs[reminderSnapshotKey]
        val warranties = mutableListOf<ReminderSnapshotItem>()
        val subscriptions = mutableListOf<ReminderSnapshotItem>()
        val products = mutableListOf<ReminderSnapshotItem>()

        if (!raw.isNullOrBlank()) {
            runCatching {
                val root = JSONObject(raw)
                fun parseArray(key: String, target: MutableList<ReminderSnapshotItem>) {
                    val arr = root.optJSONArray(key) ?: return
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        target.add(
                            ReminderSnapshotItem(
                                id = obj.optString("id"),
                                title = obj.optString("title"),
                                category = obj.optString("category"),
                                targetMillis = obj.optLong("targetMillis"),
                                extraLabel = obj.optString("extraLabel")
                            )
                        )
                    }
                }
                parseArray("warranties", warranties)
                parseArray("subscriptions", subscriptions)
                parseArray("products", products)
            }
        }

        return CachedReminderConfig(
            notificationsEnabled = prefs[notifEnabledKey] ?: true,
            warrantyAlertsEnabled = prefs[warrantyNotifKey] ?: true,
            subscriptionAlertsEnabled = prefs[subNotifKey] ?: true,
            expiryAlertsEnabled = prefs[expiryNotifKey] ?: true,
            notificationHour = prefs[notifHourKey] ?: 9,
            notificationMinute = prefs[notifMinuteKey] ?: 0,
            warranties = warranties,
            subscriptions = subscriptions,
            products = products
        )
    }
}
