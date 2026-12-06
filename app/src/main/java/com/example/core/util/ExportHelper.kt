package com.example.core.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.model.ExpiryProduct
import com.example.data.model.SubscriptionItem
import com.example.data.model.WarrantyItem
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object ExportHelper {
    fun buildJsonExport(
        warranties: List<WarrantyItem>,
        subscriptions: List<SubscriptionItem>,
        products: List<ExpiryProduct>
    ): String {
        val root = JSONObject()
        root.put("exportedAt", DateUtils.formatIsoDate())
        root.put("warranties", JSONArray().apply {
            warranties.forEach { w ->
                put(JSONObject().apply {
                    put("productName", w.productName)
                    put("brand", w.brand)
                    put("model", w.model)
                    put("category", w.category)
                    put("purchaseDate", DateUtils.formatShortDateTr(w.purchaseDateMillis))
                    put("warrantyMonths", w.warrantyMonths)
                    put("warrantyEndDate", DateUtils.formatShortDateTr(w.warrantyEndDateMillis))
                    put("price", w.price)
                    put("currency", w.currency)
                    put("storeName", w.storeName)
                    put("invoiceNumber", w.invoiceNumber)
                    put("serialNumber", w.serialNumber)
                    put("barcode", w.barcode)
                })
            }
        })
        root.put("subscriptions", JSONArray().apply {
            subscriptions.forEach { s ->
                put(JSONObject().apply {
                    put("name", s.name)
                    put("provider", s.provider)
                    put("planName", s.planName)
                    put("amount", s.amount)
                    put("currency", s.currency)
                    put("frequency", s.frequency)
                    put("nextPaymentDate", DateUtils.formatShortDateTr(s.nextPaymentDateMillis))
                    put("category", s.category)
                    put("status", s.status)
                })
            }
        })
        root.put("products", JSONArray().apply {
            products.forEach { p ->
                put(JSONObject().apply {
                    put("name", p.name)
                    put("brand", p.brand)
                    put("category", p.category)
                    put("expiryDate", DateUtils.formatShortDateTr(p.expiryDateMillis))
                    put("lotNumber", p.lotNumber)
                    put("barcode", p.barcode)
                    put("quantity", p.quantity)
                    put("status", p.status)
                })
            }
        })
        return root.toString(2)
    }

    fun shareExportFile(
        context: Context,
        warranties: List<WarrantyItem>,
        subscriptions: List<SubscriptionItem>,
        products: List<ExpiryProduct>
    ): Result<Unit> {
        return runCatching {
            val exportDir = File(context.filesDir, "exports").apply { mkdirs() }
            val fileName = "yadda-yedek-${DateUtils.formatIsoDate()}.json"
            val file = File(exportDir, fileName)
            file.writeText(buildJsonExport(warranties, subscriptions, products), Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "YADDA Veri Dışa Aktarımı")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Verileri Dışa Aktar"))
        }
    }
}
