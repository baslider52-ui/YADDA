package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Log
import androidx.core.content.FileProvider
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

interface DocumentAiExtractorPort {
    suspend fun analyzeText(
        rawText: String,
        preferredCategoryHint: AiRecordCategory? = null,
        onStage: (String) -> Unit
    ): AiExtractionDraft

    suspend fun analyzeImageUri(
        context: Context,
        uri: Uri,
        preferredCategoryHint: AiRecordCategory? = null,
        onStage: (String) -> Unit
    ): AiExtractionDraft

    suspend fun analyzeDocumentUri(
        context: Context,
        uri: Uri,
        preferredCategoryHint: AiRecordCategory? = null,
        onStage: (String) -> Unit
    ): AiExtractionDraft
}

class DocumentAiExtractor : DocumentAiExtractorPort {

    private val extractionSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "category" to Schema.enumeration(
                    values = listOf("WARRANTY", "SUBSCRIPTION", "EXPIRY", "UNKNOWN"),
                    description = "Detected record category: WARRANTY (fatura/garanti/elektronik ürün), SUBSCRIPTION (abonelik/üyelik/yenileme/ödeme bildirimi), EXPIRY (gıda/kozmetik/ilaç/SKT etiketi), or UNKNOWN if genuinely ambiguous."
                ),
                "categoryConfidence" to Schema.enumeration(
                    values = listOf("HIGH", "MEDIUM", "LOW"),
                    description = "Confidence in category classification."
                ),
                "categoryReason" to Schema.string(
                    description = "Short Turkish explanation of why this category was chosen."
                ),
                "warranty" to Schema.obj(
                    properties = mapOf(
                        "productName" to Schema.string(description = "Product name", nullable = true),
                        "productNameConfidence" to Schema.enumeration(listOf("HIGH", "MEDIUM", "LOW", "MISSING")),
                        "brand" to Schema.string(description = "Brand name", nullable = true),
                        "model" to Schema.string(description = "Model code/name", nullable = true),
                        "category" to Schema.string(description = "Best matching warranty category in Turkish", nullable = true),
                        "storeName" to Schema.string(description = "Seller or store name", nullable = true),
                        "purchaseDate" to Schema.string(description = "Purchase/invoice date strictly in DD.MM.YYYY or YYYY-MM-DD, empty if absent", nullable = true),
                        "invoiceNumber" to Schema.string(description = "Invoice or receipt number", nullable = true),
                        "price" to Schema.double(description = "Total price numeric value", nullable = true),
                        "currency" to Schema.string(description = "TRY, USD, or EUR", nullable = true),
                        "warrantyMonths" to Schema.integer(description = "Explicitly stated warranty duration in months, ONLY if stated in document; null if not stated", nullable = true),
                        "warrantyEndDate" to Schema.string(description = "Explicit warranty end date in DD.MM.YYYY if written in document", nullable = true),
                        "serialNumber" to Schema.string(description = "Serial/IMEI number if shown", nullable = true),
                        "barcode" to Schema.string(description = "Barcode digits if shown", nullable = true),
                        "notes" to Schema.string(description = "Helpful non-sensitive notes", nullable = true)
                    ),
                    optionalProperties = listOf(
                        "productName", "brand", "model", "category", "storeName", "purchaseDate",
                        "invoiceNumber", "price", "currency", "warrantyMonths", "warrantyEndDate",
                        "serialNumber", "barcode", "notes"
                    )
                ),
                "subscription" to Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Service or subscription name", nullable = true),
                        "provider" to Schema.string(description = "Company/provider", nullable = true),
                        "planName" to Schema.string(description = "Plan/tier name (e.g., Premium, Aile)", nullable = true),
                        "amount" to Schema.double(description = "Price numeric amount", nullable = true),
                        "currency" to Schema.string(description = "TRY, USD, or EUR", nullable = true),
                        "frequency" to Schema.enumeration(
                            values = listOf("WEEKLY", "MONTHLY", "QUARTERLY", "SEMI_ANNUAL", "YEARLY", "CUSTOM", "UNKNOWN"),
                            description = "Billing cadence ONLY if clearly stated, otherwise UNKNOWN"
                        ),
                        "customIntervalDays" to Schema.integer(description = "Custom interval days if CUSTOM", nullable = true),
                        "nextPaymentDate" to Schema.string(description = "Next renewal/billing date in DD.MM.YYYY if full date known, or '15 Ocak' if year missing", nullable = true),
                        "startDate" to Schema.string(description = "Subscription start date in DD.MM.YYYY if stated", nullable = true),
                        "trialEndDate" to Schema.string(description = "Free trial end date in DD.MM.YYYY if stated", nullable = true),
                        "paymentMethodLabel" to Schema.string(description = "General category only like Kredi Kartı / Mobil Ödeme; NEVER card digits or CVV", nullable = true),
                        "category" to Schema.string(description = "Best matching subscription category in Turkish", nullable = true),
                        "notes" to Schema.string(description = "Short non-sensitive note", nullable = true)
                    ),
                    optionalProperties = listOf(
                        "name", "provider", "planName", "amount", "currency", "customIntervalDays",
                        "nextPaymentDate", "startDate", "trialEndDate", "paymentMethodLabel", "category", "notes"
                    )
                ),
                "expiry" to Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Product name", nullable = true),
                        "brand" to Schema.string(description = "Brand name", nullable = true),
                        "category" to Schema.string(description = "Gıda, İçecek, Kozmetik, Temizlik, İlaç ve Sağlık, or Diğer", nullable = true),
                        "expiryDate" to Schema.string(description = "Expiry date (SKT/TETT/EXP) strictly in DD.MM.YYYY; leave empty or include ? if blurry/unreadable", nullable = true),
                        "expiryDateUncertain" to Schema.boolean(description = "True if the printed date on packaging is blurry, cut off, or ambiguous"),
                        "productionDate" to Schema.string(description = "Production/MFG date strictly in DD.MM.YYYY if printed", nullable = true),
                        "lotNumber" to Schema.string(description = "Lot/batch code if printed", nullable = true),
                        "quantity" to Schema.integer(description = "Item count, default 1", nullable = true),
                        "barcode" to Schema.string(description = "Barcode digits if visible", nullable = true),
                        "notes" to Schema.string(description = "Short packaging note", nullable = true)
                    ),
                    optionalProperties = listOf(
                        "name", "brand", "category", "expiryDate", "productionDate", "lotNumber",
                        "quantity", "barcode", "notes"
                    )
                ),
                "warnings" to Schema.array(
                    items = Schema.string(),
                    description = "Short Turkish warnings about missing, blurry, or ambiguous fields."
                )
            ),
            optionalProperties = listOf("warranty", "subscription", "expiry", "warnings")
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = extractionSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val systemPrompt = content {
        text(
            """
            Sen YADDA kişisel garanti, abonelik ve son kullanma tarihi takip uygulaması için belge ve metin analiz motorusun.
            KESİN KURALLAR:
            1. Hiçbir eksik bilgiyi UYDURMA veya TAHMİN ETME. Belgede veya metinde açıkça yazmayan garanti süresini (warrantyMonths), yılı eksik tarihi, abonelik periyodunu veya son kullanma tarihini boş/null/UNKNOWN bırak.
            2. Tarih formatı olarak Türkiye standardını (GG.AA.YYYY / DD.MM.YYYY) esas al. Örneğin "12.05.2027" kesinlikle 12 Mayıs 2027'dir (5 Aralık değil).
            3. Eğer abonelik metninde yalnızca gün ve ay yazıyorsa (ör. "15 Ocak") ama yıl yoksa, nextPaymentDate alanına yalnızca "15 Ocak" yaz; yıl uydurma.
            4. Eğer ödeme periyodu (aylık/yıllık) metinde açıkça geçmiyorsa frequency değerini "UNKNOWN" döndür.
            5. Etiket fotoğrafında son kullanma tarihi (SKT, TETT, EXP) bulanık, kesik veya okunaksızsa expiryDateUncertain = true yap ve kesinmiş gibi tarih uydurma.
            6. Güvenlik: Kart numarası (16 hane), CVV, CVC, şifre veya PIN bilgilerini ASLA çıktıya alma; paymentMethodLabel yalnızca genel kategori ("Kredi Kartı", "Mobil Ödeme" vb.) olabilir.
            7. Tüm uyarıları (warnings) ve kategori açıklamasını (categoryReason) kısa, sade Türkçe yaz.
            """.trimIndent()
        )
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    override suspend fun analyzeText(
        rawText: String,
        preferredCategoryHint: AiRecordCategory?,
        onStage: (String) -> Unit
    ): AiExtractionDraft = withContext(Dispatchers.IO) {
        val sanitizedInput = TurkishDocumentParser.scrubSensitivePaymentDetails(rawText).take(12_000)
        require(sanitizedInput.isNotBlank()) { "Analiz edilecek metin boş olamaz." }

        onStage("Belgen inceleniyor...")
        val hintText = preferredCategoryHint?.takeIf { it != AiRecordCategory.UNKNOWN }
            ?.let { "Kullanıcı bu kaydın muhtemelen '${it.label}' (${it.name}) kategorisinde olabileceğini belirtti; içerik başka bir kategoriye açıkça uyuyorsa yine doğru kategoriyi seç." }
            .orEmpty()

        val prompt = content {
            text("Aşağıdaki e-posta, SMS, bildirim veya belge metnini analiz et ve JSON şemasına göre çıkar.\n$hintText\n\nMetin:\n$sanitizedInput")
        }

        onStage("Bilgiler ayıklanıyor...")
        val json = streamJsonWithFailover(prompt)
        onStage("Kontrol ekranı hazırlanıyor...")
        TurkishDocumentParser.parseStructuredAiJson(
            jsonString = json,
            sourceKind = AiInputKind.TEXT,
            preferredCategoryHint = preferredCategoryHint
        )
    }

    override suspend fun analyzeImageUri(
        context: Context,
        uri: Uri,
        preferredCategoryHint: AiRecordCategory?,
        onStage: (String) -> Unit
    ): AiExtractionDraft = withContext(Dispatchers.IO) {
        onStage("Belgen inceleniyor...")
        val mime = context.contentResolver.getType(uri).orEmpty().ifBlank { "image/jpeg" }
        val bitmap = decodeScaledBitmap(context, uri)
            ?: throw IllegalArgumentException("Görsel okunamadı. Lütfen başka bir görsel deneyin.")

        val tempFile = saveBitmapToTemp(context, bitmap)
        val jpegBytes = compressBitmapUnderLimit(bitmap)
        bitmap.recycle()

        if (jpegBytes.size > MAX_INLINE_MEDIA_BYTES) {
            tempFile.delete()
            throw IllegalArgumentException("Görsel boyutu 20 MB sınırını aşıyor.")
        }

        val decodedForModel = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
            ?: run {
                tempFile.delete()
                throw IllegalArgumentException("Görsel hazırlanamadı.")
            }

        val hintText = preferredCategoryHint?.takeIf { it != AiRecordCategory.UNKNOWN }
            ?.let { "İpucu: Kullanıcı '${it.label}' ekranından başlattı." }
            .orEmpty()

        val prompt = content {
            image(decodedForModel)
            text("Bu görseli (ürün, fatura, garanti belgesi, etiket veya ekran görüntüsü) dikkatle incele ve JSON şemasına uygun şekilde tüm doğrulanabilir bilgileri çıkar. $hintText")
        }

        onStage("Bilgiler ayıklanıyor...")
        val json = try {
            streamJsonWithFailover(prompt)
        } catch (e: Exception) {
            tempFile.delete()
            throw e
        } finally {
            decodedForModel.recycle()
        }

        onStage("Kontrol ekranı hazırlanıyor...")
        TurkishDocumentParser.parseStructuredAiJson(
            jsonString = json,
            sourceKind = AiInputKind.PHOTO,
            tempFilePath = tempFile.absolutePath,
            sourcePreviewUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                tempFile
            ).toString(),
            sourceMimeType = mime,
            preferredCategoryHint = preferredCategoryHint
        )
    }

    override suspend fun analyzeDocumentUri(
        context: Context,
        uri: Uri,
        preferredCategoryHint: AiRecordCategory?,
        onStage: (String) -> Unit
    ): AiExtractionDraft = withContext(Dispatchers.IO) {
        val mime = context.contentResolver.getType(uri).orEmpty()
        if (mime.startsWith("image/")) {
            return@withContext analyzeImageUri(context, uri, preferredCategoryHint, onStage)
        }

        onStage("Belgen inceleniyor...")
        val sizeBytes = queryDocumentSize(context, uri)
        if (sizeBytes > MAX_INLINE_MEDIA_BYTES) {
            throw IllegalArgumentException("PDF dosyası 18 MB sınırından büyük. Lütfen daha küçük bir belge seçin.")
        }

        val pdfBytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
                if (total > MAX_INLINE_MEDIA_BYTES) {
                    throw IllegalArgumentException("Belge boyutu 18 MB sınırını aşıyor.")
                }
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        } ?: throw IllegalArgumentException("Belge okunamadı.")

        if (pdfBytes.isEmpty()) {
            throw IllegalArgumentException("Seçilen belge boş görünüyor.")
        }

        val tempDir = File(context.cacheDir, AI_TEMP_DIR).apply { mkdirs() }
        val tempPdf = File(tempDir, "doc_${System.currentTimeMillis()}.pdf")
        tempPdf.writeBytes(pdfBytes)

        val effectiveMime = mime.ifBlank { "application/pdf" }
        val hintText = preferredCategoryHint?.takeIf { it != AiRecordCategory.UNKNOWN }
            ?.let { "İpucu: Kullanıcı '${it.label}' ekranından başlattı." }
            .orEmpty()

        val prompt = content {
            inlineData(pdfBytes, effectiveMime)
            text("Bu belgeyi incele (fatura, garanti belgesi veya abonelik dokümanı olabilir). Yalnızca belgede gerçekten bulunan bilgileri çıkar; eksik bilgileri uydurma. $hintText")
        }

        onStage("Bilgiler ayıklanıyor...")
        val json = try {
            streamJsonWithFailover(prompt)
        } catch (e: Exception) {
            tempPdf.delete()
            throw e
        }

        onStage("Kontrol ekranı hazırlanıyor...")
        TurkishDocumentParser.parseStructuredAiJson(
            jsonString = json,
            sourceKind = AiInputKind.PDF,
            tempFilePath = tempPdf.absolutePath,
            sourcePreviewUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                tempPdf
            ).toString(),
            sourceMimeType = effectiveMime,
            preferredCategoryHint = preferredCategoryHint
        )
    }

    private suspend fun streamJsonWithFailover(prompt: Content): String {
        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }
        if (rawJson.isBlank()) {
            throw IllegalStateException("Yapay zekâ belgeden yanıt üretemedi. Lütfen tekrar deneyin.")
        }
        return rawJson.trim()
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI model timed out; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary AI model transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? {
        return try {
            val rawBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val maxDim = max(info.size.width, info.size.height)
                    if (maxDim > MAX_IMAGE_SIDE_PX) {
                        val ratio = MAX_IMAGE_SIDE_PX.toFloat() / maxDim.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * ratio).toInt().coerceAtLeast(1),
                            (info.size.height * ratio).toInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                var sample = 1
                val maxSide = max(bounds.outWidth, bounds.outHeight)
                while (maxSide / sample > MAX_IMAGE_SIDE_PX) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            }
            rawBitmap
        } catch (e: Exception) {
            Log.e(TAG, "Bitmap decode failed", e)
            null
        }
    }

    private fun saveBitmapToTemp(context: Context, bitmap: Bitmap): File {
        val dir = File(context.cacheDir, AI_TEMP_DIR).apply { mkdirs() }
        val file = File(dir, "img_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }
        return file
    }

    private fun compressBitmapUnderLimit(bitmap: Bitmap): ByteArray {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
        return stream.toByteArray()
    }

    private fun queryDocumentSize(context: Context, uri: Uri): Long {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getLong(idx) else -1L
            } ?: -1L
        }.getOrDefault(-1L)
    }

    companion object {
        private const val TAG = "DocumentAiExtractor"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private const val MAX_IMAGE_SIDE_PX = 1600
        private const val MAX_INLINE_MEDIA_BYTES = 18 * 1024 * 1024
        private const val AI_TEMP_DIR = "ai_temp"
        private const val ATTACHMENTS_DIR = "attachments"

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand",
            "resource exhausted", "resource_exhausted",
            "quota", "rate limit", "too many requests", "deadline exceeded"
        )

        fun cleanupTempFile(path: String?) {
            if (path.isNullOrBlank()) return
            runCatching {
                val file = File(path)
                if (file.exists()) file.delete()
            }
        }

        fun persistTempAttachment(context: Context, draft: AiExtractionDraft): String {
            val tempPath = draft.tempFilePath ?: return ""
            val src = File(tempPath)
            if (!src.exists()) return ""
            return runCatching {
                val destDir = File(context.filesDir, ATTACHMENTS_DIR).apply { mkdirs() }
                val ext = if (draft.sourceKind == AiInputKind.PDF) "pdf" else "jpg"
                val dest = File(destDir, "yadda_doc_${System.currentTimeMillis()}.$ext")
                src.copyTo(dest, overwrite = true)
                src.delete()
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    dest
                ).toString()
            }.getOrDefault("")
        }
    }
}
