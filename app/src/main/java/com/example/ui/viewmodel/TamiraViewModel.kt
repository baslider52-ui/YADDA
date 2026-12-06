package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.core.data.PreferencesStore
import com.example.core.util.DateUtils
import com.example.data.ai.AiExtractionDraft
import com.example.data.ai.AiExtractionUiState
import com.example.data.ai.AiInputKind
import com.example.data.ai.AiRecordCategory
import com.example.data.ai.DocumentAiExtractor
import com.example.data.ai.DocumentAiExtractorPort
import com.example.data.ai.FieldConfidence
import com.example.data.ai.TurkishDocumentParser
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
import com.example.data.remote.ApkVerificationResult
import com.example.data.remote.AppReleaseInfo
import com.example.data.remote.BarcodeDuplicateMatch
import com.example.data.remote.BarcodeLookupPort
import com.example.data.remote.BarcodeLookupResult
import com.example.data.remote.BarcodeProductLookupService
import com.example.data.remote.BarcodeUtils
import com.example.data.remote.GitHubUpdateService
import com.example.data.remote.TamiraRepositoryPort
import com.example.data.remote.UpdateCheckResult
import com.example.notifications.ReminderWorker
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.messaging.messaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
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
    data class Downloading(
        val release: AppReleaseInfo,
        val percent: Int,
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = release.apkSizeBytes,
        val bytesPerSecond: Long = 0L
    ) : UpdateUiState
    data class ReadyToInstall(val release: AppReleaseInfo, val apkFile: File) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

data class AppVersionInfo(
    val versionName: String = BuildConfig.VERSION_NAME,
    val versionCode: Int = BuildConfig.VERSION_CODE
)

sealed interface UpdateInstallAction {
    data class RequestUnknownSourcesPermission(val intent: Intent) : UpdateInstallAction
    data class LaunchPackageInstaller(val intent: Intent) : UpdateInstallAction
}

sealed interface BarcodeScanUiState {
    data object Idle : BarcodeScanUiState
    data class LookingUp(val barcode: String, val formatLabel: String) : BarcodeScanUiState
    data class Ready(
        val barcode: String,
        val formatLabel: String,
        val lookup: BarcodeLookupResult,
        val duplicateMatch: BarcodeDuplicateMatch
    ) : BarcodeScanUiState
}

enum class BarcodeTargetScope {
    DASHBOARD,
    WARRANTY_FORM,
    EXPIRY_FORM
}

data class BarcodePrefillData(
    val barcode: String,
    val productName: String = "",
    val brand: String = "",
    val category: String = "",
    val imageUrl: String = "",
    val notes: String = ""
)

class TamiraViewModel(
    private val repository: TamiraRepositoryPort,
    private val preferencesStore: PreferencesStore,
    private val updateService: GitHubUpdateService,
    private val appContext: Context,
    val currentUserId: String,
    private val aiExtractor: DocumentAiExtractorPort = DocumentAiExtractor(),
    private val barcodeLookupService: BarcodeLookupPort = BarcodeProductLookupService(),
    private val autoInitializeSession: Boolean = true
) : ViewModel() {

    private val _feedbackMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val feedbackMessages = _feedbackMessages.asSharedFlow()

    private val _updateState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _aiState = MutableStateFlow<AiExtractionUiState>(AiExtractionUiState.Idle)
    val aiState: StateFlow<AiExtractionUiState> = _aiState.asStateFlow()

    private val _showAiSourceSheet = MutableStateFlow(false)
    val showAiSourceSheet: StateFlow<Boolean> = _showAiSourceSheet.asStateFlow()

    private val _aiPreferredHint = MutableStateFlow<AiRecordCategory?>(null)
    val aiPreferredHint: StateFlow<AiRecordCategory?> = _aiPreferredHint.asStateFlow()

    private val _barcodeScanState = MutableStateFlow<BarcodeScanUiState>(BarcodeScanUiState.Idle)
    val barcodeScanState: StateFlow<BarcodeScanUiState> = _barcodeScanState.asStateFlow()

    private val _showBarcodeScanner = MutableStateFlow(false)
    val showBarcodeScanner: StateFlow<Boolean> = _showBarcodeScanner.asStateFlow()

    private val _barcodeTargetScope = MutableStateFlow(BarcodeTargetScope.DASHBOARD)
    val barcodeTargetScope: StateFlow<BarcodeTargetScope> = _barcodeTargetScope.asStateFlow()

    private val _pendingWarrantyBarcodePrefill = MutableStateFlow<BarcodePrefillData?>(null)
    val pendingWarrantyBarcodePrefill: StateFlow<BarcodePrefillData?> = _pendingWarrantyBarcodePrefill.asStateFlow()

    private val _pendingExpiryBarcodePrefill = MutableStateFlow<BarcodePrefillData?>(null)
    val pendingExpiryBarcodePrefill: StateFlow<BarcodePrefillData?> = _pendingExpiryBarcodePrefill.asStateFlow()

    private val _installedVersion = MutableStateFlow(readInstalledVersionSnapshot(appContext))
    val installedVersion: StateFlow<AppVersionInfo> = _installedVersion.asStateFlow()

    private val _updateInstallAction = MutableSharedFlow<UpdateInstallAction>(extraBufferCapacity = 4)
    val updateInstallAction = _updateInstallAction.asSharedFlow()

    private var apkDownloadJob: Job? = null
    private var pendingInstallApkFile: File? = null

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
        if (autoInitializeSession) {
            initializeUserSession()
            observeAndCacheReminderSnapshot()
        }
    }

    private fun initializeUserSession() {
        viewModelScope.launch {
            reconcilePostUpdateVersionCache()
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

    private suspend fun reconcilePostUpdateVersionCache() {
        refreshInstalledVersionInfo()
        val currentCode = _installedVersion.value.versionCode
        val previousCode = preferencesStore.getLastInstalledVersionCode()
        if (currentCode > previousCode) {
            if (previousCode > 0) {
                updateService.clearAllUpdateFiles(appContext)
                preferencesStore.clearUpdateCheckState()
                _updateState.value = UpdateUiState.UpToDate
            }
            preferencesStore.setLastInstalledVersionCode(currentCode)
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

    fun refreshInstalledVersionInfo() {
        val snapshot = readInstalledVersionSnapshot(appContext)
        val previous = _installedVersion.value
        _installedVersion.value = snapshot
        if (snapshot.versionCode > previous.versionCode) {
            updateService.clearAllUpdateFiles(appContext)
            _updateState.value = UpdateUiState.UpToDate
            _showUpdateDialog.value = false
        }
    }

    fun onAppResumed() {
        refreshInstalledVersionInfo()
        val pending = pendingInstallApkFile
        if (pending != null && updateService.canRequestPackageInstalls(appContext)) {
            pendingInstallApkFile = null
            installDownloadedApk(pending)
        }
        checkForUpdatesIfDue(force = false)
    }

    fun checkForUpdatesIfDue(force: Boolean) {
        viewModelScope.launch {
            if (!force && (
                    _updateState.value is UpdateUiState.Downloading ||
                        _updateState.value is UpdateUiState.ReadyToInstall
                    )
            ) {
                return@launch
            }
            val now = System.currentTimeMillis()
            val last = preferencesStore.getLastUpdateCheckMillis()
            if (!force && (now - last) < UPDATE_THROTTLE_MS) {
                return@launch
            }
            val repoSlug = preferencesStore.getFixedGithubRepo()
            val currentInfo = readInstalledVersionSnapshot(appContext)
            _installedVersion.value = currentInfo
            if (force) _updateState.value = UpdateUiState.Checking
            preferencesStore.setLastUpdateCheckMillis(now)

            when (
                val res = updateService.checkForUpdate(
                    repoSlug = repoSlug,
                    localVersionName = currentInfo.versionName,
                    localVersionCode = currentInfo.versionCode
                )
            ) {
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
            val msg = "Bu sürümde indirilebilir geçerli bir APK dosyası bulunamadı."
            _updateState.value = UpdateUiState.Error(msg)
            _feedbackMessages.tryEmit(msg)
            return
        }
        if (apkDownloadJob?.isActive == true) {
            return
        }
        _updateState.value = UpdateUiState.Downloading(
            release = release,
            percent = 0,
            downloadedBytes = 0L,
            totalBytes = release.apkSizeBytes,
            bytesPerSecond = 0L
        )
        apkDownloadJob = viewModelScope.launch {
            try {
                updateService.downloadApk(
                    context = appContext,
                    downloadUrl = url,
                    versionTag = release.tagName,
                    expectedSizeBytes = release.apkSizeBytes
                ).collect { state ->
                    when (state) {
                        is ApkDownloadState.Downloading -> {
                            _updateState.value = UpdateUiState.Downloading(
                                release = release,
                                percent = state.progressPercent,
                                downloadedBytes = state.downloadedBytes,
                                totalBytes = state.totalBytes.takeIf { it > 0L } ?: release.apkSizeBytes,
                                bytesPerSecond = state.bytesPerSecond
                            )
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
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                apkDownloadJob = null
            }
        }
    }

    fun cancelApkDownload(release: AppReleaseInfo) {
        apkDownloadJob?.cancel()
        apkDownloadJob = null
        pendingInstallApkFile = null
        updateService.clearPartialDownloads(appContext)
        _updateState.value = UpdateUiState.Available(release)
    }

    fun installDownloadedApk(apkFile: File) {
        val verification = updateService.verifyApkBeforeInstall(appContext, apkFile)
        if (verification is ApkVerificationResult.Invalid) {
            runCatching { apkFile.delete() }
            pendingInstallApkFile = null
            _updateState.value = UpdateUiState.Error(verification.message)
            _feedbackMessages.tryEmit(verification.message)
            _showUpdateDialog.value = true
            return
        }

        if (!updateService.canRequestPackageInstalls(appContext)) {
            pendingInstallApkFile = apkFile
            val permIntent = updateService.createManageUnknownSourcesIntent(appContext, newTask = false)
            _updateInstallAction.tryEmit(UpdateInstallAction.RequestUnknownSourcesPermission(permIntent))
            _feedbackMessages.tryEmit("Kurulum için 'Bu kaynaktan izin ver' ayarını açın; geri döndüğünüzde kurulum otomatik devam edecektir.")
            return
        }

        pendingInstallApkFile = null
        runCatching {
            updateService.createInstallApkIntent(appContext, apkFile, newTask = false, returnResult = true)
        }.onSuccess { installIntent ->
            _updateInstallAction.tryEmit(UpdateInstallAction.LaunchPackageInstaller(installIntent))
        }.onFailure { err ->
            val msg = err.localizedMessage ?: "Paket yükleyici başlatılamadı."
            _updateState.value = UpdateUiState.Error(msg)
            _feedbackMessages.tryEmit(msg)
        }
    }

    fun onUnknownSourcesPermissionResult() {
        val pending = pendingInstallApkFile ?: return
        if (updateService.canRequestPackageInstalls(appContext)) {
            pendingInstallApkFile = null
            installDownloadedApk(pending)
        } else {
            _feedbackMessages.tryEmit("Yükleme izni verilmedi. Güncellemeyi kurmak için ayarlardan izin vermeniz gerekir.")
        }
    }

    fun onApkInstallerActivityResult() {
        viewModelScope.launch {
            reconcilePostUpdateVersionCache()
        }
    }

    private fun readInstalledVersionSnapshot(context: Context): AppVersionInfo {
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
        }.getOrNull()
        val versionName = pkgInfo?.versionName?.takeIf { it.isNotBlank() } ?: BuildConfig.VERSION_NAME
        val versionCode = pkgInfo?.let { PackageInfoCompat.getLongVersionCode(it).toInt() }
            ?.takeIf { it > 0 }
            ?: BuildConfig.VERSION_CODE
        return AppVersionInfo(versionName = versionName, versionCode = versionCode)
    }

    // --- AI DOCUMENT / IMAGE / TEXT EXTRACTION ---

    fun openAiAssistant(hint: AiRecordCategory? = null) {
        _aiPreferredHint.value = hint
        if (_aiState.value is AiExtractionUiState.Error) {
            _aiState.value = AiExtractionUiState.Idle
        }
        _showAiSourceSheet.value = true
    }

    fun closeAiSourceSheet() {
        _showAiSourceSheet.value = false
        if (_aiState.value is AiExtractionUiState.Error || _aiState.value is AiExtractionUiState.Idle) {
            _aiState.value = AiExtractionUiState.Idle
        }
    }

    fun analyzeTextWithAi(rawText: String, hint: AiRecordCategory? = _aiPreferredHint.value) {
        if (rawText.isBlank()) {
            _aiState.value = AiExtractionUiState.Error("Lütfen analiz edilecek e-posta, SMS veya bildirim metnini yapıştırın.")
            return
        }
        viewModelScope.launch {
            cleanupCurrentAiTempFile()
            _aiState.value = AiExtractionUiState.Analyzing("Belgen inceleniyor...")
            try {
                val draft = aiExtractor.analyzeText(rawText, hint) { stage ->
                    _aiState.value = AiExtractionUiState.Analyzing(stage)
                }
                routeExtractedDraft(draft, hint)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "AI text analysis failed", e)
                _aiState.value = AiExtractionUiState.Error(formatAiErrorMessage(e))
            }
        }
    }

    fun analyzeImageUriWithAi(uri: Uri, hint: AiRecordCategory? = _aiPreferredHint.value) {
        viewModelScope.launch {
            cleanupCurrentAiTempFile()
            _aiState.value = AiExtractionUiState.Analyzing("Belgen inceleniyor...")
            try {
                val draft = aiExtractor.analyzeImageUri(appContext, uri, hint) { stage ->
                    _aiState.value = AiExtractionUiState.Analyzing(stage)
                }
                routeExtractedDraft(draft, hint)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "AI image analysis failed", e)
                _aiState.value = AiExtractionUiState.Error(formatAiErrorMessage(e))
            }
        }
    }

    fun analyzeDocumentUriWithAi(uri: Uri, hint: AiRecordCategory? = _aiPreferredHint.value) {
        viewModelScope.launch {
            cleanupCurrentAiTempFile()
            _aiState.value = AiExtractionUiState.Analyzing("Belgen inceleniyor...")
            try {
                val draft = aiExtractor.analyzeDocumentUri(appContext, uri, hint) { stage ->
                    _aiState.value = AiExtractionUiState.Analyzing(stage)
                }
                routeExtractedDraft(draft, hint)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "AI document analysis failed", e)
                _aiState.value = AiExtractionUiState.Error(formatAiErrorMessage(e))
            }
        }
    }

    private fun routeExtractedDraft(draft: AiExtractionDraft, hint: AiRecordCategory?) {
        _showAiSourceSheet.value = false
        val needsUserCategory = draft.detectedCategory == AiRecordCategory.UNKNOWN ||
            (draft.categoryConfidence == FieldConfidence.LOW && hint == null)
        _aiState.value = if (needsUserCategory) {
            AiExtractionUiState.NeedsCategorySelection(draft)
        } else {
            AiExtractionUiState.ReviewDraft(draft)
        }
    }

    fun selectAiCategory(category: AiRecordCategory) {
        if (category == AiRecordCategory.UNKNOWN) return
        val currentDraft = when (val state = _aiState.value) {
            is AiExtractionUiState.NeedsCategorySelection -> state.draft
            is AiExtractionUiState.ReviewDraft -> state.draft
            else -> return
        }
        val updated = TurkishDocumentParser.switchCategory(currentDraft, category)
        _aiState.value = AiExtractionUiState.ReviewDraft(updated)
    }

    fun updateAiDraft(transform: (AiExtractionDraft) -> AiExtractionDraft) {
        val current = _aiState.value
        if (current is AiExtractionUiState.ReviewDraft) {
            _aiState.value = AiExtractionUiState.ReviewDraft(transform(current.draft))
        }
    }

    fun retakeAiSource() {
        val hint = (_aiState.value as? AiExtractionUiState.ReviewDraft)?.draft?.detectedCategory
            ?.takeIf { it != AiRecordCategory.UNKNOWN } ?: _aiPreferredHint.value
        cleanupCurrentAiTempFile()
        _aiState.value = AiExtractionUiState.Idle
        _aiPreferredHint.value = hint
        _showAiSourceSheet.value = true
    }

    fun dismissAiReview() {
        cleanupCurrentAiTempFile()
        _aiState.value = AiExtractionUiState.Idle
        _showAiSourceSheet.value = false
    }

    /**
     * Explicit confirmation gate: Firestore is written ONLY when the user clicks "Onayla ve Kaydet".
     */
    fun confirmAndSaveAiDraft(
        draft: AiExtractionDraft,
        onSaved: (AiRecordCategory, String) -> Unit = { _, _ -> }
    ) {
        val validationError = validateDraftForSave(draft)
        if (validationError != null) {
            _feedbackMessages.tryEmit(validationError)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val persistedAttachmentUri = if (draft.saveAttachment && !draft.tempFilePath.isNullOrBlank()) {
                DocumentAiExtractor.persistTempAttachment(appContext, draft)
            } else {
                DocumentAiExtractor.cleanupTempFile(draft.tempFilePath)
                ""
            }

            val result: Result<String> = when (draft.detectedCategory) {
                AiRecordCategory.WARRANTY -> {
                    val months = (draft.warrantyMonths ?: 24).coerceIn(1, 240)
                    val endMillis = if (draft.warrantyEndDateMillis > 0L) {
                        draft.warrantyEndDateMillis
                    } else {
                        DateUtils.addMonthsToMillis(draft.purchaseDateMillis, months)
                    }
                    val invoiceUri = if (draft.sourceKind == AiInputKind.PDF || persistedAttachmentUri.isNotBlank()) {
                        persistedAttachmentUri
                    } else ""
                    repository.saveWarranty(
                        WarrantyItem(
                            productName = draft.productName.trim(),
                            brand = draft.brand.trim(),
                            model = draft.model.trim(),
                            category = draft.warrantyCategory,
                            purchaseDateMillis = draft.purchaseDateMillis,
                            warrantyMonths = months.toLong(),
                            warrantyEndDateMillis = endMillis,
                            price = (draft.price ?: 0.0).coerceAtLeast(0.0),
                            currency = CurrencyCode.fromRaw(draft.currency).code,
                            storeName = draft.storeName.trim(),
                            invoiceNumber = draft.invoiceNumber.trim(),
                            serialNumber = draft.serialNumber.trim(),
                            barcode = draft.warrantyBarcode.trim(),
                            invoiceUri = invoiceUri,
                            notes = draft.warrantyNotes.trim()
                        )
                    )
                }
                AiRecordCategory.SUBSCRIPTION -> {
                    val freq = SubscriptionFrequency.fromRaw(draft.subFrequency)
                    val cleanName = draft.subName.trim()
                    val cleanProvider = draft.provider.trim()
                    repository.saveSubscription(
                        SubscriptionItem(
                            name = cleanName,
                            provider = cleanProvider,
                            planName = draft.planName.trim(),
                            iconKey = draft.iconKey.ifBlank {
                                TurkishDocumentParser.inferIconKey(cleanName, cleanProvider)
                            },
                            amount = (draft.subAmount ?: 0.0).coerceAtLeast(0.0),
                            currency = CurrencyCode.fromRaw(draft.subCurrency).code,
                            frequency = freq.name,
                            customIntervalDays = draft.customIntervalDays.coerceIn(1, 3650).toLong(),
                            nextPaymentDateMillis = draft.nextPaymentDateMillis,
                            startDateMillis = draft.startDateMillis.coerceAtLeast(0L),
                            trialEndDateMillis = draft.trialEndDateMillis.coerceAtLeast(0L),
                            paymentMethodLabel = TurkishDocumentParser.normalizePaymentMethodLabel(draft.paymentMethodLabel),
                            category = draft.subCategory,
                            notes = draft.subNotes.trim()
                        )
                    )
                }
                AiRecordCategory.EXPIRY -> {
                    repository.saveProduct(
                        ExpiryProduct(
                            name = draft.expiryName.trim(),
                            brand = draft.expiryBrand.trim(),
                            category = draft.expiryCategory,
                            imageUri = persistedAttachmentUri,
                            expiryDateMillis = draft.expiryDateMillis,
                            productionDateMillis = draft.productionDateMillis.coerceAtLeast(0L),
                            lotNumber = draft.lotNumber.trim(),
                            quantity = draft.quantity.coerceIn(1, 10000).toLong(),
                            notes = draft.expiryNotes.trim(),
                            barcode = draft.expiryBarcode.trim()
                        )
                    )
                }
                AiRecordCategory.UNKNOWN -> Result.failure(IllegalStateException("Lütfen bir kayıt kategorisi seçin."))
            }

            _isBusy.value = false
            result.onSuccess { docId ->
                _aiState.value = AiExtractionUiState.Idle
                _showAiSourceSheet.value = false
                _feedbackMessages.tryEmit("${draft.detectedCategory.label} kaydı doğrulandı ve kaydedildi.")
                onSaved(draft.detectedCategory, docId)
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.localizedMessage ?: "Kayıt kaydedilemedi.")
            }
        }
    }

    private fun validateDraftForSave(draft: AiExtractionDraft): String? {
        return when (draft.detectedCategory) {
            AiRecordCategory.UNKNOWN -> "Lütfen kayıt türünü (Garanti, Abonelik veya Son Kullanma) seçin."
            AiRecordCategory.WARRANTY -> when {
                draft.productName.isBlank() -> "Ürün adı zorunludur."
                draft.purchaseDateMillis <= 0L -> "Lütfen satın alma tarihini seçin."
                draft.warrantyMonths == null || draft.warrantyMonths < 1 -> "Lütfen garanti süresini (ay) seçin."
                else -> null
            }
            AiRecordCategory.SUBSCRIPTION -> when {
                draft.subName.isBlank() -> "Abonelik adı zorunludur."
                draft.subFrequency.isNullOrBlank() -> "Lütfen ödeme sıklığını (aylık/yıllık vb.) seçin."
                draft.nextPaymentDateMillis <= 0L -> "Lütfen tam sonraki ödeme tarihini (gün/ay/yıl) seçin."
                else -> null
            }
            AiRecordCategory.EXPIRY -> when {
                draft.expiryName.isBlank() -> "Ürün adı zorunludur."
                draft.expiryDateMillis <= 0L -> "Lütfen son kullanma tarihini seçin."
                else -> null
            }
        }
    }

    private fun cleanupCurrentAiTempFile() {
        val path = when (val state = _aiState.value) {
            is AiExtractionUiState.NeedsCategorySelection -> state.draft.tempFilePath
            is AiExtractionUiState.ReviewDraft -> state.draft.tempFilePath
            else -> null
        }
        DocumentAiExtractor.cleanupTempFile(path)
    }

    private fun formatAiErrorMessage(e: Exception): String {
        val msg = e.message.orEmpty()
        return when {
            msg.contains("app check", ignoreCase = true) || msg.contains("403") ->
                "Güvenlik doğrulaması (App Check) tamamlanamadı. Lütfen ağ bağlantınızı kontrol edin."
            msg.contains("timeout", ignoreCase = true) ->
                "Analiz zaman aşımına uğradı. Lütfen tekrar deneyin."
            msg.contains("18 MB", ignoreCase = true) || msg.contains("20 MB", ignoreCase = true) -> msg
            msg.isNotBlank() && msg.length < 180 -> msg
            else -> "Belge analiz edilirken bir sorun oluştu. Lütfen tekrar deneyin."
        }
    }

    // --- BARCODE SCANNING & LOOKUP ---

    fun openBarcodeScanner(scope: BarcodeTargetScope) {
        _barcodeTargetScope.value = scope
        _barcodeScanState.value = BarcodeScanUiState.Idle
        _showBarcodeScanner.value = true
    }

    fun closeBarcodeScanner() {
        _showBarcodeScanner.value = false
        _barcodeScanState.value = BarcodeScanUiState.Idle
    }

    fun resetBarcodeLookup() {
        _barcodeScanState.value = BarcodeScanUiState.Idle
    }

    fun onBarcodeDetected(rawValue: String, formatLabel: String) {
        val normalized = BarcodeUtils.normalizeScannedBarcode(rawValue)
        if (normalized.isEmpty()) return
        val currentState = _barcodeScanState.value
        if (currentState is BarcodeScanUiState.LookingUp && currentState.barcode == normalized) return
        if (currentState is BarcodeScanUiState.Ready && currentState.barcode == normalized) return

        val warranties = (warrantiesState.value as? UiState.Success)?.data.orEmpty()
        val products = (productsState.value as? UiState.Success)?.data.orEmpty()
        val duplicates = BarcodeUtils.findDuplicates(normalized, warranties, products)

        _barcodeScanState.value = BarcodeScanUiState.LookingUp(normalized, formatLabel)
        viewModelScope.launch {
            val lookupResult = barcodeLookupService.lookupBarcode(normalized)
            _barcodeScanState.value = BarcodeScanUiState.Ready(
                barcode = normalized,
                formatLabel = formatLabel,
                lookup = lookupResult,
                duplicateMatch = duplicates
            )
        }
    }

    fun applyBarcodeToForm(prefill: BarcodePrefillData, target: BarcodeTargetScope) {
        when (target) {
            BarcodeTargetScope.WARRANTY_FORM -> _pendingWarrantyBarcodePrefill.value = prefill
            BarcodeTargetScope.EXPIRY_FORM -> _pendingExpiryBarcodePrefill.value = prefill
            BarcodeTargetScope.DASHBOARD -> Unit
        }
        closeBarcodeScanner()
    }

    fun consumeWarrantyBarcodePrefill() {
        _pendingWarrantyBarcodePrefill.value = null
    }

    fun consumeExpiryBarcodePrefill() {
        _pendingExpiryBarcodePrefill.value = null
    }

    override fun onCleared() {
        cleanupCurrentAiTempFile()
        super.onCleared()
    }

    private companion object {
        const val TAG = "TamiraVM"
        const val STOP_TIMEOUT = 5000L
        const val UPDATE_THROTTLE_MS = 15 * 60 * 1000L
    }
}
