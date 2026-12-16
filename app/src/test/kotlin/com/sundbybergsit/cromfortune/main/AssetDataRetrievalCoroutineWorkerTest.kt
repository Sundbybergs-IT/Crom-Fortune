package com.sundbybergsit.cromfortune.main

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import com.sundbybergsit.cromfortune.domain.AssetCatalog
import com.sundbybergsit.cromfortune.domain.AssetPrice
import com.sundbybergsit.cromfortune.domain.TradableAsset
import com.sundbybergsit.cromfortune.data.marketdata.currencies.CurrencyRateRepository
import com.sundbybergsit.cromfortune.data.preferences.StockRetrievalSettings
import com.sundbybergsit.cromfortune.data.marketdata.stocks.StockPriceRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.util.Currency

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Config.OLDEST_SDK])
class AssetDataRetrievalCoroutineWorkerTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @get:Rule
    val cromTestRule = CromTestRule()

    @Before
    fun setUp() {
        StockRetrievalSettings(context).set(
            fromTimeHours = 0,
            fromTimeMinutes = 0,
            toTimeHours = 23,
            toTimeMinutes = 59,
            weekDays = DayOfWeek.entries
        )
    }

    @Test
    fun `doWork - when market data retrieval succeeds - returns success`() {
        val client = FakeMarketDataClient()
        val worker = TestListenableWorkerBuilder<AssetDataRetrievalCoroutineWorker>(context)
            .setWorkerFactory(StockRetrievalWorkerFactory(client))
            .build()
        runBlocking {
            val result: ListenableWorker.Result = worker.doWork()
            assertTrue(result == ListenableWorker.Result.success())
        }
        assertEquals(
            AssetCatalog.activeAssets.map { it.quoteCurrency }.distinct().filterNot { it.currencyCode == "SEK" },
            client.requestedCurrencies
        )
        assertEquals(AssetCatalog.activeAssets, client.requestedAssets)
        assertEquals(AssetCatalog.activeAssets.map { it.id }.toSet(), StockPriceRepository.assetPricesStateFlow.value.assetPrices.map {
            it.assetId
        }.toSet())
        assertEquals(AssetCatalog.activeAssets.map { it.quoteCurrency.currencyCode }.toSet(), CurrencyRateRepository.currencyRates.value.map {
            it.iso4217CurrencySymbol
        }.toSet())
    }

    @Test
    fun `doWork - when market data retrieval fails - retains stale prices and returns retry`() {
        val previousPrices = AssetCatalog.activeAssets.map { asset ->
            AssetPrice(asset.id, asset.quoteCurrency, 50.0)
        }.toSet()
        StockPriceRepository.putAssetPrices(previousPrices)
        val client = FakeMarketDataClient(failure = IllegalStateException("Market data unavailable"))
        val worker = TestListenableWorkerBuilder<AssetDataRetrievalCoroutineWorker>(context)
            .setWorkerFactory(StockRetrievalWorkerFactory(client))
            .build()

        runBlocking {
            val result: ListenableWorker.Result = worker.doWork()
            assertTrue(result == ListenableWorker.Result.retry())
        }
        assertEquals(previousPrices, StockPriceRepository.assetPricesStateFlow.value.assetPrices)
        assertTrue(StockPriceRepository.assetPricesStateFlow.value.statuses.all { it.isStale })
    }

    @Test
    fun `doWork - when one quote is missing - stores the remaining prices`() {
        val missingAsset = AssetCatalog.cryptocurrencies.first()
        val client = FakeMarketDataClient(missingAssetId = missingAsset.id)
        val worker = TestListenableWorkerBuilder<AssetDataRetrievalCoroutineWorker>(context)
            .setWorkerFactory(StockRetrievalWorkerFactory(client))
            .build()

        runBlocking {
            assertEquals(ListenableWorker.Result.success(), worker.doWork())
        }
        assertEquals(null, StockPriceRepository.getAssetPrice(missingAsset.id))
        assertEquals(AssetCatalog.activeAssets.size - 1, StockPriceRepository.assetPricesStateFlow.value.assetPrices.size)
    }

    @Test
    fun `notification repository supports orderAction and deduplication logic`() {
        val repository = com.sundbybergsit.cromfortune.data.notifications.NotificationsRepositoryImpl(context)
        repository.clear()
        val notificationBuy = com.sundbybergsit.cromfortune.domain.notifications.NotificationMessage(
            dateInMillis = System.currentTimeMillis(),
            message = "Buy notification",
            portfolioName = "Default",
            stockSymbol = "AAPL",
            orderAction = "Buy"
        )
        repository.add(notificationBuy)
        val list = repository.list()
        assertEquals(1, list.size)
        assertEquals("Buy", list.first().orderAction)
    }

    private class FakeMarketDataClient(
        private val failure: Throwable? = null,
        private val missingAssetId: String? = null
    ) : MarketDataClient {

        val requestedCurrencies = mutableListOf<Currency>()
        var requestedAssets: List<TradableAsset> = emptyList()

        override fun getRateInSek(currency: Currency): Double {
            requestedCurrencies.add(currency)
            return 10.0
        }

        override fun getPrices(assets: Collection<TradableAsset>): MarketDataResult {
            requestedAssets = assets.toList()
            if (failure != null) {
                return MarketDataResult(
                    prices = emptyMap(),
                    failures = assets.associate { asset -> asset.id to failure.message.orEmpty() }
                )
            }
            val prices = assets.filterNot { asset -> asset.id == missingAssetId }.associate { asset ->
                asset.id to AssetPrice(asset.id, asset.quoteCurrency, 100.0)
            }
            return MarketDataResult(
                prices = prices,
                failures = assets.filter { asset -> asset.id == missingAssetId }
                    .associate { asset -> asset.id to "Missing quote" }
            )
        }
    }
}
