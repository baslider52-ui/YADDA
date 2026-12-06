package com.example.data.ai

enum class AiRecordCategory(val label: String) {
    WARRANTY("Garanti"),
    SUBSCRIPTION("Abonelik"),
    EXPIRY("Son Kullanma"),
    UNKNOWN("Belirsiz")
}

enum class FieldConfidence {
    HIGH,
    MEDIUM,
    LOW,
    MISSING
}

enum class AiInputKind(val label: String) {
    PHOTO("Fotoğraf / Görsel"),
    PDF("PDF / Belge"),
    TEXT("Metin")
}

data class ExtractedFieldMeta(
    val confidence: FieldConfidence,
    val isCalculated: Boolean = false,
    val note: String = ""
)

data class AiExtractionDraft(
    val detectedCategory: AiRecordCategory = AiRecordCategory.UNKNOWN,
    val categoryConfidence: FieldConfidence = FieldConfidence.LOW,
    val categoryReason: String = "",
    val sourceKind: AiInputKind = AiInputKind.TEXT,
    val tempFilePath: String? = null,
    val sourcePreviewUri: String? = null,
    val sourceMimeType: String? = null,
    val saveAttachment: Boolean = false,

    // Warranty fields
    val productName: String = "",
    val brand: String = "",
    val model: String = "",
    val warrantyCategory: String = "Elektronik",
    val storeName: String = "",
    val purchaseDateMillis: Long = 0L,
    val invoiceNumber: String = "",
    val price: Double? = null,
    val currency: String = "TRY",
    val warrantyMonths: Int? = null,
    val warrantyEndDateMillis: Long = 0L,
    val warrantyEndCalculated: Boolean = false,
    val serialNumber: String = "",
    val warrantyBarcode: String = "",
    val warrantyNotes: String = "",

    // Subscription fields
    val subName: String = "",
    val provider: String = "",
    val planName: String = "",
    val iconKey: String = "default",
    val subAmount: Double? = null,
    val subCurrency: String = "TRY",
    val subFrequency: String? = null, // null means missing/unknown -> user selects
    val customIntervalDays: Int = 30,
    val nextPaymentDateMillis: Long = 0L,
    val startDateMillis: Long = 0L,
    val trialEndDateMillis: Long = 0L,
    val paymentMethodLabel: String = "",
    val subCategory: String = "Eğlence",
    val subNotes: String = "",

    // Expiry fields
    val expiryName: String = "",
    val expiryBrand: String = "",
    val expiryCategory: String = "Gıda",
    val expiryDateMillis: Long = 0L,
    val productionDateMillis: Long = 0L,
    val lotNumber: String = "",
    val quantity: Int = 1,
    val expiryBarcode: String = "",
    val expiryNotes: String = "",

    val fieldMeta: Map<String, ExtractedFieldMeta> = emptyMap(),
    val warnings: List<String> = emptyList()
)

sealed interface AiExtractionUiState {
    data object Idle : AiExtractionUiState
    data class Analyzing(val message: String) : AiExtractionUiState
    data class NeedsCategorySelection(val draft: AiExtractionDraft) : AiExtractionUiState
    data class ReviewDraft(val draft: AiExtractionDraft) : AiExtractionUiState
    data class Error(val message: String) : AiExtractionUiState
}
