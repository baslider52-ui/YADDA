package com.example.data.ai

import com.example.core.brand.TamiraBrandConfig
import com.example.core.util.DateUtils
import com.example.data.model.CurrencyCode
import com.example.data.model.SubscriptionFrequency
import com.example.data.model.TamiraCategories
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class ParsedDateResult(
    val millis: Long,
    val confidence: FieldConfidence,
    val isYearMissing: Boolean = false,
    val note: String = ""
)

object TurkishDocumentParser {
    private val mapAdapter by lazy {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val type = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        moshi.adapter<Map<String, Any?>>(type)
    }

    private fun Map<*, *>?.str(key: String, fallback: String = ""): String {
        val v = this?.get(key) ?: return fallback
        return v.toString()
    }

    private fun Map<*, *>?.obj(key: String): Map<*, *>? = this?.get(key) as? Map<*, *>

    private fun Map<*, *>?.intOrNull(key: String): Int? = when (val v = this?.get(key)) {
        is Number -> v.toInt()
        is String -> v.trim().toIntOrNull()
        else -> null
    }

    private fun Map<*, *>?.bool(key: String): Boolean = when (val v = this?.get(key)) {
        is Boolean -> v
        is String -> v.equals("true", ignoreCase = true)
        else -> false
    }

    private val istanbulTz: TimeZone
        get() = TimeZone.getTimeZone(TamiraBrandConfig.DEFAULT_TIMEZONE)

    private val trMonths = mapOf(
        "ocak" to 1, "oca" to 1,
        "şubat" to 2, "subat" to 2, "şub" to 2, "sub" to 2,
        "mart" to 3, "mar" to 3,
        "nisan" to 4, "nis" to 4,
        "mayıs" to 5, "mayis" to 5, "may" to 5,
        "haziran" to 6, "haz" to 6,
        "temmuz" to 7, "tem" to 7,
        "ağustos" to 8, "agustos" to 8, "ağu" to 8, "agu" to 8,
        "eylül" to 9, "eylul" to 9, "eyl" to 9,
        "ekim" to 10, "eki" to 10,
        "kasım" to 11, "kasim" to 11, "kas" to 11,
        "aralık" to 12, "aralik" to 12, "ara" to 12
    )

    private val dotSlashDateRegex = Regex("""\b(\d{1,2})[./-](\d{1,2})[./-](\d{2,4})\b""")
    private val isoDateRegex = Regex("""\b(\d{4})-(\d{1,2})-(\d{1,2})\b""")
    private val textDateWithYearRegex = Regex("""\b(\d{1,2})\s+([a-zA-ZçğıöşüÇĞİÖŞÜ]+)\s+(\d{4})\b""")
    private val textDateNoYearRegex = Regex("""\b(\d{1,2})\s+([a-zA-ZçğıöşüÇĞİÖŞÜ]+)\b""")
    private val monthYearRegex = Regex("""\b(\d{1,2})[./](\d{4})\b""")

    private val panRegex = Regex("""\b(?:\d[ -]*?){13,19}\b""")
    private val cvvPinRegex = Regex(
        """(?i)\b(cvv|cvc|ccv|pin|şifre|parola)\b\s*[:=\-]?\s*[A-Za-z0-9*]{2,16}"""
    )
    private val cardPrefixRegex = Regex(
        """(?i)\b(kart\s*no|kart\s*numarası|card\s*number)\b\s*[:=\-]?\s*(?:\[gizli kart bilgisi\]|[\d* -]{4,24})"""
    )

    /**
     * Parses Turkish and ISO dates strictly prioritizing DD.MM.YYYY over MM.DD.YYYY.
     * Never fabricates a missing year; returns millis = 0L and isYearMissing = true when year is absent.
     */
    fun parseTurkishDateToMillis(raw: String?): ParsedDateResult {
        val input = raw?.trim().orEmpty()
        if (input.isEmpty() || input.equals("null", ignoreCase = true)) {
            return ParsedDateResult(0L, FieldConfidence.MISSING)
        }
        if (input.contains("?") || input.contains("*") || input.contains("x", ignoreCase = true) && dotSlashDateRegex.find(input) == null) {
            return ParsedDateResult(0L, FieldConfidence.LOW, note = "Tarih tam okunamadı")
        }

        isoDateRegex.find(input)?.let { m ->
            val y = m.groupValues[1].toIntOrNull()
            val mo = m.groupValues[2].toIntOrNull()
            val d = m.groupValues[3].toIntOrNull()
            val millis = toIstanbulMidnight(y, mo, d)
            if (millis > 0L) return ParsedDateResult(millis, FieldConfidence.HIGH)
        }

        dotSlashDateRegex.find(input)?.let { m ->
            val d = m.groupValues[1].toIntOrNull()
            val mo = m.groupValues[2].toIntOrNull()
            val rawY = m.groupValues[3].toIntOrNull()
            val y = when {
                rawY == null -> null
                rawY < 100 -> 2000 + rawY
                else -> rawY
            }
            val millis = toIstanbulMidnight(y, mo, d)
            if (millis > 0L) return ParsedDateResult(millis, FieldConfidence.HIGH)
        }

        textDateWithYearRegex.find(input)?.let { m ->
            val d = m.groupValues[1].toIntOrNull()
            val monthName = m.groupValues[2].lowercase(Locale("tr", "TR"))
            val y = m.groupValues[3].toIntOrNull()
            val mo = trMonths[monthName]
            val millis = toIstanbulMidnight(y, mo, d)
            if (millis > 0L) return ParsedDateResult(millis, FieldConfidence.HIGH)
        }

        textDateNoYearRegex.find(input)?.let { m ->
            val d = m.groupValues[1].toIntOrNull()
            val monthName = m.groupValues[2].lowercase(Locale("tr", "TR"))
            val mo = trMonths[monthName]
            if (d != null && d in 1..31 && mo != null) {
                return ParsedDateResult(
                    millis = 0L,
                    confidence = FieldConfidence.LOW,
                    isYearMissing = true,
                    note = "Yıl bilgisi belgede belirtilmemiş (${m.value})"
                )
            }
        }

        monthYearRegex.find(input)?.let { m ->
            val mo = m.groupValues[1].toIntOrNull()
            val y = m.groupValues[2].toIntOrNull()
            if (mo != null && mo in 1..12 && y != null && y in 1990..2100) {
                // End of month for MM/YYYY expiry format
                val cal = Calendar.getInstance(istanbulTz).apply {
                    clear()
                    set(Calendar.YEAR, y)
                    set(Calendar.MONTH, mo - 1)
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                }
                return ParsedDateResult(
                    millis = cal.timeInMillis,
                    confidence = FieldConfidence.MEDIUM,
                    note = "Ay/yıl formatından ay sonu olarak hesaplandı"
                )
            }
        }

        return ParsedDateResult(0L, FieldConfidence.LOW, note = "Tarih formatı doğrulanamadı: $input")
    }

    private fun toIstanbulMidnight(year: Int?, month: Int?, day: Int?): Long {
        if (year == null || month == null || day == null) return 0L
        if (year !in 1990..2100 || month !in 1..12 || day !in 1..31) return 0L
        val cal = Calendar.getInstance(istanbulTz).apply {
            isLenient = false
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return runCatching { cal.timeInMillis }.getOrDefault(0L)
    }

    fun normalizeCurrency(raw: String?): String {
        val up = raw?.trim()?.uppercase(Locale.US).orEmpty()
        return when {
            up in listOf("TRY", "TL", "₺", "TÜRK LİRASI", "TURK LIRASI") -> CurrencyCode.TRY.code
            up in listOf("USD", "$", "DOLAR") -> CurrencyCode.USD.code
            up in listOf("EUR", "€", "EURO", "AVRO") -> CurrencyCode.EUR.code
            else -> CurrencyCode.TRY.code
        }
    }

    fun normalizeFrequency(raw: String?): SubscriptionFrequency? {
        val up = raw?.trim()?.uppercase(Locale.US).orEmpty()
        if (up.isEmpty() || up == "UNKNOWN" || up == "NULL" || up == "BELIRSIZ") return null
        return when {
            up == "WEEKLY" || up.contains("HAFTA") -> SubscriptionFrequency.WEEKLY
            up == "MONTHLY" || up.contains("AYLIK") || up == "MONTH" -> SubscriptionFrequency.MONTHLY
            up == "QUARTERLY" || up.contains("3 AY") -> SubscriptionFrequency.QUARTERLY
            up == "SEMI_ANNUAL" || up.contains("6 AY") -> SubscriptionFrequency.SEMI_ANNUAL
            up == "YEARLY" || up == "ANNUAL" || up.contains("YIL") -> SubscriptionFrequency.YEARLY
            up == "CUSTOM" -> SubscriptionFrequency.CUSTOM
            else -> null
        }
    }

    /**
     * Removes any payment card PANs, CVVs, PINs, or password strings.
     */
    fun scrubSensitivePaymentDetails(raw: String?): String {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return ""
        var cleaned = panRegex.replace(text) { match ->
            val digits = match.value.filter(Char::isDigit)
            // Keep valid EAN-13 if explicitly only 13 digits and not grouped like a 16-digit card
            if (digits.length == 13 && !match.value.contains(' ') && !match.value.contains('-')) {
                match.value
            } else {
                "[gizli kart bilgisi]"
            }
        }
        cleaned = cvvPinRegex.replace(cleaned, "[gizlendi]")
        cleaned = cardPrefixRegex.replace(cleaned, "[gizlendi]")
        return cleaned.trim()
    }

    fun normalizePaymentMethodLabel(raw: String?): String {
        val cleaned = scrubSensitivePaymentDetails(raw).lowercase(Locale("tr", "TR"))
        if (cleaned.isBlank() || cleaned.contains("gizl")) return ""
        return when {
            cleaned.contains("kredi") || cleaned.contains("credit") || cleaned.contains("visa") || cleaned.contains("master") -> "Kredi Kartı"
            cleaned.contains("banka") || cleaned.contains("debit") || cleaned.contains("hesap") -> "Banka Kartı / Hesap"
            cleaned.contains("otomatik") -> "Otomatik Ödeme"
            cleaned.contains("mobil") || cleaned.contains("google play") || cleaned.contains("apple") -> "Mobil Ödeme"
            else -> ""
        }
    }

    fun inferIconKey(name: String, provider: String): String {
        val text = "$name $provider".lowercase(Locale("tr", "TR"))
        return when {
            "netflix" in text -> "netflix"
            "spotify" in text -> "spotify"
            "youtube" in text -> "youtube"
            "google" in text -> "google_one"
            "icloud" in text || "apple" in text -> "icloud"
            else -> "default"
        }
    }

    fun parseAmount(raw: Any?): Double? {
        return when (raw) {
            is Number -> raw.toDouble().takeIf { it >= 0.0 }
            is String -> {
                val clean = raw.trim()
                    .replace("TL", "", ignoreCase = true)
                    .replace("TRY", "", ignoreCase = true)
                    .replace("₺", "")
                    .replace("$", "")
                    .replace("€", "")
                    .trim()
                if (clean.isEmpty()) return null
                // Handle Turkish 1.299,99 vs US 1,299.99
                val normalized = when {
                    clean.contains(",") && clean.contains(".") -> {
                        if (clean.lastIndexOf(',') > clean.lastIndexOf('.')) {
                            clean.replace(".", "").replace(",", ".")
                        } else {
                            clean.replace(",", "")
                        }
                    }
                    clean.contains(",") -> clean.replace(",", ".")
                    else -> clean
                }
                normalized.toDoubleOrNull()?.takeIf { it >= 0.0 }
            }
            else -> null
        }
    }

    fun parseStructuredAiJson(
        jsonString: String,
        sourceKind: AiInputKind,
        tempFilePath: String? = null,
        sourcePreviewUri: String? = null,
        sourceMimeType: String? = null,
        preferredCategoryHint: AiRecordCategory? = null
    ): AiExtractionDraft {
        val json = mapAdapter.fromJson(jsonString).orEmpty()

        val rawCat = json.str("category", "UNKNOWN").uppercase(Locale.US)
        val rawCatConf = parseConfidence(json.str("categoryConfidence", "LOW"))
        val catReason = scrubSensitivePaymentDetails(json.str("categoryReason", ""))

        val detectedCategory = when (rawCat) {
            "WARRANTY" -> AiRecordCategory.WARRANTY
            "SUBSCRIPTION" -> AiRecordCategory.SUBSCRIPTION
            "EXPIRY" -> AiRecordCategory.EXPIRY
            else -> preferredCategoryHint ?: AiRecordCategory.UNKNOWN
        }

        val warnings = mutableListOf<String>()
        val fieldMeta = mutableMapOf<String, ExtractedFieldMeta>()

        // Warranty JSON block
        val wObj = json.obj("warranty")
        val wName = scrubSensitivePaymentDetails(wObj.str("productName")).take(120)
        val wBrand = scrubSensitivePaymentDetails(wObj.str("brand")).take(80)
        val wModel = scrubSensitivePaymentDetails(wObj.str("model")).take(100)
        val wCategory = matchCategory(wObj?.str("category"), TamiraCategories.warrantyCategories, "Elektronik")
        val wStore = scrubSensitivePaymentDetails(wObj.str("storeName")).take(100)
        val wInvoiceNumber = scrubSensitivePaymentDetails(wObj.str("invoiceNumber")).take(80)
        val wSerial = scrubSensitivePaymentDetails(wObj.str("serialNumber")).take(100)
        val wBarcode = wObj.str("barcode").filter { it.isLetterOrDigit() }.take(80)
        val wPrice = parseAmount(wObj?.get("price"))
        val wCurrency = normalizeCurrency(wObj?.str("currency"))
        val wMonthsRaw = wObj.intOrNull("warrantyMonths")?.takeIf { it in 1..240 }
        val wPurchaseParsed = parseTurkishDateToMillis(wObj?.str("purchaseDate"))
        val wEndParsed = parseTurkishDateToMillis(wObj?.str("warrantyEndDate"))

        var finalWEndMillis = wEndParsed.millis
        var warrantyEndCalculated = false
        if (finalWEndMillis == 0L && wPurchaseParsed.millis > 0L && wMonthsRaw != null) {
            finalWEndMillis = DateUtils.addMonthsToMillis(wPurchaseParsed.millis, wMonthsRaw)
            warrantyEndCalculated = true
        }

        fieldMeta["w_productName"] = ExtractedFieldMeta(
            confidence = if (wName.isNotBlank()) parseConfidence(wObj?.str("productNameConfidence"), FieldConfidence.HIGH) else FieldConfidence.MISSING
        )
        fieldMeta["w_purchaseDate"] = ExtractedFieldMeta(confidence = wPurchaseParsed.confidence, note = wPurchaseParsed.note)
        fieldMeta["w_warrantyMonths"] = ExtractedFieldMeta(
            confidence = if (wMonthsRaw != null) FieldConfidence.HIGH else FieldConfidence.MISSING,
            note = if (wMonthsRaw == null) "Garanti süresi belgede belirtilmedi" else ""
        )
        fieldMeta["w_warrantyEndDate"] = ExtractedFieldMeta(
            confidence = when {
                wEndParsed.millis > 0L -> wEndParsed.confidence
                warrantyEndCalculated -> FieldConfidence.MEDIUM
                else -> FieldConfidence.MISSING
            },
            isCalculated = warrantyEndCalculated,
            note = if (warrantyEndCalculated) "Satın alma tarihi ve garanti süresinden hesaplandı" else ""
        )

        // Subscription JSON block
        val sObj = json.obj("subscription")
        val sName = scrubSensitivePaymentDetails(sObj.str("name")).take(120)
        val sProvider = scrubSensitivePaymentDetails(sObj.str("provider")).take(100)
        val sPlan = scrubSensitivePaymentDetails(sObj.str("planName")).take(80)
        val sAmount = parseAmount(sObj?.get("amount"))
        val sCurrency = normalizeCurrency(sObj?.str("currency"))
        val sFreq = normalizeFrequency(sObj?.str("frequency"))
        val sCustomDays = sObj.intOrNull("customIntervalDays")?.coerceIn(1, 3650) ?: 30
        val sNextParsed = parseTurkishDateToMillis(sObj?.str("nextPaymentDate"))
        val sStartParsed = parseTurkishDateToMillis(sObj?.str("startDate"))
        val sTrialParsed = parseTurkishDateToMillis(sObj?.str("trialEndDate"))
        val sPaymentLabel = normalizePaymentMethodLabel(sObj?.str("paymentMethodLabel"))
        val sCategory = matchCategory(sObj?.str("category"), TamiraCategories.subscriptionCategories, "Eğlence")
        val sIconKey = inferIconKey(sName, sProvider)

        fieldMeta["s_name"] = ExtractedFieldMeta(if (sName.isNotBlank()) FieldConfidence.HIGH else FieldConfidence.MISSING)
        fieldMeta["s_amount"] = ExtractedFieldMeta(if (sAmount != null) FieldConfidence.HIGH else FieldConfidence.MISSING)
        fieldMeta["s_frequency"] = ExtractedFieldMeta(
            confidence = if (sFreq != null) FieldConfidence.HIGH else FieldConfidence.MISSING,
            note = if (sFreq == null) "Ödeme sıklığı metinden net anlaşılamadı" else ""
        )
        fieldMeta["s_nextPaymentDate"] = ExtractedFieldMeta(
            confidence = sNextParsed.confidence,
            note = sNextParsed.note
        )

        // Expiry JSON block
        val eObj = json.obj("expiry")
        val eName = scrubSensitivePaymentDetails(eObj.str("name")).take(120)
        val eBrand = scrubSensitivePaymentDetails(eObj.str("brand")).take(80)
        val eCategory = matchCategory(eObj?.str("category"), TamiraCategories.expiryCategories, "Gıda")
        val eDateParsed = parseTurkishDateToMillis(eObj?.str("expiryDate"))
        val eProdParsed = parseTurkishDateToMillis(eObj?.str("productionDate"))
        val eLot = scrubSensitivePaymentDetails(eObj.str("lotNumber")).take(80)
        val eQty = eObj.intOrNull("quantity")?.coerceIn(1, 10000) ?: 1
        val eBarcode = eObj.str("barcode").filter { it.isLetterOrDigit() }.take(80)

        val eDateLowConfidenceFlag = eObj.bool("expiryDateUncertain")
        val finalEDateConf = when {
            eDateParsed.millis == 0L -> if (eDateParsed.confidence == FieldConfidence.MISSING) FieldConfidence.MISSING else FieldConfidence.LOW
            eDateLowConfidenceFlag -> FieldConfidence.LOW
            else -> eDateParsed.confidence
        }

        fieldMeta["e_name"] = ExtractedFieldMeta(if (eName.isNotBlank()) FieldConfidence.HIGH else FieldConfidence.MISSING)
        fieldMeta["e_expiryDate"] = ExtractedFieldMeta(
            confidence = finalEDateConf,
            note = if (finalEDateConf == FieldConfidence.LOW) "Son kullanma tarihi bulanık veya belirsiz, lütfen doğrulayın" else eDateParsed.note
        )

        val modelWarnings = (json["warnings"] as? List<*>)
            ?.mapNotNull { item -> item?.toString()?.let(::scrubSensitivePaymentDetails)?.takeIf { it.isNotBlank() } }
            .orEmpty()
        warnings.addAll(modelWarnings)
        warnings.addAll(
            buildCategoryWarnings(
                category = detectedCategory,
                warrantyMonths = wMonthsRaw,
                purchaseDateMillis = wPurchaseParsed.millis,
                nextPaymentDateMillis = sNextParsed.millis,
                nextPaymentYearMissing = sNextParsed.isYearMissing,
                subFrequencyPresent = sFreq != null,
                expiryDateMillis = eDateParsed.millis,
                expiryDateConfidence = finalEDateConf
            )
        )

        val wNotes = scrubSensitivePaymentDetails(wObj.str("notes")).take(500)
        val sNotes = scrubSensitivePaymentDetails(sObj.str("notes")).take(500)
        val eNotes = scrubSensitivePaymentDetails(eObj.str("notes")).take(500)

        return AiExtractionDraft(
            detectedCategory = detectedCategory,
            categoryConfidence = rawCatConf,
            categoryReason = catReason,
            sourceKind = sourceKind,
            tempFilePath = tempFilePath,
            sourcePreviewUri = sourcePreviewUri,
            sourceMimeType = sourceMimeType,
            saveAttachment = false,
            productName = wName,
            brand = wBrand,
            model = wModel,
            warrantyCategory = wCategory,
            storeName = wStore,
            purchaseDateMillis = wPurchaseParsed.millis,
            invoiceNumber = wInvoiceNumber,
            price = wPrice,
            currency = wCurrency,
            warrantyMonths = wMonthsRaw,
            warrantyEndDateMillis = finalWEndMillis,
            warrantyEndCalculated = warrantyEndCalculated,
            serialNumber = wSerial,
            warrantyBarcode = wBarcode,
            warrantyNotes = wNotes,
            subName = sName,
            provider = sProvider,
            planName = sPlan,
            iconKey = sIconKey,
            subAmount = sAmount,
            subCurrency = sCurrency,
            subFrequency = sFreq?.name,
            customIntervalDays = sCustomDays,
            nextPaymentDateMillis = sNextParsed.millis,
            startDateMillis = sStartParsed.millis,
            trialEndDateMillis = sTrialParsed.millis,
            paymentMethodLabel = sPaymentLabel,
            subCategory = sCategory,
            subNotes = sNotes,
            expiryName = eName,
            expiryBrand = eBrand,
            expiryCategory = eCategory,
            expiryDateMillis = eDateParsed.millis,
            productionDateMillis = eProdParsed.millis,
            lotNumber = eLot,
            quantity = eQty,
            expiryBarcode = eBarcode,
            expiryNotes = eNotes,
            fieldMeta = fieldMeta,
            warnings = warnings.distinct()
        )
    }

    fun buildCategoryWarnings(
        category: AiRecordCategory,
        warrantyMonths: Int?,
        purchaseDateMillis: Long,
        nextPaymentDateMillis: Long,
        nextPaymentYearMissing: Boolean,
        subFrequencyPresent: Boolean,
        expiryDateMillis: Long,
        expiryDateConfidence: FieldConfidence
    ): List<String> = buildList {
        when (category) {
            AiRecordCategory.WARRANTY -> {
                if (warrantyMonths == null) add("Garanti süresi belgede bulunamadı; lütfen garanti süresini seçin.")
                if (purchaseDateMillis <= 0L) add("Satın alma tarihi net okunamadı; lütfen seçin.")
            }
            AiRecordCategory.SUBSCRIPTION -> {
                if (nextPaymentYearMissing) add("Yenileme tarihinin yılı metinde bulunamadı; lütfen tam tarihi seçin.")
                else if (nextPaymentDateMillis <= 0L) add("Sonraki ödeme tarihi bulunamadı; lütfen seçin.")
                if (!subFrequencyPresent) add("Ödeme sıklığı (aylık/yıllık) belirtilmemiş; lütfen seçin.")
            }
            AiRecordCategory.EXPIRY -> {
                if (expiryDateConfidence == FieldConfidence.LOW || expiryDateMillis <= 0L) {
                    add("Son kullanma tarihi net okunamadı; tekrar fotoğraf çekebilir veya elle düzeltebilirsiniz.")
                }
            }
            AiRecordCategory.UNKNOWN -> {
                add("Kayıt türü otomatik olarak kesinleştirilemedi; lütfen kategori seçin.")
            }
        }
    }

    fun switchCategory(draft: AiExtractionDraft, newCategory: AiRecordCategory): AiExtractionDraft {
        val expiryConf = draft.fieldMeta["e_expiryDate"]?.confidence ?: FieldConfidence.MISSING
        val nextYearMissing = draft.fieldMeta["s_nextPaymentDate"]?.note?.contains("Yıl bilgisi") == true
        val refreshedWarnings = buildCategoryWarnings(
            category = newCategory,
            warrantyMonths = draft.warrantyMonths,
            purchaseDateMillis = draft.purchaseDateMillis,
            nextPaymentDateMillis = draft.nextPaymentDateMillis,
            nextPaymentYearMissing = nextYearMissing,
            subFrequencyPresent = draft.subFrequency != null,
            expiryDateMillis = draft.expiryDateMillis,
            expiryDateConfidence = expiryConf
        )
        return draft.copy(
            detectedCategory = newCategory,
            warnings = refreshedWarnings
        )
    }

    private fun parseConfidence(raw: String?, fallback: FieldConfidence = FieldConfidence.LOW): FieldConfidence {
        return when (raw?.trim()?.uppercase(Locale.US)) {
            "HIGH" -> FieldConfidence.HIGH
            "MEDIUM" -> FieldConfidence.MEDIUM
            "LOW" -> FieldConfidence.LOW
            "MISSING" -> FieldConfidence.MISSING
            else -> fallback
        }
    }

    private fun matchCategory(raw: String?, allowed: List<String>, default: String): String {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return default
        return allowed.firstOrNull { it.equals(clean, ignoreCase = true) }
            ?: allowed.firstOrNull { it.contains(clean, ignoreCase = true) || clean.contains(it, ignoreCase = true) }
            ?: default
    }
}
