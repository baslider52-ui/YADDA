package com.example.data.remote

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.example.BuildConfig
import com.example.core.util.YaddaVersion
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Path
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.ZipFile
import kotlin.coroutines.coroutineContext

@JsonClass(generateAdapter = true)
data class GitHubAssetDto(
    val name: String = "",
    @Json(name = "browser_download_url") val browserDownloadUrl: String = "",
    val size: Long = 0L,
    @Json(name = "content_type") val contentType: String = ""
)

@JsonClass(generateAdapter = true)
data class GitHubReleaseDto(
    @Json(name = "tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @Json(name = "published_at") val publishedAt: String = "",
    @Json(name = "html_url") val htmlUrl: String = "",
    val prerelease: Boolean = false,
    val draft: Boolean = false,
    val assets: List<GitHubAssetDto> = emptyList()
)

interface GitHubReleasesApi {
    @Headers(
        "Accept: application/vnd.github+json",
        "Cache-Control: no-cache"
    )
    @GET("repos/{owner}/{repo}/releases/latest")
    suspend fun getLatestRelease(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): GitHubReleaseDto
}

data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val versionCode: Int,
    val releaseDate: String,
    val releaseNotes: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long,
    val htmlUrl: String
)

sealed interface ApkDownloadState {
    data class Downloading(
        val progressPercent: Int,
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = 0L,
        val bytesPerSecond: Long = 0L
    ) : ApkDownloadState
    data class Completed(val apkFile: File) : ApkDownloadState
    data class Failed(val message: String) : ApkDownloadState
}

sealed interface UpdateCheckResult {
    data object NotConfigured : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class UpdateAvailable(val release: AppReleaseInfo) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

sealed interface ApkVerificationResult {
    data class Valid(
        val packageName: String,
        val versionCode: Long,
        val certSha256Set: Set<String>
    ) : ApkVerificationResult

    data class Invalid(
        val message: String,
        val isSignatureMismatch: Boolean = false
    ) : ApkVerificationResult
}

fun interface ApkIntegrityVerifier {
    fun verify(context: Context, apkFile: File, expectedSizeBytes: Long): ApkVerificationResult
}

object DefaultApkIntegrityVerifier : ApkIntegrityVerifier {
    override fun verify(context: Context, apkFile: File, expectedSizeBytes: Long): ApkVerificationResult {
        if (!apkFile.exists() || !apkFile.isFile || apkFile.length() <= 0L) {
            return ApkVerificationResult.Invalid("İndirilen APK dosyası bulunamadı veya boş.")
        }
        if (expectedSizeBytes > 0L && apkFile.length() != expectedSizeBytes) {
            return ApkVerificationResult.Invalid(
                "İndirilen APK boyutu doğrulanamadı (beklenen: $expectedSizeBytes, indirilen: ${apkFile.length()} bayt)."
            )
        }

        val hasManifest = runCatching {
            ZipFile(apkFile).use { zip ->
                zip.getEntry("AndroidManifest.xml") != null
            }
        }.getOrElse { false }

        if (!hasManifest) {
            return ApkVerificationResult.Invalid("İndirilen dosya geçerli bir Android APK arşivi değil.")
        }

        val pm = context.packageManager
        val installedPkg = getInstalledPackageWithSigners(pm, context.packageName)
        val archivePkg = getArchivePackageWithSigners(pm, apkFile.absolutePath)
            ?: return ApkVerificationResult.Invalid("İndirilen APK paket bilgileri okunamadı veya dosya bozuk.")

        if (archivePkg.packageName != context.packageName) {
            return ApkVerificationResult.Invalid(
                "İndirilen APK paket adı (${archivePkg.packageName ?: "bilinmiyor"}) mevcut uygulamayla (${context.packageName}) eşleşmiyor."
            )
        }

        val archiveVersionCode = PackageInfoCompat.getLongVersionCode(archivePkg)
        if (archiveVersionCode > 0L && archiveVersionCode < BuildConfig.VERSION_CODE.toLong()) {
            return ApkVerificationResult.Invalid(
                "İndirilen APK sürüm kodu ($archiveVersionCode), mevcut kurulu sürümden (${BuildConfig.VERSION_CODE}) daha eski."
            )
        }

        val installedCerts = installedPkg?.let { extractSignerSha256Set(it) }.orEmpty()
        val archiveCerts = extractSignerSha256Set(archivePkg)

        if (installedCerts.isNotEmpty()) {
            if (archiveCerts.isEmpty()) {
                return ApkVerificationResult.Invalid(
                    "İndirilen APK'nın imza sertifikası doğrulanamadı. Güvenlik nedeniyle kurulum durduruldu.",
                    isSignatureMismatch = true
                )
            }
            if (installedCerts.intersect(archiveCerts).isEmpty()) {
                return ApkVerificationResult.Invalid(
                    "İndirilen APK'nın imza sertifikası mevcut kurulumla uyuşmuyor. Veri kaybını önlemek için kurulum durduruldu.",
                    isSignatureMismatch = true
                )
            }
        }

        return ApkVerificationResult.Valid(
            packageName = archivePkg.packageName.orEmpty(),
            versionCode = archiveVersionCode,
            certSha256Set = archiveCerts
        )
    }

    @Suppress("DEPRECATION")
    private fun getInstalledPackageWithSigners(pm: PackageManager, packageName: String): PackageInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(
                        packageName,
                        PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                    )
                } else {
                    pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                }
                if (info.signingInfo != null) {
                    info
                } else {
                    pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
                }
            } else {
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun getArchivePackageWithSigners(pm: PackageManager, archivePath: String): PackageInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageArchiveInfo(
                        archivePath,
                        PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                    )
                } else {
                    pm.getPackageArchiveInfo(archivePath, PackageManager.GET_SIGNING_CERTIFICATES)
                }
                if (info != null && info.signingInfo != null) {
                    info
                } else {
                    pm.getPackageArchiveInfo(archivePath, PackageManager.GET_SIGNATURES) ?: info
                }
            } else {
                pm.getPackageArchiveInfo(archivePath, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun extractSignerSha256Set(packageInfo: PackageInfo): Set<String> {
        val signatures = mutableListOf<Signature>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.signingInfo?.let { info ->
                info.apkContentsSigners?.let { signatures.addAll(it) }
                info.signingCertificateHistory?.let { signatures.addAll(it) }
            }
        }
        if (signatures.isEmpty()) {
            packageInfo.signatures?.let { signatures.addAll(it) }
        }
        val digest = MessageDigest.getInstance("SHA-256")
        return signatures.mapNotNull { sig ->
            val bytes = sig.toByteArray()
            if (bytes.isEmpty()) null else digest.digest(bytes).joinToString(":") { "%02X".format(it) }
        }.toSet()
    }
}

private class RangeUnsupportedException : Exception()

class GitHubUpdateService(
    apiBaseUrl: String = DEFAULT_GITHUB_API_BASE_URL,
    private val apkVerifier: ApkIntegrityVerifier = DefaultApkIntegrityVerifier
) {
    private val ipv4FirstDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val addresses = Dns.SYSTEM.lookup(hostname)
            val ipv4 = addresses.filterIsInstance<Inet4Address>()
            val ipv6 = addresses.filterIsInstance<Inet6Address>()
            return ipv4 + ipv6
        }
    }

    private val okHttpClient = OkHttpClient.Builder()
        .dns(ipv4FirstDns)
        .connectionPool(ConnectionPool(6, 2, TimeUnit.MINUTES))
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("User-Agent", "YADDA-Android/${BuildConfig.VERSION_NAME}")
                .build()
            chain.proceed(req)
        }
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val normalizedBaseUrl = if (apiBaseUrl.endsWith("/")) apiBaseUrl else "$apiBaseUrl/"

    private val api: GitHubReleasesApi = Retrofit.Builder()
        .baseUrl(normalizedBaseUrl)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(GitHubReleasesApi::class.java)

    suspend fun checkForUpdate(
        repoSlug: String,
        localVersionName: String = BuildConfig.VERSION_NAME,
        localVersionCode: Int = BuildConfig.VERSION_CODE
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val parts = repoSlug.trim().removePrefix("https://github.com/").trim('/').split('/')
        if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) {
            return@withContext UpdateCheckResult.NotConfigured
        }
        val owner = parts[0]
        val repo = parts[1]

        return@withContext try {
            val dto = api.getLatestRelease(owner, repo)
            if (dto.draft || dto.prerelease) {
                return@withContext UpdateCheckResult.UpToDate
            }
            val parsed = parseRelease(dto)
            if (!isNewerVersion(
                    remoteVersionName = parsed.versionName,
                    remoteVersionCode = parsed.versionCode,
                    localVersionName = localVersionName,
                    localVersionCode = localVersionCode
                )
            ) {
                return@withContext UpdateCheckResult.UpToDate
            }
            if (parsed.apkDownloadUrl.isNullOrBlank()) {
                return@withContext UpdateCheckResult.Error(
                    "Yeni sürüm (${parsed.versionName}) bulundu ancak indirilebilir geçerli bir APK dosyası bulunamadı."
                )
            }
            UpdateCheckResult.UpdateAvailable(parsed)
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.localizedMessage ?: "GitHub sürüm kontrolü başarısız oldu.")
        }
    }

    fun clearPartialDownloads(context: Context) {
        val updatesDir = File(context.cacheDir, "updates")
        updatesDir.listFiles()?.forEach { file ->
            if (file.name.endsWith(".part")) {
                runCatching { file.delete() }
            }
        }
    }

    fun clearAllUpdateFiles(context: Context) {
        val updatesDir = File(context.cacheDir, "updates")
        updatesDir.listFiles()?.forEach { file ->
            runCatching { file.delete() }
        }
    }

    fun downloadApk(
        context: Context,
        downloadUrl: String,
        versionTag: String = "latest",
        expectedSizeBytes: Long = 0L
    ): Flow<ApkDownloadState> = channelFlow {
        if (!isValidApkDownloadUrl(downloadUrl)) {
            send(ApkDownloadState.Failed("Geçersiz APK indirme bağlantısı."))
            return@channelFlow
        }

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val safeTag = versionTag.ifBlank { "latest" }.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val targetFile = File(updatesDir, "yadda-$safeTag.apk")
        val partFile = File(updatesDir, "yadda-$safeTag.apk.part")

        // Remove older cached APKs and stale partial files from other versions
        updatesDir.listFiles()?.forEach { existing ->
            if (existing.name != targetFile.name && existing.name != partFile.name) {
                runCatching { existing.delete() }
            }
        }

        // Instant cache hit ONLY if cached file exists, matches size, and passes APK + signature verification
        val isCompleteCachedFile = targetFile.exists() && if (expectedSizeBytes > 0L) {
            targetFile.length() == expectedSizeBytes
        } else {
            targetFile.length() > 100_000L
        }
        if (isCompleteCachedFile) {
            when (val cachedCheck = apkVerifier.verify(context, targetFile, expectedSizeBytes)) {
                is ApkVerificationResult.Valid -> {
                    send(ApkDownloadState.Completed(targetFile))
                    return@channelFlow
                }
                is ApkVerificationResult.Invalid -> {
                    runCatching { targetFile.delete() }
                    if (cachedCheck.isSignatureMismatch) {
                        send(ApkDownloadState.Failed(cachedCheck.message))
                        return@channelFlow
                    }
                }
            }
        }

        if (partFile.exists()) partFile.delete()
        send(ApkDownloadState.Downloading(0, 0L, expectedSizeBytes, 0L))

        try {
            val probe = probeDownloadCapabilities(downloadUrl, expectedSizeBytes)
            val completed = if (probe.supportsRanges && probe.totalBytes >= PARALLEL_THRESHOLD_BYTES) {
                try {
                    downloadParallelRanges(
                        resolvedUrl = probe.resolvedUrl,
                        totalBytes = probe.totalBytes,
                        partFile = partFile,
                        onProgress = { percent, downloaded, total, speed ->
                            trySend(ApkDownloadState.Downloading(percent, downloaded, total, speed))
                        }
                    )
                    true
                } catch (_: RangeUnsupportedException) {
                    if (partFile.exists()) partFile.delete()
                    false
                }
            } else {
                false
            }

            if (!completed) {
                downloadSingleStream(
                    downloadUrl = probe.resolvedUrl.ifBlank { downloadUrl },
                    expectedSizeBytes = probe.totalBytes.takeIf { it > 0L } ?: expectedSizeBytes,
                    partFile = partFile,
                    onProgress = { percent, downloaded, total, speed ->
                        trySend(ApkDownloadState.Downloading(percent, downloaded, total, speed))
                    }
                )
            }

            val finalExpectedSize = expectedSizeBytes.takeIf { it > 0L } ?: probe.totalBytes
            when (val verification = apkVerifier.verify(context, partFile, finalExpectedSize)) {
                is ApkVerificationResult.Invalid -> {
                    runCatching { partFile.delete() }
                    send(ApkDownloadState.Failed(verification.message))
                    return@channelFlow
                }
                is ApkVerificationResult.Valid -> Unit
            }

            if (targetFile.exists()) targetFile.delete()
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }
            send(ApkDownloadState.Completed(targetFile))
        } catch (ce: CancellationException) {
            runCatching { partFile.delete() }
            throw ce
        } catch (e: Exception) {
            runCatching { partFile.delete() }
            send(ApkDownloadState.Failed(e.localizedMessage ?: "APK indirilemedi."))
        }
    }.flowOn(Dispatchers.IO)

    private data class ProbeResult(
        val resolvedUrl: String,
        val totalBytes: Long,
        val supportsRanges: Boolean
    )

    private fun probeDownloadCapabilities(downloadUrl: String, fallbackSize: Long): ProbeResult {
        return try {
            val headRequest = Request.Builder()
                .url(downloadUrl)
                .head()
                .build()
            okHttpClient.newCall(headRequest).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return ProbeResult(downloadUrl, fallbackSize, false)
                }
                val finalUrl = resp.request.url.toString()
                val contentLength = resp.header("Content-Length")?.toLongOrNull() ?: fallbackSize
                val acceptRanges = resp.header("Accept-Ranges").orEmpty()
                val supportsRanges = acceptRanges.equals("bytes", ignoreCase = true) && contentLength > 0L
                ProbeResult(finalUrl, contentLength, supportsRanges)
            }
        } catch (_: Exception) {
            ProbeResult(downloadUrl, fallbackSize, false)
        }
    }

    private suspend fun downloadParallelRanges(
        resolvedUrl: String,
        totalBytes: Long,
        partFile: File,
        onProgress: (percent: Int, downloaded: Long, total: Long, bytesPerSecond: Long) -> Unit
    ) {
        RandomAccessFile(partFile, "rw").use { it.setLength(totalBytes) }

        val chunkCount = PARALLEL_CONNECTIONS
        val chunkSize = totalBytes / chunkCount
        val downloadedCounter = AtomicLong(0L)
        val startTimeNanos = System.nanoTime()

        coroutineScope {
            val tickerJob = launch {
                var lastSentAt = 0L
                while (true) {
                    delay(PROGRESS_INTERVAL_MS)
                    val downloaded = downloadedCounter.get().coerceAtMost(totalBytes)
                    val now = System.nanoTime()
                    val elapsedSec = ((now - startTimeNanos) / 1_000_000_000.0).coerceAtLeast(0.05)
                    val speed = (downloaded / elapsedSec).toLong()
                    val percent = ((downloaded * 100) / totalBytes).toInt().coerceIn(0, 99)
                    if (now - lastSentAt >= 120_000_000L) {
                        lastSentAt = now
                        onProgress(percent, downloaded, totalBytes, speed)
                    }
                }
            }

            try {
                val workers = (0 until chunkCount).map { index ->
                    val start = index * chunkSize
                    val end = if (index == chunkCount - 1) totalBytes - 1L else ((index + 1) * chunkSize) - 1L
                    async(Dispatchers.IO) {
                        val req = Request.Builder()
                            .url(resolvedUrl)
                            .header("Range", "bytes=$start-$end")
                            .build()
                        okHttpClient.newCall(req).execute().use { resp ->
                            if (resp.code != 206) {
                                throw RangeUnsupportedException()
                            }
                            val body = resp.body ?: throw IllegalStateException("Boş indirme yanıtı.")
                            RandomAccessFile(partFile, "rw").use { raf ->
                                raf.seek(start)
                                val buffer = ByteArray(IO_BUFFER_SIZE)
                                body.byteStream().use { input ->
                                    var remaining = end - start + 1L
                                    while (remaining > 0L) {
                                        ensureActive()
                                        val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                                        val read = input.read(buffer, 0, toRead)
                                        if (read == -1) break
                                        raf.write(buffer, 0, read)
                                        remaining -= read
                                        downloadedCounter.addAndGet(read.toLong())
                                    }
                                    if (remaining > 0L) {
                                        throw IllegalStateException("APK parçası eksik indirildi.")
                                    }
                                }
                            }
                        }
                    }
                }
                workers.awaitAll()
            } finally {
                tickerJob.cancel()
            }
        }

        val elapsedSec = ((System.nanoTime() - startTimeNanos) / 1_000_000_000.0).coerceAtLeast(0.05)
        val finalSpeed = (totalBytes / elapsedSec).toLong()
        onProgress(100, totalBytes, totalBytes, finalSpeed)
    }

    private suspend fun downloadSingleStream(
        downloadUrl: String,
        expectedSizeBytes: Long,
        partFile: File,
        onProgress: (percent: Int, downloaded: Long, total: Long, bytesPerSecond: Long) -> Unit
    ) {
        val request = Request.Builder().url(downloadUrl).build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("APK indirilemedi (HTTP ${response.code}).")
            }
            val body = response.body ?: throw IllegalStateException("Boş indirme yanıtı.")
            val totalBytes = body.contentLength().takeIf { it > 0L } ?: expectedSizeBytes
            var downloadedBytes = 0L
            var lastEmitNanos = 0L
            var lastPercent = -1
            val startTimeNanos = System.nanoTime()

            body.byteStream().use { input ->
                BufferedOutputStream(FileOutputStream(partFile), IO_BUFFER_SIZE * 2).use { output ->
                    val buffer = ByteArray(IO_BUFFER_SIZE)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        coroutineContext.ensureActive()
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        val now = System.nanoTime()
                        val percent = if (totalBytes > 0L) {
                            ((downloadedBytes * 100) / totalBytes).toInt().coerceIn(0, 100)
                        } else {
                            0
                        }
                        if (percent == 100 ||
                            now - lastEmitNanos >= 150_000_000L ||
                            (percent != lastPercent && percent % 5 == 0)
                        ) {
                            lastEmitNanos = now
                            lastPercent = percent
                            val elapsedSec = ((now - startTimeNanos) / 1_000_000_000.0).coerceAtLeast(0.05)
                            val speed = (downloadedBytes / elapsedSec).toLong()
                            onProgress(percent, downloadedBytes, totalBytes, speed)
                        }
                    }
                    output.flush()
                }
            }
            val finalTotal = totalBytes.takeIf { it > 0L } ?: downloadedBytes
            val elapsedSec = ((System.nanoTime() - startTimeNanos) / 1_000_000_000.0).coerceAtLeast(0.05)
            val speed = (downloadedBytes / elapsedSec).toLong()
            onProgress(100, downloadedBytes, finalTotal, speed)
        }
    }

    fun verifyApkBeforeInstall(context: Context, apkFile: File): ApkVerificationResult {
        return apkVerifier.verify(context, apkFile, 0L)
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()
    }

    fun createManageUnknownSourcesIntent(context: Context, newTask: Boolean = false): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).apply {
            if (newTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createInstallApkIntent(
        context: Context,
        apkFile: File,
        newTask: Boolean = false,
        returnResult: Boolean = !newTask
    ): Intent {
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (newTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (returnResult) putExtra(Intent.EXTRA_RETURN_RESULT, true)
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Result<Boolean> {
        return runCatching {
            val check = verifyApkBeforeInstall(context, apkFile)
            if (check is ApkVerificationResult.Invalid) {
                throw IllegalStateException(check.message)
            }
            if (!canRequestPackageInstalls(context)) {
                context.startActivity(createManageUnknownSourcesIntent(context, newTask = true))
                return@runCatching false
            }
            context.startActivity(createInstallApkIntent(context, apkFile, newTask = true, returnResult = false))
            true
        }
    }

    companion object {
        const val DEFAULT_GITHUB_API_BASE_URL = "https://api.github.com/"
        private const val PARALLEL_CONNECTIONS = 4
        private const val PARALLEL_THRESHOLD_BYTES = 4L * 1024L * 1024L
        private const val IO_BUFFER_SIZE = 64 * 1024
        private const val PROGRESS_INTERVAL_MS = 150L

        fun isValidApkDownloadUrl(url: String): Boolean {
            val trimmed = url.trim()
            if (trimmed.isEmpty()) return false
            val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return false
            val scheme = parsed.scheme?.lowercase() ?: return false
            if (scheme != "https" && scheme != "http") return false
            val path = parsed.path?.lowercase().orEmpty()
            return path.endsWith(".apk")
        }

        fun parseRelease(dto: GitHubReleaseDto): AppReleaseInfo {
            val trimmedTag = dto.tagName.trim()
            val parsedSemVer = YaddaVersion.parseStrict(trimmedTag)
            val versionName = parsedSemVer?.format()
                ?: trimmedTag.ifEmpty { dto.name.trim() }
            val codeFromTag = YaddaVersion.parseCodeSuffix(trimmedTag)
            val codeFromBody = Regex("versionCode\\s*[:=]\\s*(\\d+)", RegexOption.IGNORE_CASE)
                .find(dto.body)
                ?.groupValues
                ?.getOrNull(1)
                ?.toIntOrNull()
            val versionCode = codeFromTag ?: codeFromBody ?: parsedSemVer?.toVersionCode() ?: 0
            val apkAssets = dto.assets.filter { asset ->
                asset.name.endsWith(".apk", ignoreCase = true) && isValidApkDownloadUrl(asset.browserDownloadUrl)
            }
            val apkAsset = apkAssets.firstOrNull { !it.name.contains("-debug", ignoreCase = true) }
                ?: apkAssets.firstOrNull()

            return AppReleaseInfo(
                tagName = dto.tagName,
                versionName = versionName,
                versionCode = versionCode,
                releaseDate = dto.publishedAt.take(10),
                releaseNotes = dto.body.ifBlank { "Performans iyileştirmeleri ve hata düzeltmeleri." },
                apkDownloadUrl = apkAsset?.browserDownloadUrl,
                apkSizeBytes = apkAsset?.size ?: 0L,
                htmlUrl = dto.htmlUrl
            )
        }

        fun isNewerVersion(
            remoteVersionName: String,
            remoteVersionCode: Int,
            localVersionName: String,
            localVersionCode: Int
        ): Boolean = YaddaVersion.isNewer(
            remoteVersionName = remoteVersionName,
            localVersionName = localVersionName,
            remoteVersionCode = remoteVersionCode,
            localVersionCode = localVersionCode
        )
    }
}
