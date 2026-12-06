package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.util.DateUtils
import com.example.data.model.CurrencyCode
import com.example.data.model.TamiraCategories
import com.example.data.model.UiState
import com.example.data.model.WarrantyItem
import com.example.data.model.WarrantyStatus
import com.example.ui.components.AdaptiveFieldWithAccessory
import com.example.ui.components.AdaptivePair
import com.example.ui.components.AiAutoFillTriggerCard
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ResponsiveChipGroup
import com.example.ui.components.ResponsiveKeyValue
import com.example.ui.components.StatusPill
import com.example.ui.components.TamiraDatePickerDialog
import com.example.ui.components.YaddaHandLoader
import com.example.ui.components.rememberCameraCaptureLauncher
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTamiraColors
import com.example.ui.viewmodel.BarcodePrefillData

@Composable
fun WarrantyListScreen(
    warrantiesState: UiState<List<WarrantyItem>>,
    onAddWarranty: () -> Unit,
    onOpenAiAutoFill: () -> Unit = {},
    onOpenBarcodeScanner: () -> Unit = {},
    onOpenDetail: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Tümü") }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddWarranty,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_add_warranty")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Garanti Ekle")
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
                    text = "Garanti Takipçisi",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Ürün, marka veya seri no ara...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("warranty_search_input")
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    val cats = listOf("Tümü") + TamiraCategories.warrantyCategories
                    cats.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            when (warrantiesState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        YaddaHandLoader()
                    }
                }
                is UiState.Error -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(warrantiesState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    val filtered = remember(warrantiesState.data, searchQuery, selectedCategory) {
                        warrantiesState.data.filter { item ->
                            val matchesCat = selectedCategory == "Tümü" || item.category == selectedCategory
                            val q = searchQuery.trim().lowercase()
                            val matchesSearch = q.isEmpty() ||
                                item.productName.lowercase().contains(q) ||
                                item.brand.lowercase().contains(q) ||
                                item.model.lowercase().contains(q) ||
                                item.invoiceNumber.lowercase().contains(q) ||
                                item.barcode.lowercase().contains(q) ||
                                item.serialNumber.lowercase().contains(q) ||
                                item.storeName.lowercase().contains(q)
                            matchesCat && matchesSearch
                        }.sortedBy { it.warrantyEndDateMillis }
                    }

                    if (filtered.isEmpty()) {
                        EmptyStatePanel(
                            drawableRes = R.drawable.img_empty_warranty_1796471174366,
                            title = if (warrantiesState.data.isEmpty()) "Henüz Garanti Kaydı Yok" else "Eşleşen Kayıt Bulunamadı",
                            subtitle = "Satın aldığınız ürünlerin fatura ve garanti sürelerini kaydederek bitiş tarihlerini kaçırmayın.",
                            actionLabel = "Garanti Ekle",
                            onAction = onAddWarranty
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { item ->
                                WarrantyCard(item = item, onClick = { onOpenDetail(item.id) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WarrantyCard(
    item: WarrantyItem,
    onClick: () -> Unit
) {
    val semanticColors = LocalTamiraColors.current
    val status = DateUtils.warrantyStatus(item.warrantyEndDateMillis)
    val days = DateUtils.daysUntil(item.warrantyEndDateMillis)
    val (statusColor, statusContainer) = when (status) {
        WarrantyStatus.ACTIVE -> semanticColors.success to semanticColors.successContainer
        WarrantyStatus.EXPIRING_30_DAYS, WarrantyStatus.EXPIRING_7_DAYS -> semanticColors.warning to semanticColors.warningContainer
        WarrantyStatus.EXPIRED -> semanticColors.danger to semanticColors.dangerContainer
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (item.productImageUri.isNotBlank()) {
                    AsyncImage(
                        model = item.productImageUri,
                        contentDescription = item.productName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.productName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOfNotNull(
                            item.brand.takeIf { it.isNotBlank() },
                            item.category
                        ).joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Bitiş: ${DateUtils.formatShortDateTr(item.warrantyEndDateMillis)} (${DateUtils.formatDaysRemainingTr(days)})",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = JetBrainsMonoFamily,
                        color = statusColor
                    )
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
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WarrantyDetailScreen(
    item: WarrantyItem?,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val semanticColors = LocalTamiraColors.current
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showInvoicePreview by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            TopAppBar(
                title = { Text("Garanti Detayı", maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                Text("Garanti kaydı bulunamadı.")
            }
            return@Scaffold
        }

        val status = DateUtils.warrantyStatus(item.warrantyEndDateMillis)
        val days = DateUtils.daysUntil(item.warrantyEndDateMillis)
        val (statusColor, statusContainer) = when (status) {
            WarrantyStatus.ACTIVE -> semanticColors.success to semanticColors.successContainer
            WarrantyStatus.EXPIRING_30_DAYS, WarrantyStatus.EXPIRING_7_DAYS -> semanticColors.warning to semanticColors.warningContainer
            WarrantyStatus.EXPIRED -> semanticColors.danger to semanticColors.dangerContainer
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (item.productImageUri.isNotBlank()) {
                AsyncImage(
                    model = item.productImageUri,
                    contentDescription = item.productName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(20.dp))
                )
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
                            Text(item.productName, style = MaterialTheme.typography.headlineSmall)
                            if (item.brand.isNotBlank()) {
                                Text(
                                    "${item.brand} • ${item.category}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        StatusPill(
                            label = status.label,
                            textColor = statusColor,
                            containerColor = statusContainer
                        )
                    }

                    Surface(
                        color = statusContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Kalan Süre: ${DateUtils.formatDaysRemainingTr(days)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = JetBrainsMonoFamily,
                            color = statusColor,
                            modifier = Modifier.padding(12.dp)
                        )
                    }

                    if (item.model.isNotBlank()) {
                        DetailKeyValue("Model", item.model)
                    }
                    DetailKeyValue("Satın Alma Tarihi", DateUtils.formatDateTr(item.purchaseDateMillis))
                    DetailKeyValue("Garanti Süresi", "${item.warrantyMonths} ay")
                    DetailKeyValue("Garanti Bitiş Tarihi", DateUtils.formatDateTr(item.warrantyEndDateMillis))
                    if (item.price > 0.0) {
                        DetailKeyValue("Satın Alma Fiyatı", DateUtils.formatCurrency(item.price, item.currency))
                    }
                    if (item.storeName.isNotBlank()) {
                        DetailKeyValue("Mağaza", item.storeName)
                    }
                    if (item.invoiceNumber.isNotBlank()) {
                        DetailKeyValue("Fatura No", item.invoiceNumber)
                    }
                    if (item.serialNumber.isNotBlank()) {
                        DetailKeyValue("Seri Numarası", item.serialNumber)
                    }
                    if (item.barcode.isNotBlank()) {
                        DetailKeyValue("Barkod", item.barcode)
                    }
                    if (item.notes.isNotBlank()) {
                        DetailKeyValue("Açıklama", item.notes)
                    }
                }
            }

            if (item.invoiceUri.isNotBlank()) {
                OutlinedButton(
                    onClick = {
                        val uri = Uri.parse(item.invoiceUri)
                        val mime = context.contentResolver.getType(uri).orEmpty()
                        if (mime.contains("pdf")) {
                            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, "application/pdf")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching { context.startActivity(viewIntent) }
                        } else {
                            showInvoicePreview = true
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.ReceiptLong, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Faturayı Görüntüle", textAlign = TextAlign.Center)
                }
            }

            if (item.historyEntries.isNotEmpty()) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Garanti Geçmişi", style = MaterialTheme.typography.titleMedium)
                        item.historyEntries.reversed().forEach { entry ->
                            val parts = entry.split("|")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = parts.getOrElse(1) { entry },
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                if (parts.size > 1) {
                                    Text(
                                        text = parts[0],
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
            title = "Garanti Kaydını Sil",
            message = "${item.productName} kaydını silmek istediğinizden emin misiniz?",
            onConfirm = onDelete,
            onDismiss = { showDeleteConfirm = false }
        )
    }

    if (showInvoicePreview && item != null && item.invoiceUri.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { showInvoicePreview = false },
            title = { Text("Fatura Görüntüsü") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    AsyncImage(
                        model = item.invoiceUri,
                        contentDescription = "Fatura",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 180.dp, max = 340.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showInvoicePreview = false }) {
                    Text("Kapat")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WarrantyFormScreen(
    existing: WarrantyItem?,
    defaultCurrency: String,
    isBusy: Boolean,
    barcodePrefill: BarcodePrefillData? = null,
    onConsumeBarcodePrefill: () -> Unit = {},
    onOpenAiAutoFill: () -> Unit = {},
    onOpenBarcodeScanner: () -> Unit = {},
    onBack: () -> Unit,
    onSave: (WarrantyItem) -> Unit
) {
    val context = LocalContext.current
    var productName by remember(existing) { mutableStateOf(existing?.productName.orEmpty()) }
    var brand by remember(existing) { mutableStateOf(existing?.brand.orEmpty()) }
    var model by remember(existing) { mutableStateOf(existing?.model.orEmpty()) }
    var category by remember(existing) { mutableStateOf(existing?.category ?: TamiraCategories.warrantyCategories.first()) }
    var purchaseDateMillis by remember(existing) {
        mutableLongStateOf(existing?.purchaseDateMillis?.takeIf { it > 0L } ?: DateUtils.startOfTodayMillis())
    }
    var warrantyMonths by remember(existing) { mutableIntStateOf(existing?.warrantyMonths?.toInt() ?: 24) }
    var customMonthsText by remember(existing) { mutableStateOf((existing?.warrantyMonths ?: 24L).toString()) }
    var priceText by remember(existing) {
        mutableStateOf(if (existing != null && existing.price > 0.0) existing.price.toString() else "")
    }
    var currency by remember(existing) { mutableStateOf(existing?.currency ?: defaultCurrency) }
    var storeName by remember(existing) { mutableStateOf(existing?.storeName.orEmpty()) }
    var invoiceNumber by remember(existing) { mutableStateOf(existing?.invoiceNumber.orEmpty()) }
    var serialNumber by remember(existing) { mutableStateOf(existing?.serialNumber.orEmpty()) }
    var barcode by remember(existing) { mutableStateOf(existing?.barcode.orEmpty()) }
    var invoiceUri by remember(existing) { mutableStateOf(existing?.invoiceUri.orEmpty()) }
    var productImageUri by remember(existing) { mutableStateOf(existing?.productImageUri.orEmpty()) }
    var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }
    var showDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(barcodePrefill) {
        if (barcodePrefill != null) {
            if (barcodePrefill.barcode.isNotBlank()) barcode = barcodePrefill.barcode
            if (productName.isBlank() && barcodePrefill.productName.isNotBlank()) productName = barcodePrefill.productName
            if (brand.isBlank() && barcodePrefill.brand.isNotBlank()) brand = barcodePrefill.brand
            if (notes.isBlank() && barcodePrefill.notes.isNotBlank()) notes = barcodePrefill.notes
            if (productImageUri.isBlank() && barcodePrefill.imageUrl.isNotBlank()) productImageUri = barcodePrefill.imageUrl
            onConsumeBarcodePrefill()
        }
    }

    val computedEndDateMillis = remember(purchaseDateMillis, warrantyMonths) {
        DateUtils.addMonthsToMillis(purchaseDateMillis, warrantyMonths.coerceIn(1, 240))
    }

    val productPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { productImageUri = it.toString() }
    }

    val launchCameraForProduct = rememberCameraCaptureLauncher { uri ->
        productImageUri = uri.toString()
    }

    val invoiceDocumentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            invoiceUri = it.toString()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (existing == null) "Garanti Ekle" else "Garantiyi Düzenle",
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
                    subtitle = "Fatura fotoğrafı, garanti PDF'i veya metninden garanti bilgilerini otomatik çıkar.",
                    testTag = "warranty_ai_autofill_button"
                )
            }

            OutlinedTextField(
                value = productName,
                onValueChange = { productName = it },
                label = { Text("Ürün Adı *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("warranty_name_input")
            )

            AdaptivePair(
                first = { mod ->
                    OutlinedTextField(
                        value = brand,
                        onValueChange = { brand = it },
                        label = { Text("Marka") },
                        singleLine = true,
                        modifier = mod
                    )
                },
                second = { mod ->
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        label = { Text("Model") },
                        singleLine = true,
                        modifier = mod
                    )
                }
            )

            Text("Kategori", style = MaterialTheme.typography.titleSmall)
            ResponsiveChipGroup {
                TamiraCategories.warrantyCategories.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat) }
                    )
                }
            }

            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Satın Alma Tarihi: ${DateUtils.formatDateTr(purchaseDateMillis)}",
                    textAlign = TextAlign.Center
                )
            }

            Text("Garanti Süresi", style = MaterialTheme.typography.titleSmall)
            ResponsiveChipGroup {
                listOf(6 to "6 Ay", 12 to "1 Yıl", 24 to "2 Yıl", 36 to "3 Yıl", 60 to "5 Yıl").forEach { (m, label) ->
                    FilterChip(
                        selected = warrantyMonths == m,
                        onClick = {
                            warrantyMonths = m
                            customMonthsText = m.toString()
                        },
                        label = { Text(label) }
                    )
                }
            }

            OutlinedTextField(
                value = customMonthsText,
                onValueChange = { raw ->
                    customMonthsText = raw.filter(Char::isDigit)
                    customMonthsText.toIntOrNull()?.let { parsed ->
                        warrantyMonths = parsed.coerceIn(1, 240)
                    }
                },
                label = { Text("Garanti Süresi (Ay)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Hesaplanan Garanti Bitiş Tarihi",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = DateUtils.formatDateTr(computedEndDateMillis),
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            AdaptiveFieldWithAccessory(
                field = { mod ->
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Satın Alma Fiyatı") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = mod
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

            AdaptivePair(
                first = { mod ->
                    OutlinedTextField(
                        value = storeName,
                        onValueChange = { storeName = it },
                        label = { Text("Mağaza Adı") },
                        leadingIcon = { Icon(Icons.Rounded.Store, contentDescription = null) },
                        singleLine = true,
                        modifier = mod
                    )
                },
                second = { mod ->
                    OutlinedTextField(
                        value = invoiceNumber,
                        onValueChange = { invoiceNumber = it },
                        label = { Text("Fatura No") },
                        singleLine = true,
                        modifier = mod
                    )
                }
            )

            OutlinedTextField(
                value = serialNumber,
                onValueChange = { serialNumber = it },
                label = { Text("Seri Numarası (İsteğe Bağlı)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            AdaptiveFieldWithAccessory(
                field = { mod ->
                    OutlinedTextField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = { Text("Barkod (İsteğe Bağlı)") },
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
                            .testTag("warranty_scan_barcode_button")
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Barkod Tara")
                        Spacer(Modifier.width(6.dp))
                        Text("Barkod Tara", textAlign = TextAlign.Center)
                    }
                }
            )

            AdaptivePair(
                minSideBySideWidth = 310.dp,
                maxFontScaleForSideBySide = 1.3f,
                matchRowHeight = true,
                first = { mod ->
                    OutlinedButton(
                        onClick = {
                            productPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = mod.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ürün Fotoğrafı", textAlign = TextAlign.Center, maxLines = 2)
                    }
                },
                second = { mod ->
                    OutlinedButton(
                        onClick = { launchCameraForProduct() },
                        modifier = mod.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Fotoğraf Çek", textAlign = TextAlign.Center, maxLines = 2)
                    }
                }
            )

            if (productImageUri.isNotBlank()) {
                AsyncImage(
                    model = productImageUri,
                    contentDescription = "Seçilen ürün fotoğrafı",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }

            OutlinedButton(
                onClick = {
                    invoiceDocumentPicker.launch(arrayOf("image/*", "application/pdf"))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (invoiceUri.isBlank()) "Fatura Fotoğrafı veya PDF Ekle" else "Fatura Eklendi (Değiştir)",
                    textAlign = TextAlign.Center
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Açıklama") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(6.dp))

            Button(
                onClick = {
                    val parsedPrice = priceText.replace(",", ".").toDoubleOrNull() ?: 0.0
                    onSave(
                        WarrantyItem(
                            id = existing?.id.orEmpty(),
                            userId = existing?.userId.orEmpty(),
                            productName = productName,
                            brand = brand,
                            model = model,
                            category = category,
                            purchaseDateMillis = purchaseDateMillis,
                            warrantyMonths = warrantyMonths.toLong(),
                            warrantyEndDateMillis = computedEndDateMillis,
                            price = parsedPrice,
                            currency = currency,
                            storeName = storeName,
                            invoiceNumber = invoiceNumber,
                            serialNumber = serialNumber,
                            barcode = barcode,
                            invoiceUri = invoiceUri,
                            productImageUri = productImageUri,
                            notes = notes,
                            historyEntries = existing?.historyEntries.orEmpty(),
                            createdAt = existing?.createdAt
                        )
                    )
                },
                enabled = productName.isNotBlank() && !isBusy,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("save_warranty_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text(
                        text = if (existing == null) "Garantiyi Kaydet" else "Değişiklikleri Kaydet",
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        TamiraDatePickerDialog(
            initialMillis = purchaseDateMillis,
            onConfirm = { purchaseDateMillis = it },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
internal fun DetailKeyValue(label: String, value: String) {
    ResponsiveKeyValue(label = label, value = value)
}
