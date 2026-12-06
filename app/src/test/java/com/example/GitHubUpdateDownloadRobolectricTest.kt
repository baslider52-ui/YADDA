package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.Signature
import android.net.Uri
import androidx.core.content.FileProvider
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
import com.example.data.remote.ApkIntegrityVerifier
import com.example.data.remote.ApkVerificationResult
import com.example.data.remote.AppReleaseInfo
import com.example.data.remote.BarcodeLookupPort
import com.example.data.remote.BarcodeLookupResult
import com.example.data.remote.DefaultApkIntegrityVerifier
import com.example.data.remote.GitHubUpdateService
import com.example.data.remote.TamiraRepositoryPort
import com.example.data.remote.UpdateCheckResult
import com.example.ui.viewmodel.TamiraViewModel
import com.example.ui.viewmodel.UpdateInstallAction
import com.example.ui.viewmodel.UpdateUiState
import com.google.firebase.auth.FirebaseUser
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.net.InetSocketAddress
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GitHubUpdateDownloadRobolectricTest {

    @Before
    fun resetFileProviderCacheForTest() {
        runCatching {
            val field = FileProvider::class.java.getDeclaredField("sCache")
            field.isAccessible = true
            (field.get(null) as? MutableMap<*, *>)?.clear()
        }
    }

    private val transportTestVerifier = ApkIntegrityVerifier { context, apkFile, expectedSize ->
        if (expectedSize > 0L && apkFile.length() != expectedSize) {
            ApkVerificationResult.Invalid("Boyut uyuşmuyor")
        } else {
            ApkVerificationResult.Valid(context.packageName, 4L, emptySet())
        }
    }

    @Test
    fun `checkForUpdate detects official release, skips prerelease, and reports error when APK asset is missing`() = runBlocking {
        var jsonResponse = """
            {
              "tag_name": "v.1.0.3",
              "name": "YADDA v.1.0.3",
              "body": "Güncelleme notları",
              "published_at": "2026-12-06T10:00:00Z",
              "html_url": "https://github.com/baslider52-ui/YADDA/releases/tag/v.1.0.3",
              "prerelease": false,
              "draft": false,
              "assets": [
                {
                  "name": "YADDA-v.1.0.3-debug.apk",
                  "browser_download_url": "https://github.com/baslider52-ui/YADDA/releases/download/v.1.0.3/YADDA-v.1.0.3-debug.apk",
                  "size": 1000
                },
                {
                  "name": "YADDA-v.1.0.3.apk",
                  "browser_download_url": "https://github.com/baslider52-ui/YADDA/releases/download/v.1.0.3/YADDA-v.1.0.3.apk",
                  "size": 52000000
                }
              ]
            }
        """.trimIndent()
        var statusCode = 200

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/repos/baslider52-ui/YADDA/releases/latest") { exchange ->
                val bytes = jsonResponse.toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(statusCode, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
            start()
        }

        try {
            val service = GitHubUpdateService(apiBaseUrl = "http://127.0.0.1:${server.address.port}/")

            // 1. Official release found & release APK preferred over -debug.apk
            val available = service.checkForUpdate(
                repoSlug = "baslider52-ui/YADDA",
                localVersionName = "v.1.0.2",
                localVersionCode = 3
            ) as UpdateCheckResult.UpdateAvailable
            assertEquals("v.1.0.3", available.release.versionName)
            assertEquals(4, available.release.versionCode)
            assertTrue(available.release.apkDownloadUrl!!.endsWith("YADDA-v.1.0.3.apk"))

            // 2. Same version -> UpToDate
            val same = service.checkForUpdate(
                repoSlug = "baslider52-ui/YADDA",
                localVersionName = "v.1.0.3",
                localVersionCode = 4
            )
            assertEquals(UpdateCheckResult.UpToDate, same)

            // 3. Prerelease skipped
            jsonResponse = jsonResponse.replace("\"prerelease\": false", "\"prerelease\": true")
            val prerelease = service.checkForUpdate(
                repoSlug = "baslider52-ui/YADDA",
                localVersionName = "v.1.0.2",
                localVersionCode = 3
            )
            assertEquals(UpdateCheckResult.UpToDate, prerelease)

            // 4. Missing APK asset -> Error
            jsonResponse = """
                {
                  "tag_name": "v.1.0.4",
                  "name": "YADDA v.1.0.4",
                  "body": "APK eksik",
                  "published_at": "2026-12-06T11:00:00Z",
                  "html_url": "https://github.com/baslider52-ui/YADDA/releases/tag/v.1.0.4",
                  "prerelease": false,
                  "draft": false,
                  "assets": []
                }
            """.trimIndent()
            val missingAsset = service.checkForUpdate(
                repoSlug = "baslider52-ui/YADDA",
                localVersionName = "v.1.0.3",
                localVersionCode = 4
            )
            assertTrue(missingAsset is UpdateCheckResult.Error)
            assertTrue((missingAsset as UpdateCheckResult.Error).message.contains("APK"))

            // 5. Server HTTP 500 -> Error without crash
            statusCode = 500
            jsonResponse = "{}"
            val serverErr = service.checkForUpdate("baslider52-ui/YADDA", "v.1.0.3", 4)
            assertTrue(serverErr is UpdateCheckResult.Error)
        } finally {
            server.stop(0)
        }
    }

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
            val states = GitHubUpdateService(apkVerifier = transportTestVerifier)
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
            val states = GitHubUpdateService(apkVerifier = transportTestVerifier)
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
            val states = GitHubUpdateService(apkVerifier = transportTestVerifier)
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
    fun `default verifier rejects corrupt file, wrong package name, and mismatched signature while accepting matching signature`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }

        // 1. Corrupt / non-APK file rejected
        val corruptFile = File(updatesDir, "corrupt.apk").apply { writeText("<html>404</html>") }
        val corruptResult = DefaultApkIntegrityVerifier.verify(context, corruptFile, 0L)
        assertTrue(corruptResult is ApkVerificationResult.Invalid)

        // 2. Prepare valid minimal ZIP with AndroidManifest.xml and test ShadowPackageManager
        val validZipApk = File(updatesDir, "valid-test.apk")
        ZipOutputStream(FileOutputStream(validZipApk)).use { zos ->
            zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
            zos.write("manifest-bytes".toByteArray())
            zos.closeEntry()
        }

        val matchingCert = Signature("30820123308200ab".toByteArray())
        val wrongCert = Signature("deadbeefcafe1234".toByteArray())
        val shadowPm = shadowOf(context.packageManager)

        @Suppress("DEPRECATION")
        val installedPkg = context.packageManager.getPackageInfo(
            context.packageName,
            android.content.pm.PackageManager.GET_PROVIDERS or android.content.pm.PackageManager.GET_META_DATA
        ).apply {
            versionCode = 3
            signatures = arrayOf(matchingCert)
        }
        shadowPm.installPackage(installedPkg)

        // 2a. Wrong package name -> Invalid
        @Suppress("DEPRECATION")
        val wrongPkgArchive = PackageInfo().apply {
            packageName = "com.other.fake.app"
            versionCode = 4
            signatures = arrayOf(matchingCert)
        }
        shadowPm.setPackageArchiveInfo(validZipApk.absolutePath, wrongPkgArchive)
        val wrongPkgRes = DefaultApkIntegrityVerifier.verify(context, validZipApk, validZipApk.length())
        assertTrue(wrongPkgRes is ApkVerificationResult.Invalid)
        assertTrue((wrongPkgRes as ApkVerificationResult.Invalid).message.contains("paket adı"))

        // 2b. Mismatched signing certificate -> Invalid with isSignatureMismatch = true, no data-wipe advice
        @Suppress("DEPRECATION")
        val wrongSigArchive = PackageInfo().apply {
            packageName = context.packageName
            versionCode = 4
            signatures = arrayOf(wrongCert)
        }
        shadowPm.setPackageArchiveInfo(validZipApk.absolutePath, wrongSigArchive)
        val wrongSigRes = DefaultApkIntegrityVerifier.verify(context, validZipApk, validZipApk.length())
        assertTrue(wrongSigRes is ApkVerificationResult.Invalid)
        wrongSigRes as ApkVerificationResult.Invalid
        assertTrue(wrongSigRes.isSignatureMismatch)
        assertTrue(wrongSigRes.message.contains("imza sertifikası"))
        assertFalse(wrongSigRes.message.contains("kaldır", ignoreCase = true))

        // 2c. Matching package name + matching signature -> Valid & FileProvider URI works
        @Suppress("DEPRECATION")
        val matchingArchive = PackageInfo().apply {
            packageName = context.packageName
            versionCode = 4
            signatures = arrayOf(matchingCert)
        }
        shadowPm.setPackageArchiveInfo(validZipApk.absolutePath, matchingArchive)
        val okRes = DefaultApkIntegrityVerifier.verify(context, validZipApk, validZipApk.length())
        assertTrue(okRes is ApkVerificationResult.Valid)

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", validZipApk)
        assertEquals("content", uri.scheme)
        assertTrue(uri.toString().contains("updates"))
    }

    @Test
    fun `missing unknown-sources permission routes to settings and automatically resumes install on permission return`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val context = ApplicationProvider.getApplicationContext<Application>()
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val apkFile = File(updatesDir, "yadda-v.1.0.3.apk").apply { writeText("apk") }

            val shadowApp = shadowOf(context)
            val shadowPm = shadowOf(context.packageManager)
            shadowPm.setCanRequestPackageInstalls(false)

            val service = GitHubUpdateService(
                apkVerifier = ApkIntegrityVerifier { ctx, _, _ ->
                    ApkVerificationResult.Valid(ctx.packageName, 4L, setOf("AA:BB"))
                }
            )

            val vm = TamiraViewModel(
                repository = EmptyRepo(),
                preferencesStore = PreferencesStore(context),
                updateService = service,
                appContext = context,
                currentUserId = "test-user",
                aiExtractor = NoopAi(),
                barcodeLookupService = NoopBarcode(),
                autoInitializeSession = false
            )

            val actions = mutableListOf<UpdateInstallAction>()
            val collectJob = launch {
                vm.updateInstallAction.collect { actions.add(it) }
            }
            advanceUntilIdle()

            // 1. Permission missing -> emits RequestUnknownSourcesPermission
            vm.installDownloadedApk(apkFile)
            advanceUntilIdle()
            assertEquals(1, actions.size)
            assertTrue(actions[0] is UpdateInstallAction.RequestUnknownSourcesPermission)
            assertEquals(
                android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                (actions[0] as UpdateInstallAction.RequestUnknownSourcesPermission).intent.action
            )

            // 2. User grants permission and ActivityResult returns -> automatically emits LaunchPackageInstaller
            shadowPm.setCanRequestPackageInstalls(true)
            vm.onUnknownSourcesPermissionResult()
            advanceUntilIdle()
            assertEquals(2, actions.size)
            assertTrue(actions[1] is UpdateInstallAction.LaunchPackageInstaller)
            val installIntent = (actions[1] as UpdateInstallAction.LaunchPackageInstaller).intent
            assertEquals(Intent.ACTION_VIEW, installIntent.action)
            assertEquals("application/vnd.android.package-archive", installIntent.type)
            assertTrue((installIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
            assertEquals(0, installIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK)

            collectJob.cancel()
        } finally {
            Dispatchers.resetMain()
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
