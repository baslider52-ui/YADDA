package com.example

import com.example.core.util.DateUtils
import com.example.data.model.ExpiryStatus
import com.example.data.model.SubscriptionFrequency
import com.example.data.model.WarrantyStatus
import com.example.data.remote.GitHubAssetDto
import com.example.data.remote.GitHubReleaseDto
import com.example.data.remote.GitHubUpdateService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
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
    fun `github release parser and version comparison detect newer versions`() {
        val dto = GitHubReleaseDto(
            tagName = "v1.2.0+5",
            body = "Yeni özellikler",
            publishedAt = "2026-12-05T10:00:00Z",
            assets = listOf(GitHubAssetDto(name = "app-release.apk", browserDownloadUrl = "https://example.com/app.apk", size = 12345L))
        )
        val parsed = GitHubUpdateService.parseRelease(dto)
        assertEquals("1.2.0", parsed.versionName)
        assertEquals(5, parsed.versionCode)
        assertTrue(GitHubUpdateService.isNewerVersion(parsed.versionName, parsed.versionCode, "1.0", 1))
        assertFalse(GitHubUpdateService.isNewerVersion("1.0", 1, "1.0", 1))
    }
}
