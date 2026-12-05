package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.util.ExportHelper
import com.example.data.model.ExpiryProduct
import com.example.data.model.SubscriptionItem
import com.example.data.model.WarrantyItem
import com.example.notifications.NotificationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app_name matches YADDA and notification channels initialize cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("YADDA", appName)

        val dbId = context.getString(R.string.firestore_database_id)
        assertTrue(dbId.isNotBlank())

        assertEquals("baslider52-ui/YADDA", com.example.core.brand.TamiraBrandConfig.defaultGithubRepo(context))
        assertEquals("baslider52-ui/YADDA", com.example.core.data.PreferencesStore(context).getFixedGithubRepo())

        val leftPath = com.example.ui.components.YaddaLogoGeometry.buildLeftContourAndUpperArch(1f, 1f)
        val centerPath = com.example.ui.components.YaddaLogoGeometry.buildLowerLeftDiagonalRightArch(1f, 1f)
        val rightPath = com.example.ui.components.YaddaLogoGeometry.buildRightOuterAndBottom(1f, 1f)
        val bevelPath = com.example.ui.components.YaddaLogoGeometry.buildBevelCutouts(1f, 1f)
        assertTrue(!leftPath.isEmpty)
        assertTrue(!centerPath.isEmpty)
        assertTrue(!rightPath.isEmpty)
        assertTrue(!bevelPath.isEmpty)

        NotificationHelper.createNotificationChannels(context)
    }

    @Test
    fun `json export contains warranties, subscriptions, and products`() {
        val json = ExportHelper.buildJsonExport(
            warranties = listOf(WarrantyItem(productName = "Laptop", brand = "Lenovo")),
            subscriptions = listOf(SubscriptionItem(name = "Spotify", amount = 59.99)),
            products = listOf(ExpiryProduct(name = "Süt", quantity = 2))
        )
        assertTrue(json.contains("Laptop"))
        assertTrue(json.contains("Spotify"))
        assertTrue(json.contains("Süt"))
    }
}
