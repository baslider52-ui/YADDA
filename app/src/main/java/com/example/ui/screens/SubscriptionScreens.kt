package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.util.DateUtils
import com.example.data.ai.TurkishDocumentParser
import com.example.data.model.CurrencyCode
import com.example.data.model.SubscriptionFrequency
import com.example.data.model.SubscriptionItem
import com.example.data.model.SubscriptionStatus
import com.example.data.model.TamiraCategories
import com.example.data.model.UiState
import com.example.ui.components.AdaptiveFieldWithAccessory
import com.example.ui.components.AdaptivePair
import com.example.ui.components.AiAutoFillTriggerCard
import com.example.ui.components.CategorySpendingDonutChart
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ResponsiveChipGroup
import com.example.ui.components.ResponsiveSegmentedTabs
import com.example.ui.components.StatusPill
import com.example.ui.components.TamiraDatePickerDialog
import com.example.ui.components.YaddaHandLoader
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTamiraColors

@Composable
fun SubscriptionListScreen(
    subscriptionsState: UiState<List<SubscriptionItem>>,
    defaultCurrency: String,
    onAddSubscription: () -> Unit,
    onOpenAiAutoFill: () -> Unit = {},
    onOpenDetail: (String) -> Unit,
    onConfirmPayment: (SubscriptionItem) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Aktif, 1=Yaklaşan, 2=İptal

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddSubscription,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_add_subscription")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Abonelik Ekle")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                val fontScale = LocalDensity.current.fontScale
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val stackHeader = maxWidth < 330.dp || fontScale > 1.3f
                    if (stackHeader) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Abonelik Dedektifi",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            FilledTonalButton(
                                onClick = onOpenAiAutoFill,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Yapay Zekâ", textAlign = TextAlign.Center)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Abonelik Dedektifi",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                onClick = onOpenAiAutoFill,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Yapay Zekâ")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                ResponsiveSegmentedTabs(
                    options = listOf("Aktif", "Yaklaşan", "İptal"),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it }
                )
            }

            when (subscriptionsState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        YaddaHandLoader()
                    }
                }
                is UiState.Error -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(subscriptionsState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    val allSubs = subscriptionsState.data
                    val activeSubs = remember(allSubs) {
                        allSubs.filter { SubscriptionStatus.fromRaw(it.status) == SubscriptionStatus.ACTIVE }
                    }
                    val cancelledSubs = remember(allSubs) {
                        allSubs.filter { SubscriptionStatus.fromRaw(it.status) == SubscriptionStatus.CANCELLED }
                    }
                    val upcomingSubs = remember(activeSubs) {
                        activeSubs.filter { DateUtils.daysUntil(it.nextPaymentDateMillis) <= 7L }
                            .sortedBy { it.nextPaymentDateMillis }
                    }

                    val displayed = when (selectedTab) {
                        0 -> activeSubs.sortedBy { it.nextPaymentDateMillis }
                        1 -> upcomingSubs
                        else -> cancelledSubs.sortedByDescending { it.updatedAt?.seconds ?: 0L }
                    }

                    if (allSubs.isEmpty()) {
                        EmptyStatePanel(
                            drawableRes = R.drawable.img_empty_subscription_1796471176462,
                            title = "Henüz Abonelik Kaydı Yok",
                            subtitle = "Netflix, Spotify veya diğer düzenli ödemelerinizi ekleyerek aylık ve yıllık maliyetinizi görün.",
                            actionLabel = "Abonelik Ekle",
                            onAction = onAddSubscription
                        )
                    } else {
                        val monthlyTotals = remember(activeSubs) {
                            activeSubs.groupBy { it.currency }.mapValues { (_, list) ->
                                list.sumOf {
                                    DateUtils.monthlyEquivalent(
                                        it.amount,
                                        SubscriptionFrequency.fromRaw(it.frequency),
                                        it.customIntervalDays.toInt()
                                    )
                                }
                            }
                        }
                        val yearlyTotals = remember(activeSubs) {
                            activeSubs.groupBy { it.currency }.mapValues { (_, list) ->
                                list.sumOf {
                                    DateUtils.yearlyEquivalent(
                                        it.amount,
                                        SubscriptionFrequency.fromRaw(it.frequency),
                                        it.customIntervalDays.toInt()
                                    )
                                }
                            }
                        }
                        val categorySlices = remember(activeSubs, defaultCurrency) {
                            activeSubs
                                .groupBy { it.category }
                                .map { (cat, list) ->
                                    cat to list.sumOf {
                                        DateUtils.monthlyEquivalent(
                                            it.amount,
                                            SubscriptionFrequency.fromRaw(it.frequency),
                                            it.customIntervalDays.toInt()
                                        )
                                    }
                                }
                                .filter { it.second > 0.0 }
                                .sortedByDescending { it.second }
                        }

                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (activeSubs.isNotEmpty()) {
                                item {
                                    AdaptivePair(
                                        horizontalSpacing = 10.dp,
                                        verticalSpacing = 10.dp,
                                        minSideBySideWidth = 280.dp,
                                        maxFontScaleForSideBySide = 1.35f,
                                        matchRowHeight = true,
                                        first = { mod ->
                                            CostSummaryCard(
                                                title = "Aylık Toplam",
                                                totals = monthlyTotals,
                                                fallbackCurrency = defaultCurrency,
                                                modifier = mod
                                            )
                                        },
                                        second = { mod ->
                                            CostSummaryCard(
                                                title = "Yıllık Toplam",
                                                totals = yearlyTotals,
                                                fallbackCurrency = defaultCurrency,
                                                modifier = mod
                                            )
                                        }
                                    )
                                }
                                if (categorySlices.isNotEmpty() && selectedTab == 0) {
                                    item {
                                        CategorySpendingDonutChart(
                                            slices = categorySlices,
                                            currencyCode = activeSubs.firstOrNull()?.currency ?: defaultCurrency
                                        )
                                    }
                                }
                            }

                            if (displayed.isEmpty()) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = when (selectedTab) {
                                                1 -> "Önümüzdeki 7 gün içinde beklenen ödeme yok."
                                                2 -> "İptal edilmiş abonelik bulunmuyor."
                                                else -> "Aktif abonelik bulunmuyor."
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                }
                            } else {
                                items(displayed, key = { it.id }) { sub ->
                                    SubscriptionCard(
                                        item = sub,
                                        onClick = { onOpenDetail(sub.id) },
                                        onConfirmPayment = { onConfirmPayment(sub) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CostSummaryCard(
    title: String,
    totals: Map<String, Double>,
    fallbackCurrency: String,
    modifier: Modifier = Modifier
) {
    val text = if (totals.isEmpty()) {
        DateUtils.formatCurrency(0.0, fallbackCurrency)
    } else {
        totals.entries.joinToString("\n") { (cur, amt) -> DateUtils.formatCurrency(amt, cur) }
    }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.titleLarge,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun SubscriptionCard(
    item: SubscriptionItem,
    onClick: () -> Unit,
    onConfirmPayment: () -> Unit
) {
    val semanticColors = LocalTamiraColors.current
    val isActive = SubscriptionStatus.fromRaw(item.status) == SubscriptionStatus.ACTIVE
    val freq = SubscriptionFrequency.fromRaw(item.frequency)
    val days = DateUtils.daysUntil(item.nextPaymentDateMillis)
    val (pillColor, pillContainer) = when {
        !isActive -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceVariant
        days <= 0L -> semanticColors.danger to semanticColors.dangerContainer
        days <= 3L -> semanticColors.warning to semanticColors.warningContainer
        else -> semanticColors.success to semanticColors.successContainer
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        val fontScale = LocalDensity.current.fontScale
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            val stackAmountAndPill = maxWidth < 310.dp || fontScale > 1.35f
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ProviderBadge(iconKey = item.iconKey, name = item.name)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${freq.label} • ${item.category}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!stackAmountAndPill) {
                        Spacer(Modifier.width(10.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = DateUtils.formatCurrency(item.amount, item.currency),
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                            Spacer(Modifier.height(4.dp))
                            StatusPill(
                                label = if (isActive) DateUtils.formatDaysRemainingTr(days) else "İptal Edildi",
                                textColor = pillColor,
                                containerColor = pillContainer
                            )
                        }
                    }
                }

                if (stackAmountAndPill) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = DateUtils.formatCurrency(item.amount, item.currency),
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(8.dp))
                        StatusPill(
                            label = if (isActive) DateUtils.formatDaysRemainingTr(days) else "İptal Edildi",
                            textColor = pillColor,
                            containerColor = pillContainer
                        )
                    }
                }

                if (isActive && days <= 3L) {
                    Spacer(Modifier.height(10.dp))
                    FilledTonalButton(
                        onClick = onConfirmPayment,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Ödemeyi Onayla (${DateUtils.formatShortDateTr(item.nextPaymentDateMillis)})",
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ProviderBadge(iconKey: String, name: String, sizeDp: Int = 44) {
    val (bg, icon) = when (iconKey) {
        "netflix" -> Color(0xFFB91C1C) to Icons.Rounded.Movie
        "spotify" -> Color(0xFF15803D) to Icons.Rounded.MusicNote
        "youtube" -> Color(0xFFDC2626) to Icons.Rounded.PlayCircle
        "google_one" -> Color(0xFF1D4ED8) to Icons.Rounded.Cloud
        "icloud" -> Color(0xFF0284C7) to Icons.Rounded.Cloud
        else -> MaterialTheme.colorScheme.primary to Icons.Rounded.Subscriptions
    }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = name,
            tint = Color.White,
            modifier = Modifier.size((sizeDp * 0.5).dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionDetailScreen(
    item: SubscriptionItem?,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onConfirmPayment: () -> Unit,
    onToggleStatus: () -> Unit,
    onDelete: () -> Unit
) {
    val semanticColors = LocalTamiraColors.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            TopAppBar(
                title = { Text("Abonelik Detayı", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri")
                    }
                },
                actions = {
                    if (item != null) {
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Düzenle")
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Sil", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (item == null) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Text("Abonelik kaydı bulunamadı.")
            }
            return@Scaffold
        }

        val isActive = SubscriptionStatus.fromRaw(item.status) == SubscriptionStatus.ACTIVE
        val freq = SubscriptionFrequency.fromRaw(item.frequency)
        val monthlyEq = DateUtils.monthlyEquivalent(item.amount, freq, item.customIntervalDays.toInt())
        val yearlyEq = DateUtils.yearlyEquivalent(item.amount, freq, item.customIntervalDays.toInt())
        val days = DateUtils.daysUntil(item.nextPaymentDateMillis)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ProviderBadge(iconKey = item.iconKey, name = item.name, sizeDp = 52)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.headlineSmall)
                            Text(
                                text = listOfNotNull(
                                    item.provider.takeIf { it.isNotBlank() },
                                    item.category
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            label = if (isActive) "Aktif" else "İptal",
                            textColor = if (isActive) semanticColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                            containerColor = if (isActive) semanticColors.successContainer else MaterialTheme.colorScheme.surfaceVariant
                        )
                    }

                    if (item.planName.isNotBlank()) {
                        DetailKeyValue("Plan", item.planName)
                    }
                    DetailKeyValue("Ücret", "${DateUtils.formatCurrency(item.amount, item.currency)} (${freq.label})")
                    DetailKeyValue("Aylık Maliyet Karşılığı", DateUtils.formatCurrency(monthlyEq, item.currency))
                    DetailKeyValue("Yıllık Maliyet Karşılığı", DateUtils.formatCurrency(yearlyEq, item.currency))
                    DetailKeyValue(
                        "Sonraki Ödeme Tarihi",
                        "${DateUtils.formatDateTr(item.nextPaymentDateMillis)} (${DateUtils.formatDaysRemainingTr(days)})"
                    )
                    if (item.startDateMillis > 0L) {
                        DetailKeyValue("Başlangıç Tarihi", DateUtils.formatDateTr(item.startDateMillis))
                    }
                    if (item.trialEndDateMillis > 0L) {
                        DetailKeyValue("Ücretsiz Deneme Bitişi", DateUtils.formatDateTr(item.trialEndDateMillis))
                    }
                    if (item.lastPaymentDateMillis > 0L) {
                        DetailKeyValue("Son Ödeme Tarihi", DateUtils.formatDateTr(item.lastPaymentDateMillis))
                    }
                    if (item.paymentMethodLabel.isNotBlank()) {
                        DetailKeyValue("Ödeme Yöntemi", item.paymentMethodLabel)
                    }
                    if (item.notes.isNotBlank()) {
                        DetailKeyValue("Açıklama", item.notes)
                    }
                }
            }

            if (isActive) {
                Button(
                    onClick = onConfirmPayment,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("confirm_subscription_payment_button")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Ödeme Yapıldı Olarak Onayla", textAlign = TextAlign.Center)
                }
            }

            OutlinedButton(
                onClick = onToggleStatus,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                colors = if (isActive) ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                else ButtonDefaults.outlinedButtonColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = if (isActive) Icons.Rounded.Cancel else Icons.Rounded.Restore,
                    contentDescription = null
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isActive) "Aboneliği İptal Et" else "Aboneliği Yeniden Etkinleştir",
                    textAlign = TextAlign.Center
                )
            }

            if (item.paymentHistory.isNotEmpty()) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Ödeme ve Durum Geçmişi", style = MaterialTheme.typography.titleMedium)
                        item.paymentHistory.reversed().forEach { entry ->
                            val parts = entry.split("|")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = parts.getOrElse(3) { entry },
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                if (parts.size >= 3) {
                                    Text(
                                        text = "${parts[0]} • ${parts[1]} ${parts[2]}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && item != null) {
        ConfirmDeleteDialog(
            title = "Aboneliği Sil",
            message = "${item.name} aboneliğini kalıcı olarak silmek istiyor musunuz?",
            onConfirm = onDelete,
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionFormScreen(
    existing: SubscriptionItem?,
    defaultCurrency: String,
    isBusy: Boolean,
    onOpenAiAutoFill: () -> Unit = {},
    onBack: () -> Unit,
    onSave: (SubscriptionItem) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var provider by remember(existing) { mutableStateOf(existing?.provider.orEmpty()) }
    var planName by remember(existing) { mutableStateOf(existing?.planName.orEmpty()) }
    var iconKey by remember(existing) { mutableStateOf(existing?.iconKey ?: "default") }
    var amountText by remember(existing) {
        mutableStateOf(if (existing != null && existing.amount > 0.0) existing.amount.toString() else "")
    }
    var currency by remember(existing) { mutableStateOf(existing?.currency ?: defaultCurrency) }
    var frequency by remember(existing) { mutableStateOf(SubscriptionFrequency.fromRaw(existing?.frequency)) }
    var customDaysText by remember(existing) {
        mutableStateOf((existing?.customIntervalDays ?: 30L).toString())
    }
    var lastPaymentMillis by remember(existing) {
        mutableLongStateOf(existing?.lastPaymentDateMillis ?: 0L)
    }
    var nextPaymentMillis by remember(existing) {
        mutableLongStateOf(
            existing?.nextPaymentDateMillis?.takeIf { it > 0L }
                ?: DateUtils.advancePaymentDate(DateUtils.startOfTodayMillis(), SubscriptionFrequency.MONTHLY, 30)
        )
    }
    var startDateMillis by remember(existing) {
        mutableLongStateOf(existing?.startDateMillis ?: 0L)
    }
    var trialEndDateMillis by remember(existing) {
        mutableLongStateOf(existing?.trialEndDateMillis ?: 0L)
    }
    var paymentMethodLabel by remember(existing) { mutableStateOf(existing?.paymentMethodLabel.orEmpty()) }
    var category by remember(existing) {
        mutableStateOf(existing?.category ?: TamiraCategories.subscriptionCategories.first())
    }
    var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }
    var pickingLastDate by remember { mutableStateOf(false) }
    var pickingNextDate by remember { mutableStateOf(false) }
    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingTrialDate by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (existing == null) "Abonelik Ekle" else "Aboneliği Düzenle",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (existing == null) {
                AiAutoFillTriggerCard(
                    onClick = onOpenAiAutoFill,
                    subtitle = "Abonelik e-postası, SMS veya bildirim metninden bilgileri otomatik çıkar.",
                    testTag = "subscription_ai_autofill_button"
                )
                Text("Hızlı Hizmet Seçimi", style = MaterialTheme.typography.titleSmall)
                ResponsiveChipGroup {
                    TamiraCategories.subscriptionPresets.forEach { (presetName, presetProvider, presetKey) ->
                        FilterChip(
                            selected = iconKey == presetKey && name == presetName,
                            onClick = {
                                if (presetKey != "default") {
                                    name = presetName
                                    provider = presetProvider
                                }
                                iconKey = presetKey
                            },
                            label = { Text(presetName) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Abonelik Adı *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("subscription_name_input")
            )

            AdaptivePair(
                first = { mod ->
                    OutlinedTextField(
                        value = provider,
                        onValueChange = { provider = it },
                        label = { Text("Hizmet Sağlayıcı") },
                        singleLine = true,
                        modifier = mod
                    )
                },
                second = { mod ->
                    OutlinedTextField(
                        value = planName,
                        onValueChange = { planName = it },
                        label = { Text("Plan (Opsiyonel)") },
                        singleLine = true,
                        modifier = mod
                    )
                }
            )

            AdaptiveFieldWithAccessory(
                field = { mod ->
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Ücret *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = mod.testTag("subscription_amount_input")
                    )
                },
                accessory = { mod ->
                    ResponsiveChipGroup(horizontalSpacing = 6.dp, modifier = mod) {
                        CurrencyCode.entries.forEach { c ->
                            FilterChip(
                                selected = currency == c.code,
                                onClick = { currency = c.code },
                                label = { Text(c.symbol) }
                            )
                        }
                    }
                }
            )

            Text("Ödeme Sıklığı", style = MaterialTheme.typography.titleSmall)
            ResponsiveChipGroup {
                SubscriptionFrequency.entries.forEach { f ->
                    FilterChip(
                        selected = frequency == f,
                        onClick = {
                            frequency = f
                            if (lastPaymentMillis > 0L) {
                                nextPaymentMillis = DateUtils.advancePaymentDate(
                                    lastPaymentMillis,
                                    f,
                                    customDaysText.toIntOrNull() ?: 30
                                )
                            }
                        },
                        label = { Text(f.label) }
                    )
                }
            }

            if (frequency == SubscriptionFrequency.CUSTOM) {
                OutlinedTextField(
                    value = customDaysText,
                    onValueChange = { customDaysText = it.filter(Char::isDigit) },
                    label = { Text("Özel Dönem (Gün)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedButton(
                onClick = { pickingLastDate = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (lastPaymentMillis > 0L) "Son Ödeme: ${DateUtils.formatDateTr(lastPaymentMillis)}"
                    else "Son Ödeme Tarihi (İsteğe Bağlı)",
                    textAlign = TextAlign.Center
                )
            }

            OutlinedButton(
                onClick = { pickingNextDate = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Sonraki Ödeme Tarihi: ${DateUtils.formatDateTr(nextPaymentMillis)}",
                    textAlign = TextAlign.Center
                )
            }

            AdaptivePair(
                minSideBySideWidth = 310.dp,
                maxFontScaleForSideBySide = 1.3f,
                matchRowHeight = true,
                first = { mod ->
                    OutlinedButton(
                        onClick = { pickingStartDate = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = mod.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (startDateMillis > 0L) "Başlangıç: ${DateUtils.formatShortDateTr(startDateMillis)}"
                            else "Başlangıç (Opsiyonel)",
                            textAlign = TextAlign.Center
                        )
                    }
                },
                second = { mod ->
                    OutlinedButton(
                        onClick = { pickingTrialDate = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = mod.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (trialEndDateMillis > 0L) "Deneme: ${DateUtils.formatShortDateTr(trialEndDateMillis)}"
                            else "Deneme Bitişi",
                            textAlign = TextAlign.Center
                        )
                    }
                }
            )

            OutlinedTextField(
                value = paymentMethodLabel,
                onValueChange = { paymentMethodLabel = it },
                label = { Text("Ödeme Yöntemi Türü (Örn: Kredi Kartı)") },
                supportingText = { Text("Güvenlik için kart numarası, CVV veya şifre girmeyin.") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Kategori", style = MaterialTheme.typography.titleSmall)
            ResponsiveChipGroup {
                TamiraCategories.subscriptionCategories.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat) }
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Açıklama") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            val parsedAmount = amountText.replace(",", ".").toDoubleOrNull() ?: 0.0
            Button(
                onClick = {
                    val customDays = (customDaysText.toLongOrNull() ?: 30L).coerceIn(1L, 3650L)
                    onSave(
                        SubscriptionItem(
                            id = existing?.id.orEmpty(),
                            userId = existing?.userId.orEmpty(),
                            name = name,
                            provider = provider,
                            planName = planName,
                            iconKey = iconKey,
                            amount = parsedAmount,
                            currency = currency,
                            frequency = frequency.name,
                            customIntervalDays = customDays,
                            lastPaymentDateMillis = lastPaymentMillis,
                            nextPaymentDateMillis = nextPaymentMillis,
                            startDateMillis = startDateMillis,
                            trialEndDateMillis = trialEndDateMillis,
                            paymentMethodLabel = TurkishDocumentParser.normalizePaymentMethodLabel(paymentMethodLabel),
                            category = category,
                            notes = notes,
                            status = existing?.status ?: SubscriptionStatus.ACTIVE.name,
                            paymentHistory = existing?.paymentHistory.orEmpty(),
                            createdAt = existing?.createdAt
                        )
                    )
                },
                enabled = name.isNotBlank() && parsedAmount >= 0.0 && !isBusy,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("save_subscription_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text(
                        text = if (existing == null) "Aboneliği Kaydet" else "Değişiklikleri Kaydet",
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    if (pickingLastDate) {
        TamiraDatePickerDialog(
            initialMillis = lastPaymentMillis,
            onConfirm = { chosen ->
                lastPaymentMillis = chosen
                nextPaymentMillis = DateUtils.advancePaymentDate(
                    chosen,
                    frequency,
                    customDaysText.toIntOrNull() ?: 30
                )
            },
            onDismiss = { pickingLastDate = false }
        )
    }

    if (pickingNextDate) {
        TamiraDatePickerDialog(
            initialMillis = nextPaymentMillis,
            onConfirm = { nextPaymentMillis = it },
            onDismiss = { pickingNextDate = false }
        )
    }

    if (pickingStartDate) {
        TamiraDatePickerDialog(
            initialMillis = startDateMillis,
            onConfirm = { startDateMillis = it },
            onDismiss = { pickingStartDate = false }
        )
    }

    if (pickingTrialDate) {
        TamiraDatePickerDialog(
            initialMillis = trialEndDateMillis,
            onConfirm = { trialEndDateMillis = it },
            onDismiss = { pickingTrialDate = false }
        )
    }
}
