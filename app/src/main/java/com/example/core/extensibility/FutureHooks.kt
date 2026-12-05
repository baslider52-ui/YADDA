package com.example.core.extensibility

import android.net.Uri

/**
 * Architectural extension ports for upcoming v2 capabilities:
 * - Barcode scanning for household products
 * - Receipt/invoice OCR extraction for warranties
 *
 * Implementations can be swapped in cleanly without coupling UI screens to
 * specific ML Kit or scanner SDKs.
 */
data class ScannedBarcodeResult(
    val rawValue: String,
    val suggestedName: String? = null
)

data class ExtractedInvoiceData(
    val productName: String? = null,
    val brand: String? = null,
    val storeName: String? = null,
    val purchaseDateMillis: Long? = null,
    val totalAmount: Double? = null
)

interface BarcodeScannerPort {
    val isSupported: Boolean
    suspend fun scanFromImage(imageUri: Uri): Result<ScannedBarcodeResult>
}

interface ReceiptOcrPort {
    val isSupported: Boolean
    suspend fun extractInvoiceDetails(imageUri: Uri): Result<ExtractedInvoiceData>
}

class UnconfiguredBarcodeScannerPort : BarcodeScannerPort {
    override val isSupported: Boolean = false
    override suspend fun scanFromImage(imageUri: Uri): Result<ScannedBarcodeResult> =
        Result.failure(UnsupportedOperationException("Barkod okuyucu modülü henüz etkinleştirilmedi."))
}

class UnconfiguredReceiptOcrPort : ReceiptOcrPort {
    override val isSupported: Boolean = false
    override suspend fun extractInvoiceDetails(imageUri: Uri): Result<ExtractedInvoiceData> =
        Result.failure(UnsupportedOperationException("Fatura OCR modülü henüz etkinleştirilmedi."))
}
