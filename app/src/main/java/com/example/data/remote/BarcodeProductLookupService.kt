package com.example.data.remote

import com.example.data.model.ExpiryProduct
import com.example.data.model.TamiraCategories
import com.example.data.model.WarrantyItem
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.Locale
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class OpenFoodFactsResponseDto(
    @Json(name = "status") val status: Int = 0,
    @Json(name = "code") val code: String? = null,
    @Json(name = "product") val product: OpenFoodFactsProductDto? = null
)

@JsonClass(generateAdapter = true)
data class OpenFoodFactsProductDto(
    @Json(name = "product_name") val productName: String? = null,
    @Json(name = "product_name_tr") val productNameTr: String? = null,
    @Json(name = "brands") val brands: String? = null,
    @Json(name = "quantity") val quantity: String? = null,
    @Json(name = "categories_tags") val categoriesTags: List<String>? = null,
    @Json(name = "image_front_small_url") val imageFrontSmallUrl: String? = null
)

interface OpenFoodFactsApi {
    @GET("api/v2/product/{barcode}.json")
    suspend fun getProduct(
        @Path("barcode") barcode: String,
        @Query("fields") fields: String = "product_name,product_name_tr,brands,quantity,categories_tags,image_front_small_url",
        @Header("User-Agent") userAgent: String = "YADDA-Android/1.0 (https://github.com/baslider52-ui/YADDA)"
    ): OpenFoodFactsResponseDto
}

sealed interface BarcodeLookupResult {
    data class Found(
        val barcode: String,
        val productName: String,
        val brand: String,
        val suggestedCategory: String,
        val imageUrl: String,
        val packageSizeNote: String
    ) : BarcodeLookupResult

    data class NotFound(val barcode: String) : BarcodeLookupResult
    data class Error(val barcode: String, val message: String) : BarcodeLookupResult
}

data class BarcodeDuplicateMatch(
    val matchingProducts: List<ExpiryProduct> = emptyList(),
    val matchingWarranties: List<WarrantyItem> = emptyList()
) {
    val hasDuplicate: Boolean get() = matchingProducts.isNotEmpty() || matchingWarranties.isNotEmpty()
    val totalCount: Int get() = matchingProducts.size + matchingWarranties.size
}

object BarcodeUtils {
    private val digitsOnlyRegex = Regex("\\d{8,14}")

    fun normalizeScannedBarcode(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        // If QR/code contains a URL ending with EAN/UPC digits, extract the retail code; otherwise clean whitespace.
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            val match = digitsOnlyRegex.findAll(trimmed).lastOrNull()?.value
            if (!match.isNullOrBlank()) return match
        }
        val compact = trimmed.replace("\\s+".toRegex(), "")
        return compact.take(80)
    }

    fun isValidEan13(code: String): Boolean {
        if (!code.matches(Regex("^\\d{13}$"))) return false
        val digits = code.map { it - '0' }
        val sum = (0 until 12).sumOf { idx ->
            if (idx % 2 == 0) digits[idx] else digits[idx] * 3
        }
        val check = (10 - (sum % 10)) % 10
        return check == digits[12]
    }

    fun findDuplicates(
        barcode: String,
        warranties: List<WarrantyItem>,
        products: List<ExpiryProduct>
    ): BarcodeDuplicateMatch {
        val normalized = normalizeScannedBarcode(barcode)
        if (normalized.isEmpty()) return BarcodeDuplicateMatch()
        val matchedProducts = products.filter {
            normalizeScannedBarcode(it.barcode).equals(normalized, ignoreCase = true)
        }
        val matchedWarranties = warranties.filter {
            normalizeScannedBarcode(it.barcode).equals(normalized, ignoreCase = true) ||
                it.serialNumber.trim().equals(normalized, ignoreCase = true)
        }
        return BarcodeDuplicateMatch(
            matchingProducts = matchedProducts,
            matchingWarranties = matchedWarranties
        )
    }

    fun mapOpenFoodFactsCategory(tags: List<String>?): String {
        val joined = tags.orEmpty().joinToString(" ").lowercase(Locale.US)
        return when {
            "beverage" in joined || "water" in joined || "milk" in joined || "juice" in joined || "coffee" in joined || "tea" in joined -> "İçecek"
            "cosmetic" in joined || "shampoo" in joined || "skin" in joined || "hygiene" in joined -> "Kozmetik"
            "cleaning" in joined || "detergent" in joined -> "Temizlik"
            "medicine" in joined || "vitamin" in joined || "supplement" in joined || "health" in joined -> "İlaç ve Sağlık"
            else -> TamiraCategories.expiryCategories.first()
        }
    }

    fun parseDto(barcode: String, dto: OpenFoodFactsResponseDto): BarcodeLookupResult {
        if (dto.status != 1 || dto.product == null) {
            return BarcodeLookupResult.NotFound(barcode)
        }
        val p = dto.product
        val resolvedName = p.productNameTr?.trim()?.takeIf { it.isNotBlank() }
            ?: p.productName?.trim()?.takeIf { it.isNotBlank() }
            ?: return BarcodeLookupResult.NotFound(barcode)
        val brand = p.brands?.split(",")?.firstOrNull()?.trim().orEmpty().take(80)
        val cat = mapOpenFoodFactsCategory(p.categoriesTags)
        val imageUrl = p.imageFrontSmallUrl?.trim().orEmpty().take(1000)
        val sizeNote = p.quantity?.trim().orEmpty()
        return BarcodeLookupResult.Found(
            barcode = barcode,
            productName = resolvedName.take(120),
            brand = brand,
            suggestedCategory = cat,
            imageUrl = imageUrl,
            packageSizeNote = sizeNote
        )
    }
}

interface BarcodeLookupPort {
    suspend fun lookupBarcode(rawBarcode: String): BarcodeLookupResult
}

class BarcodeProductLookupService(
    private val api: OpenFoodFactsApi = defaultApi()
) : BarcodeLookupPort {
    override suspend fun lookupBarcode(rawBarcode: String): BarcodeLookupResult {
        val normalized = BarcodeUtils.normalizeScannedBarcode(rawBarcode)
        if (normalized.isEmpty()) return BarcodeLookupResult.NotFound("")
        return try {
            val dto = api.getProduct(normalized)
            BarcodeUtils.parseDto(normalized, dto)
        } catch (e: Exception) {
            BarcodeLookupResult.Error(
                barcode = normalized,
                message = "Ürün veritabanına ulaşılamadı. Barkod numarası korundu, bilgileri elle girebilirsiniz."
            )
        }
    }

    companion object {
        private fun defaultApi(): OpenFoodFactsApi {
            val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
            val client = OkHttpClient.Builder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(8, TimeUnit.SECONDS)
                .build()
            return Retrofit.Builder()
                .baseUrl("https://world.openfoodfacts.org/")
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(OpenFoodFactsApi::class.java)
        }
    }
}
