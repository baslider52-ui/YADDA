package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.TextSnippet
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.util.DateUtils
import com.example.data.ai.AiExtractionDraft
import com.example.data.ai.AiExtractionUiState
import com.example.data.ai.AiInputKind
import com.example.data.ai.AiRecordCategory
import com.example.data.ai.FieldConfidence
import com.example.data.model.CurrencyCode
import com.example.data.model.SubscriptionFrequency
import com.example.data.model.TamiraCategories
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTamiraColors

@Composable
fun AiAutoFillTriggerCard(
    onClick: () -> Unit,
    subtitle: String = "Fatura, garanti belgesi, etiket veya e-posta/SMS metnini otomatik analiz et.",
    testTag: String = "ai_autofill_trigger_button",
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.secondary
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "Yapay zekâ ile otomatik doldur",
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Yapay zekâ ile otomatik doldur",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiSourcePickerSheet(
    aiState: AiExtractionUiState,
    preferredHint: AiRecordCategory?,
    onAnalyzeImage: (Uri) -> Unit,
    onAnalyzeDocument: (Uri) -> Unit,
    onAnalyzeText: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showTextPasteBox by remember { mutableStateOf(false) }
    var pastedText by remember { mutableStateOf("") }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let(onAnalyzeImage)
    }

    val launchCamera = rememberCameraCaptureLauncher { uri ->
        onAnalyzeImage(uri)
    }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onAnalyzeDocument(it)
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (aiState !is AiExtractionUiState.Analyzing) onDismiss()
        },
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Yapay zekâ ile otomatik doldur",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = preferredHint?.takeIf { it != AiRecordCategory.UNKNOWN }
                            ?.let { "Hedef: ${it.label} (farklıysa otomatik düzeltilir)" }
                            ?: "Kategori belge veya metinden otomatik algılanır",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when (aiState) {
                is AiExtractionUiState.Analyzing -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = aiState.message,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Bilgiler kaydedilmeden önce kontrol ekranında sana gösterilecek.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                else -> {
                    if (aiState is AiExtractionUiState.Error) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = aiState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    // 1. Fotoğraf veya görsel yükle
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "1. Fotoğraf veya görsel yükle",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Ürün, fatura, garanti belgesi, etiket veya ekran görüntüsü",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            AdaptivePair(
                                minSideBySideWidth = 300.dp,
                                maxFontScaleForSideBySide = 1.3f,
                                horizontalSpacing = 10.dp,
                                verticalSpacing = 8.dp,
                                matchRowHeight = true,
                                first = { mod ->
                                    OutlinedButton(
                                        onClick = { launchCamera() },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        modifier = mod
                                            .heightIn(min = 48.dp)
                                            .testTag("ai_source_camera_button")
                                    ) {
                                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Kamerayla Çek",
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                second = { mod ->
                                    OutlinedButton(
                                        onClick = {
                                            galleryPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        modifier = mod
                                            .heightIn(min = 48.dp)
                                            .testTag("ai_source_gallery_button")
                                    ) {
                                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Galeriden Seç",
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            )
                        }
                    }

                    // 2. PDF veya belge yükle
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { docPicker.launch(arrayOf("application/pdf", "image/*")) }
                            .testTag("ai_source_pdf_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("2. PDF veya belge yükle", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Garanti belgesi, e-arşiv fatura PDF veya doküman seç",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // 3. Metin yapıştır
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showTextPasteBox = !showTextPasteBox }
                            .testTag("ai_source_text_toggle")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.TextSnippet,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("3. Metin yapıştır", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "E-posta, SMS, abonelik veya yenileme mesajını yapıştır",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (showTextPasteBox) {
                                OutlinedTextField(
                                    value = pastedText,
                                    onValueChange = { pastedText = it },
                                    label = { Text("Mesaj veya e-posta içeriği") },
                                    placeholder = { Text("Örn: Spotify Premium aboneliğiniz 15 Ocak tarihinde yenilenecektir...") },
                                    minLines = 4,
                                    maxLines = 8,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ai_paste_text_input")
                                )
                                Text(
                                    text = "Gizlilik: E-posta hesabınıza erişim istenmez; yalnızca yapıştırdığınız metin analiz edilir.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = { onAnalyzeText(pastedText) },
                                    enabled = pastedText.isNotBlank(),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("ai_analyze_text_button")
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Metni Analiz Et", textAlign = TextAlign.Center)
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
fun AiCategorySelectionDialog(
    draft: AiExtractionDraft,
    onSelectCategory: (AiRecordCategory) -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Hangi kayıt türüne eklensin?") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = draft.categoryReason.ifBlank {
                        "Paylaştığın içerik birden fazla kayıt türüne benziyor. Kayıt türünü seçerek devam edebilirsin."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CategoryChoiceButton(
                    title = "Garanti Kaydı",
                    subtitle = "Ürün, fatura ve garanti süresi takibi",
                    icon = Icons.Rounded.VerifiedUser,
                    onClick = { onSelectCategory(AiRecordCategory.WARRANTY) },
                    testTag = "ai_choose_warranty"
                )
                CategoryChoiceButton(
                    title = "Abonelik Kaydı",
                    subtitle = "Düzenli ödeme, yenileme ve maliyet takibi",
                    icon = Icons.Rounded.Subscriptions,
                    onClick = { onSelectCategory(AiRecordCategory.SUBSCRIPTION) },
                    testTag = "ai_choose_subscription"
                )
                CategoryChoiceButton(
                    title = "Son Kullanma Tarihi",
                    subtitle = "Gıda, kozmetik veya ilaç SKT takibi",
                    icon = Icons.Rounded.Inventory2,
                    onClick = { onSelectCategory(AiRecordCategory.EXPIRY) },
                    testTag = "ai_choose_expiry"
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Text("Vazgeç", textAlign = TextAlign.Center)
            }
        }
    )
}

@Composable
private fun CategoryChoiceButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiReviewConfirmationDialog(
    draft: AiExtractionDraft,
    isBusy: Boolean,
    onDraftChange: ((AiExtractionDraft) -> AiExtractionDraft) -> Unit,
    onSwitchCategory: (AiRecordCategory) -> Unit,
    onRetakeSource: () -> Unit,
    onConfirmSave: (AiExtractionDraft) -> Unit,
    onCancel: () -> Unit,
    snackbarHostState: SnackbarHostState? = null
) {
    val semanticColors = LocalTamiraColors.current
    var activeDateTarget by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = !isBusy) {
        onCancel()
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        event.changes.forEach { if (!it.isConsumed) it.consume() }
                    }
                }
            }
            .testTag("ai_review_screen_root")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                title = {
                    Text(
                        text = "Bilgilerini kontrol et",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = { if (!isBusy) onCancel() },
                        modifier = Modifier.testTag("close_ai_review_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "İptal")
                    }
                }
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("ai_review_scroll_content"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "YADDA bilgileri belgeden çıkardı. Kaydetmeden önce kontrol edebilirsin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }

                // Category switcher pills
                Text("Kayıt Türü", style = MaterialTheme.typography.titleSmall)
                ResponsiveChipGroup {
                    listOf(
                        AiRecordCategory.WARRANTY,
                        AiRecordCategory.SUBSCRIPTION,
                        AiRecordCategory.EXPIRY
                    ).forEach { cat ->
                        FilterChip(
                            selected = draft.detectedCategory == cat,
                            onClick = { onSwitchCategory(cat) },
                            label = { Text(cat.label) }
                        )
                    }
                }

                // Warnings banner when fields are missing or low-confidence
                if (draft.warnings.isNotEmpty()) {
                    Surface(
                        color = semanticColors.warningContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = semanticColors.warning
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Kontrol veya tamamlama gereken alanlar var",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = semanticColors.warning
                                )
                            }
                            draft.warnings.forEach { w ->
                                Text(
                                    text = "• $w",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (draft.sourceKind != AiInputKind.TEXT) {
                                TextButton(onClick = onRetakeSource) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Tekrar Fotoğraf Çek / Belge Değiştir")
                                }
                            }
                        }
                    }
                }

                // Source preview when image or PDF exists
                if (!draft.sourcePreviewUri.isNullOrBlank()) {
                    if (draft.sourceKind == AiInputKind.PHOTO) {
                        AsyncImage(
                            model = draft.sourcePreviewUri,
                            contentDescription = "Analiz edilen görsel",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    } else if (draft.sourceKind == AiInputKind.PDF) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Description, contentDescription = null)
                                Spacer(Modifier.width(10.dp))
                                Text("PDF belgesi analiz edildi", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }

                // Category-specific editable fields
                when (draft.detectedCategory) {
                    AiRecordCategory.WARRANTY -> {
                        WarrantyReviewFields(
                            draft = draft,
                            onDraftChange = onDraftChange,
                            onPickPurchaseDate = { activeDateTarget = "w_purchase" },
                            onPickEndDate = { activeDateTarget = "w_end" }
                        )
                    }
                    AiRecordCategory.SUBSCRIPTION -> {
                        SubscriptionReviewFields(
                            draft = draft,
                            onDraftChange = onDraftChange,
                            onPickNextDate = { activeDateTarget = "s_next" },
                            onPickStartDate = { activeDateTarget = "s_start" },
                            onPickTrialDate = { activeDateTarget = "s_trial" }
                        )
                    }
                    AiRecordCategory.EXPIRY -> {
                        ExpiryReviewFields(
                            draft = draft,
                            onDraftChange = onDraftChange,
                            onPickExpiryDate = { activeDateTarget = "e_expiry" },
                            onPickProductionDate = { activeDateTarget = "e_prod" }
                        )
                    }
                    AiRecordCategory.UNKNOWN -> Unit
                }

                if (!draft.tempFilePath.isNullOrBlank()) {
                    HorizontalDivider()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Belgeyi ek olarak sakla", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Kapalıysa geçici analiz dosyası kayıttan sonra cihazdan silinir.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = draft.saveAttachment,
                            onCheckedChange = { checked ->
                                onDraftChange { it.copy(saveAttachment = checked) }
                            },
                            modifier = Modifier.testTag("ai_save_attachment_switch")
                        )
                    }
                }

                    Spacer(Modifier.height(8.dp))
                }

                snackbarHostState?.let { hostState ->
                    SnackbarHost(
                        hostState = hostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_review_bottom_bar")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.navigationBars
                                .union(WindowInsets.ime)
                                .union(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                        )
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    AdaptivePair(
                        minSideBySideWidth = 310.dp,
                        maxFontScaleForSideBySide = 1.35f,
                        horizontalSpacing = 10.dp,
                        verticalSpacing = 10.dp,
                        firstWeight = 1f,
                        secondWeight = 1.35f,
                        matchRowHeight = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                        first = { mod ->
                            OutlinedButton(
                                onClick = onCancel,
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                modifier = mod
                                    .heightIn(min = 50.dp)
                                    .testTag("cancel_ai_review_button")
                            ) {
                                Text(
                                    text = "Vazgeç",
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        second = { mod ->
                            Button(
                                onClick = { onConfirmSave(draft) },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                modifier = mod
                                    .heightIn(min = 50.dp)
                                    .testTag("confirm_save_ai_draft_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Onayla ve Kaydet",
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    if (activeDateTarget != null) {
        val initial = when (activeDateTarget) {
            "w_purchase" -> draft.purchaseDateMillis
            "w_end" -> draft.warrantyEndDateMillis
            "s_next" -> draft.nextPaymentDateMillis
            "s_start" -> draft.startDateMillis
            "s_trial" -> draft.trialEndDateMillis
            "e_expiry" -> draft.expiryDateMillis
            "e_prod" -> draft.productionDateMillis
            else -> 0L
        }
        TamiraDatePickerDialog(
            initialMillis = initial,
            onConfirm = { chosen ->
                onDraftChange { current ->
                    when (activeDateTarget) {
                        "w_purchase" -> {
                            val calcEnd = current.warrantyMonths?.let {
                                DateUtils.addMonthsToMillis(chosen, it)
                            } ?: current.warrantyEndDateMillis
                            current.copy(
                                purchaseDateMillis = chosen,
                                warrantyEndDateMillis = calcEnd,
                                warrantyEndCalculated = current.warrantyMonths != null
                            )
                        }
                        "w_end" -> current.copy(warrantyEndDateMillis = chosen, warrantyEndCalculated = false)
                        "s_next" -> current.copy(nextPaymentDateMillis = chosen)
                        "s_start" -> current.copy(startDateMillis = chosen)
                        "s_trial" -> current.copy(trialEndDateMillis = chosen)
                        "e_expiry" -> current.copy(expiryDateMillis = chosen)
                        "e_prod" -> current.copy(productionDateMillis = chosen)
                        else -> current
                    }
                }
            },
            onDismiss = { activeDateTarget = null }
        )
    }
}

@Composable
private fun WarrantyReviewFields(
    draft: AiExtractionDraft,
    onDraftChange: ((AiExtractionDraft) -> AiExtractionDraft) -> Unit,
    onPickPurchaseDate: () -> Unit,
    onPickEndDate: () -> Unit
) {
    FieldLabelWithBadge(
        label = "Ürün Adı *",
        confidence = if (draft.productName.isBlank()) FieldConfidence.MISSING
        else draft.fieldMeta["w_productName"]?.confidence ?: FieldConfidence.HIGH
    )
    OutlinedTextField(
        value = draft.productName,
        onValueChange = { v -> onDraftChange { it.copy(productName = v) } },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_review_warranty_name")
    )

    AdaptivePair(
        minSideBySideWidth = 340.dp,
        maxFontScaleForSideBySide = 1.25f,
        first = { mod ->
            OutlinedTextField(
                value = draft.brand,
                onValueChange = { v -> onDraftChange { it.copy(brand = v) } },
                label = { Text("Marka") },
                singleLine = true,
                modifier = mod
            )
        },
        second = { mod ->
            OutlinedTextField(
                value = draft.model,
                onValueChange = { v -> onDraftChange { it.copy(model = v) } },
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
                selected = draft.warrantyCategory == cat,
                onClick = { onDraftChange { it.copy(warrantyCategory = cat) } },
                label = { Text(cat) }
            )
        }
    }

    FieldLabelWithBadge(
        label = "Satın Alma Tarihi *",
        confidence = if (draft.purchaseDateMillis <= 0L) FieldConfidence.MISSING
        else draft.fieldMeta["w_purchaseDate"]?.confidence ?: FieldConfidence.HIGH
    )
    OutlinedButton(
        onClick = onPickPurchaseDate,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
    ) {
        Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (draft.purchaseDateMillis > 0L) DateUtils.formatDateTr(draft.purchaseDateMillis)
            else "Tarih seçin (Belgede bulunamadı)",
            textAlign = TextAlign.Center
        )
    }

    FieldLabelWithBadge(
        label = "Garanti Süresi (Ay) *",
        confidence = if (draft.warrantyMonths == null) FieldConfidence.MISSING else FieldConfidence.HIGH
    )
    ResponsiveChipGroup {
        listOf(12 to "1 Yıl", 24 to "2 Yıl", 36 to "3 Yıl", 60 to "5 Yıl").forEach { (m, label) ->
            FilterChip(
                selected = draft.warrantyMonths == m,
                onClick = {
                    onDraftChange { current ->
                        val end = if (current.purchaseDateMillis > 0L) {
                            DateUtils.addMonthsToMillis(current.purchaseDateMillis, m)
                        } else current.warrantyEndDateMillis
                        current.copy(
                            warrantyMonths = m,
                            warrantyEndDateMillis = end,
                            warrantyEndCalculated = current.purchaseDateMillis > 0L
                        )
                    }
                },
                label = { Text(label) }
            )
        }
    }
    OutlinedTextField(
        value = draft.warrantyMonths?.toString().orEmpty(),
        onValueChange = { raw ->
            val parsed = raw.filter(Char::isDigit).toIntOrNull()?.coerceIn(1, 240)
            onDraftChange { current ->
                val end = if (parsed != null && current.purchaseDateMillis > 0L) {
                    DateUtils.addMonthsToMillis(current.purchaseDateMillis, parsed)
                } else current.warrantyEndDateMillis
                current.copy(
                    warrantyMonths = parsed,
                    warrantyEndDateMillis = end,
                    warrantyEndCalculated = parsed != null && current.purchaseDateMillis > 0L
                )
            }
        },
        label = { Text("Süre (Ay)") },
        placeholder = { Text("Belgede yazmıyorsa elle girin") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    FieldLabelWithBadge(
        label = "Garanti Bitiş Tarihi",
        confidence = if (draft.warrantyEndDateMillis <= 0L) FieldConfidence.MISSING
        else if (draft.warrantyEndCalculated) FieldConfidence.MEDIUM else FieldConfidence.HIGH,
        isCalculated = draft.warrantyEndCalculated
    )
    OutlinedButton(
        onClick = onPickEndDate,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
    ) {
        Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (draft.warrantyEndDateMillis > 0L) DateUtils.formatDateTr(draft.warrantyEndDateMillis)
            else "Bitiş tarihini seçin",
            textAlign = TextAlign.Center
        )
    }

    AdaptiveFieldWithAccessory(
        field = { mod ->
            OutlinedTextField(
                value = draft.price?.toString().orEmpty(),
                onValueChange = { raw ->
                    val v = raw.replace(",", ".").toDoubleOrNull()
                    onDraftChange { it.copy(price = v) }
                },
                label = { Text("Fiyat") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = mod
            )
        },
        accessory = { mod ->
            ResponsiveChipGroup(modifier = mod, horizontalSpacing = 6.dp) {
                CurrencyCode.entries.forEach { c ->
                    FilterChip(
                        selected = draft.currency == c.code,
                        onClick = { onDraftChange { it.copy(currency = c.code) } },
                        label = { Text(c.symbol) }
                    )
                }
            }
        }
    )

    AdaptivePair(
        minSideBySideWidth = 340.dp,
        maxFontScaleForSideBySide = 1.25f,
        first = { mod ->
            OutlinedTextField(
                value = draft.storeName,
                onValueChange = { v -> onDraftChange { it.copy(storeName = v) } },
                label = { Text("Satıcı / Mağaza") },
                singleLine = true,
                modifier = mod
            )
        },
        second = { mod ->
            OutlinedTextField(
                value = draft.invoiceNumber,
                onValueChange = { v -> onDraftChange { it.copy(invoiceNumber = v) } },
                label = { Text("Fatura No") },
                singleLine = true,
                modifier = mod
            )
        }
    )

    AdaptivePair(
        minSideBySideWidth = 340.dp,
        maxFontScaleForSideBySide = 1.25f,
        first = { mod ->
            OutlinedTextField(
                value = draft.serialNumber,
                onValueChange = { v -> onDraftChange { it.copy(serialNumber = v) } },
                label = { Text("Seri / IMEI No") },
                singleLine = true,
                modifier = mod
            )
        },
        second = { mod ->
            OutlinedTextField(
                value = draft.warrantyBarcode,
                onValueChange = { v -> onDraftChange { it.copy(warrantyBarcode = v) } },
                label = { Text("Barkod") },
                singleLine = true,
                modifier = mod
            )
        }
    )

    OutlinedTextField(
        value = draft.warrantyNotes,
        onValueChange = { v -> onDraftChange { it.copy(warrantyNotes = v) } },
        label = { Text("Notlar") },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun SubscriptionReviewFields(
    draft: AiExtractionDraft,
    onDraftChange: ((AiExtractionDraft) -> AiExtractionDraft) -> Unit,
    onPickNextDate: () -> Unit,
    onPickStartDate: () -> Unit,
    onPickTrialDate: () -> Unit
) {
    FieldLabelWithBadge(
        label = "Abonelik Adı *",
        confidence = if (draft.subName.isBlank()) FieldConfidence.MISSING else FieldConfidence.HIGH
    )
    OutlinedTextField(
        value = draft.subName,
        onValueChange = { v -> onDraftChange { it.copy(subName = v) } },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_review_subscription_name")
    )

    AdaptivePair(
        minSideBySideWidth = 340.dp,
        maxFontScaleForSideBySide = 1.25f,
        first = { mod ->
            OutlinedTextField(
                value = draft.provider,
                onValueChange = { v -> onDraftChange { it.copy(provider = v) } },
                label = { Text("Sağlayıcı") },
                singleLine = true,
                modifier = mod
            )
        },
        second = { mod ->
            OutlinedTextField(
                value = draft.planName,
                onValueChange = { v -> onDraftChange { it.copy(planName = v) } },
                label = { Text("Plan") },
                singleLine = true,
                modifier = mod
            )
        }
    )

    AdaptiveFieldWithAccessory(
        field = { mod ->
            OutlinedTextField(
                value = draft.subAmount?.toString().orEmpty(),
                onValueChange = { raw ->
                    onDraftChange { it.copy(subAmount = raw.replace(",", ".").toDoubleOrNull()) }
                },
                label = { Text("Ücret *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = mod
            )
        },
        accessory = { mod ->
            ResponsiveChipGroup(modifier = mod, horizontalSpacing = 6.dp) {
                CurrencyCode.entries.forEach { c ->
                    FilterChip(
                        selected = draft.subCurrency == c.code,
                        onClick = { onDraftChange { it.copy(subCurrency = c.code) } },
                        label = { Text(c.symbol) }
                    )
                }
            }
        }
    )

    FieldLabelWithBadge(
        label = "Ödeme Periyodu *",
        confidence = if (draft.subFrequency.isNullOrBlank()) FieldConfidence.MISSING else FieldConfidence.HIGH
    )
    ResponsiveChipGroup {
        SubscriptionFrequency.entries.forEach { freq ->
            FilterChip(
                selected = draft.subFrequency == freq.name,
                onClick = { onDraftChange { it.copy(subFrequency = freq.name) } },
                label = { Text(freq.label) }
            )
        }
    }

    FieldLabelWithBadge(
        label = "Sonraki Yenileme Tarihi *",
        confidence = if (draft.nextPaymentDateMillis <= 0L) FieldConfidence.MISSING
        else draft.fieldMeta["s_nextPaymentDate"]?.confidence ?: FieldConfidence.HIGH
    )
    OutlinedButton(
        onClick = onPickNextDate,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
    ) {
        Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (draft.nextPaymentDateMillis > 0L) DateUtils.formatDateTr(draft.nextPaymentDateMillis)
            else "Tam tarihi (Gün/Ay/Yıl) seçin",
            textAlign = TextAlign.Center
        )
    }

    AdaptivePair(
        minSideBySideWidth = 340.dp,
        maxFontScaleForSideBySide = 1.25f,
        first = { mod ->
            OutlinedButton(
                onClick = onPickStartDate,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = mod.heightIn(min = 48.dp)
            ) {
                Text(
                    text = if (draft.startDateMillis > 0L) "Başlangıç: ${DateUtils.formatShortDateTr(draft.startDateMillis)}"
                    else "Başlangıç (İsteğe Bağlı)",
                    textAlign = TextAlign.Center
                )
            }
        },
        second = { mod ->
            OutlinedButton(
                onClick = onPickTrialDate,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = mod.heightIn(min = 48.dp)
            ) {
                Text(
                    text = if (draft.trialEndDateMillis > 0L) "Deneme: ${DateUtils.formatShortDateTr(draft.trialEndDateMillis)}"
                    else "Deneme Bitişi",
                    textAlign = TextAlign.Center
                )
            }
        }
    )

    OutlinedTextField(
        value = draft.paymentMethodLabel,
        onValueChange = { v -> onDraftChange { it.copy(paymentMethodLabel = v) } },
        label = { Text("Ödeme Yöntemi Türü (Örn: Kredi Kartı)") },
        supportingText = { Text("Güvenlik için yalnızca genel ödeme türü kaydedilir; kart numarası veya şifre saklanmaz.") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    Text("Kategori", style = MaterialTheme.typography.titleSmall)
    ResponsiveChipGroup {
        TamiraCategories.subscriptionCategories.forEach { cat ->
            FilterChip(
                selected = draft.subCategory == cat,
                onClick = { onDraftChange { it.copy(subCategory = cat) } },
                label = { Text(cat) }
            )
        }
    }

    OutlinedTextField(
        value = draft.subNotes,
        onValueChange = { v -> onDraftChange { it.copy(subNotes = v) } },
        label = { Text("Notlar") },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ExpiryReviewFields(
    draft: AiExtractionDraft,
    onDraftChange: ((AiExtractionDraft) -> AiExtractionDraft) -> Unit,
    onPickExpiryDate: () -> Unit,
    onPickProductionDate: () -> Unit
) {
    FieldLabelWithBadge(
        label = "Ürün Adı *",
        confidence = if (draft.expiryName.isBlank()) FieldConfidence.MISSING else FieldConfidence.HIGH
    )
    OutlinedTextField(
        value = draft.expiryName,
        onValueChange = { v -> onDraftChange { it.copy(expiryName = v) } },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_review_expiry_name")
    )

    AdaptivePair(
        minSideBySideWidth = 340.dp,
        maxFontScaleForSideBySide = 1.25f,
        first = { mod ->
            OutlinedTextField(
                value = draft.expiryBrand,
                onValueChange = { v -> onDraftChange { it.copy(expiryBrand = v) } },
                label = { Text("Marka") },
                singleLine = true,
                modifier = mod
            )
        },
        second = { mod ->
            OutlinedTextField(
                value = draft.lotNumber,
                onValueChange = { v -> onDraftChange { it.copy(lotNumber = v) } },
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
                selected = draft.expiryCategory == cat,
                onClick = { onDraftChange { it.copy(expiryCategory = cat) } },
                label = { Text(cat) }
            )
        }
    }

    FieldLabelWithBadge(
        label = "Son Kullanma Tarihi (SKT) *",
        confidence = if (draft.expiryDateMillis <= 0L) FieldConfidence.MISSING
        else draft.fieldMeta["e_expiryDate"]?.confidence ?: FieldConfidence.HIGH
    )
    OutlinedButton(
        onClick = onPickExpiryDate,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
    ) {
        Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (draft.expiryDateMillis > 0L) DateUtils.formatDateTr(draft.expiryDateMillis)
            else "Son kullanma tarihini seçin",
            textAlign = TextAlign.Center
        )
    }

    OutlinedButton(
        onClick = onPickProductionDate,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
    ) {
        Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (draft.productionDateMillis > 0L) "Üretim Tarihi: ${DateUtils.formatDateTr(draft.productionDateMillis)}"
            else "Üretim Tarihi (İsteğe Bağlı)",
            textAlign = TextAlign.Center
        )
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Adet", style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    if (draft.quantity > 1) onDraftChange { it.copy(quantity = it.quantity - 1) }
                }) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Azalt")
                }
                Text(
                    text = draft.quantity.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMonoFamily
                )
                IconButton(onClick = { onDraftChange { it.copy(quantity = it.quantity + 1) } }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Artır")
                }
            }
        }
    }

    OutlinedTextField(
        value = draft.expiryBarcode,
        onValueChange = { v -> onDraftChange { it.copy(expiryBarcode = v) } },
        label = { Text("Barkod") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    OutlinedTextField(
        value = draft.expiryNotes,
        onValueChange = { v -> onDraftChange { it.copy(expiryNotes = v) } },
        label = { Text("Notlar") },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun FieldLabelWithBadge(
    label: String,
    confidence: FieldConfidence,
    isCalculated: Boolean = false
) {
    val semanticColors = LocalTamiraColors.current
    val (badgeText, textColor, bgColor) = when {
        isCalculated -> Triple("Hesaplandı", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
        confidence == FieldConfidence.HIGH -> Triple("Doğrulandı", semanticColors.success, semanticColors.successContainer)
        confidence == FieldConfidence.MEDIUM -> Triple("Kontrol et", semanticColors.warning, semanticColors.warningContainer)
        confidence == FieldConfidence.LOW -> Triple("Belirsiz", semanticColors.danger, semanticColors.dangerContainer)
        else -> Triple("Eksik", semanticColors.danger, semanticColors.dangerContainer)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f)
        )
        StatusPill(label = badgeText, textColor = textColor, containerColor = bgColor)
    }
}
