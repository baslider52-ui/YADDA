package com.example

import android.Manifest
import android.app.Application
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ApplicationProvider
import kotlin.math.abs
import kotlin.math.roundToInt
import com.example.data.ai.AiExtractionDraft
import com.example.data.ai.AiExtractionUiState
import com.example.data.ai.AiInputKind
import com.example.data.ai.AiRecordCategory
import com.example.data.ai.FieldConfidence
import com.example.data.model.AppNotificationItem
import com.example.data.model.ExpiryProduct
import com.example.data.model.SubscriptionItem
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.WarrantyItem
import com.example.data.remote.AppReleaseInfo
import com.example.data.remote.BarcodeDuplicateMatch
import com.example.data.remote.BarcodeLookupResult
import com.example.ui.auth.AuthScreen
import com.example.ui.components.AiCategorySelectionDialog
import com.example.ui.components.AiReviewConfirmationDialog
import com.example.ui.components.AiSourcePickerSheet
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.YaddaSplashScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpiryDetailScreen
import com.example.ui.screens.ExpiryFormScreen
import com.example.ui.screens.ExpiryListScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SubscriptionDetailScreen
import com.example.ui.screens.SubscriptionFormScreen
import com.example.ui.screens.SubscriptionListScreen
import com.example.ui.screens.UpdateAvailableDialog
import com.example.ui.screens.WarrantyDetailScreen
import com.example.ui.screens.WarrantyFormScreen
import com.example.ui.screens.WarrantyListScreen
import com.example.ui.theme.TamiraTheme
import com.example.ui.viewmodel.BarcodeScanUiState
import com.example.ui.viewmodel.BarcodeTargetScope
import com.example.ui.viewmodel.DashboardSummary
import com.example.ui.viewmodel.UpcomingEventItem
import com.example.ui.viewmodel.UpcomingType
import com.example.ui.viewmodel.UpdateUiState
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w320dp-h568dp-xxhdpi")
class ResponsiveLayoutRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun setCompactLargeFontContent(content: @Composable () -> Unit) {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.6f)
            ) {
                TamiraTheme {
                    Box(modifier = Modifier.fillMaxSize().testTag("test_root_viewport")) {
                        content()
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun SemanticsNodeInteraction.assertInsideViewportHorizontally(): SemanticsNodeInteraction {
        val rootBounds = composeRule.onNodeWithTag("test_root_viewport")
            .fetchSemanticsNode()
            .boundsInRoot
        val node: SemanticsNode = fetchSemanticsNode()
        val bounds = node.boundsInRoot
        assertTrue(
            "Expected node left (${bounds.left}) >= root left (${rootBounds.left}) for $bounds",
            bounds.left >= rootBounds.left - 2f
        )
        assertTrue(
            "Expected node right (${bounds.right}) <= root right (${rootBounds.right}) for $bounds",
            bounds.right <= rootBounds.right + 2f
        )
        assertTrue(
            "Expected non-empty width (${bounds.width}) and height (${bounds.height})",
            bounds.width > 0f && bounds.height > 0f
        )
        return this
    }

    private fun ensureTestFirebaseApp() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            val options = FirebaseOptions.Builder()
                .setApplicationId("1:1234567890:android:abcdef123456")
                .setApiKey("AIzaSyTestKeyForUnitTestsOnly1234567890")
                .setProjectId("yadda-test-project")
                .build()
            FirebaseApp.initializeApp(context, options)
        }
    }

    @Test
    fun `1_compact_dashboard_large_font_stays_within_bounds_and_scrolls_cleanly`() {
        val summary = DashboardSummary(
            totalProductsCount = 14,
            activeSubscriptionsCount = 6,
            upcomingWarrantiesCount = 2,
            upcomingExpiryCount = 3,
            monthlySubscriptionCostByCurrency = mapOf("TRY" to 1249.50, "USD" to 19.99, "EUR" to 12.00),
            upcoming7Days = listOf(
                UpcomingEventItem(
                    id = "u1",
                    title = "Çok Uzun İsimli Profesyonel Kurutmalı Çamaşır Makinesi Garantisi",
                    subtitle = "Garanti • 3 gün kaldı",
                    categoryType = UpcomingType.WARRANTY,
                    daysRemaining = 3,
                    targetMillis = 1800000000000L
                )
            ),
            unreadNotificationsCount = 2
        )
        val notifications = listOf(
            AppNotificationItem(
                id = "n1",
                title = "Acil Garanti Bitiş Uyarısı — Uzun Başlıklı Bildirim Kartı Kontrolü",
                message = "Bu ürünün garanti süresi 3 gün içinde dolacaktır.",
                category = "WARRANTY"
            )
        )
        setCompactLargeFontContent {
            DashboardScreen(
                profileState = UiState.Success(UserProfile(displayName = "Ahmet Yılmaz Uzun İsim")),
                summary = summary,
                notificationsState = UiState.Success(notifications),
                onOpenNotifications = {},
                onOpenProfile = {},
                onOpenAiAutoFill = {},
                onOpenBarcodeScanner = {},
                onQuickAddWarranty = {},
                onQuickAddSubscription = {},
                onQuickAddProduct = {},
                onOpenUpcomingItem = {},
                onOpenNotificationItem = {}
            )
        }

        composeRule.onNodeWithTag("dashboard_ai_autofill")
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasText("Barkod Tara"))
        composeRule.onNodeWithTag("dashboard_scan_barcode")
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasText("Bu Ayki Abonelik Gideri"))
        composeRule.onNodeWithText("Bu Ayki Abonelik Gideri")
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasText("Yaklaşanlar"))
        composeRule.onNodeWithText("Yaklaşanlar")
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
    }

    @Test
    fun `2a_warranty_form_reaches_all_actions_on_320dp_large_font`() {
        setCompactLargeFontContent {
            WarrantyFormScreen(
                existing = null,
                defaultCurrency = "TRY",
                isBusy = false,
                onOpenAiAutoFill = {},
                onOpenBarcodeScanner = {},
                onBack = {},
                onSave = {}
            )
        }

        composeRule.onNodeWithTag("warranty_ai_autofill_button")
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
        composeRule.onNodeWithTag("warranty_scan_barcode_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
        composeRule.onNodeWithTag("save_warranty_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
    }

    @Test
    fun `2b_warranty_detail_fits_long_title_on_320dp_large_font`() {
        val longTitle = "Çok Uzun İsimli Profesyonel Endüstriyel Çamaşır ve Kurutma Makinesi Model X9000 Pro"
        setCompactLargeFontContent {
            WarrantyDetailScreen(
                item = WarrantyItem(
                    id = "w1",
                    productName = longTitle,
                    brand = "Bosch",
                    model = "Serie 8 Pro",
                    category = "Beyaz Eşya",
                    purchaseDateMillis = 1710000000000L,
                    warrantyEndDateMillis = 1800000000000L,
                    warrantyMonths = 24,
                    price = 38990.0,
                    currency = "TRY",
                    storeName = "Teknosa Mağazacılık İstanbul Avrupa Merkez Şubesi"
                ),
                onBack = {},
                onEdit = {},
                onDelete = {}
            )
        }
        composeRule.onNodeWithText(longTitle)
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
    }

    @Test
    fun `3_long_titles_in_warranty_list_never_overflow_cards`() {
        val longTitle = "Çok Uzun İsimli Profesyonel Endüstriyel Çamaşır ve Kurutma Makinesi Model X9000 Pro"
        setCompactLargeFontContent {
            WarrantyListScreen(
                warrantiesState = UiState.Success(
                    listOf(
                        WarrantyItem(
                            id = "w1",
                            productName = longTitle,
                            brand = "Arçelik",
                            category = "Beyaz Eşya",
                            warrantyEndDateMillis = 1850000000000L
                        )
                    )
                ),
                onAddWarranty = {},
                onOpenAiAutoFill = {},
                onOpenBarcodeScanner = {},
                onOpenDetail = {}
            )
        }
        composeRule.onNodeWithText("Yapay Zekâ")
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
        composeRule.onNodeWithText("Barkod Tara")
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasText(longTitle))
        composeRule.onNodeWithText(longTitle)
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
    }

    @Test
    fun `4a_subscription_list_adapts_header_tabs_and_cards_on_compact_screen`() {
        setCompactLargeFontContent {
            SubscriptionListScreen(
                subscriptionsState = UiState.Success(
                    listOf(
                        SubscriptionItem(
                            id = "s1",
                            name = "Çok Uzun Kurumsal Bulut Depolama ve Tasarım Paketi Pro",
                            provider = "Adobe Creative Cloud",
                            amount = 1499.90,
                            currency = "TRY",
                            nextPaymentDateMillis = com.example.core.util.DateUtils.addDaysToMillis(
                                com.example.core.util.DateUtils.startOfTodayMillis(),
                                2
                            )
                        )
                    )
                ),
                defaultCurrency = "TRY",
                onAddSubscription = {},
                onOpenAiAutoFill = {},
                onOpenDetail = {},
                onConfirmPayment = {}
            )
        }
        composeRule.onNodeWithText("Abonelik Dedektifi")
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
        composeRule.onNodeWithText("Yapay Zekâ")
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasText("Ödemeyi Onayla", substring = true))
        composeRule.onNodeWithText("Ödemeyi Onayla", substring = true)
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
    }

    @Test
    fun `4b_subscription_form_and_detail_reach_all_actions_on_compact_screen`() {
        setCompactLargeFontContent {
            SubscriptionFormScreen(
                existing = null,
                defaultCurrency = "TRY",
                isBusy = false,
                onOpenAiAutoFill = {},
                onBack = {},
                onSave = {}
            )
        }
        composeRule.onNodeWithTag("save_subscription_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
    }

    @Test
    fun `4c_subscription_detail_displays_cleanly_on_compact_screen`() {
        setCompactLargeFontContent {
            SubscriptionDetailScreen(
                item = SubscriptionItem(
                    id = "s1",
                    name = "Çok Uzun Kurumsal Bulut Depolama ve Tasarım Paketi Pro",
                    provider = "Adobe Creative Cloud",
                    amount = 1499.90,
                    currency = "TRY",
                    nextPaymentDateMillis = 1850000000000L
                ),
                onBack = {},
                onEdit = {},
                onConfirmPayment = {},
                onToggleStatus = {},
                onDelete = {}
            )
        }
        composeRule.onNodeWithTag("confirm_subscription_payment_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
    }

    @Test
    fun `5a_expiry_list_stacks_quantity_and_consumed_button_cleanly`() {
        setCompactLargeFontContent {
            ExpiryListScreen(
                productsState = UiState.Success(
                    listOf(
                        ExpiryProduct(
                            id = "e1",
                            name = "Organik Tam Yağlı Uzun Ömürlü Probiyotik Kefir 1 Litre Özel Seri",
                            brand = "Altınkılıç",
                            category = "Gıda",
                            expiryDateMillis = 1850000000000L,
                            quantity = 3
                        )
                    )
                ),
                onAddProduct = {},
                onOpenAiAutoFill = {},
                onOpenBarcodeScanner = {},
                onOpenDetail = {},
                onAdjustQuantity = { _, _ -> },
                onMarkConsumed = { _, _ -> }
            )
        }
        composeRule.onNodeWithText("Tüketildi")
            .performScrollTo()
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
    }

    @Test
    fun `5b_expiry_form_and_detail_reach_save_and_consume_buttons_cleanly`() {
        setCompactLargeFontContent {
            ExpiryFormScreen(
                existing = null,
                isBusy = false,
                onOpenBarcodeScanner = {},
                onOpenAiAutoFill = {},
                onBack = {},
                onSave = {}
            )
        }
        composeRule.onNodeWithTag("save_expiry_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
    }

    @Test
    fun `5c_expiry_detail_displays_cleanly_on_compact_screen`() {
        setCompactLargeFontContent {
            ExpiryDetailScreen(
                product = ExpiryProduct(
                    id = "e1",
                    name = "Organik Tam Yağlı Uzun Ömürlü Probiyotik Kefir 1 Litre Özel Seri",
                    brand = "Altınkılıç",
                    category = "Gıda",
                    expiryDateMillis = 1850000000000L,
                    quantity = 3
                ),
                onBack = {},
                onEdit = {},
                onMarkConsumed = {},
                onDelete = {}
            )
        }
        composeRule.onNodeWithText("Tüketildi Olarak İşaretle")
            .performScrollTo()
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
    }

    private fun assertInsideViewportFullyAndAboveBottomInset(
        nodeInteraction: SemanticsNodeInteraction,
        bottomInsetPx: Float = 0f
    ) {
        val rootBounds = composeRule.onNodeWithTag("test_root_viewport")
            .fetchSemanticsNode()
            .boundsInRoot
        val bounds = nodeInteraction.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected node left (${bounds.left}) >= root left (${rootBounds.left}) for $bounds",
            bounds.left >= rootBounds.left - 2f
        )
        assertTrue(
            "Expected node right (${bounds.right}) <= root right (${rootBounds.right}) for $bounds",
            bounds.right <= rootBounds.right + 2f
        )
        assertTrue(
            "Expected node top (${bounds.top}) >= root top (${rootBounds.top}) for $bounds",
            bounds.top >= rootBounds.top - 2f
        )
        assertTrue(
            "Expected node bottom (${bounds.bottom}) <= root bottom minus inset (${rootBounds.bottom - bottomInsetPx}) for $bounds",
            bounds.bottom <= rootBounds.bottom - bottomInsetPx + 2f
        )
        assertTrue(
            "Expected non-empty width (${bounds.width}) and height (${bounds.height})",
            bounds.width > 0f && bounds.height > 0f
        )
    }

    private fun dispatchSystemInsets(
        hostView: View,
        statusBarPx: Int,
        navBarPx: Int,
        imePx: Int = 0
    ) {
        composeRule.runOnUiThread {
            val builder = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, statusBarPx, 0, 0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, navBarPx))
            if (imePx > 0) {
                builder.setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, imePx))
                builder.setVisible(WindowInsetsCompat.Type.ime(), true)
            }
            ViewCompat.dispatchApplyWindowInsets(hostView.rootView, builder.build())
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `6_ai_review_confirmation_dialog_fits_320dp_large_font_with_visible_bottom_buttons`() {
        val draft = AiExtractionDraft(
            detectedCategory = AiRecordCategory.WARRANTY,
            categoryConfidence = FieldConfidence.HIGH,
            sourceKind = AiInputKind.TEXT,
            productName = "Çok Uzun İsimli Akıllı Robot Süpürge Ultra Pro Max",
            brand = "Roborock",
            warrantyMonths = 24,
            warrantyNotes = (1..12).joinToString("\n") { "Garanti şartı satırı #$it - uzun belge açıklaması" },
            tempFilePath = "/tmp/fake-invoice.jpg",
            warnings = listOf("Fatura tarihi doğrulanmalı", "Seri numarası okunamadı")
        )
        var hostView: View? = null
        var densityPx = 3f
        var canceled = false
        var confirmed = false
        setCompactLargeFontContent {
            hostView = LocalView.current
            densityPx = LocalDensity.current.density
            AiReviewConfirmationDialog(
                draft = draft,
                isBusy = false,
                onDraftChange = {},
                onSwitchCategory = {},
                onRetakeSource = {},
                onConfirmSave = { confirmed = true },
                onCancel = { canceled = true }
            )
        }
        val statusBarPx = (24 * densityPx).roundToInt()
        val navBarPx = (48 * densityPx).roundToInt()
        dispatchSystemInsets(hostView!!, statusBarPx = statusBarPx, navBarPx = navBarPx)

        composeRule.onNodeWithText("Bilgilerini kontrol et").assertIsDisplayed()
        val cancelButton = composeRule.onNodeWithTag("cancel_ai_review_button").assertIsDisplayed()
        val confirmButton = composeRule.onNodeWithTag("confirm_save_ai_draft_button").assertIsDisplayed()
        assertInsideViewportFullyAndAboveBottomInset(cancelButton, bottomInsetPx = navBarPx.toFloat())
        assertInsideViewportFullyAndAboveBottomInset(confirmButton, bottomInsetPx = navBarPx.toFloat())

        val scrollBounds = composeRule.onNodeWithTag("ai_review_scroll_content").fetchSemanticsNode().boundsInRoot
        val bottomBarBounds = composeRule.onNodeWithTag("ai_review_bottom_bar").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Scrollable body bottom (${scrollBounds.bottom}) must stay above bottom bar top (${bottomBarBounds.top})",
            scrollBounds.bottom <= bottomBarBounds.top + 1f
        )

        val cancelBoundsBefore = cancelButton.fetchSemanticsNode().boundsInRoot
        val confirmBoundsBefore = confirmButton.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected minimum 48dp button height for cancel (${cancelBoundsBefore.height}) and confirm (${confirmBoundsBefore.height})",
            cancelBoundsBefore.height >= 48f * densityPx - 2f &&
                confirmBoundsBefore.height >= 48f * densityPx - 2f
        )

        // Scroll long form to the bottom switch and verify bottom buttons remain pinned and clickable
        composeRule.onNodeWithTag("ai_save_attachment_switch").performScrollTo().assertIsDisplayed()
        val cancelBoundsAfter = composeRule.onNodeWithTag("cancel_ai_review_button").fetchSemanticsNode().boundsInRoot
        val confirmBoundsAfter = composeRule.onNodeWithTag("confirm_save_ai_draft_button").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Bottom buttons must stay pinned during scroll",
            abs(cancelBoundsBefore.top - cancelBoundsAfter.top) < 2f &&
                abs(confirmBoundsBefore.top - confirmBoundsAfter.top) < 2f
        )
        composeRule.onNodeWithTag("confirm_save_ai_draft_button").performClick()
        assertTrue(confirmed)
        composeRule.onNodeWithTag("cancel_ai_review_button").performClick()
        assertTrue(canceled)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w390dp-h844dp-xxhdpi")
    fun `6b_ai_review_standard_phone_shows_side_by_side_buttons_above_navigation_bar`() {
        val draft = AiExtractionDraft(
            detectedCategory = AiRecordCategory.SUBSCRIPTION,
            categoryConfidence = FieldConfidence.HIGH,
            sourceKind = AiInputKind.PDF,
            sourcePreviewUri = "content://docs/invoice.pdf",
            subName = "Kurumsal Bulut Depolama ve Yedekleme Paketi",
            provider = "CloudCo",
            planName = "Pro 2 TB",
            subAmount = 299.90,
            subNotes = (1..15).joinToString("\n") { "Abonelik maddesi #$it - otomatik yenileme detayı" },
            tempFilePath = "/tmp/sub.pdf",
            warnings = listOf("Ödeme periyodunu kontrol edin")
        )
        var hostView: View? = null
        var densityPx = 3f
        composeRule.setContent {
            hostView = LocalView.current
            densityPx = LocalDensity.current.density
            TamiraTheme {
                Box(modifier = Modifier.fillMaxSize().testTag("test_root_viewport")) {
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
        }
        composeRule.waitForIdle()
        val navBarPx = (48 * densityPx).roundToInt()
        val statusBarPx = (24 * densityPx).roundToInt()
        dispatchSystemInsets(hostView!!, statusBarPx = statusBarPx, navBarPx = navBarPx)

        val cancelNode = composeRule.onNodeWithTag("cancel_ai_review_button").assertIsDisplayed()
        val confirmNode = composeRule.onNodeWithTag("confirm_save_ai_draft_button").assertIsDisplayed()
        assertInsideViewportFullyAndAboveBottomInset(cancelNode, bottomInsetPx = navBarPx.toFloat())
        assertInsideViewportFullyAndAboveBottomInset(confirmNode, bottomInsetPx = navBarPx.toFloat())

        val cancelBounds = cancelNode.fetchSemanticsNode().boundsInRoot
        val confirmBounds = confirmNode.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "On 390dp standard phone, buttons must be side-by-side (cancel.top=${cancelBounds.top}, confirm.top=${confirmBounds.top})",
            abs(cancelBounds.top - confirmBounds.top) < 4f && cancelBounds.right < confirmBounds.left
        )

        composeRule.onNodeWithTag("ai_save_attachment_switch").performScrollTo().assertIsDisplayed()
        assertInsideViewportFullyAndAboveBottomInset(
            composeRule.onNodeWithTag("confirm_save_ai_draft_button"),
            bottomInsetPx = navBarPx.toFloat()
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "w360dp-h780dp-xxhdpi")
    fun `6c_ai_review_lifts_bottom_buttons_cleanly_above_ime_keyboard_without_clipping`() {
        val draft = AiExtractionDraft(
            detectedCategory = AiRecordCategory.EXPIRY,
            categoryConfidence = FieldConfidence.HIGH,
            sourceKind = AiInputKind.TEXT,
            expiryName = "Multivitamin 60 Kapsül",
            expiryBrand = "VitaCo",
            expiryNotes = "Serin ve kuru yerde saklayınız."
        )
        var hostView: View? = null
        var densityPx = 3f
        composeRule.setContent {
            hostView = LocalView.current
            densityPx = LocalDensity.current.density
            TamiraTheme {
                Box(modifier = Modifier.fillMaxSize().testTag("test_root_viewport")) {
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
        }
        composeRule.waitForIdle()
        val navBarPx = (48 * densityPx).roundToInt()
        val statusBarPx = (24 * densityPx).roundToInt()
        val imePx = (260 * densityPx).roundToInt()
        dispatchSystemInsets(hostView!!, statusBarPx = statusBarPx, navBarPx = navBarPx, imePx = imePx)

        val cancelNode = composeRule.onNodeWithTag("cancel_ai_review_button").assertIsDisplayed()
        val confirmNode = composeRule.onNodeWithTag("confirm_save_ai_draft_button").assertIsDisplayed()
        assertInsideViewportFullyAndAboveBottomInset(cancelNode, bottomInsetPx = imePx.toFloat())
        assertInsideViewportFullyAndAboveBottomInset(confirmNode, bottomInsetPx = imePx.toFloat())
    }

    @Test
    fun `7a_barcode_scanner_permission_rationale_fits_compact_screen`() {
        setCompactLargeFontContent {
            BarcodeScannerDialog(
                scanState = BarcodeScanUiState.Idle,
                targetScope = BarcodeTargetScope.DASHBOARD,
                onBarcodeDetected = { _, _ -> },
                onRetryScan = {},
                onApplyToTarget = { _, _ -> },
                onDismiss = {}
            )
        }
        composeRule.onNodeWithTag("grant_camera_permission_button")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `7b_barcode_scanner_result_panel_fits_compact_screen`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.CAMERA)

        setCompactLargeFontContent {
            BarcodeScannerDialog(
                scanState = BarcodeScanUiState.Ready(
                    barcode = "8690504012345",
                    formatLabel = "EAN-13",
                    lookup = BarcodeLookupResult.Found(
                        barcode = "8690504012345",
                        productName = "Uzun İsimli Profesyonel Organik Ürün Adı 1 Litre Özel Ambalaj",
                        brand = "Marka",
                        suggestedCategory = "Gıda",
                        imageUrl = "",
                        packageSizeNote = "1 L"
                    ),
                    duplicateMatch = BarcodeDuplicateMatch(
                        matchingProducts = listOf(ExpiryProduct(name = "Kayıtlı Ürün")),
                        matchingWarranties = emptyList()
                    )
                ),
                targetScope = BarcodeTargetScope.DASHBOARD,
                onBarcodeDetected = { _, _ -> },
                onRetryScan = {},
                onApplyToTarget = { _, _ -> },
                onDismiss = {}
            )
        }
        composeRule.onNodeWithTag("barcode_route_expiry_button")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("barcode_route_warranty_button")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `8a_update_dialog_keeps_buttons_accessible_with_long_release_notes`() {
        val longNotes = (1..25).joinToString("\n") { "• Güncelleme maddesi #$it: Performans ve arayüz iyileştirmeleri." }
        setCompactLargeFontContent {
            UpdateAvailableDialog(
                updateState = UpdateUiState.Available(
                    AppReleaseInfo(
                        tagName = "v.1.2.3",
                        versionName = "v.1.2.3",
                        versionCode = 10203,
                        releaseDate = "2026-12-06",
                        releaseNotes = longNotes,
                        apkDownloadUrl = "https://example.com/app.apk",
                        apkSizeBytes = 123456L,
                        htmlUrl = "https://github.com/baslider52-ui/YADDA"
                    )
                ),
                onStartDownload = {},
                onInstallApk = {},
                onRemindLater = {},
                onDismiss = {}
            )
        }
        composeRule.onNodeWithText("Güncelle").assertIsDisplayed()
        composeRule.onNodeWithText("Daha Sonra Hatırlat").assertIsDisplayed()
    }

    @Test
    fun `8b_ai_category_and_delete_dialogs_stay_scrollable_with_long_text`() {
        val longNotes = (1..20).joinToString("\n") { "• Uzun açıklama satırı #$it: Tüm alanlar güvenli biçimde kaydırılmalıdır." }
        setCompactLargeFontContent {
            AiCategorySelectionDialog(
                draft = AiExtractionDraft(categoryReason = longNotes),
                onSelectCategory = {},
                onCancel = {}
            )
        }
        composeRule.onNodeWithTag("ai_choose_warranty").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Vazgeç").assertIsDisplayed()
    }

    @Test
    fun `8c_confirm_delete_dialog_keeps_buttons_visible_with_long_message`() {
        val longNotes = (1..20).joinToString("\n") { "• Silme onayı uyarısı #$it: Bu kayıt kalıcı olarak kaldırılacaktır." }
        setCompactLargeFontContent {
            ConfirmDeleteDialog(
                title = "Kaydı Kalıcı Olarak Sil",
                message = longNotes,
                onConfirm = {},
                onDismiss = {}
            )
        }
        composeRule.onNodeWithText("Sil").assertIsDisplayed()
        composeRule.onNodeWithText("Vazgeç").assertIsDisplayed()
    }

    @Test
    fun `9_ai_source_picker_sheet_scrolls_expanded_text_input_and_analyze_button`() {
        setCompactLargeFontContent {
            AiSourcePickerSheet(
                aiState = AiExtractionUiState.Idle,
                preferredHint = AiRecordCategory.WARRANTY,
                onAnalyzeImage = {},
                onAnalyzeDocument = {},
                onAnalyzeText = {},
                onDismiss = {}
            )
        }
        composeRule.onNodeWithTag("ai_source_camera_button").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_source_gallery_button").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_source_text_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_paste_text_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("ai_analyze_text_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `10a_auth_screen_fits_320dp_large_font`() {
        ensureTestFirebaseApp()
        setCompactLargeFontContent {
            AuthScreen(onAuthSuccess = {})
        }
        composeRule.onNodeWithTag("google_sign_in_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
    }

    @Test
    fun `10b_splash_screen_wordmark_stays_within_320dp_large_font_bounds`() {
        setCompactLargeFontContent {
            YaddaSplashScreen(onSplashFinished = {})
        }
        composeRule.mainClock.advanceTimeBy(1800L)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("YADDA")
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
    }

    @Test
    fun `10c_profile_screen_wraps_chips_and_fits_320dp_large_font`() {
        setCompactLargeFontContent {
            ProfileScreen(
                profileState = UiState.Success(
                    UserProfile(
                        displayName = "Çok Uzun Kullanıcı Adı Soyadı Örneği",
                        email = "uzun.kullanici.adresi@ornekdomain.com.tr"
                    )
                ),
                githubRepo = "baslider52-ui/YADDA",
                updateState = UpdateUiState.Idle,
                onSaveProfileSettings = { _, _, _, _, _, _, _, _, _ -> },
                onCheckForUpdates = {},
                onOpenUpdateDialog = {},
                onExportData = {},
                onSignOut = {},
                onDeleteAccount = {}
            )
        }
        composeRule.onNodeWithTag("check_updates_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
        composeRule.onNodeWithTag("sign_out_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
    }

    @Test
    fun `10d_notifications_screen_handles_long_title_on_320dp_large_font`() {
        setCompactLargeFontContent {
            NotificationsScreen(
                notificationsState = UiState.Success(
                    listOf(
                        AppNotificationItem(
                            id = "n1",
                            title = "Çok Uzun Başlıklı Garanti Bitiş ve Abonelik Hatırlatma Bildirimi",
                            message = "Açıklama metni",
                            category = "WARRANTY"
                        )
                    )
                ),
                onBack = {},
                onNotificationClick = {},
                onDeleteNotification = {}
            )
        }
        composeRule.onNodeWithText("Bildirimler").assertIsDisplayed()
        composeRule.onNodeWithText("Çok Uzun Başlıklı Garanti Bitiş ve Abonelik Hatırlatma Bildirimi")
            .assertIsDisplayed()
            .assertInsideViewportHorizontally()
    }
}
