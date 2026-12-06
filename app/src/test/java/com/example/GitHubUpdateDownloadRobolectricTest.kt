package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.PreferencesStore
import com.example.data.ai.AiRecordCategory
import com.example.data.ai.DocumentAiExtractorPort
import com.example.data.model.AppNotificationItem
import com.example.data.model.CurrencyCode
import com.example.data.model.ExpiryProduct
import com.example.data.model.SubscriptionItem
import com.example.data.model.ThemePreference
import com.example.data.model.UserProfile
import com.example.data.model.WarrantyItem
import com.example.data.remote.ApkDownloadState
import com.example.data.remote.AppReleaseInfo
import com.example.data.remote.BarcodeLookupPort
import com.example.data.remote.BarcodeLookupResult
import com.example.data.remote.GitHubUpdateService
import com.example.data.remote.TamiraRepositoryPort
import com.example.ui.viewmodel.TamiraViewModel
import com.example.ui.viewmodel.UpdateUiState
import com.google.firebase.auth.FirebaseUser
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GitHubUpdateDownloadRobolectricTest {

    @Test
    fun `cached versioned APK emits Completed immediately without hitting network`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { it.delete() }

        val payload = ByteArray(150 * 1024) { (it * 13 + 3).toByte() }
        val cachedFile = File(updatesDir, "yadda-v.2.0.0.apk").apply {
            writeBytes(payload)
        }

        val hitCount = AtomicInteger(0)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/release.apk") { exchange ->
                hitCount.incrementAndGet()
                exchange.sendResponseHeaders(500, -1)
                exchange.close()
            }
            start()
        }

        try {
            val url = "http://127.0.0.1:${server.address.port}/release.apk"
            val states = GitHubUpdateService()
                .downloadApk(
                    context = context,
                    downloadUrl = url,
                    versionTag = "v.2.0.0",
                    expectedSizeBytes = payload.size.toLong()
                )
                .toList()

            assertEquals(0, hitCount.get())
            assertEquals(1, states.size)
            val completed = states.single() as ApkDownloadState.Completed
            assertEquals(cachedFile.absolutePath, completed.apkFile.absolutePath)
            assertArrayEquals(payload, completed.apkFile.readBytes())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `parallel 4-connection range download assembles exact 4_5MB payload`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { it.delete() }

        val totalSize = 4 * 1024 * 1024 + 512 * 1024 // 4.5 MB (> 4 MB threshold)
        val payload = ByteArray(totalSize) { (it * 31 + 7).toByte() }
        val rangeRequestCount = AtomicInteger(0)

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            executor = Executors.newFixedThreadPool(6)
            createContext("/app-parallel.apk") { exchange ->
                when (exchange.requestMethod) {
                    "HEAD" -> {
                        exchange.responseHeaders.add("Accept-Ranges", "bytes")
                        exchange.responseHeaders.add("Content-Length", payload.size.toString())
                        exchange.sendResponseHeaders(200, -1)
                        exchange.close()
                    }
                    "GET" -> {
                        val rangeHeader = exchange.requestHeaders.getFirst("Range")
                        if (rangeHeader != null && rangeHeader.startsWith("bytes=")) {
                            rangeRequestCount.incrementAndGet()
                            val bounds = rangeHeader.removePrefix("bytes=").split("-")
                            val start = bounds[0].toInt()
                            val end = bounds[1].toInt().coerceAtMost(payload.lastIndex)
                            val sliceLen = end - start + 1
                            exchange.responseHeaders.add("Content-Range", "bytes $start-$end/${payload.size}")
                            exchange.responseHeaders.add("Accept-Ranges", "bytes")
                            exchange.sendResponseHeaders(206, sliceLen.toLong())
                            exchange.responseBody.use { out ->
                                out.write(payload, start, sliceLen)
                            }
                        } else {
                            exchange.sendResponseHeaders(200, payload.size.toLong())
                            exchange.responseBody.use { out ->
                                out.write(payload)
                            }
                        }
                    }
                    else -> {
                        exchange.sendResponseHeaders(405, -1)
                        exchange.close()
                    }
                }
            }
            start()
        }

        try {
            val url = "http://127.0.0.1:${server.address.port}/app-parallel.apk"
            val states = GitHubUpdateService()
                .downloadApk(
                    context = context,
                    downloadUrl = url,
                    versionTag = "v.2.1.0",
                    expectedSizeBytes = payload.size.toLong()
                )
                .toList()

            assertEquals(4, rangeRequestCount.get())
            val downloadingStates = states.filterIsInstance<ApkDownloadState.Downloading>()
            assertTrue(downloadingStates.isNotEmpty())
            assertEquals(100, downloadingStates.last().progressPercent)

            val completed = states.filterIsInstance<ApkDownloadState.Completed>().single()
            assertEquals(payload.size.toLong(), completed.apkFile.length())
            assertArrayEquals(payload, completed.apkFile.readBytes())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `single stream fallback uses expectedSizeBytes when Content-Length is missing`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { it.delete() }

        val payload = ByteArray(256 * 1024) { (it * 17 + 5).toByte() }
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/app-chunked.apk") { exchange ->
                if (exchange.requestMethod == "HEAD") {
                    exchange.sendResponseHeaders(405, -1)
                    exchange.close()
                } else {
                    // Chunked transfer encoding (no Content-Length header)
                    exchange.sendResponseHeaders(200, 0L)
                    exchange.responseBody.use { out ->
                        var offset = 0
                        val chunk = 32 * 1024
                        while (offset < payload.size) {
                            val len = minOf(chunk, payload.size - offset)
                            out.write(payload, offset, len)
                            offset += len
                        }
                    }
                }
            }
            start()
        }

        try {
            val url = "http://127.0.0.1:${server.address.port}/app-chunked.apk"
            val states = GitHubUpdateService()
                .downloadApk(
                    context = context,
                    downloadUrl = url,
                    versionTag = "v.2.2.0",
                    expectedSizeBytes = payload.size.toLong()
                )
                .toList()

            val downloadingStates = states.filterIsInstance<ApkDownloadState.Downloading>()
            assertTrue(downloadingStates.any { it.progressPercent > 0 })
            assertEquals(100, downloadingStates.last().progressPercent)

            val completed = states.filterIsInstance<ApkDownloadState.Completed>().single()
            assertArrayEquals(payload, completed.apkFile.readBytes())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `viewmodel startApkDownload transitions immediately and cancelApkDownload restores Available`() {
        val dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val vm = TamiraViewModel(
                repository = EmptyRepo(),
                preferencesStore = PreferencesStore(context),
                updateService = GitHubUpdateService(),
                appContext = context,
                currentUserId = "test-user",
                aiExtractor = NoopAi(),
                barcodeLookupService = NoopBarcode(),
                autoInitializeSession = false
            )
            val release = AppReleaseInfo(
                tagName = "v.9.9.9",
                versionName = "v.9.9.9",
                versionCode = 999,
                releaseDate = "2026-12-06",
                releaseNotes = "Test sürümü",
                apkDownloadUrl = "http://127.0.0.1:1/unreachable.apk",
                apkSizeBytes = 50_000_000L,
                htmlUrl = "https://github.com/baslider52-ui/YADDA"
            )

            vm.startApkDownload(release)
            val downloading = vm.updateState.value as UpdateUiState.Downloading
            assertEquals(0, downloading.percent)
            assertEquals(50_000_000L, downloading.totalBytes)

            vm.cancelApkDownload(release)
            assertEquals(UpdateUiState.Available(release), vm.updateState.value)
            val updatesDir = File(context.cacheDir, "updates")
            assertFalse(updatesDir.listFiles()?.any { it.name.endsWith(".part") } == true)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private class NoopAi : DocumentAiExtractorPort {
        override suspend fun analyzeText(rawText: String, preferredCategoryHint: AiRecordCategory?, onStage: (String) -> Unit) =
            throw UnsupportedOperationException()
        override suspend fun analyzeImageUri(context: Context, uri: Uri, preferredCategoryHint: AiRecordCategory?, onStage: (String) -> Unit) =
            throw UnsupportedOperationException()
        override suspend fun analyzeDocumentUri(context: Context, uri: Uri, preferredCategoryHint: AiRecordCategory?, onStage: (String) -> Unit) =
            throw UnsupportedOperationException()
    }

    private class NoopBarcode : BarcodeLookupPort {
        override suspend fun lookupBarcode(rawBarcode: String) = BarcodeLookupResult.NotFound(rawBarcode)
    }

    private class EmptyRepo : TamiraRepositoryPort {
        override fun observeUserProfile(userId: String): Flow<UserProfile?> = MutableStateFlow(null)
        override fun observeWarranties(userId: String): Flow<List<WarrantyItem>> = MutableStateFlow(emptyList())
        override fun observeSubscriptions(userId: String): Flow<List<SubscriptionItem>> = MutableStateFlow(emptyList())
        override fun observeProducts(userId: String): Flow<List<ExpiryProduct>> = MutableStateFlow(emptyList())
        override fun observeNotifications(userId: String): Flow<List<AppNotificationItem>> = MutableStateFlow(emptyList())
        override suspend fun ensureUserProfile(user: FirebaseUser) = Result.success(Unit)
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
        ) = Result.success(Unit)
        override suspend fun updateFcmToken(token: String) = Result.success(Unit)
        override suspend fun saveWarranty(item: WarrantyItem) = Result.success("w")
        override suspend fun deleteWarranty(itemId: String) = Result.success(Unit)
        override suspend fun saveSubscription(item: SubscriptionItem) = Result.success("s")
        override suspend fun confirmSubscriptionPayment(item: SubscriptionItem) = Result.success(Unit)
        override suspend fun toggleSubscriptionStatus(item: SubscriptionItem) = Result.success(Unit)
        override suspend fun deleteSubscription(subscriptionId: String) = Result.success(Unit)
        override suspend fun saveProduct(product: ExpiryProduct) = Result.success("p")
        override suspend fun adjustProductQuantity(productId: String, newQuantity: Long) = Result.success(Unit)
        override suspend fun markProductConsumed(productId: String, consumed: Boolean) = Result.success(Unit)
        override suspend fun deleteProduct(productId: String) = Result.success(Unit)
        override suspend fun markNotificationRead(notificationId: String) = Result.success(Unit)
        override suspend fun deleteNotification(notificationId: String) = Result.success(Unit)
        override suspend fun deleteAllUserData() = Result.success(Unit)
    }
}
