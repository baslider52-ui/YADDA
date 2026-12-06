package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.util.DateUtils
import com.example.data.model.AppNotificationItem
import com.example.data.model.CurrencyCode
import com.example.data.model.NotificationCategory
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.AdaptivePair
import com.example.ui.components.AiAutoFillTriggerCard
import com.example.ui.components.MetricTile
import com.example.ui.components.ResponsiveSegmentedTabs
import com.example.ui.components.StatusPill
import com.example.ui.components.YaddaHeaderBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTamiraColors
import com.example.ui.viewmodel.DashboardSummary
import com.example.ui.viewmodel.UpcomingEventItem
import com.example.ui.viewmodel.UpcomingType

@Composable
fun DashboardScreen(
    profileState: UiState<UserProfile?>,
    summary: DashboardSummary,
    notificationsState: UiState<List<AppNotificationItem>>,
    onOpenNotifications: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAiAutoFill: () -> Unit,
    onOpenBarcodeScanner: () -> Unit,
    onQuickAddWarranty: () -> Unit,
    onQuickAddSubscription: () -> Unit,
    onQuickAddProduct: () -> Unit,
    onOpenUpcomingItem: (UpcomingEventItem) -> Unit,
    onOpenNotificationItem: (AppNotificationItem) -> Unit
) {
    val semanticColors = LocalTamiraColors.current
    val profile = (profileState as? UiState.Success)?.data
    val displayName = profile?.displayName?.takeIf { it.isNotBlank() } ?: "Hoş Geldiniz"
    val preferredCurrency = profile?.currency ?: CurrencyCode.TRY.code
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val priorityNotifications = remember(notifications) {
        notifications.sortedByDescending { it.createdAt?.seconds ?: 0L }.take(3)
    }

    var selectedUpcomingTab by remember { mutableIntStateOf(0) } // 0 = 7 gün, 1 = 30 gün

    val monthlyCostDisplay = remember(summary.monthlySubscriptionCostByCurrency, preferredCurrency) {
        if (summary.monthlySubscriptionCostByCurrency.isEmpty()) {
            DateUtils.formatCurrency(0.0, preferredCurrency)
        } else {
            val primary = summary.monthlySubscriptionCostByCurrency[preferredCurrency]
            if (primary != null && summary.monthlySubscriptionCostByCurrency.size == 1) {
                DateUtils.formatCurrency(primary, preferredCurrency)
            } else {
                summary.monthlySubscriptionCostByCurrency.entries.joinToString(" + ") { (cur, amt) ->
                    DateUtils.formatCurrency(amt, cur)
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header: Logo, Personalized Greeting, Notification Bell, Profile Avatar
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f)
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            YaddaHeaderBadge(size = 42.dp)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = stringResource(id = R.string.app_name),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = "Merhaba, ${displayName.substringBefore(' ')}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(Modifier.width(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onOpenNotifications,
                                modifier = Modifier.testTag("dashboard_notifications_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (summary.unreadNotificationsCount > 0) {
                                            Badge {
                                                Text(summary.unreadNotificationsCount.coerceAtMost(99).toString())
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Notifications,
                                        contentDescription = "Bildirimler",
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                            Spacer(Modifier.width(4.dp))
                            IconButton(
                                onClick = onOpenProfile,
                                modifier = Modifier.testTag("dashboard_profile_button")
                            ) {
                                if (!profile?.photoUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = profile?.photoUrl,
                                        contentDescription = "Profil",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = "Profil",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Hızlı İşlemler
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Hızlı İşlemler",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                AiAutoFillTriggerCard(
                    onClick = onOpenAiAutoFill,
                    testTag = "dashboard_ai_autofill"
                )
                AdaptivePair(
                    horizontalSpacing = 10.dp,
                    verticalSpacing = 10.dp,
                    minSideBySideWidth = 270.dp,
                    maxFontScaleForSideBySide = 1.45f,
                    matchRowHeight = true,
                    first = { mod ->
                        QuickActionChip(
                            label = "Garanti Ekle",
                            icon = Icons.Rounded.VerifiedUser,
                            onClick = onQuickAddWarranty,
                            modifier = mod.testTag("quick_add_warranty")
                        )
                    },
                    second = { mod ->
                        QuickActionChip(
                            label = "Abonelik Ekle",
                            icon = Icons.Rounded.Subscriptions,
                            onClick = onQuickAddSubscription,
                            modifier = mod.testTag("quick_add_subscription")
                        )
                    }
                )
                AdaptivePair(
                    horizontalSpacing = 10.dp,
                    verticalSpacing = 10.dp,
                    minSideBySideWidth = 270.dp,
                    maxFontScaleForSideBySide = 1.45f,
                    matchRowHeight = true,
                    first = { mod ->
                        QuickActionChip(
                            label = "Ürün Ekle",
                            icon = Icons.Rounded.Inventory2,
                            onClick = onQuickAddProduct,
                            modifier = mod.testTag("quick_add_product")
                        )
                    },
                    second = { mod ->
                        QuickActionChip(
                            label = "Barkod Tara",
                            icon = Icons.Rounded.QrCodeScanner,
                            onClick = onOpenBarcodeScanner,
                            modifier = mod.testTag("dashboard_scan_barcode")
                        )
                    }
                )
            }
        }

        // Genel Bakış
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Genel Bakış",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                AdaptivePair(
                    horizontalSpacing = 10.dp,
                    verticalSpacing = 10.dp,
                    minSideBySideWidth = 270.dp,
                    maxFontScaleForSideBySide = 1.45f,
                    matchRowHeight = true,
                    first = { mod ->
                        MetricTile(
                            title = "Toplam Kayıtlı Ürün",
                            value = summary.totalProductsCount.toString(),
                            icon = Icons.Rounded.Inventory2,
                            accentColor = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            modifier = mod
                        )
                    },
                    second = { mod ->
                        MetricTile(
                            title = "Aktif Abonelik",
                            value = summary.activeSubscriptionsCount.toString(),
                            icon = Icons.Rounded.Subscriptions,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = mod
                        )
                    }
                )
                AdaptivePair(
                    horizontalSpacing = 10.dp,
                    verticalSpacing = 10.dp,
                    minSideBySideWidth = 270.dp,
                    maxFontScaleForSideBySide = 1.45f,
                    matchRowHeight = true,
                    first = { mod ->
                        MetricTile(
                            title = "Yaklaşan Garanti",
                            value = summary.upcomingWarrantiesCount.toString(),
                            icon = Icons.Rounded.VerifiedUser,
                            accentColor = semanticColors.warning,
                            containerColor = semanticColors.warningContainer,
                            modifier = mod
                        )
                    },
                    second = { mod ->
                        MetricTile(
                            title = "Yaklaşan SKT",
                            value = summary.upcomingExpiryCount.toString(),
                            icon = Icons.Rounded.WarningAmber,
                            accentColor = semanticColors.danger,
                            containerColor = semanticColors.dangerContainer,
                            modifier = mod
                        )
                    }
                )
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val fontScale = LocalDensity.current.fontScale
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        val stackMonthlyCost = maxWidth < 330.dp || fontScale > 1.25f || monthlyCostDisplay.length > 14

                        @Composable
                        fun CostHeader(headerMod: Modifier) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = headerMod
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccountBalanceWallet,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Bu Ayki Abonelik Gideri",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Tüm aktif dönemlerin aylık karşılığı",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (stackMonthlyCost) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                CostHeader(Modifier.fillMaxWidth())
                                Text(
                                    text = monthlyCostDisplay,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 52.dp)
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CostHeader(Modifier.weight(1f))
                                Text(
                                    text = monthlyCostDisplay,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // Yaklaşanlar (7 gün / 30 gün)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Yaklaşanlar",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                ResponsiveSegmentedTabs(
                    options = listOf(
                        "Önümüzdeki 7 Gün (${summary.upcoming7Days.size})",
                        "8–30 Gün (${summary.upcoming30Days.size})"
                    ),
                    selectedIndex = selectedUpcomingTab,
                    onSelect = { selectedUpcomingTab = it }
                )
            }
        }

        val displayedEvents = if (selectedUpcomingTab == 0) summary.upcoming7Days else summary.upcoming30Days
        if (displayedEvents.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EventAvailable,
                            contentDescription = null,
                            tint = semanticColors.success
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = if (selectedUpcomingTab == 0) {
                                "Önümüzdeki 7 gün içinde kritik bir tarih bulunmuyor."
                            } else {
                                "8–30 gün aralığında yaklaşan bir tarih bulunmuyor."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(displayedEvents, key = { "${it.categoryType}_${it.id}" }) { event ->
                AnimatedVisibility(visible = true, enter = fadeIn()) {
                    UpcomingEventRow(event = event, onClick = { onOpenUpcomingItem(event) })
                }
            }
        }

        // Öncelikli Bildirimler
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Öncelikli Bildirimler",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = onOpenNotifications,
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text("Tümü")
                }
            }
        }

        if (priorityNotifications.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Henüz öncelikli bir bildirim yok. Tarihler yaklaştığında burada görünecek.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(priorityNotifications, key = { it.id }) { item ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenNotificationItem(item) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (!item.read) semanticColors.warningContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = if (!item.read) semanticColors.warning else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusPill(
                                    label = NotificationCategory.fromRaw(item.category).label,
                                    textColor = MaterialTheme.colorScheme.primary,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
            .defaultMinSize(minHeight = 78.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun UpcomingEventRow(
    event: UpcomingEventItem,
    onClick: () -> Unit
) {
    val semanticColors = LocalTamiraColors.current
    val (pillTextColor, pillContainerColor) = when {
        event.daysRemaining <= 0L -> semanticColors.danger to semanticColors.dangerContainer
        event.daysRemaining <= 7L -> semanticColors.warning to semanticColors.warningContainer
        else -> semanticColors.success to semanticColors.successContainer
    }
    val icon = when (event.categoryType) {
        UpcomingType.WARRANTY -> Icons.Rounded.VerifiedUser
        UpcomingType.SUBSCRIPTION -> Icons.Rounded.Subscriptions
        UpcomingType.EXPIRY -> Icons.Rounded.Inventory2
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(pillContainerColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = pillTextColor)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = event.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(
                label = DateUtils.formatDaysRemainingTr(event.daysRemaining),
                textColor = pillTextColor,
                containerColor = pillContainerColor
            )
        }
    }
}
