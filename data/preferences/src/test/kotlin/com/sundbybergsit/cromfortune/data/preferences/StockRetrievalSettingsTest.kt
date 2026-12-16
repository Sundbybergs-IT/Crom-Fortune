package com.sundbybergsit.cromfortune.data.preferences

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.DayOfWeek

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Config.OLDEST_SDK])
class StockRetrievalSettingsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    @Before fun clearSettings() { StockRetrievalSettings(context).clear(context) }
    @Test fun `refresh interval defaults to one hour`() = assertEquals(
        StockRetrievalSettings.RefreshInterval.ONE_HOUR, StockRetrievalSettings(
            context
        ).timeInterval.value.refreshInterval)
    @Test fun `selected refresh interval is persisted`() {
        StockRetrievalSettings(context).set(8, 0, 17, 0, listOf(DayOfWeek.MONDAY), StockRetrievalSettings.RefreshInterval.THREE_HOURS)
        assertEquals(StockRetrievalSettings.RefreshInterval.THREE_HOURS, StockRetrievalSettings(context).timeInterval.value.refreshInterval)
    }
}
