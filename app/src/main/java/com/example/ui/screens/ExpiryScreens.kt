package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.util.DateUtils
import com.example.data.model.ExpiryProduct
import com.example.data.model.ExpiryStatus
import com.example.data.model.ProductStatus
import com.example.data.model.TamiraCategories
import com.example.data.model.UiState
import com.example.ui.components.AdaptiveFieldWithAccessory
import com.example.ui.components.AdaptivePair
import com.example.ui.components.AiAutoFillTriggerCard
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ResponsiveChipGroup
import com.example.ui.components.ResponsiveSegmentedTabs
import com.example.ui.components.StatusPill
import com.example.ui.components.TamiraDatePickerDialog
import com.example.ui.components.YaddaHandLoader
import com.example.ui.components.rememberCameraCaptureLauncher
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTamiraColors
import com.example.ui.viewmodel.BarcodePrefillData

@Composable
fun ExpiryListScreen(
    productsState: UiState<List<ExpiryProduct>>,
    onAddProduct: () -> Unit,
    onOpenAiAutoFill: () -> Unit = {},
    onOpenBarcodeScanner: () -> Unit = {},
    onOpenDetail: (String) -> Unit,
    onAdjustQuantity: (ExpiryProduct, Int) -> Unit,
    onMarkConsumed: (ExpiryProduct, Boolean) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Tümü") }
    var filterTab by remember { mutableIntStateOf(0) } // 0=Aktif (SKT sıralı), 1=Yaklaşan/Geçmiş, 2=Tüketildi

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddProduct,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_add_product")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Ürün Ekle")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text(
                    text = "Son Kullanma Takipçisi",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Ürün veya barkod ara...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expiry_search_input")
                )
                Spacer(Modifier.height(8.dp))
                AdaptivePair(
                    minSideBySideWidth = 300.dp,
                    maxFontScaleForSideBySide = 1.35f,
                    matchRowHeight = true,
                    first = { mod ->
                        OutlinedButton(
                            onClick = onOpenAiAutoFill,
                            shape = RoundedCornerShape(12.dp),
                            modifier = mod.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Yapay Zekâ", textAlign = TextAlign.Center, maxLines = 2)
                        }
                    },
                    second = { mod ->
                        OutlinedButton(
                            onClick = onOpenBarcodeScanner,
                            shape = RoundedCornerShape(12.dp),
                            modifier = mod.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Barkod Tara", textAlign = TextAlign.Center, maxLines = 2)
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))
                ResponsiveSegmentedTabs(
                    options = listOf("Aktif", "Yaklaşan", "Tüketilen"),
                    selectedIndex = filterTab,
                    onSelect = { filterTab = it }
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    val cats = listOf("Tümü") + TamiraCategories.expiryCategories
                    cats.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            when (productsState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        YaddaHandLoader()
                    }
                }
                is UiState.Error -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(productsState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    val filtered = remember(productsState.data, searchQuery, selectedCategory, filterTab) {
                        productsState.data.filter { p ->
                            val isConsumed = ProductStatus.fromRaw(p.status) == ProductStatus.CONSUMED
                            val matchesTab = when (filterTab) {
                                0 -> !isConsumed
                                1 -> !isConsumed && DateUtils.daysUntil(p.expiryDateMillis) <= 7L
                                else -> isConsumed
                            }
                            val matchesCat = selectedCategory == "Tümü" || p.category == selectedCategory
                            val q = searchQuery.trim().lowercase()
                            val matchesSearch = q.isEmpty() ||
                                p.name.lowercase().contains(q) ||
                                p.brand.lowercase().contains(q) ||
                                p.lotNumber.lowercase().contains(q) ||
                                p.barcode.lowercase().contains(q)
                            matchesTab && matchesCat && matchesSearch
                        }.sortedBy { it.expiryDateMillis }
                    }

                    if (filtered.isEmpty()) {
                        EmptyStatePanel(
                            drawableRes = R.drawable.img_empty_expiry_1796471176722,
                            title = if (productsState.data.isEmpty()) "Henüz Ürün Kaydı Yok" else "Eşleşen Ürün Bulunamadı",
                            subtitle = "Evdeki gıda, kozmetik ve ilaç ürünlerini ekleyerek israfı ve son kullanma risklerini önleyin.",
                            actionLabel = "Ürün Ekle",
                            onAction = onAddProduct
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { product ->
                                ExpiryProductCard(
                                    product = product,
                                    onClick = { onOpenDetail(product.id) },
                                    onAdjustQuantity = { delta -> onAdjustQuantity(product, delta) },
                                    onMarkConsumed = { onMarkConsumed(product, ProductStatus.fromRaw(product.status) != ProductStatus.CONSUMED) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpiryProductCard(
    product: ExpiryProduct,
    onClick: () -> Unit,
    onAdjustQuantity: (Int) -> Unit,
    onMarkConsumed: () -> Unit
) {
    val semanticColors = LocalTamiraColors.current
    val isConsumed = ProductStatus.fromRaw(product.status) == ProductStatus.CONSUMED
    val status = DateUtils.expiryStatus(product.expiryDateMillis, isConsumed)
    val days = DateUtils.daysUntil(product.expiryDateMillis)

    val (statusColor, statusContainer) = when (status) {
        ExpiryStatus.NORMAL -> semanticColors.success to semanticColors.successContainer
        ExpiryStatus.EXPIRING_7_DAYS, ExpiryStatus.EXPIRING_3_DAYS -> semanticColors.warning to semanticColors.warningContainer
        ExpiryStatus.EXPIRES_TOMORROW, ExpiryStatus.EXPIRES_TODAY, ExpiryStatus.EXPIRED -> semanticColors.danger to semanticColors.dangerContainer
        ExpiryStatus.CONSUMED -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceVariant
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
            val stackStatusPill = maxWidth < 300.dp || fontScale > 1.35f
            val stackControls = maxWidth < 310.dp || fontScale > 1.35f

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (product.imageUri.isNotBlank()) {
                        AsyncImage(
                            model = product.imageUri,
                            contentDescription = product.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(statusContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (status == ExpiryStatus.EXPIRED) Icons.Rounded.Warning else Icons.Rounded.Inventory2,
                                contentDescription = null,
                                tint = statusColor
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = product.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${product.category} • SKT: ${DateUtils.formatShortDateTr(product.expiryDateMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!isConsumed) {
                            Text(
                                text = DateUtils.formatDaysRemainingTr(days),
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFamily,
                                color = statusColor
                            )
                        }
                        if (stackStatusPill) {
                            Spacer(Modifier.height(6.dp))
                            StatusPill(
                                label = status.label,
                                textColor = statusColor,
                                containerColor = statusContainer
                            )
                        }
                    }
                    if (!stackStatusPill) {
                        Spacer(Modifier.width(8.dp))
                        StatusPill(
                            label = status.label,
                            textColor = statusColor,
                            containerColor = statusContainer
                        )
                    }
                }

                if (status == ExpiryStatus.EXPIRED) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        color = semanticColors.dangerContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Son kullanma tarihi geçmiştir. Güvenli değildir, tüketmeyiniz.",
                            style = MaterialTheme.typography.labelSmall,
                            color = semanticColors.danger,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                if (!isConsumed) {
                    Spacer(Modifier.height(10.dp))
                    if (stackControls) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onAdjustQuantity(-1) },
                                    enabled = product.quantity > 0L
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Miktarı azalt")
                                }
                                Text(
                                    text = "${product.quantity} adet",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = JetBrainsMonoFamily
                                )
                                IconButton(onClick = { onAdjustQuantity(1) }) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Miktarı artır")
                                }
                            }
                            OutlinedButton(
                                onClick = onMarkConsumed,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Tüketildi", textAlign = TextAlign.Center)
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                IconButton(
                                    onClick = { onAdjustQuantity(-1) },
                                    enabled = product.quantity > 0L
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Miktarı azalt")
                                }
                                Text(
                                    text = "${product.quantity} adet",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = JetBrainsMonoFamily
                                )
                                IconButton(onClick = { onAdjustQuantity(1) }) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Miktarı artır")
                                }
                            }

                            OutlinedButton(
                                onClick = onMarkConsumed,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Tüketildi")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpiryDetailScreen(
    product: ExpiryProduct?,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onMarkConsumed: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val semanticColors = LocalTamiraColors.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            TopAppBar(
                title = { Text("Ürün Detayı", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri")
                    }
                },
                actions = {
                    if (product != null) {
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
        if (product == null) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Text("Ürün bulunamadı.")
            }
            return@Scaffold
        }

        val isConsumed = ProductStatus.fromRaw(product.status) == ProductStatus.CONSUMED
        val status = DateUtils.expiryStatus(product.expiryDateMillis, isConsumed)
        val days = DateUtils.daysUntil(product.expiryDateMillis)
        val (statusColor, statusContainer) = when (status) {
            ExpiryStatus.NORMAL -> semanticColors.success to semanticColors.successContainer
            ExpiryStatus.EXPIRING_7_DAYS, ExpiryStatus.EXPIRING_3_DAYS -> semanticColors.warning to semanticColors.warningContainer
            ExpiryStatus.EXPIRES_TOMORROW, ExpiryStatus.EXPIRES_TODAY, ExpiryStatus.EXPIRED -> semanticColors.danger to semanticColors.dangerContainer
            ExpiryStatus.CONSUMED -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceVariant
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (product.imageUri.isNotBlank()) {
                AsyncImage(
                    model = product.imageUri,
                    contentDescription = product.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(20.dp))
                )
            }

            if (status == ExpiryStatus.EXPIRED) {
                Surface(
                    color = semanticColors.dangerContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = semanticColors.danger)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Dikkat: Bu ürünün son kullanma tarihi geçmiştir. Güvenli değildir, tüketmeyiniz.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = semanticColors.danger
                        )
                    }
                }
            }

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(product.name, style = MaterialTheme.typography.headlineSmall)
                            Text(
                                product.category,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(label = status.label, textColor = statusColor, containerColor = statusContainer)
                    }

                    if (product.brand.isNotBlank()) {
                        DetailKeyValue("Marka", product.brand)
                    }
                    DetailKeyValue("Son Kullanma Tarihi", "${DateUtils.formatDateTr(product.expiryDateMillis)} (${DateUtils.formatDaysRemainingTr(days)})")
                    if (product.productionDateMillis > 0L) {
                        DetailKeyValue("Üretim Tarihi", DateUtils.formatDateTr(product.productionDateMillis))
                    }
                    if (product.lotNumber.isNotBlank()) {
                        DetailKeyValue("Parti / Lot No", product.lotNumber)
                    }
                    DetailKeyValue("Adet", "${product.quantity}")
                    if (product.barcode.isNotBlank()) {
                        DetailKeyValue("Barkod", product.barcode)
                    }
                    if (product.notes.isNotBlank()) {
                        DetailKeyValue("Açıklama", product.notes)
                    }
                }
            }

            Button(
                onClick = { onMarkConsumed(!isConsumed) },
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
            ) {
                Icon(
                    imageVector = if (isConsumed) Icons.Rounded.Restore else Icons.Rounded.CheckCircle,
                    contentDescription = null
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isConsumed) "Ürünü Tekrar Aktif Yap" else "Tüketildi Olarak İşaretle",
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    if (showDeleteConfirm && product != null) {
        ConfirmDeleteDialog(
            title = "Ürünü Sil",
            message = "${product.name} kaydını silmek istediğinize emin misiniz?",
            onConfirm = onDelete,
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpiryFormScreen(
    existing: ExpiryProduct?,
    isBusy: Boolean,
    barcodePrefill: BarcodePrefillData? = null,
    onConsumeBarcodePrefill: () -> Unit = {},
    onOpenAiAutoFill: () -> Unit = {},
    onOpenBarcodeScanner: () -> Unit = {},
    onBack: () -> Unit,
    onSave: (ExpiryProduct) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var brand by remember(existing) { mutableStateOf(existing?.brand.orEmpty()) }
    var category by remember(existing) { mutableStateOf(existing?.category ?: TamiraCategories.expiryCategories.first()) }
    var imageUri by remember(existing) { mutableStateOf(existing?.imageUri.orEmpty()) }
    var expiryDateMillis by remember(existing) {
        mutableLongStateOf(
            existing?.expiryDateMillis?.takeIf { it > 0L }
                ?: DateUtils.addDaysToMillis(DateUtils.startOfTodayMillis(), 7)
        )
    }
    var productionDateMillis by remember(existing) {
        mutableLongStateOf(existing?.productionDateMillis ?: 0L)
    }
    var lotNumber by remember(existing) { mutableStateOf(existing?.lotNumber.orEmpty()) }
    var quantity by remember(existing) { mutableIntStateOf(existing?.quantity?.toInt() ?: 1) }
    var barcode by remember(existing) { mutableStateOf(existing?.barcode.orEmpty()) }
    var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }

    var pickingExpiry by remember { mutableStateOf(false) }
    var pickingProduction by remember { mutableStateOf(false) }

    LaunchedEffect(barcodePrefill) {
        if (barcodePrefill != null) {
            if (barcodePrefill.barcode.isNotBlank()) barcode = barcodePrefill.barcode
            if (name.isBlank() && barcodePrefill.productName.isNotBlank()) name = barcodePrefill.productName
            if (brand.isBlank() && barcodePrefill.brand.isNotBlank()) brand = barcodePrefill.brand
            if (barcodePrefill.category in TamiraCategories.expiryCategories) category = barcodePrefill.category
            if (imageUri.isBlank() && barcodePrefill.imageUrl.isNotBlank()) imageUri = barcodePrefill.imageUrl
            if (notes.isBlank() && barcodePrefill.notes.isNotBlank()) notes = barcodePrefill.notes
            onConsumeBarcodePrefill()
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { imageUri = it.toString() }
    }
    val launchCamera = rememberCameraCaptureLauncher { uri ->
        imageUri = uri.toString()
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (existing == null) "Ürün Ekle" else "Ürünü Düzenle",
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
                    subtitle = "Ürün etiketi veya SKT fotoğrafından ürün adı ve tarihi otomatik çıkar.",
                    testTag = "expiry_ai_autofill_button"
                )
            }

            AdaptivePair(
                minSideBySideWidth = 310.dp,
                maxFontScaleForSideBySide = 1.3f,
                matchRowHeight = true,
                first = { mod ->
                    OutlinedButton(
                        onClick = { launchCamera() },
                        modifier = mod.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Fotoğraf Çek", textAlign = TextAlign.Center, maxLines = 2)
                    }
                },
                second = { mod ->
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = mod.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Galeriden Seç", textAlign = TextAlign.Center, maxLines = 2)
                    }
                }
            )

            if (imageUri.isNotBlank()) {
                AsyncImage(
                    model = imageUri,
                    contentDescription = "Ürün fotoğrafı",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Ürün Adı *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expiry_name_input")
            )

            AdaptivePair(
                first = { mod ->
                    OutlinedTextField(
                        value = brand,
                        onValueChange = { brand = it },
                        label = { Text("Marka (İsteğe Bağlı)") },
                        singleLine = true,
                        modifier = mod
                    )
                },
                second = { mod ->
                    OutlinedTextField(
                        value = lotNumber,
                        onValueChange = { lotNumber = it },
                        label = { Text("Parti / Lot No") },
                        singleLine = true,
                        modifier = mod
                    )
                }
            )

            Text("Kategori", style = MaterialTheme.typography.titleSmall)
            ResponsiveChipGroup {
                TamiraCategories.expiryCategories.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat) }
                    )
                }
            }

            OutlinedButton(
                onClick = { pickingExpiry = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Son Kullanma Tarihi: ${DateUtils.formatDateTr(expiryDateMillis)}",
                    textAlign = TextAlign.Center
                )
            }

            OutlinedButton(
                onClick = { pickingProduction = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (productionDateMillis > 0L) "Üretim Tarihi: ${DateUtils.formatDateTr(productionDateMillis)}"
                    else "Üretim Tarihi Ekle (İsteğe Bağlı)",
                    textAlign = TextAlign.Center
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Adet", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (quantity > 1) quantity-- }) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Azalt")
                        }
                        Text(
                            text = quantity.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFamily
                        )
                        IconButton(onClick = { quantity++ }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Artır")
                        }
                    }
                }
            }

            AdaptiveFieldWithAccessory(
                field = { mod ->
                    OutlinedTextField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = { Text("Barkod") },
                        leadingIcon = { Icon(Icons.Rounded.QrCode2, contentDescription = null) },
                        singleLine = true,
                        modifier = mod
                    )
                },
                accessory = { mod ->
                    Button(
                        onClick = onOpenBarcodeScanner,
                        shape = RoundedCornerShape(12.dp),
                        modifier = mod
                            .heightIn(min = 52.dp)
                            .testTag("expiry_scan_barcode_button")
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Barkod Tara")
                        Spacer(Modifier.width(6.dp))
                        Text("Barkod Tara", textAlign = TextAlign.Center)
                    }
                }
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Açıklama") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onSave(
                        ExpiryProduct(
                            id = existing?.id.orEmpty(),
                            userId = existing?.userId.orEmpty(),
                            name = name,
                            brand = brand,
                            category = category,
                            imageUri = imageUri,
                            expiryDateMillis = expiryDateMillis,
                            productionDateMillis = productionDateMillis,
                            lotNumber = lotNumber,
                            quantity = quantity.toLong(),
                            notes = notes,
                            barcode = barcode,
                            status = existing?.status ?: ProductStatus.ACTIVE.name,
                            createdAt = existing?.createdAt
                        )
                    )
                },
                enabled = name.isNotBlank() && !isBusy,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("save_expiry_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text(
                        text = if (existing == null) "Ürünü Kaydet" else "Değişiklikleri Kaydet",
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    if (pickingExpiry) {
        TamiraDatePickerDialog(
            initialMillis = expiryDateMillis,
            onConfirm = { expiryDateMillis = it },
            onDismiss = { pickingExpiry = false }
        )
    }

    if (pickingProduction) {
        TamiraDatePickerDialog(
            initialMillis = productionDateMillis,
            onConfirm = { productionDateMillis = it },
            onDismiss = { pickingProduction = false }
        )
    }
}
