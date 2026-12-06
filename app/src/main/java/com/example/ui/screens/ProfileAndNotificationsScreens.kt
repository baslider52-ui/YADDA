package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.data.model.AppNotificationItem
import com.example.data.model.CurrencyCode
import com.example.data.model.NotificationCategory
import com.example.data.model.ThemePreference
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.ResponsiveChipGroup
import com.example.ui.components.StatusPill
import com.example.ui.components.TamiraTimePickerDialog
import com.example.ui.components.YaddaHandLoader
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTamiraColors
import com.example.ui.viewmodel.UpdateUiState
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    notificationsState: UiState<List<AppNotificationItem>>,
    onBack: () -> Unit,
    onNotificationClick: (AppNotificationItem) -> Unit,
    onDeleteNotification: (String) -> Unit
) {
    val semanticColors = LocalTamiraColors.current

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Bildirimler",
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
        when (notificationsState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                    YaddaHandLoader()
                }
            }
            is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(innerPadding).padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(notificationsState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                val list = remember(notificationsState.data) {
                    notificationsState.data.sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                if (list.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Bildirim Kutunuz Boş",
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Garanti bitişleri, abonelik ödemeleri ve son kullanma uyarıları burada listelenecek.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(innerPadding),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(list, key = { it.id }) { item ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (!item.read) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                    else MaterialTheme.colorScheme.surface
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNotificationClick(item) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (!item.read) semanticColors.warning
                                                else MaterialTheme.colorScheme.outline
                                            )
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = item.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeleteNotification(item.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Bildirimi sil")
                                    }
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
fun ProfileScreen(
    profileState: UiState<UserProfile?>,
    githubRepo: String,
    updateState: UpdateUiState,
    onSaveProfileSettings: (
        displayName: String,
        currency: CurrencyCode,
        themeMode: ThemePreference,
        notificationsEnabled: Boolean,
        warrantyAlertsEnabled: Boolean,
        subscriptionAlertsEnabled: Boolean,
        expiryAlertsEnabled: Boolean,
        hour: Int,
        minute: Int
    ) -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onExportData: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    appVersionName: String = BuildConfig.VERSION_NAME,
    appVersionCode: Int = BuildConfig.VERSION_CODE
) {
    val context = LocalContext.current
    val profile = (profileState as? UiState.Success)?.data
    var displayName by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: "YADDA Kullanıcısı") }
    var currency by remember(profile?.currency) { mutableStateOf(CurrencyCode.fromRaw(profile?.currency)) }
    var themeMode by remember(profile?.themeMode) { mutableStateOf(ThemePreference.fromRaw(profile?.themeMode)) }
    var notifEnabled by remember(profile?.notificationsEnabled) { mutableStateOf(profile?.notificationsEnabled ?: true) }
    var warrantyAlerts by remember(profile?.warrantyAlertsEnabled) { mutableStateOf(profile?.warrantyAlertsEnabled ?: true) }
    var subAlerts by remember(profile?.subscriptionAlertsEnabled) { mutableStateOf(profile?.subscriptionAlertsEnabled ?: true) }
    var expiryAlerts by remember(profile?.expiryAlertsEnabled) { mutableStateOf(profile?.expiryAlertsEnabled ?: true) }
    var notifHour by remember(profile?.notificationHour) { mutableIntStateOf((profile?.notificationHour ?: 9L).toInt()) }
    var notifMinute by remember(profile?.notificationMinute) { mutableIntStateOf((profile?.notificationMinute ?: 0L).toInt()) }

    var showEditNameDialog by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }

    fun pushSettingsUpdate(
        newName: String = displayName,
        newCurrency: CurrencyCode = currency,
        newTheme: ThemePreference = themeMode,
        newNotif: Boolean = notifEnabled,
        newWarranty: Boolean = warrantyAlerts,
        newSub: Boolean = subAlerts,
        newExpiry: Boolean = expiryAlerts,
        newHour: Int = notifHour,
        newMinute: Int = notifMinute
    ) {
        onSaveProfileSettings(
            newName, newCurrency, newTheme, newNotif, newWarranty, newSub, newExpiry, newHour, newMinute
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Profil ve Ayarlar",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        // User Profile Header Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!profile?.photoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = profile?.photoUrl,
                        contentDescription = displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = profile?.email?.takeIf { it.isNotBlank() } ?: "Google Hesabı Bağlı",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Saat Dilimi: ${profile?.timezone ?: "Europe/Istanbul"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { showEditNameDialog = true },
                    modifier = Modifier.testTag("edit_profile_name_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Profili düzenle")
                }
            }
        }

        // Theme & Currency
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Görünüm ve Para Birimi", style = MaterialTheme.typography.titleMedium)

                Text("Tema Seçimi", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ResponsiveChipGroup {
                    ThemePreference.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = {
                                themeMode = mode
                                pushSettingsUpdate(newTheme = mode)
                            },
                            label = { Text(mode.label) }
                        )
                    }
                }

                Text("Varsayılan Para Birimi", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ResponsiveChipGroup {
                    CurrencyCode.entries.forEach { code ->
                        FilterChip(
                            selected = currency == code,
                            onClick = {
                                currency = code
                                pushSettingsUpdate(newCurrency = code)
                            },
                            label = { Text("${code.code} (${code.symbol})") }
                        )
                    }
                }
            }
        }

        // Notification Settings
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Bildirim Ayarları", style = MaterialTheme.typography.titleMedium)

                SettingSwitchRow(
                    title = "Tüm Bildirimler",
                    checked = notifEnabled,
                    onCheckedChange = {
                        notifEnabled = it
                        pushSettingsUpdate(newNotif = it)
                    }
                )
                HorizontalDivider()
                SettingSwitchRow(
                    title = "Garanti Bitiş Uyarıları (30 / 7 / 0 gün)",
                    checked = warrantyAlerts,
                    enabled = notifEnabled,
                    onCheckedChange = {
                        warrantyAlerts = it
                        pushSettingsUpdate(newWarranty = it)
                    }
                )
                SettingSwitchRow(
                    title = "Abonelik Ödeme Uyarıları (3 / 1 / 0 gün)",
                    checked = subAlerts,
                    enabled = notifEnabled,
                    onCheckedChange = {
                        subAlerts = it
                        pushSettingsUpdate(newSub = it)
                    }
                )
                SettingSwitchRow(
                    title = "Son Kullanma Tarihi Uyarıları (7 / 3 / 1 / 0 gün)",
                    checked = expiryAlerts,
                    enabled = notifEnabled,
                    onCheckedChange = {
                        expiryAlerts = it
                        pushSettingsUpdate(newExpiry = it)
                    }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTimePicker = true }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text("Bildirim Saati", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        text = String.format(Locale.US, "%02d:%02d", notifHour, notifMinute),
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Data & Security
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Veri ve Güvenlik", style = MaterialTheme.typography.titleMedium)

                OutlinedButton(
                    onClick = onExportData,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("export_data_button")
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Verileri Dışa Aktar (JSON)", textAlign = TextAlign.Center)
                }

                OutlinedButton(
                    onClick = { showPrivacyDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Security, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Gizlilik ve Güvenlik", textAlign = TextAlign.Center)
                }
            }
        }

        // App Version & Fixed GitHub Releases Update Section
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Uygulama ve Güncellemeler", style = MaterialTheme.typography.titleMedium)
                DetailKeyValue("Sürüm", "$appVersionName (Kod: $appVersionCode)")
                DetailKeyValue("Güncelleme Deposu", githubRepo)

                if (updateState is UpdateUiState.Error) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_error_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = updateState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        if (updateState is UpdateUiState.Available ||
                            updateState is UpdateUiState.Downloading ||
                            updateState is UpdateUiState.ReadyToInstall
                        ) {
                            onOpenUpdateDialog()
                        } else {
                            onCheckForUpdates()
                        }
                    },
                    enabled = updateState !is UpdateUiState.Checking,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("check_updates_button")
                ) {
                    if (updateState is UpdateUiState.Checking) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        val label = when (updateState) {
                            is UpdateUiState.Downloading -> "İndiriliyor (%${updateState.percent}) — Gör"
                            is UpdateUiState.ReadyToInstall -> "Güncelleme Hazır — Kur"
                            is UpdateUiState.Available -> "Yeni Güncelleme Mevcut — İndir"
                            is UpdateUiState.Error -> "Güncellemeyi Tekrar Kontrol Et"
                            else -> "Güncellemeleri Kontrol Et"
                        }
                        Text(label, textAlign = TextAlign.Center)
                    }
                }

                TextButton(
                    onClick = {
                        val url = "https://github.com/${githubRepo.trim('/')}"
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.End)
                        .heightIn(min = 44.dp)
                ) {
                    Text("GitHub Sayfasını Aç", textAlign = TextAlign.Center)
                }
            }
        }

        // Sign Out & Delete Account
        OutlinedButton(
            onClick = onSignOut,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Güvenli Çıkış Yap", textAlign = TextAlign.Center)
        }

        TextButton(
            onClick = { showDeleteAccountDialog = true },
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("delete_account_button")
        ) {
            Icon(Icons.Rounded.DeleteForever, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Hesabımı Kalıcı Olarak Sil", textAlign = TextAlign.Center)
        }

        Spacer(Modifier.height(16.dp))
    }

    if (showEditNameDialog) {
        var tempName by remember { mutableStateOf(displayName) }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = { Text("Profili Düzenle") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                ) {
                    OutlinedTextField(
                        value = tempName,
                        onValueChange = { tempName = it },
                        label = { Text("Ad Soyad") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (tempName.isNotBlank()) {
                            displayName = tempName.trim()
                            pushSettingsUpdate(newName = displayName)
                            showEditNameDialog = false
                        }
                    },
                    modifier = Modifier.heightIn(min = 44.dp)
                ) { Text("Kaydet", textAlign = TextAlign.Center) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showEditNameDialog = false },
                    modifier = Modifier.heightIn(min = 44.dp)
                ) { Text("İptal", textAlign = TextAlign.Center) }
            }
        )
    }

    if (showTimePicker) {
        TamiraTimePickerDialog(
            initialHour = notifHour,
            initialMinute = notifMinute,
            onConfirm = { h, m ->
                notifHour = h
                notifMinute = m
                pushSettingsUpdate(newHour = h, newMinute = m)
            },
            onDismiss = { showTimePicker = false }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Gizlilik ve Güvenlik") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "Tüm garanti, abonelik, ürün ve bildirim kayıtlarınız yalnızca Google hesabınıza özel Firestore koleksiyonunda saklanır. Güvenlik kuralları gereği başka hiçbir kullanıcı kayıtlarınızı okuyamaz veya değiştiremez."
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showPrivacyDialog = false },
                    modifier = Modifier.heightIn(min = 44.dp)
                ) { Text("Tamam", textAlign = TextAlign.Center) }
            }
        )
    }

    if (showDeleteAccountDialog) {
        ConfirmDeleteDialog(
            title = "Hesabı Sil",
            message = "Bu işlem tüm garanti, abonelik, ürün ve bildirim verilerinizi kalıcı olarak silecektir. Devam etmek istiyor musunuz?",
            confirmLabel = "Hesabımı Sil",
            onConfirm = onDeleteAccount,
            onDismiss = { showDeleteAccountDialog = false }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).padding(end = 12.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

@Composable
fun UpdateAvailableDialog(
    updateState: UpdateUiState,
    onStartDownload: (com.example.data.remote.AppReleaseInfo) -> Unit,
    onInstallApk: (File) -> Unit,
    onRemindLater: (String) -> Unit,
    onDismiss: () -> Unit,
    onCancelDownload: (com.example.data.remote.AppReleaseInfo) -> Unit = {},
    onRetryCheck: () -> Unit = {}
) {
    if (updateState is UpdateUiState.Error) {
        AlertDialog(
            onDismissRequest = onDismiss,
            icon = {
                Icon(
                    Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Güncelleme Doğrulanamadı") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = updateState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onRetryCheck,
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .testTag("update_retry_button")
                ) {
                    Text("Tekrar Kontrol Et", textAlign = TextAlign.Center)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .testTag("update_error_close_button")
                ) {
                    Text("Kapat", textAlign = TextAlign.Center)
                }
            }
        )
        return
    }

    val release = when (updateState) {
        is UpdateUiState.Available -> updateState.release
        is UpdateUiState.Downloading -> updateState.release
        is UpdateUiState.ReadyToInstall -> updateState.release
        else -> return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null) },
        title = { Text("Yeni Sürüm Mevcut: ${release.versionName}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (release.releaseDate.isNotBlank()) {
                    Text(
                        text = "Yayın Tarihi: ${release.releaseDate}",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (release.apkSizeBytes > 0L) {
                    Text(
                        text = "Paket Boyutu: ${formatBytesTr(release.apkSizeBytes)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = release.releaseNotes,
                    style = MaterialTheme.typography.bodyMedium
                )
                if (updateState is UpdateUiState.Downloading) {
                    Spacer(Modifier.height(6.dp))
                    if (updateState.downloadedBytes <= 0L) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(
                            text = "Sunucuya bağlanılıyor...",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily
                        )
                    } else {
                        LinearProgressIndicator(
                            progress = { updateState.percent.coerceIn(0, 100) / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        val totalText = if (updateState.totalBytes > 0L) {
                            " / ${formatBytesTr(updateState.totalBytes)}"
                        } else {
                            ""
                        }
                        val speedText = if (updateState.bytesPerSecond > 0L) {
                            " • ${formatBytesTr(updateState.bytesPerSecond)}/sn"
                        } else {
                            ""
                        }
                        Text(
                            text = "%${updateState.percent} • ${formatBytesTr(updateState.downloadedBytes)}$totalText$speedText",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily
                        )
                    }
                }
            }
        },
        confirmButton = {
            when (updateState) {
                is UpdateUiState.Available -> {
                    Button(
                        onClick = { onStartDownload(release) },
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("update_confirm_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Güncelle", textAlign = TextAlign.Center)
                    }
                }
                is UpdateUiState.Downloading -> {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("update_background_button")
                    ) {
                        Text("Arka Planda İndir", textAlign = TextAlign.Center)
                    }
                }
                is UpdateUiState.ReadyToInstall -> {
                    Button(
                        onClick = { onInstallApk(updateState.apkFile) },
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("update_install_button")
                    ) {
                        Text("Kurulumu Başlat", textAlign = TextAlign.Center)
                    }
                }
                UpdateUiState.Idle,
                UpdateUiState.Checking,
                UpdateUiState.UpToDate,
                UpdateUiState.NotConfigured,
                is UpdateUiState.Error -> Unit
            }
        },
        dismissButton = {
            if (updateState is UpdateUiState.Downloading) {
                TextButton(
                    onClick = { onCancelDownload(release) },
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .testTag("update_cancel_button")
                ) {
                    Text("İptal", textAlign = TextAlign.Center)
                }
            } else {
                TextButton(
                    onClick = { onRemindLater(release.tagName) },
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .testTag("update_later_button")
                ) {
                    Text("Daha Sonra Hatırlat", textAlign = TextAlign.Center)
                }
            }
        }
    )
}

private fun formatBytesTr(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val locale = Locale.forLanguageTag("tr-TR")
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(locale, "%.0f KB", kb)
    val mb = kb / 1024.0
    return String.format(locale, "%.1f MB", mb)
}
