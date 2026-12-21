package com.sundbybergsit.cromfortune.feature.home

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sundbybergsit.cromfortune.algorithm.api.Recommendation
import com.sundbybergsit.cromfortune.algorithm.api.RecommendationAlgorithm
import com.sundbybergsit.cromfortune.algorithm.core.BuyStockCommand
import com.sundbybergsit.cromfortune.algorithm.cromfortunev1.CromFortuneV1RecommendationAlgorithm
import com.sundbybergsit.cromfortune.domain.AssetCatalog
import com.sundbybergsit.cromfortune.domain.AssetType
import com.sundbybergsit.cromfortune.domain.StockEvent
import com.sundbybergsit.cromfortune.domain.StockOrder
import com.sundbybergsit.cromfortune.domain.StockOrderAggregate
import com.sundbybergsit.cromfortune.domain.StockPrice
import com.sundbybergsit.cromfortune.domain.StockSplit
import com.sundbybergsit.cromfortune.domain.notifications.NotificationMessage
import com.sundbybergsit.cromfortune.data.portfolio.screen.SimulatedCashWallet
import com.sundbybergsit.cromfortune.data.portfolio.screen.applyNotificationForRecommendedEvent
import com.sundbybergsit.cromfortune.data.portfolio.screen.applyStockOrderForRecommendedEvent
import junit.framework.TestCase.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.util.Currency
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Config.OLDEST_SDK])
class StockOrderAggregateExtensionsKtTest {

    @Test
    fun `notification decision cannot add cash to Crom wallet`() {
        val aggregate = aggregateWithOneShare()
        val notification = notification(price = 80.0)

        val event = aggregate.applyNotificationForRecommendedEvent(
            notification = notification,
            existingEvents = aggregate.events,
            recommendationAlgorithm = AlwaysBuyAlgorithm(),
            cromCashWallet = SimulatedCashWallet()
        )

        assertNull(event)
    }

    @Test
    fun `notification decision buys using existing Crom cash`() {
        val aggregate = aggregateWithOneShare()
        val notification = notification(price = 80.0)
        val wallet = SimulatedCashWallet(BigDecimal("200"))

        val event = aggregate.applyNotificationForRecommendedEvent(
            notification = notification,
            existingEvents = aggregate.events,
            recommendationAlgorithm = AlwaysBuyAlgorithm(),
            cromCashWallet = wallet
        )

        assertNotNull(event)
        assertEquals("Buy", event.stockOrder?.orderAction)
        assertEquals(0, BigDecimal("81").compareTo(wallet.creditSek))
    }

    @Test
    fun `applyStockOrderForRecommendedEvent - after reverse split - returns no new event`() {
        val ticker = AssetCatalog.stocks[0].symbol
        val stockOrderAggregate = StockOrderAggregate(
            rateInSek = 1.0,
            displayName = "",
            stockSymbol = ticker,
            currency = Currency.getInstance(AssetCatalog.stocks[0].quoteCurrency.currencyCode)
        )
        val stockEvent1 = newBuyStockEvent(
            dateInMillis = 0L,
            ticker = ticker,
            price = 0.80,
            quantity = 1500
        )
        val stockEvent2 = StockSplit(
            reverse = true,
            dateInMillis = 20000L,
            name = ticker,
            quantity = 8
        ).toStockEvent()
        stockOrderAggregate.aggregate(stockEvent1)
        stockOrderAggregate.aggregate(stockEvent2)
        val newStockEvent = stockOrderAggregate.applyStockOrderForRecommendedEvent(
            eventToConsider = newSellStockEvent(
                dateInMillis = 300000L,
                ticker = ticker,
                price = 2.20
            ),
            existingEvents = listOf(stockEvent1, stockEvent2),
            recommendationAlgorithm = CromFortuneV1RecommendationAlgorithm(),
            cromCashWallet = SimulatedCashWallet(),
            userSimulatedCashWallet = SimulatedCashWallet()
        )

        assertNull(newStockEvent)
    }

    private fun newSellStockEvent(
        dateInMillis: Long,
        ticker: String = AssetCatalog.stocks[0].symbol,
        price: Double = 1.0
    ): StockEvent {
        return StockOrder(
            "Sell",
            "SEK",
            dateInMillis,
            ticker,
            price,
            0.0,
            1
        ).toStockEvent()
    }

    private fun newBuyStockEvent(
        dateInMillis: Long,
        ticker: String = AssetCatalog.stocks[0].symbol,
        price: Double = 1.0,
        quantity: Int = 1,
    ): StockEvent {
        return StockOrder(
            "Buy",
            "SEK",
            dateInMillis,
            ticker,
            price,
            0.0,
            quantity
        ).toStockEvent()
    }

    private fun aggregateWithOneShare(): StockOrderAggregate {
        val ticker = AssetCatalog.stocks[0].symbol
        return StockOrderAggregate(1.0, ticker, ticker, Currency.getInstance("SEK")).also {
            it.aggregate(newBuyStockEvent(0L, ticker, price = 100.0))
        }
    }

    private fun notification(price: Double) = NotificationMessage(
        dateInMillis = 10L,
        message = "recommendation",
        portfolioName = "Default",
        stockSymbol = AssetCatalog.stocks[0].symbol,
        currencyCode = "SEK",
        pricePerStock = price
    )

    private class AlwaysBuyAlgorithm : RecommendationAlgorithm() {
        override val supportedAssetTypes = setOf(AssetType.STOCK)

        override fun getRecommendation(
            stockPrice: StockPrice,
            currencyRateInSek: Double,
            commissionFee: Double,
            stockEvents: Collection<StockEvent>,
            timeInMillis: Long
        ) = Recommendation(
            BuyStockCommand(timeInMillis, stockPrice.currency, stockPrice.stockSymbol, stockPrice.price, 1, commissionFee)
        )
    }

    @Test
    fun `applyStockOrderForRecommendedEvent with Dividend credits user and Crom wallets`() {
        val aggregate = aggregateWithOneShare()
        val ticker = AssetCatalog.stocks[0].symbol
        val dividendEvent = StockOrder(
            "Dividend",
            "SEK",
            100L,
            ticker,
            5.0,
            0.0,
            1
        ).toStockEvent()
        val userWallet = SimulatedCashWallet()
        val cromWallet = SimulatedCashWallet()

        val result = aggregate.applyStockOrderForRecommendedEvent(
            eventToConsider = dividendEvent,
            existingEvents = aggregate.events,
            recommendationAlgorithm = AlwaysBuyAlgorithm(),
            cromCashWallet = cromWallet,
            userSimulatedCashWallet = userWallet
        )

        assertNotNull(result)
        assertEquals("Dividend", result.stockOrder?.orderAction)
        assertEquals(0, BigDecimal("5.0").compareTo(userWallet.creditSek))
        assertEquals(0, BigDecimal("5.0").compareTo(cromWallet.creditSek))
    }

    @Test
    fun `applyStockOrderForRecommendedEvent with Dividend when Crom owns zero shares returns null and does not credit Crom wallet`() {
        val aggregate = StockOrderAggregate(1.0, "Test", AssetCatalog.stocks[0].symbol, Currency.getInstance("SEK"))
        val ticker = AssetCatalog.stocks[0].symbol
        val dividendEvent = StockOrder(
            "Dividend",
            "SEK",
            100L,
            ticker,
            5.0,
            0.0,
            1
        ).toStockEvent()
        val userWallet = SimulatedCashWallet()
        val cromWallet = SimulatedCashWallet()

        val result = aggregate.applyStockOrderForRecommendedEvent(
            eventToConsider = dividendEvent,
            existingEvents = aggregate.events,
            recommendationAlgorithm = AlwaysBuyAlgorithm(),
            cromCashWallet = cromWallet,
            userSimulatedCashWallet = userWallet
        )

        assertNull(result)
        assertEquals(0, BigDecimal("5.0").compareTo(userWallet.creditSek))
        assertEquals(0, BigDecimal.ZERO.compareTo(cromWallet.creditSek))
    }

    @Test
    fun `applyStockOrderForRecommendedEvent with Sell at zero price when Crom owns shares returns bankruptcy Sell event`() {
        val aggregate = aggregateWithOneShare()
        val ticker = AssetCatalog.stocks[0].symbol
        val bankruptcyEvent = StockOrder(
            "Sell",
            "SEK",
            200L,
            ticker,
            0.0,
            0.0,
            10
        ).toStockEvent()
        val userWallet = SimulatedCashWallet()
        val cromWallet = SimulatedCashWallet()

        val result = aggregate.applyStockOrderForRecommendedEvent(
            eventToConsider = bankruptcyEvent,
            existingEvents = aggregate.events,
            recommendationAlgorithm = AlwaysBuyAlgorithm(),
            cromCashWallet = cromWallet,
            userSimulatedCashWallet = userWallet
        )

        assertNotNull(result)
        assertEquals("Sell", result.stockOrder?.orderAction)
        assertEquals(0, BigDecimal.ONE.compareTo(result.stockOrder?.quantity))
        assertEquals(0.0, result.stockOrder?.pricePerStock ?: -1.0, 0.0001)
    }

}


