package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.core.util.ExportHelper
import com.example.data.ai.AiExtractionUiState
import com.example.data.ai.AiRecordCategory
import com.example.data.model.CurrencyCode
import com.example.data.model.NotificationCategory
import com.example.data.model.UiState
import com.example.ui.auth.signOut
import com.example.ui.components.AiCategorySelectionDialog
import com.example.ui.components.AiReviewConfirmationDialog
import com.example.ui.components.AiSourcePickerSheet
import com.example.ui.components.BarcodeScannerDialog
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
import com.example.ui.viewmodel.BarcodeTargetScope
import com.example.ui.viewmodel.TamiraViewModel
import com.example.ui.viewmodel.UpdateInstallAction
import com.example.ui.viewmodel.UpcomingType
import kotlinx.coroutines.launch

data class NotificationDeepLink(
    val category: String = "",
    val itemId: String = "",
    val openUpdate: Boolean = false,
    val token: Long = 0L
)

private object TamiraRoutes {
    const val HOME = "home"
    const val WARRANTIES = "warranties"
    const val SUBSCRIPTIONS = "subscriptions"
    const val PRODUCTS = "products"
    const val PROFILE = "profile"
    const val NOTIFICATIONS = "notifications"
    const val WARRANTY_DETAIL = "warranty_detail/{id}"
    const val WARRANTY_FORM = "warranty_form?id={id}"
    const val SUBSCRIPTION_DETAIL = "subscription_detail/{id}"
    const val SUBSCRIPTION_FORM = "subscription_form?id={id}"
    const val EXPIRY_DETAIL = "expiry_detail/{id}"
    const val EXPIRY_FORM = "expiry_form?id={id}"
}

private data class BottomNavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val mainTabs = listOf(
    BottomNavTab(TamiraRoutes.HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    BottomNavTab(TamiraRoutes.WARRANTIES, R.string.nav_warranties, Icons.Rounded.VerifiedUser, Icons.Outlined.VerifiedUser, "nav_warranties"),
    BottomNavTab(TamiraRoutes.SUBSCRIPTIONS, R.string.nav_subscriptions, Icons.Rounded.Subscriptions, Icons.Outlined.Subscriptions, "nav_subscriptions"),
    BottomNavTab(TamiraRoutes.PRODUCTS, R.string.nav_products, Icons.Rounded.Inventory2, Icons.Outlined.Inventory2, "nav_products"),
    BottomNavTab(TamiraRoutes.PROFILE, R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile")
)

@Composable
fun TamiraAppShell(
    viewModel: TamiraViewModel,
    deepLink: NotificationDeepLink?,
    onDeepLinkConsumed: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val warrantiesState by viewModel.warrantiesState.collectAsStateWithLifecycle()
    val subscriptionsState by viewModel.subscriptionsState.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val summary by viewModel.dashboardSummary.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val installedVersion by viewModel.installedVersion.collectAsStateWithLifecycle()
    val showUpdateDialog by viewModel.showUpdateDialog.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val showAiSourceSheet by viewModel.showAiSourceSheet.collectAsStateWithLifecycle()
    val aiPreferredHint by viewModel.aiPreferredHint.collectAsStateWithLifecycle()
    val barcodeScanState by viewModel.barcodeScanState.collectAsStateWithLifecycle()
    val showBarcodeScanner by viewModel.showBarcodeScanner.collectAsStateWithLifecycle()
    val barcodeTargetScope by viewModel.barcodeTargetScope.collectAsStateWithLifecycle()
    val warrantyBarcodePrefill by viewModel.pendingWarrantyBarcodePrefill.collectAsStateWithLifecycle()
    val expiryBarcodePrefill by viewModel.pendingExpiryBarcodePrefill.collectAsStateWithLifecycle()

    val defaultCurrency = (profileState as? UiState.Success)?.data?.currency ?: CurrencyCode.TRY.code

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.onUnknownSourcesPermissionResult()
    }

    val apkInstallerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.onApkInstallerActivityResult()
    }

    // Observe foreground resume for permission return, version refresh & GitHub Releases check
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAppResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.updateInstallAction.collect { action ->
            when (action) {
                is UpdateInstallAction.RequestUnknownSourcesPermission -> {
                    runCatching { unknownSourcesLauncher.launch(action.intent) }.onFailure { err ->
                        snackbarHostState.showSnackbar(err.localizedMessage ?: "İzin ekranı açılamadı.")
                    }
                }
                is UpdateInstallAction.LaunchPackageInstaller -> {
                    runCatching { apkInstallerLauncher.launch(action.intent) }.onFailure { err ->
                        snackbarHostState.showSnackbar(err.localizedMessage ?: "Paket yükleyici başlatılamadı.")
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.feedbackMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(deepLink?.token) {
        if (deepLink != null && deepLink.token > 0L) {
            if (deepLink.openUpdate || deepLink.category == NotificationCategory.APP_UPDATE.name) {
                viewModel.checkForUpdatesIfDue(force = true)
                viewModel.openUpdateDialog()
            } else if (deepLink.itemId.isNotBlank()) {
                when (NotificationCategory.fromRaw(deepLink.category)) {
                    NotificationCategory.WARRANTY -> navController.navigate("warranty_detail/${deepLink.itemId}")
                    NotificationCategory.SUBSCRIPTION -> navController.navigate("subscription_detail/${deepLink.itemId}")
                    NotificationCategory.EXPIRY -> navController.navigate("expiry_detail/${deepLink.itemId}")
                    NotificationCategory.APP_UPDATE -> viewModel.openUpdateDialog()
                }
            } else {
                navController.navigate(TamiraRoutes.NOTIFICATIONS)
            }
            onDeepLinkConsumed()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showChromeNav = currentRoute in mainTabs.map { it.route }

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp
            val isTightBottomBar = maxWidth < 360.dp || LocalDensity.current.fontScale > 1.3f

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    if (aiState !is AiExtractionUiState.ReviewDraft) {
                        SnackbarHost(snackbarHostState)
                    }
                },
            bottomBar = {
                if (showChromeNav && !useNavigationRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        mainTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                alwaysShowLabel = !isTightBottomBar || selected,
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
            ) {
                if (showChromeNav && useNavigationRail) {
                    NavigationRail(windowInsets = WindowInsets(0.dp)) {
                        mainTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = TamiraRoutes.HOME,
                        modifier = Modifier
                            .widthIn(max = 840.dp)
                            .fillMaxSize()
                    ) {
                        composable(TamiraRoutes.HOME) {
                            DashboardScreen(
                                profileState = profileState,
                                summary = summary,
                                notificationsState = notificationsState,
                                onOpenNotifications = { navController.navigate(TamiraRoutes.NOTIFICATIONS) },
                                onOpenProfile = { navigateTopTab(TamiraRoutes.PROFILE) },
                                onOpenAiAutoFill = { viewModel.openAiAssistant(null) },
                                onOpenBarcodeScanner = { viewModel.openBarcodeScanner(BarcodeTargetScope.DASHBOARD) },
                                onQuickAddWarranty = { navController.navigate("warranty_form") },
                                onQuickAddSubscription = { navController.navigate("subscription_form") },
                                onQuickAddProduct = { navController.navigate("expiry_form") },
                                onOpenUpcomingItem = { event ->
                                    when (event.categoryType) {
                                        UpcomingType.WARRANTY -> navController.navigate("warranty_detail/${event.id}")
                                        UpcomingType.SUBSCRIPTION -> navController.navigate("subscription_detail/${event.id}")
                                        UpcomingType.EXPIRY -> navController.navigate("expiry_detail/${event.id}")
                                    }
                                },
                                onOpenNotificationItem = { item ->
                                    viewModel.markNotificationRead(item.id)
                                    when (NotificationCategory.fromRaw(item.category)) {
                                        NotificationCategory.WARRANTY -> if (item.relatedItemId.isNotBlank()) navController.navigate("warranty_detail/${item.relatedItemId}")
                                        NotificationCategory.SUBSCRIPTION -> if (item.relatedItemId.isNotBlank()) navController.navigate("subscription_detail/${item.relatedItemId}")
                                        NotificationCategory.EXPIRY -> if (item.relatedItemId.isNotBlank()) navController.navigate("expiry_detail/${item.relatedItemId}")
                                        NotificationCategory.APP_UPDATE -> viewModel.openUpdateDialog()
                                    }
                                }
                            )
                        }

                        composable(TamiraRoutes.WARRANTIES) {
                            WarrantyListScreen(
                                warrantiesState = warrantiesState,
                                onAddWarranty = { navController.navigate("warranty_form") },
                                onOpenAiAutoFill = { viewModel.openAiAssistant(AiRecordCategory.WARRANTY) },
                                onOpenBarcodeScanner = { viewModel.openBarcodeScanner(BarcodeTargetScope.DASHBOARD) },
                                onOpenDetail = { id -> navController.navigate("warranty_detail/$id") }
                            )
                        }

                        composable(
                            route = TamiraRoutes.WARRANTY_DETAIL,
                            arguments = listOf(navArgument("id") { type = NavType.StringType })
                        ) { entry ->
                            val id = entry.arguments?.getString("id").orEmpty()
                            val item = (warrantiesState as? UiState.Success)?.data?.firstOrNull { it.id == id }
                            WarrantyDetailScreen(
                                item = item,
                                onBack = { navController.popBackStack() },
                                onEdit = { navController.navigate("warranty_form?id=$id") },
                                onDelete = {
                                    viewModel.deleteWarranty(id) { ok ->
                                        if (ok) navController.popBackStack()
                                    }
                                }
                            )
                        }

                        composable(
                            route = TamiraRoutes.WARRANTY_FORM,
                            arguments = listOf(navArgument("id") { type = NavType.StringType; nullable = true; defaultValue = null })
                        ) { entry ->
                            val id = entry.arguments?.getString("id")
                            val existing = if (id != null) {
                                (warrantiesState as? UiState.Success)?.data?.firstOrNull { it.id == id }
                            } else null
                            WarrantyFormScreen(
                                existing = existing,
                                defaultCurrency = defaultCurrency,
                                isBusy = isBusy,
                                barcodePrefill = if (existing == null) warrantyBarcodePrefill else null,
                                onConsumeBarcodePrefill = { viewModel.consumeWarrantyBarcodePrefill() },
                                onOpenAiAutoFill = { viewModel.openAiAssistant(AiRecordCategory.WARRANTY) },
                                onOpenBarcodeScanner = { viewModel.openBarcodeScanner(BarcodeTargetScope.WARRANTY_FORM) },
                                onBack = { navController.popBackStack() },
                                onSave = { item ->
                                    viewModel.saveWarranty(item) { ok ->
                                        if (ok) navController.popBackStack()
                                    }
                                }
                            )
                        }

                        composable(TamiraRoutes.SUBSCRIPTIONS) {
                            SubscriptionListScreen(
                                subscriptionsState = subscriptionsState,
                                defaultCurrency = defaultCurrency,
                                onAddSubscription = { navController.navigate("subscription_form") },
                                onOpenAiAutoFill = { viewModel.openAiAssistant(AiRecordCategory.SUBSCRIPTION) },
                                onOpenDetail = { id -> navController.navigate("subscription_detail/$id") },
                                onConfirmPayment = { sub -> viewModel.confirmSubscriptionPayment(sub) }
                            )
                        }

                        composable(
                            route = TamiraRoutes.SUBSCRIPTION_DETAIL,
                            arguments = listOf(navArgument("id") { type = NavType.StringType })
                        ) { entry ->
                            val id = entry.arguments?.getString("id").orEmpty()
                            val item = (subscriptionsState as? UiState.Success)?.data?.firstOrNull { it.id == id }
                            SubscriptionDetailScreen(
                                item = item,
                                onBack = { navController.popBackStack() },
                                onEdit = { navController.navigate("subscription_form?id=$id") },
                                onConfirmPayment = { item?.let { viewModel.confirmSubscriptionPayment(it) } },
                                onToggleStatus = { item?.let { viewModel.toggleSubscriptionStatus(it) } },
                                onDelete = {
                                    viewModel.deleteSubscription(id) { ok ->
                                        if (ok) navController.popBackStack()
                                    }
                                }
                            )
                        }

                        composable(
                            route = TamiraRoutes.SUBSCRIPTION_FORM,
                            arguments = listOf(navArgument("id") { type = NavType.StringType; nullable = true; defaultValue = null })
                        ) { entry ->
                            val id = entry.arguments?.getString("id")
                            val existing = if (id != null) {
                                (subscriptionsState as? UiState.Success)?.data?.firstOrNull { it.id == id }
                            } else null
                            SubscriptionFormScreen(
                                existing = existing,
                                defaultCurrency = defaultCurrency,
                                isBusy = isBusy,
                                onOpenAiAutoFill = { viewModel.openAiAssistant(AiRecordCategory.SUBSCRIPTION) },
                                onBack = { navController.popBackStack() },
                                onSave = { sub ->
                                    viewModel.saveSubscription(sub) { ok ->
                                        if (ok) navController.popBackStack()
                                    }
                                }
                            )
                        }

                        composable(TamiraRoutes.PRODUCTS) {
                            ExpiryListScreen(
                                productsState = productsState,
                                onAddProduct = { navController.navigate("expiry_form") },
                                onOpenAiAutoFill = { viewModel.openAiAssistant(AiRecordCategory.EXPIRY) },
                                onOpenBarcodeScanner = { viewModel.openBarcodeScanner(BarcodeTargetScope.DASHBOARD) },
                                onOpenDetail = { id -> navController.navigate("expiry_detail/$id") },
                                onAdjustQuantity = { p, delta -> viewModel.adjustProductQuantity(p, delta) },
                                onMarkConsumed = { p, consumed -> viewModel.markProductConsumed(p, consumed) }
                            )
                        }

                        composable(
                            route = TamiraRoutes.EXPIRY_DETAIL,
                            arguments = listOf(navArgument("id") { type = NavType.StringType })
                        ) { entry ->
                            val id = entry.arguments?.getString("id").orEmpty()
                            val product = (productsState as? UiState.Success)?.data?.firstOrNull { it.id == id }
                            ExpiryDetailScreen(
                                product = product,
                                onBack = { navController.popBackStack() },
                                onEdit = { navController.navigate("expiry_form?id=$id") },
                                onMarkConsumed = { consumed -> product?.let { viewModel.markProductConsumed(it, consumed) } },
                                onDelete = {
                                    viewModel.deleteProduct(id) { ok ->
                                        if (ok) navController.popBackStack()
                                    }
                                }
                            )
                        }

                        composable(
                            route = TamiraRoutes.EXPIRY_FORM,
                            arguments = listOf(navArgument("id") { type = NavType.StringType; nullable = true; defaultValue = null })
                        ) { entry ->
                            val id = entry.arguments?.getString("id")
                            val existing = if (id != null) {
                                (productsState as? UiState.Success)?.data?.firstOrNull { it.id == id }
                            } else null
                            ExpiryFormScreen(
                                existing = existing,
                                isBusy = isBusy,
                                barcodePrefill = if (existing == null) expiryBarcodePrefill else null,
                                onConsumeBarcodePrefill = { viewModel.consumeExpiryBarcodePrefill() },
                                onOpenAiAutoFill = { viewModel.openAiAssistant(AiRecordCategory.EXPIRY) },
                                onOpenBarcodeScanner = { viewModel.openBarcodeScanner(BarcodeTargetScope.EXPIRY_FORM) },
                                onBack = { navController.popBackStack() },
                                onSave = { prod ->
                                    viewModel.saveProduct(prod) { ok ->
                                        if (ok) navController.popBackStack()
                                    }
                                }
                            )
                        }

                        composable(TamiraRoutes.NOTIFICATIONS) {
                            NotificationsScreen(
                                notificationsState = notificationsState,
                                onBack = { navController.popBackStack() },
                                onNotificationClick = { item ->
                                    viewModel.markNotificationRead(item.id)
                                    when (NotificationCategory.fromRaw(item.category)) {
                                        NotificationCategory.WARRANTY -> if (item.relatedItemId.isNotBlank()) navController.navigate("warranty_detail/${item.relatedItemId}")
                                        NotificationCategory.SUBSCRIPTION -> if (item.relatedItemId.isNotBlank()) navController.navigate("subscription_detail/${item.relatedItemId}")
                                        NotificationCategory.EXPIRY -> if (item.relatedItemId.isNotBlank()) navController.navigate("expiry_detail/${item.relatedItemId}")
                                        NotificationCategory.APP_UPDATE -> viewModel.openUpdateDialog()
                                    }
                                },
                                onDeleteNotification = { id -> viewModel.deleteNotification(id) }
                            )
                        }

                        composable(TamiraRoutes.PROFILE) {
                            ProfileScreen(
                                profileState = profileState,
                                githubRepo = viewModel.githubRepo,
                                updateState = updateState,
                                onSaveProfileSettings = { name, cur, theme, notif, war, sub, exp, h, m ->
                                    viewModel.updateProfileSettings(name, cur, theme, notif, war, sub, exp, h, m)
                                },
                                onCheckForUpdates = { viewModel.checkForUpdatesIfDue(force = true) },
                                onOpenUpdateDialog = { viewModel.openUpdateDialog() },
                                onExportData = {
                                    val w = (warrantiesState as? UiState.Success)?.data.orEmpty()
                                    val s = (subscriptionsState as? UiState.Success)?.data.orEmpty()
                                    val p = (productsState as? UiState.Success)?.data.orEmpty()
                                    ExportHelper.shareExportFile(context, w, s, p).onFailure { err ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(err.localizedMessage ?: "Dışa aktarma başarısız.")
                                        }
                                    }
                                },
                                onSignOut = {
                                    signOut(credentialManager, scope, onSignOutComplete = onSignedOut)
                                },
                                onDeleteAccount = {
                                    viewModel.deleteAccount(
                                        onDeleted = {
                                            signOut(credentialManager, scope, onSignOutComplete = onSignedOut)
                                        },
                                        onError = { err ->
                                            scope.launch { snackbarHostState.showSnackbar(err) }
                                        }
                                    )
                                },
                                appVersionName = installedVersion.versionName,
                                appVersionCode = installedVersion.versionCode
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAiSourceSheet || aiState is AiExtractionUiState.Analyzing) {
        AiSourcePickerSheet(
            aiState = aiState,
            preferredHint = aiPreferredHint,
            onAnalyzeImage = { uri -> viewModel.analyzeImageUriWithAi(uri) },
            onAnalyzeDocument = { uri -> viewModel.analyzeDocumentUriWithAi(uri) },
            onAnalyzeText = { text -> viewModel.analyzeTextWithAi(text) },
            onDismiss = { viewModel.closeAiSourceSheet() }
        )
    }

    when (val currentAi = aiState) {
        is AiExtractionUiState.NeedsCategorySelection -> {
            AiCategorySelectionDialog(
                draft = currentAi.draft,
                onSelectCategory = { cat -> viewModel.selectAiCategory(cat) },
                onCancel = { viewModel.dismissAiReview() }
            )
        }
        is AiExtractionUiState.ReviewDraft -> {
            AiReviewConfirmationDialog(
                draft = currentAi.draft,
                isBusy = isBusy,
                onDraftChange = { transform -> viewModel.updateAiDraft(transform) },
                onSwitchCategory = { cat -> viewModel.selectAiCategory(cat) },
                onRetakeSource = { viewModel.retakeAiSource() },
                onConfirmSave = { confirmedDraft ->
                    viewModel.confirmAndSaveAiDraft(confirmedDraft) { category, docId ->
                        val targetRoute = when (category) {
                            AiRecordCategory.WARRANTY -> "warranty_detail/$docId"
                            AiRecordCategory.SUBSCRIPTION -> "subscription_detail/$docId"
                            AiRecordCategory.EXPIRY -> "expiry_detail/$docId"
                            AiRecordCategory.UNKNOWN -> TamiraRoutes.HOME
                        }
                        navController.navigate(targetRoute) {
                            if (currentRoute == TamiraRoutes.WARRANTY_FORM ||
                                currentRoute == TamiraRoutes.SUBSCRIPTION_FORM ||
                                currentRoute == TamiraRoutes.EXPIRY_FORM
                            ) {
                                popUpTo(currentRoute) { inclusive = true }
                            }
                        }
                    }
                },
                onCancel = { viewModel.dismissAiReview() },
                snackbarHostState = snackbarHostState
            )
        }
        else -> Unit
    }

    if (showBarcodeScanner) {
        BarcodeScannerDialog(
            scanState = barcodeScanState,
            targetScope = barcodeTargetScope,
            onBarcodeDetected = { raw, format -> viewModel.onBarcodeDetected(raw, format) },
            onRetryScan = { viewModel.resetBarcodeLookup() },
            onApplyToTarget = { prefill, target ->
                viewModel.applyBarcodeToForm(prefill, target)
                when (target) {
                    BarcodeTargetScope.WARRANTY_FORM -> {
                        if (currentRoute != TamiraRoutes.WARRANTY_FORM) {
                            navController.navigate("warranty_form")
                        }
                    }
                    BarcodeTargetScope.EXPIRY_FORM -> {
                        if (currentRoute != TamiraRoutes.EXPIRY_FORM) {
                            navController.navigate("expiry_form")
                        }
                    }
                    BarcodeTargetScope.DASHBOARD -> Unit
                }
            },
            onDismiss = { viewModel.closeBarcodeScanner() }
        )
    }

    if (showUpdateDialog) {
        UpdateAvailableDialog(
            updateState = updateState,
            onStartDownload = { release -> viewModel.startApkDownload(release) },
            onInstallApk = { file -> viewModel.installDownloadedApk(file) },
            onRemindLater = { tag -> viewModel.remindUpdateLater(tag) },
            onDismiss = { viewModel.dismissUpdateDialog() },
            onCancelDownload = { release -> viewModel.cancelApkDownload(release) },
            onRetryCheck = { viewModel.checkForUpdatesIfDue(force = true) }
        )
    }
    }
}
