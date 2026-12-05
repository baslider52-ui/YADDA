package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.data.PreferencesStore
import com.example.core.util.DateUtils
import com.example.data.model.AppNotificationItem
import com.example.data.model.CurrencyCode
import com.example.data.model.ExpiryProduct
import com.example.data.model.ExpiryStatus
import com.example.data.model.ProductStatus
import com.example.data.model.SubscriptionFrequency
import com.example.data.model.SubscriptionItem
import com.example.data.model.SubscriptionStatus
import com.example.data.model.ThemePreference
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.WarrantyItem
import com.example.data.model.WarrantyStatus
import com.example.data.remote.ApkDownloadState
import com.example.data.remote.AppReleaseInfo
import com.example.data.remote.GitHubUpdateService
import com.example.data.remote.TamiraRepository
import com.example.data.remote.UpdateCheckResult
import com.example.notifications.ReminderWorker
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.messaging.messaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.File

data class UpcomingEventItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val categoryType: UpcomingType,
    val daysRemaining: Long,
    val targetMillis: Long
)

enum class UpcomingType(val label: String) {
    WARRANTY("Garanti"),
    SUBSCRIPTION("Abonelik"),
    EXPIRY("SKT")
}

data class DashboardSummary(
    val totalProductsCount: Int = 0,
    val activeSubscriptionsCount: Int = 0,
    val upcomingWarrantiesCount: Int = 0,
    val upcomingExpiryCount: Int = 0,
    val monthlySubscriptionCostByCurrency: Map<String, Double> = emptyMap(),
    val yearlySubscriptionCostByCurrency: Map<String, Double> = emptyMap(),
    val upcoming7Days: List<UpcomingEventItem> = emptyList(),
    val upcoming30Days: List<UpcomingEventItem> = emptyList(),
    val unreadNotificationsCount: Int = 0
)

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data object UpToDate : UpdateUiState
    data object NotConfigured : UpdateUiState
    data class Available(val release: AppReleaseInfo) : UpdateUiState
    data class Downloading(val release: AppReleaseInfo, val percent: Int) : UpdateUiState
    data class ReadyToInstall(val release: AppReleaseInfo, val apkFile: File) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

class TamiraViewModel(
    private val repository: TamiraRepository,
    private val preferencesStore: PreferencesStore,
    private val updateService: GitHubUpdateService,
    private val appContext: Context,
    val currentUserId: String
) : ViewModel() {

    private val _feedbackMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val feedbackMessages = _feedbackMessages.asSharedFlow()

    private val _updateState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val githubRepo: String = preferencesStore.getFixedGithubRepo()

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .asUiState("Profil yüklenemedi")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val warrantiesState: StateFlow<UiState<List<WarrantyItem>>> = repository.observeWarranties(currentUserId)
        .asUiState("Garantiler yüklenemedi")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val subscriptionsState: StateFlow<UiState<List<SubscriptionItem>>> = repository.observeSubscriptions(currentUserId)
        .asUiState("Abonelikler yüklenemedi")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val productsState: StateFlow<UiState<List<ExpiryProduct>>> = repository.observeProducts(currentUserId)
        .asUiState("Ürünler yüklenemedi")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val notificationsState: StateFlow<UiState<List<AppNotificationItem>>> = repository.observeNotifications(currentUserId)
        .asUiState("Bildirimler yüklenemedi")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val dashboardSummary: StateFlow<DashboardSummary> = combine(
        warrantiesState,
        subscriptionsState,
        productsState,
        notificationsState
    ) { wState, sState, pState, nState ->
        val warranties = (wState as? UiState.Success)?.data.orEmpty()
        val subs = (sState as? UiState.Success)?.data.orEmpty()
        val products = (pState as? UiState.Success)?.data.orEmpty()
        val notifications = (nState as? UiState.Success)?.data.orEmpty()

        val activeSubs = subs.filter { SubscriptionStatus.fromRaw(it.status) == SubscriptionStatus.ACTIVE }
        val activeProducts = products.filter { ProductStatus.fromRaw(it.status) == ProductStatus.ACTIVE }

        val upcomingWarranties = warranties.filter {
            val status = DateUtils.warrantyStatus(it.warrantyEndDateMillis)
            status == WarrantyStatus.EXPIRING_30_DAYS || status == WarrantyStatus.EXPIRING_7_DAYS
        }
        val upcomingExpiry = activeProducts.filter {
            val status = DateUtils.expiryStatus(it.expiryDateMillis, false)
            status != ExpiryStatus.NORMAL && status != ExpiryStatus.CONSUMED
        }

        val monthlyByCurrency = mutableMapOf<String, Double>()
        val yearlyByCurrency = mutableMapOf<String, Double>()
        activeSubs.forEach { sub ->
            val freq = SubscriptionFrequency.fromRaw(sub.frequency)
            val m = DateUtils.monthlyEquivalent(sub.amount, freq, sub.customIntervalDays.toInt())
            val y = DateUtils.yearlyEquivalent(sub.amount, freq, sub.customIntervalDays.toInt())
            monthlyByCurrency[sub.currency] = (monthlyByCurrency[sub.currency] ?: 0.0) + m
            yearlyByCurrency[sub.currency] = (yearlyByCurrency[sub.currency] ?: 0.0) + y
        }

        val allEvents = buildList {
            warranties.forEach { w ->
                val d = DateUtils.daysUntil(w.warrantyEndDateMillis)
                if (d in 0..30) {
                    add(
                        UpcomingEventItem(
                            id = w.id,
                            title = w.productName,
                            subtitle = "Garanti bitişi • ${DateUtils.formatShortDateTr(w.warrantyEndDateMillis)}",
                            categoryType = UpcomingType.WARRANTY,
                            daysRemaining = d,
                            targetMillis = w.warrantyEndDateMillis
                        )
                    )
                }
            }
            activeSubs.forEach { s ->
                val d = DateUtils.daysUntil(s.nextPaymentDateMillis)
                if (d in 0..30) {
                    add(
                        UpcomingEventItem(
                            id = s.id,
                            title = s.name,
                            subtitle = "Ödeme • ${DateUtils.formatCurrency(s.amount, s.currency)}",
                            categoryType = UpcomingType.SUBSCRIPTION,
                            daysRemaining = d,
                            targetMillis = s.nextPaymentDateMillis
                        )
                    )
                }
            }
            activeProducts.forEach { p ->
                val d = DateUtils.daysUntil(p.expiryDateMillis)
                if (d <= 30) {
                    add(
                        UpcomingEventItem(
                            id = p.id,
                            title = p.name,
                            subtitle = if (d < 0) "Son kullanma tarihi geçti!" else "SKT • ${DateUtils.formatShortDateTr(p.expiryDateMillis)}",
                            categoryType = UpcomingType.EXPIRY,
                            daysRemaining = d,
                            targetMillis = p.expiryDateMillis
                        )
                    )
                }
            }
        }.sortedBy { it.daysRemaining }

        DashboardSummary(
            totalProductsCount = warranties.size + activeProducts.size,
            activeSubscriptionsCount = activeSubs.size,
            upcomingWarrantiesCount = upcomingWarranties.size,
            upcomingExpiryCount = upcomingExpiry.size,
            monthlySubscriptionCostByCurrency = monthlyByCurrency,
            yearlySubscriptionCostByCurrency = yearlyByCurrency,
            upcoming7Days = allEvents.filter { it.daysRemaining <= 7L },
            upcoming30Days = allEvents.filter { it.daysRemaining in 8L..30L },
            unreadNotificationsCount = notifications.count { !it.read }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), DashboardSummary())

    init {
        initializeUserSession()
        observeAndCacheReminderSnapshot()
    }

    private fun initializeUserSession() {
        viewModelScope.launch {
            Firebase.auth.currentUser?.let { user ->
                repository.ensureUserProfile(user)
            }
            runCatching {
                val token = Firebase.messaging.token.await()
                if (!token.isNullOrBlank()) {
                    repository.updateFcmToken(token)
                }
            }
            checkForUpdatesIfDue(force = false)
        }
    }

    private fun observeAndCacheReminderSnapshot() {
        viewModelScope.launch {
            combine(profileState, warrantiesState, subscriptionsState, productsState) { p, w, s, pr ->
                val profile = (p as? UiState.Success)?.data
                val warranties = (w as? UiState.Success)?.data
                val subs = (s as? UiState.Success)?.data
                val products = (pr as? UiState.Success)?.data
                if (warranties != null && subs != null && products != null) {
                    Triple(profile, warranties, Pair(subs, products))
                } else null
            }.collect { tuple ->
                if (tuple != null) {
                    val (profile, warranties, pair) = tuple
                    preferencesStore.saveReminderSnapshot(profile, warranties, pair.first, pair.second)
                    ReminderWorker.runImmediateCheck(appContext)
                }
            }
        }
    }

    private fun <T> Flow<T>.asUiState(fallbackError: String): Flow<UiState<T>> {
        return this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, fallbackError, root)
                emit(UiState.Error(root.localizedMessage ?: fallbackError))
            }
    }

    // --- PROFILE & SETTINGS ---

    fun updateProfileSettings(
        displayName: String,
        currency: CurrencyCode,
        themeMode: ThemePreference,
        notificationsEnabled: Boolean,
        warrantyAlertsEnabled: Boolean,
        subscriptionAlertsEnabled: Boolean,
        expiryAlertsEnabled: Boolean,
        notificationHour: Int,
        notificationMinute: Int,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            preferencesStore.setThemePreference(themeMode)
            val result = repository.updateUserProfile(
                displayName = displayName,
                currency = currency,
                themeMode = themeMode,
                notificationsEnabled = notificationsEnabled,
                warrantyAlertsEnabled = warrantyAlertsEnabled,
                subscriptionAlertsEnabled = subscriptionAlertsEnabled,
                expiryAlertsEnabled = expiryAlertsEnabled,
                notificationHour = notificationHour,
                notificationMinute = notificationMinute
            )
            _isBusy.value = false
            result.onSuccess {
                _feedbackMessages.tryEmit("Ayarlar kaydedildi.")
                ReminderWorker.runImmediateCheck(appContext)
                onComplete(true)
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.localizedMessage ?: "Ayarlar kaydedilemedi.")
                onComplete(false)
            }
        }
    }

    fun deleteAccount(onDeleted: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val dataResult = repository.deleteAllUserData()
            if (dataResult.isFailure) {
                _isBusy.value = false
                onError(dataResult.exceptionOrNull()?.localizedMessage ?: "Veriler silinemedi.")
                return@launch
            }
            preferencesStore.clearUserReminderCache()
            val user = Firebase.auth.currentUser
            if (user != null) {
                try {
                    user.delete().await()
                    _isBusy.value = false
                    onDeleted()
                } catch (e: Exception) {
                    _isBusy.value = false
                    onError("Güvenlik nedeniyle hesabınızı silmek için yeniden giriş yapmanız gerekebilir: ${e.localizedMessage}")
                }
            } else {
                _isBusy.value = false
                onDeleted()
            }
        }
    }

    // --- WARRANTIES ---

    fun saveWarranty(item: WarrantyItem, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveWarranty(item)
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessages.tryEmit("Garanti kaydı kaydedildi.")
                onDone(true)
            }.onFailure {
                _feedbackMessages.tryEmit(it.localizedMessage ?: "Garanti kaydedilemedi.")
                onDone(false)
            }
        }
    }

    fun deleteWarranty(id: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.deleteWarranty(id)
            res.onSuccess {
                _feedbackMessages.tryEmit("Garanti kaydı silindi.")
                onDone(true)
            }.onFailure {
                _feedbackMessages.tryEmit(it.localizedMessage ?: "Garanti silinemedi.")
                onDone(false)
            }
        }
    }

    // --- SUBSCRIPTIONS ---

    fun saveSubscription(item: SubscriptionItem, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveSubscription(item)
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessages.tryEmit("Abonelik kaydedildi.")
                onDone(true)
            }.onFailure {
                _feedbackMessages.tryEmit(it.localizedMessage ?: "Abonelik kaydedilemedi.")
                onDone(false)
            }
        }
    }

    fun confirmSubscriptionPayment(item: SubscriptionItem) {
        viewModelScope.launch {
            val res = repository.confirmSubscriptionPayment(item)
            res.onSuccess {
                _feedbackMessages.tryEmit("${item.name} ödemesi onaylandı, sonraki tarih güncellendi.")
            }.onFailure {
                _feedbackMessages.tryEmit(it.localizedMessage ?: "Ödeme onaylanamadı.")
            }
        }
    }

    fun toggleSubscriptionStatus(item: SubscriptionItem) {
        viewModelScope.launch {
            val res = repository.toggleSubscriptionStatus(item)
            res.onSuccess {
                val msg = if (item.status == "ACTIVE") "Abonelik iptal edildi." else "Abonelik yeniden etkinleştirildi."
                _feedbackMessages.tryEmit(msg)
            }.onFailure {
                _feedbackMessages.tryEmit(it.localizedMessage ?: "Durum güncellenemedi.")
            }
        }
    }

    fun deleteSubscription(id: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.deleteSubscription(id)
            res.onSuccess {
                _feedbackMessages.tryEmit("Abonelik silindi.")
                onDone(true)
            }.onFailure {
                _feedbackMessages.tryEmit(it.localizedMessage ?: "Abonelik silinemedi.")
                onDone(false)
            }
        }
    }

    // --- EXPIRY PRODUCTS ---

    fun saveProduct(product: ExpiryProduct, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveProduct(product)
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessages.tryEmit("Ürün kaydedildi.")
                onDone(true)
            }.onFailure {
                _feedbackMessages.tryEmit(it.localizedMessage ?: "Ürün kaydedilemedi.")
                onDone(false)
            }
        }
    }

    fun adjustProductQuantity(product: ExpiryProduct, delta: Int) {
        val nextQty = (product.quantity + delta).coerceIn(0L, 10000L)
        viewModelScope.launch {
            repository.adjustProductQuantity(product.id, nextQty).onFailure {
                _feedbackMessages.tryEmit(it.localizedMessage ?: "Miktar güncellenemedi.")
            }
        }
    }

    fun markProductConsumed(product: ExpiryProduct, consumed: Boolean = true) {
        viewModelScope.launch {
            repository.markProductConsumed(product.id, consumed).onSuccess {
                _feedbackMessages.tryEmit(if (consumed) "Ürün tüketildi olarak işaretlendi." else "Ürün tekrar aktifleştirildi.")
            }.onFailure {
                _feedbackMessages.tryEmit(it.localizedMessage ?: "İşlem başarısız.")
            }
        }
    }

    fun deleteProduct(id: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteProduct(id).onSuccess {
                _feedbackMessages.tryEmit("Ürün silindi.")
                onDone(true)
            }.onFailure {
                _feedbackMessages.tryEmit(it.localizedMessage ?: "Ürün silinemedi.")
                onDone(false)
            }
        }
    }

    // --- NOTIFICATIONS ---

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            repository.markNotificationRead(id)
        }
    }

    fun deleteNotification(id: String) {
        viewModelScope.launch {
            repository.deleteNotification(id)
        }
    }

    // --- GITHUB UPDATES ---

    fun checkForUpdatesIfDue(force: Boolean) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val last = preferencesStore.getLastUpdateCheckMillis()
            if (!force && (now - last) < UPDATE_THROTTLE_MS) {
                return@launch
            }
            val repoSlug = preferencesStore.getFixedGithubRepo()
            if (force) _updateState.value = UpdateUiState.Checking
            preferencesStore.setLastUpdateCheckMillis(now)

            when (val res = updateService.checkForUpdate(repoSlug)) {
                is UpdateCheckResult.NotConfigured -> {
                    if (force) _updateState.value = UpdateUiState.NotConfigured
                }
                is UpdateCheckResult.UpToDate -> {
                    _updateState.value = UpdateUiState.UpToDate
                    if (force) _feedbackMessages.tryEmit("Uygulama güncel.")
                }
                is UpdateCheckResult.UpdateAvailable -> {
                    val dismissed = preferencesStore.getDismissedUpdateTag()
                    _updateState.value = UpdateUiState.Available(res.release)
                    if (force || dismissed != res.release.tagName) {
                        _showUpdateDialog.value = true
                    }
                }
                is UpdateCheckResult.Error -> {
                    _updateState.value = UpdateUiState.Error(res.message)
                    if (force) _feedbackMessages.tryEmit(res.message)
                }
            }
        }
    }

    fun openUpdateDialog() {
        _showUpdateDialog.value = true
    }

    fun remindUpdateLater(tagName: String) {
        viewModelScope.launch {
            preferencesStore.setDismissedUpdateTag(tagName)
            _showUpdateDialog.value = false
        }
    }

    fun dismissUpdateDialog() {
        _showUpdateDialog.value = false
    }

    fun startApkDownload(release: AppReleaseInfo) {
        val url = release.apkDownloadUrl
        if (url.isNullOrBlank()) {
            _feedbackMessages.tryEmit("Bu sürümde indirilebilir APK dosyası bulunamadı.")
            return
        }
        viewModelScope.launch {
            updateService.downloadApk(appContext, url).collect { state ->
                when (state) {
                    is ApkDownloadState.Downloading -> {
                        _updateState.value = UpdateUiState.Downloading(release, state.progressPercent)
                    }
                    is ApkDownloadState.Completed -> {
                        _updateState.value = UpdateUiState.ReadyToInstall(release, state.apkFile)
                        installDownloadedApk(state.apkFile)
                    }
                    is ApkDownloadState.Failed -> {
                        _updateState.value = UpdateUiState.Error(state.message)
                        _feedbackMessages.tryEmit(state.message)
                    }
                }
            }
        }
    }

    fun installDownloadedApk(apkFile: File) {
        val result = updateService.launchApkInstaller(appContext, apkFile)
        result.onSuccess { launchedInstaller ->
            if (!launchedInstaller) {
                _feedbackMessages.tryEmit("Lütfen açılan ekrandan bilinmeyen kaynaklardan yükleme iznini onaylayın ve tekrar deneyin.")
            }
        }.onFailure {
            _feedbackMessages.tryEmit(it.localizedMessage ?: "Paket yükleyici başlatılamadı.")
        }
    }

    private companion object {
        const val TAG = "TamiraVM"
        const val STOP_TIMEOUT = 5000L
        const val UPDATE_THROTTLE_MS = 15 * 60 * 1000L
    }
}
