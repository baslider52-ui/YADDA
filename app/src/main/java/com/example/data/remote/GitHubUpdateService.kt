package com.example.data.remote

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Path
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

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
    @Headers("Accept: application/vnd.github+json")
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
    data class Downloading(val progressPercent: Int) : ApkDownloadState
    data class Completed(val apkFile: File) : ApkDownloadState
    data class Failed(val message: String) : ApkDownloadState
}

sealed interface UpdateCheckResult {
    data object NotConfigured : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class UpdateAvailable(val release: AppReleaseInfo) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

class GitHubUpdateService {
    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val api: GitHubReleasesApi = Retrofit.Builder()
        .baseUrl("https://api.github.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(GitHubReleasesApi::class.java)

    suspend fun checkForUpdate(repoSlug: String): UpdateCheckResult = withContext(Dispatchers.IO) {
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
            if (isNewerVersion(
                    remoteVersionName = parsed.versionName,
                    remoteVersionCode = parsed.versionCode,
                    localVersionName = BuildConfig.VERSION_NAME,
                    localVersionCode = BuildConfig.VERSION_CODE
                )
            ) {
                UpdateCheckResult.UpdateAvailable(parsed)
            } else {
                UpdateCheckResult.UpToDate
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.localizedMessage ?: "GitHub sürüm kontrolü başarısız oldu.")
        }
    }

    fun downloadApk(context: Context, downloadUrl: String): Flow<ApkDownloadState> = flow {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val targetFile = File(updatesDir, "tamira-update.apk")
        if (targetFile.exists()) targetFile.delete()

        val request = Request.Builder().url(downloadUrl).build()
        val response = okHttpClient.newCall(request).execute()
        if (!response.isSuccessful) {
            emit(ApkDownloadState.Failed("APK indirilemedi (HTTP ${response.code})."))
            return@flow
        }
        val body = response.body ?: run {
            emit(ApkDownloadState.Failed("Boş indirme yanıtı."))
            return@flow
        }
        val totalBytes = body.contentLength()
        var downloadedBytes = 0L
        var lastPercent = -1

        body.byteStream().use { input ->
            FileOutputStream(targetFile).use { output ->
                val buffer = ByteArray(8192)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    output.write(buffer, 0, read)
                    downloadedBytes += read
                    if (totalBytes > 0) {
                        val percent = ((downloadedBytes * 100) / totalBytes).toInt().coerceIn(0, 100)
                        if (percent != lastPercent) {
                            lastPercent = percent
                            emit(ApkDownloadState.Downloading(percent))
                        }
                    } else if (lastPercent < 0) {
                        lastPercent = 0
                        emit(ApkDownloadState.Downloading(0))
                    }
                }
            }
        }
        emit(ApkDownloadState.Completed(targetFile))
    }.flowOn(Dispatchers.IO)

    fun launchApkInstaller(context: Context, apkFile: File): Result<Boolean> {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(settingsIntent)
                return@runCatching false
            }

            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(installIntent)
            true
        }
    }

    companion object {
        fun parseRelease(dto: GitHubReleaseDto): AppReleaseInfo {
            val rawTag = dto.tagName.trim().removePrefix("v").removePrefix("V")
            val plusSplit = rawTag.split("+")
            val versionName = plusSplit[0].trim().ifEmpty { dto.name.ifEmpty { dto.tagName } }
            val codeFromTag = plusSplit.getOrNull(1)?.toIntOrNull()
            val codeFromBody = Regex("versionCode\\s*[:=]\\s*(\\d+)", RegexOption.IGNORE_CASE)
                .find(dto.body)
                ?.groupValues
                ?.getOrNull(1)
                ?.toIntOrNull()
            val versionCode = codeFromTag ?: codeFromBody ?: 0
            val apkAsset = dto.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }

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
        ): Boolean {
            if (remoteVersionCode > 0 && remoteVersionCode > localVersionCode) {
                return true
            }
            val remoteParts = remoteVersionName.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
            val localParts = localVersionName.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
            val maxLen = maxOf(remoteParts.size, localParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val l = localParts.getOrElse(i) { 0 }
                if (r > l) return true
                if (r < l) return false
            }
            return false
        }
    }
}
