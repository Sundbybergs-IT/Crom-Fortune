package com.sundbybergsit.cromfortune.data.portfolio.stocks

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sundbybergsit.cromfortune.domain.AssetCatalog
import com.sundbybergsit.cromfortune.domain.StockOrder
import com.sundbybergsit.cromfortune.domain.currencies.CurrencyRate
import com.sundbybergsit.cromfortune.data.marketdata.currencies.CurrencyRateRepository
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.Currency

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Config.OLDEST_SDK])
class StockOrderTest {

    private val currency: Currency = Currency.getInstance("SEK")

    @Before
    fun setUp() {
        CurrencyRateRepository.addAll(setOf(CurrencyRate("SEK", 1.0)))
        ShadowLooper.runUiThreadTasks()
    }

    @Test
    fun `getAcquisitionValue - when buy a stock without commission fee - returns correct value`() {
        val acquisitionValue = StockOrder(
            "Buy", currency.toString(), 0L, AssetCatalog.stocks[0].symbol,
            100.099, 0.0, 1
        ).getAcquisitionValue(1.0)

        assertEquals(100.099, acquisitionValue, 0.0001)
    }

    @Test
    fun `getAcquisitionValue - when buy a stock with commission fee - returns correct value`() {
        val acquisitionValue = StockOrder(
            "Buy", currency.toString(), 0L, AssetCatalog.stocks[0].symbol,
            100.099, 10.0, 1
        ).getAcquisitionValue(1.0)

        assertEquals(110.099, acquisitionValue, 0.0001)
    }

    @Test
    fun `getAcquisitionValue - when sell a stock - returns correct value`() {
        val acquisitionValue = StockOrder(
            "Sell", currency.toString(), 0L, AssetCatalog.stocks[0].symbol,
            100.099, 10.0, 1
        ).getAcquisitionValue(1.0)

        assertEquals(0.0, acquisitionValue, 0.0001)
    }

    @Test
    fun `getTotalCost - for buy sell and dividend - returns positive total cost`() {
        val buyTotal = StockOrder(
            "Buy", currency.toString(), 0L, AssetCatalog.stocks[0].symbol,
            100.0, 10.0, 2
        ).getTotalCost(1.0)
        assertEquals(210.0, buyTotal, 0.0001)

        val sellTotal = StockOrder(
            "Sell", currency.toString(), 0L, AssetCatalog.stocks[0].symbol,
            100.0, 10.0, 2
        ).getTotalCost(1.0)
        assertEquals(210.0, sellTotal, 0.0001)

        val dividendTotal = StockOrder(
            "Dividend", currency.toString(), 0L, AssetCatalog.stocks[0].symbol,
            10.0, 0.0, 2
        ).getTotalCost(1.0)
        assertEquals(20.0, dividendTotal, 0.0001)
    }

}
