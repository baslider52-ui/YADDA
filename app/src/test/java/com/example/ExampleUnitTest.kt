package com.example

import com.example.core.util.DateUtils
import com.example.core.util.YaddaVersion
import com.example.data.ai.AiExtractionDraft
import com.example.data.ai.AiInputKind
import com.example.data.ai.AiRecordCategory
import com.example.data.ai.FieldConfidence
import com.example.data.ai.TurkishDocumentParser
import com.example.data.model.ExpiryProduct
import com.example.data.model.ExpiryStatus
import com.example.data.model.SubscriptionFrequency
import com.example.data.model.WarrantyItem
import com.example.data.model.WarrantyStatus
import com.example.data.remote.BarcodeLookupResult
import com.example.data.remote.BarcodeProductLookupService
import com.example.data.remote.BarcodeUtils
import com.example.data.remote.GitHubAssetDto
import com.example.data.remote.GitHubReleaseDto
import com.example.data.remote.GitHubUpdateService
import com.example.data.remote.OpenFoodFactsApi
import com.example.data.remote.OpenFoodFactsProductDto
import com.example.data.remote.OpenFoodFactsResponseDto
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.Calendar
import java.util.TimeZone

class ExampleUnitTest {
    private val istanbulTz = TimeZone.getTimeZone("Europe/Istanbul")

    @Test
    fun `warranty end date adds exact 24 months from Dec 5 2026 to Dec 5 2028`() {
        val startCal = Calendar.getInstance(istanbulTz).apply {
            set(2026, Calendar.DECEMBER, 5, 14, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endMillis = DateUtils.addMonthsToMillis(startCal.timeInMillis, 24)
        val endCal = Calendar.getInstance(istanbulTz).apply { timeInMillis = endMillis }

        assertEquals(2028, endCal.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, endCal.get(Calendar.MONTH))
        assertEquals(5, endCal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun `warranty status transitions correctly for active, 30d, 7d, and expired`() {
        val base = DateUtils.startOfTodayMillis(1796470000000L)
        assertEquals(WarrantyStatus.ACTIVE, DateUtils.warrantyStatus(DateUtils.addDaysToMillis(base, 45), base))
        assertEquals(WarrantyStatus.EXPIRING_30_DAYS, DateUtils.warrantyStatus(DateUtils.addDaysToMillis(base, 25), base))
        assertEquals(WarrantyStatus.EXPIRING_7_DAYS, DateUtils.warrantyStatus(DateUtils.addDaysToMillis(base, 5), base))
        assertEquals(WarrantyStatus.EXPIRED, DateUtils.warrantyStatus(DateUtils.addDaysToMillis(base, -1), base))
    }

    @Test
    fun `subscription frequency converts accurately to monthly and yearly costs`() {
        assertEquals(100.0, DateUtils.monthlyEquivalent(100.0, SubscriptionFrequency.MONTHLY, 30), 0.01)
        assertEquals(1200.0, DateUtils.yearlyEquivalent(100.0, SubscriptionFrequency.MONTHLY, 30), 0.01)

        assertEquals(100.0, DateUtils.monthlyEquivalent(300.0, SubscriptionFrequency.QUARTERLY, 30), 0.01)
        assertEquals(1200.0, DateUtils.yearlyEquivalent(300.0, SubscriptionFrequency.QUARTERLY, 30), 0.01)

        assertEquals(100.0, DateUtils.monthlyEquivalent(600.0, SubscriptionFrequency.SEMI_ANNUAL, 30), 0.01)
        assertEquals(1200.0, DateUtils.yearlyEquivalent(600.0, SubscriptionFrequency.SEMI_ANNUAL, 30), 0.01)

        assertEquals(100.0, DateUtils.monthlyEquivalent(1200.0, SubscriptionFrequency.YEARLY, 30), 0.01)
        assertEquals(1200.0, DateUtils.yearlyEquivalent(1200.0, SubscriptionFrequency.YEARLY, 30), 0.01)

        assertEquals(520.0, DateUtils.yearlyEquivalent(10.0, SubscriptionFrequency.WEEKLY, 7), 0.01)
    }

    @Test
    fun `expiry status detects expired, today, tomorrow, 3d, 7d, and normal`() {
        val base = DateUtils.startOfTodayMillis(1796470000000L)
        assertEquals(ExpiryStatus.EXPIRED, DateUtils.expiryStatus(DateUtils.addDaysToMillis(base, -2), false, base))
        assertEquals(ExpiryStatus.EXPIRES_TODAY, DateUtils.expiryStatus(base, false, base))
        assertEquals(ExpiryStatus.EXPIRES_TOMORROW, DateUtils.expiryStatus(DateUtils.addDaysToMillis(base, 1), false, base))
        assertEquals(ExpiryStatus.EXPIRING_3_DAYS, DateUtils.expiryStatus(DateUtils.addDaysToMillis(base, 3), false, base))
        assertEquals(ExpiryStatus.EXPIRING_7_DAYS, DateUtils.expiryStatus(DateUtils.addDaysToMillis(base, 6), false, base))
        assertEquals(ExpiryStatus.NORMAL, DateUtils.expiryStatus(DateUtils.addDaysToMillis(base, 20), false, base))
        assertEquals(ExpiryStatus.CONSUMED, DateUtils.expiryStatus(DateUtils.addDaysToMillis(base, -5), true, base))
    }

    @Test
    fun `github release parser and numeric comparison use v dot MAJOR MINOR PATCH format`() {
        val dto = GitHubReleaseDto(
            tagName = "v.1.2.0",
            body = "Yeni özellikler",
            publishedAt = "2026-12-05T10:00:00Z",
            assets = listOf(GitHubAssetDto(name = "YADDA-v.1.2.0.apk", browserDownloadUrl = "https://example.com/YADDA-v.1.2.0.apk", size = 12345L))
        )
        val parsed = GitHubUpdateService.parseRelease(dto)
        assertEquals("v.1.2.0", parsed.versionName)
        assertEquals(27, parsed.versionCode)
        assertTrue(GitHubUpdateService.isNewerVersion(parsed.versionName, parsed.versionCode, "v.1.0.0", 1))
        assertFalse(GitHubUpdateService.isNewerVersion("v.1.0.0", 1, "v.1.0.0", 1))
        assertTrue(GitHubUpdateService.isNewerVersion("v.1.0.10", 0, "v.1.0.2", 0))
        assertTrue(GitHubUpdateService.isNewerVersion("v.2.0.0", 0, "v.1.3.12", 0))
    }

    @Test
    fun `yadda version transitions follow exact PATCH 0-12 and MINOR 0-3 rules`() {
        val transitions = listOf(
            "v.1.0.2" to "v.1.0.3",
            "v.1.0.11" to "v.1.0.12",
            "v.1.0.12" to "v.1.1.0",
            "v.1.1.12" to "v.1.2.0",
            "v.1.2.12" to "v.1.3.0",
            "v.1.3.11" to "v.1.3.12",
            "v.1.3.12" to "v.2.0.0",
            "v.2.0.12" to "v.2.1.0",
            "v.2.3.12" to "v.3.0.0"
        )
        for ((current, expected) in transitions) {
            assertEquals(expected, YaddaVersion.nextTag(current))
        }
        assertEquals(3, YaddaVersion.parseStrict("v.1.0.2")!!.toVersionCode())
        assertEquals(4, YaddaVersion.parseStrict("v.1.0.3")!!.toVersionCode())
        assertEquals(52, YaddaVersion.parseStrict("v.1.3.12")!!.toVersionCode())
        assertEquals(53, YaddaVersion.parseStrict("v.2.0.0")!!.toVersionCode())
    }

    @Test
    fun `yadda version starts at v_1_0_0 uses numeric order and never duplicates`() {
        assertEquals("v.1.0.0", YaddaVersion.nextReleaseVersion(emptyList()).format())
        assertEquals("v.1.0.0", YaddaVersion.nextReleaseVersion(listOf("v1.0.0", "1.0.0", "latest-build")).format())
        assertEquals("v.1.0.11", YaddaVersion.nextReleaseVersion(listOf("v.1.0.2", "v.1.0.10", "v.1.0.9")).format())

        val generated = linkedSetOf<String>()
        val codes = linkedSetOf<Int>()
        repeat(200) {
            val next = YaddaVersion.nextReleaseVersion(generated)
            val formatted = next.format()
            assertFalse("Duplicate tag $formatted", formatted in generated)
            assertFalse("Duplicate versionCode ${next.toVersionCode()}", next.toVersionCode() in codes)
            assertTrue("Invalid minor ${next.minor}", next.minor in 0..3)
            assertTrue("Invalid patch ${next.patch}", next.patch in 0..12)
            assertTrue("Invalid prefix in $formatted", formatted.startsWith("v."))
            generated.add(formatted)
            codes.add(next.toVersionCode())
        }
        assertTrue("v.1.3.12" in generated)
        assertTrue("v.2.0.0" in generated)
        assertTrue("v.3.0.0" in generated)
    }

    // --- AI DOCUMENT PARSING, TURKISH LOCALE & NON-FABRICATION TESTS ---

    @Test
    fun `turkish DD_MM_YYYY date parses as May 12 not Dec 5 and missing year never fabricates`() {
        val dotDate = TurkishDocumentParser.parseTurkishDateToMillis("12.05.2027")
        assertEquals(FieldConfidence.HIGH, dotDate.confidence)
        assertFalse(dotDate.isYearMissing)
        val cal = Calendar.getInstance(istanbulTz).apply { timeInMillis = dotDate.millis }
        assertEquals(2027, cal.get(Calendar.YEAR))
        assertEquals(Calendar.MAY, cal.get(Calendar.MONTH))
        assertEquals(12, cal.get(Calendar.DAY_OF_MONTH))

        val turkishTextDate = TurkishDocumentParser.parseTurkishDateToMillis("5 Aralık 2026")
        assertEquals(FieldConfidence.HIGH, turkishTextDate.confidence)
        val textCal = Calendar.getInstance(istanbulTz).apply { timeInMillis = turkishTextDate.millis }
        assertEquals(2026, textCal.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, textCal.get(Calendar.MONTH))
        assertEquals(5, textCal.get(Calendar.DAY_OF_MONTH))

        val missingYear = TurkishDocumentParser.parseTurkishDateToMillis("15 Ocak")
        assertEquals(0L, missingYear.millis)
        assertTrue(missingYear.isYearMissing)
        assertEquals(FieldConfidence.LOW, missingYear.confidence)
    }

    @Test
    fun `ai warranty extraction leaves missing warrantyMonths null and marks calculated end date`() {
        val noDurationJson = """
            {
              "category": "WARRANTY",
              "categoryConfidence": "HIGH",
              "categoryReason": "Elektronik ürün faturası",
              "warranty": {
                "productName": "Dyson V15 Detect",
                "productNameConfidence": "HIGH",
                "brand": "Dyson",
                "model": "V15-SV47",
                "category": "Ev Aletleri",
                "storeName": "Teknosa",
                "purchaseDate": "12.05.2026",
                "invoiceNumber": "INV-2026-8812",
                "price": 24999.90,
                "currency": "TRY"
              }
            }
        """.trimIndent()

        val draftNoDuration = TurkishDocumentParser.parseStructuredAiJson(
            jsonString = noDurationJson,
            sourceKind = AiInputKind.PDF
        )
        assertEquals(AiRecordCategory.WARRANTY, draftNoDuration.detectedCategory)
        assertEquals("Dyson V15 Detect", draftNoDuration.productName)
        assertEquals("V15-SV47", draftNoDuration.model)
        assertEquals("INV-2026-8812", draftNoDuration.invoiceNumber)
        assertEquals(24999.90, draftNoDuration.price ?: 0.0, 0.01)
        assertNull(draftNoDuration.warrantyMonths)
        assertEquals(0L, draftNoDuration.warrantyEndDateMillis)
        assertEquals(FieldConfidence.MISSING, draftNoDuration.fieldMeta["w_warrantyMonths"]?.confidence)
        assertTrue(draftNoDuration.warnings.any { it.contains("Garanti süresi") })

        val calculatedDurationJson = """
            {
              "category": "WARRANTY",
              "categoryConfidence": "HIGH",
              "categoryReason": "Garanti süresi belirtilmiş fatura",
              "warranty": {
                "productName": "MacBook Air",
                "brand": "Apple",
                "purchaseDate": "12.05.2026",
                "warrantyMonths": 24
              }
            }
        """.trimIndent()
        val draftCalculated = TurkishDocumentParser.parseStructuredAiJson(
            jsonString = calculatedDurationJson,
            sourceKind = AiInputKind.PHOTO
        )
        assertEquals(24, draftCalculated.warrantyMonths)
        assertTrue(draftCalculated.warrantyEndCalculated)
        assertTrue(draftCalculated.warrantyEndDateMillis > draftCalculated.purchaseDateMillis)
        assertTrue(draftCalculated.fieldMeta["w_warrantyEndDate"]?.isCalculated == true)
    }

    @Test
    fun `subscription extraction preserves missing frequency or year and scrubs card PAN and CVV`() {
        val json = """
            {
              "category": "SUBSCRIPTION",
              "categoryConfidence": "HIGH",
              "categoryReason": "Abonelik yenileme bildirimi",
              "subscription": {
                "name": "Spotify",
                "provider": "Spotify AB",
                "planName": "Premium",
                "amount": "99,99 TL",
                "currency": "TL",
                "frequency": "UNKNOWN",
                "nextPaymentDate": "15 Ocak",
                "paymentMethodLabel": "Visa 4543 1234 5678 9012 CVV: 999",
                "notes": "Kart No: 4543 1234 5678 9012 CVV: 999 şifre: abc"
              }
            }
        """.trimIndent()

        val draft = TurkishDocumentParser.parseStructuredAiJson(json, AiInputKind.TEXT)
        assertEquals(AiRecordCategory.SUBSCRIPTION, draft.detectedCategory)
        assertEquals("Spotify", draft.subName)
        assertEquals("Premium", draft.planName)
        assertEquals(99.99, draft.subAmount ?: 0.0, 0.01)
        assertNull(draft.subFrequency)
        assertEquals(0L, draft.nextPaymentDateMillis)
        assertEquals(FieldConfidence.LOW, draft.fieldMeta["s_nextPaymentDate"]?.confidence)
        assertEquals(FieldConfidence.MISSING, draft.fieldMeta["s_frequency"]?.confidence)
        assertFalse(draft.paymentMethodLabel.contains("4543"))
        assertFalse(draft.paymentMethodLabel.contains("999"))
        assertFalse(draft.subNotes.contains("4543"))
        assertFalse(draft.subNotes.contains("999"))
        assertEquals("Kredi Kartı", TurkishDocumentParser.normalizePaymentMethodLabel("Kredi Kartı"))
        assertTrue(draft.warnings.any { it.contains("yılı") })
        assertTrue(draft.warnings.any { it.contains("sıklığı") })
    }

    @Test
    fun `blurry expiry date lowers confidence and unknown category can be switched cleanly`() {
        val blurryJson = """
            {
              "category": "UNKNOWN",
              "categoryConfidence": "LOW",
              "categoryReason": "Etiket bulanık",
              "expiry": {
                "name": "Pınar Süt",
                "brand": "Pınar",
                "category": "İçecek",
                "expiryDate": "12.05.2027",
                "expiryDateUncertain": true,
                "lotNumber": "L-402"
              }
            }
        """.trimIndent()

        val draft = TurkishDocumentParser.parseStructuredAiJson(blurryJson, AiInputKind.PHOTO)
        assertEquals(AiRecordCategory.UNKNOWN, draft.detectedCategory)
        assertEquals(FieldConfidence.LOW, draft.fieldMeta["e_expiryDate"]?.confidence)

        val switched: AiExtractionDraft = TurkishDocumentParser.switchCategory(draft, AiRecordCategory.EXPIRY)
        assertEquals(AiRecordCategory.EXPIRY, switched.detectedCategory)
        assertTrue(switched.warnings.any { it.contains("Son kullanma tarihi") })
    }

    // --- BARCODE NORMALIZATION, CHECKSUM, LOOKUP & DUPLICATE TESTS ---

    @Test
    fun `barcode utilities normalize codes validate EAN13 and detect duplicates`() {
        assertEquals("8690504012345", BarcodeUtils.normalizeScannedBarcode(" 8690 5040 12345 "))
        assertEquals("8690504012345", BarcodeUtils.normalizeScannedBarcode("https://urun.example.com/p/8690504012345?src=qr"))
        assertTrue(BarcodeUtils.isValidEan13("4006381333931"))
        assertFalse(BarcodeUtils.isValidEan13("4006381333930"))

        val dupes = BarcodeUtils.findDuplicates(
            barcode = "8690504012345",
            warranties = listOf(
                WarrantyItem(id = "w1", productName = "Kahve Makinesi", barcode = "8690504012345"),
                WarrantyItem(id = "w2", productName = "Diğer", serialNumber = "SN-99")
            ),
            products = listOf(
                ExpiryProduct(id = "p1", name = "Süt", barcode = "8690504012345")
            )
        )
        assertTrue(dupes.hasDuplicate)
        assertEquals(2, dupes.totalCount)
        assertEquals(1, dupes.matchingWarranties.size)
        assertEquals(1, dupes.matchingProducts.size)
    }

    @Test
    fun `barcode lookup service handles found, not found, and network error gracefully`() = runTest {
        val foundApi = object : OpenFoodFactsApi {
            override suspend fun getProduct(barcode: String, fields: String, userAgent: String) =
                OpenFoodFactsResponseDto(
                    status = 1,
                    code = barcode,
                    product = OpenFoodFactsProductDto(
                        productName = "Milk",
                        productNameTr = "Organik Süt",
                        brands = "Sütaş, DairyCo",
                        quantity = "1 L",
                        categoriesTags = listOf("en:beverages", "en:milks"),
                        imageFrontSmallUrl = "https://img.example.com/milk.jpg"
                    )
                )
        }
        val found = BarcodeProductLookupService(foundApi).lookupBarcode("8690504012345")
        assertTrue(found is BarcodeLookupResult.Found)
        found as BarcodeLookupResult.Found
        assertEquals("Organik Süt", found.productName)
        assertEquals("Sütaş", found.brand)
        assertEquals("İçecek", found.suggestedCategory)

        val notFoundApi = object : OpenFoodFactsApi {
            override suspend fun getProduct(barcode: String, fields: String, userAgent: String) =
                OpenFoodFactsResponseDto(status = 0, code = barcode, product = null)
        }
        val notFound = BarcodeProductLookupService(notFoundApi).lookupBarcode("1234567890123")
        assertEquals(BarcodeLookupResult.NotFound("1234567890123"), notFound)

        val errorApi = object : OpenFoodFactsApi {
            override suspend fun getProduct(barcode: String, fields: String, userAgent: String): OpenFoodFactsResponseDto {
                throw IOException("timeout")
            }
        }
        val err = BarcodeProductLookupService(errorApi).lookupBarcode("1234567890123")
        assertTrue(err is BarcodeLookupResult.Error)
        assertEquals("1234567890123", (err as BarcodeLookupResult.Error).barcode)
    }
}
