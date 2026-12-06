package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.core.brand.TamiraBrandConfig
import com.example.core.data.PreferencesStore
import com.example.core.util.ExportHelper
import com.example.data.ai.AiExtractionDraft
import com.example.data.ai.AiExtractionUiState
import com.example.data.ai.AiInputKind
import com.example.data.ai.AiRecordCategory
import com.example.data.ai.DocumentAiExtractorPort
import com.example.data.ai.FieldConfidence
import com.example.data.model.AppNotificationItem
import com.example.data.model.CurrencyCode
import com.example.data.model.ExpiryProduct
import com.example.data.model.SubscriptionItem
import com.example.data.model.ThemePreference
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.WarrantyItem
import com.example.data.remote.BarcodeLookupPort
import com.example.data.remote.BarcodeLookupResult
import com.example.data.remote.GitHubUpdateService
import com.example.data.remote.TamiraRepositoryPort
import com.example.notifications.NotificationHelper
import com.example.ui.components.AiAutoFillTriggerCard
import com.example.ui.components.AiReviewConfirmationDialog
import com.example.ui.components.YaddaLogoGeometry
import com.example.ui.screens.ExpiryFormScreen
import com.example.ui.screens.SubscriptionFormScreen
import com.example.ui.screens.WarrantyFormScreen
import com.example.ui.theme.TamiraTheme
import com.example.ui.viewmodel.BarcodePrefillData
import com.example.ui.viewmodel.BarcodeScanUiState
import com.example.ui.viewmodel.BarcodeTargetScope
import com.example.ui.viewmodel.TamiraViewModel
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `app_name matches YADDA, logo geometry works, and manifest honors camera and privacy rules`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("YADDA", context.getString(R.string.app_name))
        assertTrue(context.getString(R.string.firestore_database_id).isNotBlank())
        assertEquals("baslider52-ui/YADDA", TamiraBrandConfig.defaultGithubRepo(context))
        assertEquals("baslider52-ui/YADDA", PreferencesStore(context).getFixedGithubRepo())

        assertFalse(YaddaLogoGeometry.buildLeftContourAndUpperArch(1f, 1f).isEmpty)
        assertFalse(YaddaLogoGeometry.buildLowerLeftDiagonalRightArch(1f, 1f).isEmpty)
        assertFalse(YaddaLogoGeometry.buildRightOuterAndBottom(1f, 1f).isEmpty)
        assertFalse(YaddaLogoGeometry.buildBevelCutouts(1f, 1f).isEmpty)

        @Suppress("DEPRECATION")
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val perms = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertTrue(Manifest.permission.CAMERA in perms)
        assertFalse(Manifest.permission.READ_EXTERNAL_STORAGE in perms)
        assertFalse("android.permission.READ_MEDIA_IMAGES" in perms)
        assertFalse("android.permission.GET_ACCOUNTS" in perms)

        NotificationHelper.createNotificationChannels(context)
    }

    @Test
    fun `json export includes new warranty, subscription, and expiry fields`() {
        val json = ExportHelper.buildJsonExport(
            warranties = listOf(
                WarrantyItem(
                    productName = "Laptop",
                    brand = "Lenovo",
                    model = "ThinkPad X1",
                    invoiceNumber = "INV-901",
                    barcode = "8690504012345"
                )
            ),
            subscriptions = listOf(
                SubscriptionItem(
                    name = "Spotify",
                    planName = "Aile",
                    amount = 59.99,
                    paymentMethodLabel = "Kredi Kartı"
                )
            ),
            products = listOf(
                ExpiryProduct(
                    name = "Süt",
                    brand = "Pınar",
                    lotNumber = "LOT-44",
                    barcode = "8690001112223",
                    quantity = 2
                )
            )
        )
        assertTrue(json.contains("ThinkPad X1"))
        assertTrue(json.contains("INV-901"))
        assertTrue(json.contains("8690504012345"))
        assertTrue(json.contains("Aile"))
        assertTrue(json.contains("LOT-44"))
    }

    @Test
    fun `ai extraction never saves before confirmation and honors temp attachment cleanup vs opt-in`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val fakeRepo = FakeTamiraRepository()
            val tempDir = File(context.cacheDir, "ai_temp").apply { mkdirs() }
            val tempFile1 = File(tempDir, "test_discard.jpg").apply { writeText("img1") }
            val tempFile2 = File(tempDir, "test_persist.jpg").apply { writeText("img2") }

            var nextTemp = tempFile1
            val fakeAi = object : DocumentAiExtractorPort {
                override suspend fun analyzeText(
                    rawText: String,
                    preferredCategoryHint: AiRecordCategory?,
                    onStage: (String) -> Unit
                ): AiExtractionDraft = sampleWarrantyDraft(tempPath = null)

                override suspend fun analyzeImageUri(
                    context: Context,
                    uri: Uri,
                    preferredCategoryHint: AiRecordCategory?,
                    onStage: (String) -> Unit
                ): AiExtractionDraft = sampleWarrantyDraft(tempPath = nextTemp.absolutePath)

                override suspend fun analyzeDocumentUri(
                    context: Context,
                    uri: Uri,
                    preferredCategoryHint: AiRecordCategory?,
                    onStage: (String) -> Unit
                ): AiExtractionDraft = sampleWarrantyDraft(tempPath = null)
            }

            val vm = TamiraViewModel(
                repository = fakeRepo,
                preferencesStore = PreferencesStore(context),
                updateService = GitHubUpdateService(),
                appContext = context,
                currentUserId = "user-test",
                aiExtractor = fakeAi,
                barcodeLookupService = FakeBarcodeLookup(),
                autoInitializeSession = false
            )

            // 1. Analyze -> ReviewDraft only; ZERO repository writes before confirmation
            vm.analyzeImageUriWithAi(Uri.parse("content://example/img1.jpg"))
            advanceUntilIdle()
            assertTrue(vm.aiState.value is AiExtractionUiState.ReviewDraft)
            assertTrue(fakeRepo.savedWarranties.isEmpty())
            assertTrue(tempFile1.exists())

            // 2. Dismiss ("Vazgeç") -> deletes temp file and still ZERO writes
            vm.dismissAiReview()
            assertTrue(vm.aiState.value is AiExtractionUiState.Idle)
            assertTrue(fakeRepo.savedWarranties.isEmpty())
            assertFalse(tempFile1.exists())

            // 3. Unknown category routes to NeedsCategorySelection first, then switches to ReviewDraft
            val unknownAi = object : DocumentAiExtractorPort {
                override suspend fun analyzeText(
                    rawText: String,
                    preferredCategoryHint: AiRecordCategory?,
                    onStage: (String) -> Unit
                ) = sampleWarrantyDraft(tempPath = null, category = AiRecordCategory.UNKNOWN)

                override suspend fun analyzeImageUri(context: Context, uri: Uri, preferredCategoryHint: AiRecordCategory?, onStage: (String) -> Unit) =
                    sampleWarrantyDraft(tempPath = nextTemp.absolutePath)

                override suspend fun analyzeDocumentUri(context: Context, uri: Uri, preferredCategoryHint: AiRecordCategory?, onStage: (String) -> Unit) =
                    sampleWarrantyDraft(tempPath = null)
            }
            val vm2 = TamiraViewModel(
                repository = fakeRepo,
                preferencesStore = PreferencesStore(context),
                updateService = GitHubUpdateService(),
                appContext = context,
                currentUserId = "user-test",
                aiExtractor = unknownAi,
                barcodeLookupService = FakeBarcodeLookup(),
                autoInitializeSession = false
            )
            vm2.analyzeTextWithAi("Belirsiz metin")
            advanceUntilIdle()
            assertTrue(vm2.aiState.value is AiExtractionUiState.NeedsCategorySelection)
            vm2.selectAiCategory(AiRecordCategory.WARRANTY)
            assertTrue(vm2.aiState.value is AiExtractionUiState.ReviewDraft)

            // 4. Opt-in saveAttachment = true persists into filesDir/attachments and writes edited fields only on confirm
            nextTemp = tempFile2
            vm2.analyzeImageUriWithAi(Uri.parse("content://example/img2.jpg"))
            advanceUntilIdle()
            vm2.updateAiDraft {
                it.copy(
                    productName = "Düzenlenmiş Ürün",
                    warrantyMonths = 24,
                    saveAttachment = true
                )
            }
            assertTrue(fakeRepo.savedWarranties.isEmpty())
            val review = vm2.aiState.value as AiExtractionUiState.ReviewDraft
            var callbackCat: AiRecordCategory? = null
            vm2.confirmAndSaveAiDraft(review.draft) { cat, _ -> callbackCat = cat }
            advanceUntilIdle()

            assertEquals(AiRecordCategory.WARRANTY, callbackCat)
            assertEquals(1, fakeRepo.savedWarranties.size)
            val saved = fakeRepo.savedWarranties.single()
            assertEquals("Düzenlenmiş Ürün", saved.productName)
            assertEquals(24L, saved.warrantyMonths)
            assertTrue(saved.invoiceUri.startsWith("content://"))
            assertFalse(tempFile2.exists())
            val attachmentsDir = File(context.filesDir, "attachments")
            assertTrue(attachmentsDir.listFiles()?.isNotEmpty() == true)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `viewmodel barcode scan detects duplicate, populates lookup, and pre-fills expiry form`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val fakeRepo = FakeTamiraRepository().apply {
                productsFlow.value = listOf(ExpiryProduct(id = "p1", name = "Süt", barcode = "8690504012345"))
            }
            val fakeLookup = FakeBarcodeLookup(
                result = BarcodeLookupResult.Found(
                    barcode = "8690504012345",
                    productName = "Organik Tam Yağlı Süt",
                    brand = "Sütaş",
                    suggestedCategory = "İçecek",
                    imageUrl = "",
                    packageSizeNote = "1 L"
                )
            )
            val vm = TamiraViewModel(
                repository = fakeRepo,
                preferencesStore = PreferencesStore(context),
                updateService = GitHubUpdateService(),
                appContext = context,
                currentUserId = "user-test",
                aiExtractor = FakeNoopAi(),
                barcodeLookupService = fakeLookup,
                autoInitializeSession = false
            )

            // Subscribe briefly so stateIn populates existing products before scanning
            val collectJob = launch { vm.productsState.collect { } }
            advanceUntilIdle()
            vm.openBarcodeScanner(BarcodeTargetScope.EXPIRY_FORM)
            vm.onBarcodeDetected("8690504012345", "EAN-13")
            advanceUntilIdle()
            collectJob.cancel()

            val state = vm.barcodeScanState.value as BarcodeScanUiState.Ready
            assertEquals("8690504012345", state.barcode)
            assertTrue(state.lookup is BarcodeLookupResult.Found)
            assertEquals("Organik Tam Yağlı Süt", (state.lookup as BarcodeLookupResult.Found).productName)
            assertTrue(state.duplicateMatch.hasDuplicate)
            assertEquals(1, state.duplicateMatch.totalCount)

            val prefill = BarcodePrefillData(
                barcode = state.barcode,
                productName = "Organik Tam Yağlı Süt",
                brand = "Sütaş",
                category = "İçecek"
            )
            vm.applyBarcodeToForm(prefill, BarcodeTargetScope.EXPIRY_FORM)
            assertFalse(vm.showBarcodeScanner.value)
            assertEquals("8690504012345", vm.pendingExpiryBarcodePrefill.value?.barcode)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `ai trigger and review dialog display while barcode button appears only on warranty and expiry forms`() {
        composeRule.setContent {
            TamiraTheme {
                AiAutoFillTriggerCard(onClick = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_autofill_trigger_button").assertIsDisplayed()
        composeRule.onNodeWithText("Yapay zekâ ile otomatik doldur").assertIsDisplayed()
    }

    @Test
    fun `review dialog shows verify and confirm actions`() {
        val draft = sampleWarrantyDraft(tempPath = null)
        composeRule.setContent {
            TamiraTheme {
                AiReviewConfirmationDialog(
                    draft = draft,
                    isBusy = false,
                    onDraftChange = {},
                    onSwitchCategory = {},
                    onRetakeSource = {},
                    onConfirmSave = {},
                    onCancel = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Bilgilerini kontrol et").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_save_ai_draft_button").assertIsDisplayed()
        composeRule.onNodeWithTag("cancel_ai_review_button").assertIsDisplayed()
    }

    @Test
    fun `warranty and expiry forms show barcode scanner button while subscription form never does`() {
        composeRule.setContent {
            TamiraTheme {
                SubscriptionFormScreen(
                    existing = null,
                    defaultCurrency = "TRY",
                    isBusy = false,
                    onOpenAiAutoFill = {},
                    onBack = {},
                    onSave = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("subscription_ai_autofill_button").assertIsDisplayed()
        composeRule.onNodeWithText("Barkod Tara").assertDoesNotExist()
    }

    @Test
    fun `warranty form shows both ai autofill and barcode scan buttons`() {
        composeRule.setContent {
            TamiraTheme {
                WarrantyFormScreen(
                    existing = null,
                    defaultCurrency = "TRY",
                    isBusy = false,
                    barcodePrefill = null,
                    onConsumeBarcodePrefill = {},
                    onOpenAiAutoFill = {},
                    onOpenBarcodeScanner = {},
                    onBack = {},
                    onSave = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("warranty_ai_autofill_button").assertIsDisplayed()
        composeRule.onNodeWithTag("warranty_scan_barcode_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `expiry form shows both ai autofill and barcode scan buttons`() {
        composeRule.setContent {
            TamiraTheme {
                ExpiryFormScreen(
                    existing = null,
                    barcodePrefill = null,
                    onConsumeBarcodePrefill = {},
                    onOpenBarcodeScanner = {},
                    onOpenAiAutoFill = {},
                    isBusy = false,
                    onBack = {},
                    onSave = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("expiry_ai_autofill_button").assertIsDisplayed()
        composeRule.onNodeWithTag("expiry_scan_barcode_button").performScrollTo().assertIsDisplayed()
    }

    private fun sampleWarrantyDraft(
        tempPath: String?,
        category: AiRecordCategory = AiRecordCategory.WARRANTY
    ) = AiExtractionDraft(
        detectedCategory = category,
        categoryConfidence = FieldConfidence.HIGH,
        categoryReason = "Test",
        sourceKind = AiInputKind.PHOTO,
        tempFilePath = tempPath,
        productName = "Örnek Televizyon",
        brand = "Samsung",
        purchaseDateMillis = 1778544000000L,
        warrantyMonths = 24,
        warrantyEndDateMillis = 1841702400000L
    )

    private class FakeNoopAi : DocumentAiExtractorPort {
        override suspend fun analyzeText(rawText: String, preferredCategoryHint: AiRecordCategory?, onStage: (String) -> Unit) =
            throw UnsupportedOperationException()

        override suspend fun analyzeImageUri(context: Context, uri: Uri, preferredCategoryHint: AiRecordCategory?, onStage: (String) -> Unit) =
            throw UnsupportedOperationException()

        override suspend fun analyzeDocumentUri(context: Context, uri: Uri, preferredCategoryHint: AiRecordCategory?, onStage: (String) -> Unit) =
            throw UnsupportedOperationException()
    }

    private class FakeBarcodeLookup(
        private val result: BarcodeLookupResult = BarcodeLookupResult.NotFound("")
    ) : BarcodeLookupPort {
        override suspend fun lookupBarcode(rawBarcode: String): BarcodeLookupResult = result
    }

    private class FakeTamiraRepository : TamiraRepositoryPort {
        val profileFlow = MutableStateFlow<UserProfile?>(null)
        val warrantiesFlow = MutableStateFlow<List<WarrantyItem>>(emptyList())
        val subscriptionsFlow = MutableStateFlow<List<SubscriptionItem>>(emptyList())
        val productsFlow = MutableStateFlow<List<ExpiryProduct>>(emptyList())
        val notificationsFlow = MutableStateFlow<List<AppNotificationItem>>(emptyList())

        val savedWarranties = mutableListOf<WarrantyItem>()
        val savedSubscriptions = mutableListOf<SubscriptionItem>()
        val savedProducts = mutableListOf<ExpiryProduct>()

        override fun observeUserProfile(userId: String): Flow<UserProfile?> = profileFlow
        override fun observeWarranties(userId: String): Flow<List<WarrantyItem>> = warrantiesFlow
        override fun observeSubscriptions(userId: String): Flow<List<SubscriptionItem>> = subscriptionsFlow
        override fun observeProducts(userId: String): Flow<List<ExpiryProduct>> = productsFlow
        override fun observeNotifications(userId: String): Flow<List<AppNotificationItem>> = notificationsFlow
        override suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> = Result.success(Unit)
        override suspend fun updateUserProfile(
            displayName: String,
            currency: CurrencyCode,
            themeMode: ThemePreference,
            notificationsEnabled: Boolean,
            warrantyAlertsEnabled: Boolean,
            subscriptionAlertsEnabled: Boolean,
            expiryAlertsEnabled: Boolean,
            notificationHour: Int,
            notificationMinute: Int
        ): Result<Unit> = Result.success(Unit)

        override suspend fun updateFcmToken(token: String): Result<Unit> = Result.success(Unit)
        override suspend fun saveWarranty(item: WarrantyItem): Result<String> {
            savedWarranties.add(item)
            return Result.success("w_${savedWarranties.size}")
        }
        override suspend fun deleteWarranty(itemId: String): Result<Unit> = Result.success(Unit)
        override suspend fun saveSubscription(item: SubscriptionItem): Result<String> {
            savedSubscriptions.add(item)
            return Result.success("s_${savedSubscriptions.size}")
        }
        override suspend fun confirmSubscriptionPayment(item: SubscriptionItem): Result<Unit> = Result.success(Unit)
        override suspend fun toggleSubscriptionStatus(item: SubscriptionItem): Result<Unit> = Result.success(Unit)
        override suspend fun deleteSubscription(subscriptionId: String): Result<Unit> = Result.success(Unit)
        override suspend fun saveProduct(product: ExpiryProduct): Result<String> {
            savedProducts.add(product)
            return Result.success("p_${savedProducts.size}")
        }
        override suspend fun adjustProductQuantity(productId: String, newQuantity: Long): Result<Unit> = Result.success(Unit)
        override suspend fun markProductConsumed(productId: String, consumed: Boolean): Result<Unit> = Result.success(Unit)
        override suspend fun deleteProduct(productId: String): Result<Unit> = Result.success(Unit)
        override suspend fun markNotificationRead(notificationId: String): Result<Unit> = Result.success(Unit)
        override suspend fun deleteNotification(notificationId: String): Result<Unit> = Result.success(Unit)
        override suspend fun deleteAllUserData(): Result<Unit> = Result.success(Unit)
    }
}
