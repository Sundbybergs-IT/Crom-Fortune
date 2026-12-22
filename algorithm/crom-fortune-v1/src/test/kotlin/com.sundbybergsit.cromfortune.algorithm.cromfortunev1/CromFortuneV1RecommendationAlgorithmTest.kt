package com.sundbybergsit.cromfortune.algorithm.cromfortunev1

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sundbybergsit.cromfortune.algorithm.api.Recommendation
import com.sundbybergsit.cromfortune.algorithm.core.BuyStockCommand
import com.sundbybergsit.cromfortune.algorithm.core.SellStockCommand
import com.sundbybergsit.cromfortune.domain.AssetType
import com.sundbybergsit.cromfortune.domain.StockOrder
import com.sundbybergsit.cromfortune.domain.StockPrice
import com.sundbybergsit.cromfortune.domain.StockSplit
import com.sundbybergsit.cromfortune.domain.currencies.CurrencyRate
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.Currency
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val DOMESTIC_STOCK_NAME = "Aktie med normal valutakurs"
private const val FOREIGN_EXCHANGE_10X_SEK_STOCK_NAME = "Aktie med annan valutakurs"

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Config.OLDEST_SDK])
class CromFortuneV1RecommendationAlgorithmTest {

    @Test
    fun `crypto events are supported by the algorithm`() {
        val cryptoEvent = StockOrder(
            orderAction = "Buy",
            currency = "USD",
            dateInMillis = 1L,
            name = "BTC",
            pricePerStock = 60_000.0,
            quantity = java.math.BigDecimal("0.001"),
            assetId = "crypto:BTC",
            assetType = AssetType.CRYPTO
        ).toStockEvent()

        assertEquals(setOf(AssetType.STOCK, AssetType.CRYPTO), algorithm.supportedAssetTypes)
        assertTrue(algorithm.supports(cryptoEvent.stockOrder!!.assetType))
        algorithm.getRecommendation(
            StockPrice("BTC", Currency.getInstance("USD"), 61_000.0),
            10.0,
            39.0,
            setOf(cryptoEvent),
            2L
        )
    }

    private lateinit var algorithm: CromFortuneV1RecommendationAlgorithm

    private val currencyRateApi = StubbedCurrencyRateApi()
    private val stockOrderApi = StubbedStockOrderApi()

    @get:Rule
    val coroutineScopeTestRule = CoroutineScopeTestRule()

    @Before
    fun setUp() {
        currencyRateApi.addAll(
            setOf(
                CurrencyRate("SEK", 1.0),
                CurrencyRate("NOK", 10.0)
            )
        )
        ShadowLooper.runUiThreadTasks()
        algorithm = CromFortuneV1RecommendationAlgorithm()
    }

    @Test
    fun `getRecommendation - when stock price increased significantly since last buy-sell but still above current buy - returns null`() =
        runBlocking {
            val currency = Currency.getInstance("SEK")
            val oldOrder1 = StockOrder(
                "Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME,
                1.0, 39.0, 100000
            )
            val oldOrder2 = StockOrder(
                "Sell", currency.toString(), 1L, DOMESTIC_STOCK_NAME,
                1.0, 39.0, 100000
            )
            val oldOrder3 = StockOrder(
                "Buy", currency.toString(), 2L, DOMESTIC_STOCK_NAME,
                5.0, 39.0, 100000
            )
            stockOrderApi.putAll(DOMESTIC_STOCK_NAME, setOf(oldOrder1, oldOrder2, oldOrder3))
            val currentPrice = 4.5

            val recommendation: Recommendation? = algorithm.getRecommendation(
                StockPrice(
                    DOMESTIC_STOCK_NAME, currency,
                    currentPrice
                ), 1.0, 39.0, setOf(oldOrder1.toStockEvent(), oldOrder2.toStockEvent(), oldOrder3.toStockEvent()),
                TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS,
                    TimeUnit.DAYS
                )
            )

            assertNull(recommendation)
        }

    @Test
    fun `getRecommendation - bug 37 sample - returns null`() =
        runBlocking {
            val currency = Currency.getInstance("SEK")
            val oldOrder1 = StockOrder(
                "Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME,
                0.9039, 39.0, 1000
            )
            val oldOrder2 = StockOrder(
                "Buy", currency.toString(), 10000L, DOMESTIC_STOCK_NAME,
                0.55, 39.0, 196
            )
            val oldOrder3 = StockSplit(reverse = true, dateInMillis = 20000L, DOMESTIC_STOCK_NAME, 8)

            val recommendation: Recommendation? = algorithm.getRecommendation(
                StockPrice(
                    stockSymbol = DOMESTIC_STOCK_NAME, currency = currency, price = 2.20
                ), 1.0, 39.0, setOf(oldOrder1.toStockEvent(), oldOrder2.toStockEvent(), oldOrder3.toStockEvent()),
                2 * TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS,
                    TimeUnit.DAYS
                )
            )

            assertNotNull(recommendation)
            assertTrue(recommendation!!.command is BuyStockCommand)
        }

    @Test
    fun `getRecommendation - bug 39 sample - returns null`() =
        runBlocking {
            val currency = Currency.getInstance("SEK")
            val oldOrder1 = StockOrder(
                "Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME,
                193.35, 39.0, 3
            )
            val oldOrder2 = StockOrder(
                "Buy", currency.toString(), 1L, DOMESTIC_STOCK_NAME,
                182.95, 39.0, 25
            )
            val oldOrder3 = StockSplit(reverse = false, dateInMillis = 2L, DOMESTIC_STOCK_NAME, 2)
            val oldOrder4 = StockOrder(
                "Buy", currency.toString(), 3L, DOMESTIC_STOCK_NAME,
                82.39, 5.0, 24
            )
            val oldOrder5 = StockOrder(
                "Buy", currency.toString(), 4L, DOMESTIC_STOCK_NAME,
                87.37, 5.0, 22
            )

            val recommendation: Recommendation? = algorithm.getRecommendation(
                StockPrice(
                    stockSymbol = DOMESTIC_STOCK_NAME, currency = currency, price = 86.99
                ), 1.0, 39.0, setOf(
                    oldOrder1.toStockEvent(), oldOrder2.toStockEvent(),
                    oldOrder3.toStockEvent(), oldOrder4.toStockEvent(), oldOrder5.toStockEvent()
                ),
                2 * TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS,
                    TimeUnit.DAYS
                )
            )

            assertNull(recommendation)
        }

    @Test
    fun `getRecommendation - after huge stock split and price back to before split - returns sell recommendation of max 1000 SEK`() =
        runBlocking {
            val currency = Currency.getInstance("SEK")
            val oldOrder1 = StockOrder(
                "Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME,
                1.0, 39.0, 10
            )
            val oldSplit = StockSplit(
                reverse = false, 1L, DOMESTIC_STOCK_NAME,
                1000000
            )
            stockOrderApi.putAll(DOMESTIC_STOCK_NAME, setOf(oldOrder1))
            val currentPrice = 100.0

            val recommendation: Recommendation? = algorithm.getRecommendation(
                StockPrice(
                    DOMESTIC_STOCK_NAME, currency,
                    currentPrice
                ), 1.0, 39.0, setOf(oldOrder1.toStockEvent(), oldSplit.toStockEvent()),
                TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS,
                    TimeUnit.DAYS
                )
            )

            assertNotNull(recommendation)
            assertTrue(recommendation!!.command is SellStockCommand)
            val sellStockCommand = recommendation.command as SellStockCommand
            assertTrue(sellStockCommand.quantity * sellStockCommand.pricePerStock <= CromFortuneV1RecommendationAlgorithm.MAX_PURCHASE_ORDER_IN_SEK)
        }

    @Test
    fun `getRecommendation - after huge reverse stock split and price increased by smaller factor - returns null`() =
        runBlocking {
            val currency = Currency.getInstance("SEK")
            val oldOrder1 = StockOrder(
                "Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME,
                1.0, 39.0, 10000
            )
            val oldSplit = StockSplit(
                reverse = true, 1L, DOMESTIC_STOCK_NAME,
                500
            )
            stockOrderApi.putAll(DOMESTIC_STOCK_NAME, setOf(oldOrder1))
            val currentPrice = 100.0

            val recommendation: Recommendation? = algorithm.getRecommendation(
                StockPrice(
                    DOMESTIC_STOCK_NAME, currency,
                    currentPrice
                ), 10.0, 39.0, setOf(oldOrder1.toStockEvent(), oldSplit.toStockEvent()),
                TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS,
                    TimeUnit.DAYS
                )
            )

            assertNotNull(recommendation)
            assertTrue(recommendation!!.command is BuyStockCommand)
        }

    @Test
    fun `getRecommendation - when stock price increased significantly - returns sell recommendation of max 1000 SEK`() =
        runBlocking {
            val currency = Currency.getInstance("SEK")
            val oldOrder1 = StockOrder(
                "Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME,
                1.0, 39.0, 100000
            )
            stockOrderApi.putAll(DOMESTIC_STOCK_NAME, setOf(oldOrder1))
            val currentPrice = 100.0

            val recommendation: Recommendation? = algorithm.getRecommendation(
                StockPrice(
                    DOMESTIC_STOCK_NAME, currency,
                    currentPrice
                ), 1.0, 39.0, setOf(oldOrder1.toStockEvent()),
                TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS,
                    TimeUnit.DAYS
                )
            )

            assertNotNull(recommendation)
            assertTrue(recommendation!!.command is SellStockCommand)
            val sellStockCommand = recommendation.command as SellStockCommand
            assertTrue(sellStockCommand.quantity * sellStockCommand.pricePerStock <= CromFortuneV1RecommendationAlgorithm.MAX_PURCHASE_ORDER_IN_SEK)
        }

    @Test
    fun `getRecommendation - when stock price dropped significantly - returns buy recommendation of max 1000 SEK`() =
        runBlocking {
            val currency = Currency.getInstance("SEK")
            val oldOrder1 = StockOrder(
                "Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME,
                100000.0, 39.0, 100000
            )
            stockOrderApi.putAll(DOMESTIC_STOCK_NAME, setOf(oldOrder1))
            val currentPrice = 1.0

            val recommendation: Recommendation? = algorithm.getRecommendation(
                StockPrice(
                    DOMESTIC_STOCK_NAME, currency,
                    currentPrice
                ), 1.0, 39.0, setOf(oldOrder1.toStockEvent()),
                TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS,
                    TimeUnit.DAYS
                )
            )

            assertNotNull(recommendation)
            assertTrue(recommendation.command is BuyStockCommand)
            val buyStockCommand = recommendation.command as BuyStockCommand
            assertTrue(buyStockCommand.quantity * buyStockCommand.pricePerStock <= CromFortuneV1RecommendationAlgorithm.MAX_PURCHASE_ORDER_IN_SEK)
        }

    @Test
    fun `getRecommendation - when stock price decreased below normal limit since last sale price when 0 stocks and commission fee not ok - returns null`() =
        runBlocking {
            val currency = Currency.getInstance("SEK")
            val oldOrder1 = StockOrder(
                "Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME,
                100.0, 39.0, 1
            )
            val oldOrder2 = StockOrder(
                "Sell", currency.toString(), 1L, DOMESTIC_STOCK_NAME,
                150.0, 39.0, 1
            )
            stockOrderApi.putAll(DOMESTIC_STOCK_NAME, setOf(oldOrder1, oldOrder2))
            val currentPrice =
                oldOrder2.pricePerStock - (CromFortuneV1RecommendationAlgorithm.NORMAL_DIFF_PERCENTAGE + 0.1)
                    .times(oldOrder2.pricePerStock)

            val recommendation: Recommendation? = algorithm.getRecommendation(
                StockPrice(
                    DOMESTIC_STOCK_NAME, currency,
                    currentPrice
                ), 1.0, 500.0, setOf(oldOrder1.toStockEvent(), oldOrder2.toStockEvent()),
                TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS,
                    TimeUnit.DAYS
                )
            )

            assertNull(recommendation)
        }

    @Test
    fun `getRecommendation - when stock price decreased below normal limit since last sale price when 0 stocks and commission fee ok - returns buy recommendation`() =
        runBlocking {
            val currency = Currency.getInstance("SEK")
            val oldOrder1 = StockOrder(
                "Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME,
                100.0, 39.0, 1
            )
            val oldOrder2 = StockOrder(
                "Sell", currency.toString(), 1L, DOMESTIC_STOCK_NAME,
                150.0, 39.0, 1
            )
            stockOrderApi.putAll(DOMESTIC_STOCK_NAME, setOf(oldOrder1, oldOrder2))
            val currentPrice =
                oldOrder2.pricePerStock - (CromFortuneV1RecommendationAlgorithm.NORMAL_DIFF_PERCENTAGE + 0.1)
                    .times(oldOrder2.pricePerStock)

            val recommendation: Recommendation? = algorithm.getRecommendation(
                StockPrice(
                    DOMESTIC_STOCK_NAME, currency,
                    currentPrice
                ), 1.0, 1.0, setOf(oldOrder1.toStockEvent(), oldOrder2.toStockEvent()),
                TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS,
                    TimeUnit.DAYS
                )
            )

            assertNotNull(recommendation)
            assertTrue(recommendation!!.command is BuyStockCommand)
            val buyStockCommand = recommendation.command as BuyStockCommand
            assertTrue(buyStockCommand.commissionFee == 1.0)
            assertQuantity(28, buyStockCommand.quantity)
            assertTrue(buyStockCommand.currency == currency)
        }

    @Test
    fun `getRecommendation - when stock price decreased to below normal limit and commission fee ok and overbought - returns null`() =
        runBlocking {
            val currency = Currency.getInstance("SEK")
            val oldOrder1 = StockOrder(
                "Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME,
                100.0, 39.0, 2
            )
            val oldOrder2 = StockOrder(
                "Sell", currency.toString(), 1L, DOMESTIC_STOCK_NAME,
                100.0, 39.0, 2
            )
            val oldOrder3 = StockOrder(
                "Buy", currency.toString(), 2L, DOMESTIC_STOCK_NAME,
                100.0, 39.0, 10
            )
            stockOrderApi.putAll(DOMESTIC_STOCK_NAME, setOf(oldOrder1, oldOrder2, oldOrder3))

            val recommendation: Recommendation? = algorithm.getRecommendation(
                StockPrice(
                    DOMESTIC_STOCK_NAME, currency,
                    oldOrder3.pricePerStock - (CromFortuneV1RecommendationAlgorithm.NORMAL_DIFF_PERCENTAGE + 0.1)
                        .times(oldOrder3.pricePerStock)
                ), 1.0, 1.0, setOf(oldOrder1.toStockEvent(), oldOrder2.toStockEvent(), oldOrder3.toStockEvent()),
                TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS,
                    TimeUnit.DAYS
                )
            )

            assertNull(recommendation)
        }

    @Test
    fun `getRecommendation - when stock price decreased to below normal limit and commission fee ok but not enough days elapsed since last buy - returns null`() =
        runBlocking {
            val currency = Currency.getInstance("SEK")
            val oldOrder = StockOrder(
                "Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME,
                100.0, 39.0, 10
            )
            stockOrderApi.putReplacingAll(DOMESTIC_STOCK_NAME, oldOrder)

            val recommendation: Recommendation? = algorithm.getRecommendation(
                StockPrice(
                    DOMESTIC_STOCK_NAME, currency,
                    oldOrder.pricePerStock - (CromFortuneV1RecommendationAlgorithm.NORMAL_DIFF_PERCENTAGE + 0.1)
                        .times(oldOrder.pricePerStock)
                ), 1.0, 1.0, setOf(oldOrder.toStockEvent()),
                TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS - 1,
                    TimeUnit.DAYS
                )
            )

            assertNull(recommendation)
        }

    @Test
    fun `getRecommendation - when stock price decreased to below normal limit and commission fee ok - returns buy recommendation`() =
        runBlocking {
            val currency = Currency.getInstance("SEK")
            val oldOrder = StockOrder(
                "Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME,
                100.0, 39.0, 10
            )
            stockOrderApi.putReplacingAll(DOMESTIC_STOCK_NAME, oldOrder)

            val recommendation: Recommendation? = algorithm.getRecommendation(
                StockPrice(
                    DOMESTIC_STOCK_NAME, currency,
                    oldOrder.pricePerStock - (CromFortuneV1RecommendationAlgorithm.NORMAL_DIFF_PERCENTAGE + 0.1)
                        .times(oldOrder.pricePerStock)
                ), 1.0, 1.0, setOf(oldOrder.toStockEvent()),
                TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS,
                    TimeUnit.DAYS
                )
            )

            assertNotNull(recommendation)
            assertTrue(recommendation!!.command is BuyStockCommand)
            val buyStockCommand = recommendation.command as BuyStockCommand
            assertTrue(buyStockCommand.commissionFee == 1.0)
            assertQuantity(2, buyStockCommand.quantity)
            assertStockPrice(70.0, buyStockCommand.pricePerStock)
            assertTrue(buyStockCommand.currency == currency)
        }

    @Test
    fun `getRecommendation - when stock price decreased to below high limit and commission fee ok and not overbought - returns null`() =
        runBlocking {
            val currency = Currency.getInstance("SEK")
            val oldOrder1 = StockOrder(
                "Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME,
                100.0, 39.0, 300
            )
            val oldOrder2 = StockOrder(
                "Sell", currency.toString(), 1L, DOMESTIC_STOCK_NAME,
                100.0, 39.0, 30
            )
            val oldOrder3 = StockOrder(
                "Buy", currency.toString(), 2L, DOMESTIC_STOCK_NAME,
                100.0, 39.0, 10
            )
            stockOrderApi.putAll(DOMESTIC_STOCK_NAME, setOf(oldOrder1, oldOrder2, oldOrder3))

            val recommendation: Recommendation? = algorithm.getRecommendation(
                StockPrice(
                    DOMESTIC_STOCK_NAME, currency,
                    oldOrder3.pricePerStock - (CromFortuneV1RecommendationAlgorithm.MAX_EXTREME_BUY_PERCENTAGE + 0.1)
                        .times(oldOrder3.pricePerStock)
                ), 1.0, 1.0, setOf(oldOrder1.toStockEvent(), oldOrder2.toStockEvent(), oldOrder3.toStockEvent()),
                TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS,
                    TimeUnit.DAYS
                )
            )

            assertNull(recommendation)
        }

    @Test
    fun `getRecommendation - when stock price decreased to below limit and commission fee ok including sell - returns buy recommendation`() =
        runBlocking {
            val currency = Currency.getInstance("SEK")
            val oldOrder = StockOrder(
                "Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME,
                100.0, 39.0, 11
            )
            val oldOrder2 = StockOrder(
                "Sell", currency.toString(), 1L, DOMESTIC_STOCK_NAME,
                100.0, 1000.0, 1
            )
            stockOrderApi.putAll(DOMESTIC_STOCK_NAME, setOf(oldOrder, oldOrder2))

            val recommendation: Recommendation? = algorithm.getRecommendation(
                StockPrice(
                    DOMESTIC_STOCK_NAME, currency,
                    oldOrder.pricePerStock - (CromFortuneV1RecommendationAlgorithm.NORMAL_DIFF_PERCENTAGE + 0.1)
                        .times(oldOrder.pricePerStock)
                ), 1.0, 1.0, setOf(oldOrder.toStockEvent()),
                TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS,
                    TimeUnit.DAYS
                )
            )

            assertNotNull(recommendation)
            assertTrue(recommendation!!.command is BuyStockCommand)
            val buyStockCommand = recommendation.command as BuyStockCommand
            assertTrue(buyStockCommand.commissionFee == 1.0)
            assertQuantity(2, buyStockCommand.quantity)
            assertStockPrice(70.0, buyStockCommand.pricePerStock)
            assertTrue(buyStockCommand.currency == currency)
        }

    @Test
    fun `getRecommendation - when stock price increased to limit but buy commission fee too high - returns null`() =
        runBlocking {
            val currency = Currency.getInstance("SEK")
            val oldOrder = StockOrder(
                "Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME,
                100.0, 39.0, 1
            )
            stockOrderApi.putReplacingAll(DOMESTIC_STOCK_NAME, oldOrder)

            val recommendation = algorithm.getRecommendation(
                StockPrice(
                    DOMESTIC_STOCK_NAME, currency,
                    oldOrder.pricePerStock + CromFortuneV1RecommendationAlgorithm.NORMAL_DIFF_PERCENTAGE
                        .times(oldOrder.pricePerStock)
                ),
                1.0, 1.0, setOf(oldOrder.toStockEvent()),
                TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS,
                    TimeUnit.DAYS
                )
            )

            assertNull(recommendation)
        }

    @Test
    fun `getRecommendation - when stock price increased to limit but sell commission fee too high - returns null`() =
        runBlocking {
            val currency = Currency.getInstance("SEK")
            val oldOrder = StockOrder(
                "Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME, 100.0,
                1.0, 1
            )
            stockOrderApi.putReplacingAll(DOMESTIC_STOCK_NAME, oldOrder)

            val recommendation = algorithm.getRecommendation(
                StockPrice(
                    DOMESTIC_STOCK_NAME, currency,
                    oldOrder.pricePerStock + CromFortuneV1RecommendationAlgorithm.NORMAL_DIFF_PERCENTAGE
                        .times(oldOrder.pricePerStock)
                ),
                1.0, 39.0, setOf(oldOrder.toStockEvent()),
                TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS,
                    TimeUnit.DAYS
                )
            )

            assertNull(recommendation)
        }

    @Test
    fun `getRecommendation - when stock price increased to max limit - returns null`() = runBlocking {
        val currency = Currency.getInstance("SEK")
        val oldOrder = StockOrder(
            "Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME, 100.0,
            1.0, 10
        )
        val oldOrder2 = StockOrder(
            "Sell", currency.toString(), 1L, DOMESTIC_STOCK_NAME, 200.0,
            1.0, 5
        )
        stockOrderApi.putAll(DOMESTIC_STOCK_NAME, setOf(oldOrder, oldOrder2))

        val recommendation = algorithm.getRecommendation(
            StockPrice(
                DOMESTIC_STOCK_NAME, currency,
                oldOrder.pricePerStock + 100
                    .times(oldOrder.pricePerStock)
            ),
            1.0, 39.0, setOf(oldOrder.toStockEvent(), oldOrder2.toStockEvent()),
            TimeUnit.MILLISECONDS.convert(CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS, TimeUnit.DAYS)
        )

        assertNull(recommendation)
    }

    @Test
    fun `getRecommendation - when stock price increased to above limit and commission fee ok but too few stocks - returns null`() =
        runBlocking {
            val currency = Currency.getInstance("SEK")
            val oldOrder = StockOrder(
                "Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME, 100.0,
                1.0, 1
            )
            stockOrderApi.putReplacingAll(DOMESTIC_STOCK_NAME, oldOrder)
            val newPrice = oldOrder.pricePerStock + (CromFortuneV1RecommendationAlgorithm.NORMAL_DIFF_PERCENTAGE + 0.1)
                .times(oldOrder.pricePerStock)

            val recommendation = algorithm.getRecommendation(
                StockPrice(DOMESTIC_STOCK_NAME, currency, newPrice),
                1.0, 1.0, setOf(oldOrder.toStockEvent()),
                TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS,
                    TimeUnit.DAYS
                )
            )

            assertNull(recommendation)
        }

    @Test
    fun `getRecommendation - when stock price increased to above limit and commission fee ok and enough stocks but not enough days elapsed since last sale - returns null`() =
        runBlocking {
            val currency = Currency.getInstance("SEK")
            val oldOrder = StockOrder(
                "Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME,
                100.0, 10.0, 14
            )
            val oldOrder2 = StockOrder(
                "Sell", currency.toString(), 1L, DOMESTIC_STOCK_NAME,
                100.0, 10.0, 1
            )
            stockOrderApi.putAll(DOMESTIC_STOCK_NAME, setOf(oldOrder, oldOrder2))
            val newPrice = oldOrder.pricePerStock + (CromFortuneV1RecommendationAlgorithm.NORMAL_DIFF_PERCENTAGE + 0.1)
                .times(oldOrder.pricePerStock)

            val recommendation = algorithm.getRecommendation(
                StockPrice(DOMESTIC_STOCK_NAME, currency, newPrice),
                1.0, 0.0, setOf(oldOrder.toStockEvent(), oldOrder2.toStockEvent()),
                TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS - 1,
                    TimeUnit.DAYS
                )
            )

            assertNull(recommendation)
        }

    @Test
    fun `getRecommendation - when stock price increased to above limit and commission fee ok and enough stocks - returns sell recommendation`() =
        runBlocking {
            val currency = Currency.getInstance("SEK")
            val oldOrder = StockOrder(
                "Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME,
                100.0, 10.0, 13
            )
            stockOrderApi.putReplacingAll(DOMESTIC_STOCK_NAME, oldOrder)
            val newPrice = oldOrder.pricePerStock + (CromFortuneV1RecommendationAlgorithm.NORMAL_DIFF_PERCENTAGE + 0.1)
                .times(oldOrder.pricePerStock)

            val recommendation = algorithm.getRecommendation(
                StockPrice(DOMESTIC_STOCK_NAME, currency, newPrice),
                1.0, 0.0, setOf(oldOrder.toStockEvent()),
                TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS,
                    TimeUnit.DAYS
                )
            )

            assertNotNull(recommendation)
            assertTrue(recommendation.command is SellStockCommand)
            val sellStockCommand = recommendation.command as SellStockCommand
            assertTrue(sellStockCommand.commissionFee == 0.0)
            assertQuantity(7, sellStockCommand.quantity)
            assertStockPrice(130.0, sellStockCommand.pricePerStock)
            assertTrue(sellStockCommand.currency == currency)
        }

    @Test
    fun `getRecommendation - when foreign stock price decreased to below limit and commission fee ok - returns buy recommendation`() =
        runBlocking {
            val currency = Currency.getInstance("NOK")
            val oldOrder = StockOrder(
                "Buy", currency.toString(), 0L, FOREIGN_EXCHANGE_10X_SEK_STOCK_NAME,
                10.0, 39.0, 10
            )
            stockOrderApi.putReplacingAll(FOREIGN_EXCHANGE_10X_SEK_STOCK_NAME, oldOrder)

            val recommendation: Recommendation? = algorithm.getRecommendation(
                StockPrice(
                    FOREIGN_EXCHANGE_10X_SEK_STOCK_NAME, currency,
                    oldOrder.pricePerStock - (CromFortuneV1RecommendationAlgorithm.NORMAL_DIFF_PERCENTAGE + 0.1)
                        .times(oldOrder.pricePerStock)
                ), 10.0, 1.0, setOf(oldOrder.toStockEvent()),
                TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS,
                    TimeUnit.DAYS
                )
            )

            assertNotNull(recommendation)
            assertTrue(recommendation.command is BuyStockCommand)
            val buyStockCommand = recommendation.command as BuyStockCommand
            assertTrue(buyStockCommand.commissionFee == 1.0)
            assertQuantity(2, buyStockCommand.quantity)
            assertStockPrice(7.0, buyStockCommand.pricePerStock)
            assertTrue(buyStockCommand.currency == currency)
        }

    @Test
    fun `getRecommendation - when foreign stock price increased to over limit and including sell - returns buy recommendation`() =
        runBlocking {
            val currency = Currency.getInstance("NOK")
            val oldOrder = StockOrder(
                "Buy", currency.toString(), 0L, FOREIGN_EXCHANGE_10X_SEK_STOCK_NAME,
                9.0, 39.0, 70
            )
            val oldOrder2 = StockOrder(
                "Sell", currency.toString(), 1L, FOREIGN_EXCHANGE_10X_SEK_STOCK_NAME,
                1000.0, 39.0, 35
            )
            stockOrderApi.putAll(FOREIGN_EXCHANGE_10X_SEK_STOCK_NAME, setOf(oldOrder, oldOrder2))

            val recommendation: Recommendation? = algorithm.getRecommendation(
                StockPrice(
                    FOREIGN_EXCHANGE_10X_SEK_STOCK_NAME, currency,
                    oldOrder.pricePerStock + (CromFortuneV1RecommendationAlgorithm.NORMAL_DIFF_PERCENTAGE + 0.09)
                        .times(oldOrder.pricePerStock)
                ), 10.0, 39.0, setOf(oldOrder.toStockEvent(), oldOrder2.toStockEvent()),
                TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS,
                    TimeUnit.DAYS
                )
            )

            assertNull(recommendation)
        }

    @Test
    fun `getRecommendation - when foreign stock price increased to limit but commission fee too high - returns null`() =
        runBlocking {
            val currency = Currency.getInstance("NOK")
            val oldOrder = StockOrder(
                "Buy",
                currency.toString(),
                0L,
                FOREIGN_EXCHANGE_10X_SEK_STOCK_NAME,
                10.0,
                39.0,
                1
            )
            stockOrderApi.putReplacingAll(FOREIGN_EXCHANGE_10X_SEK_STOCK_NAME, oldOrder)
            val recommendation = algorithm.getRecommendation(
                StockPrice(
                    FOREIGN_EXCHANGE_10X_SEK_STOCK_NAME, currency,
                    oldOrder.pricePerStock + CromFortuneV1RecommendationAlgorithm.NORMAL_DIFF_PERCENTAGE.times(
                        oldOrder.pricePerStock
                    )
                ), 10.0, 1.0, setOf(oldOrder.toStockEvent()),
                TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS,
                    TimeUnit.DAYS
                )
            )

            assertNull(recommendation)
        }

    @Test
    fun `getRecommendation - when foreign stock price increased to above limit and commission fee ok but too few stocks - returns null`() =
        runBlocking {
            val currency = Currency.getInstance("NOK")
            val oldOrder = StockOrder(
                "Buy", currency.toString(), 0L, FOREIGN_EXCHANGE_10X_SEK_STOCK_NAME,
                10.0, 1.0, 1
            )
            stockOrderApi.putReplacingAll(FOREIGN_EXCHANGE_10X_SEK_STOCK_NAME, oldOrder)
            val newPrice = oldOrder.pricePerStock + (CromFortuneV1RecommendationAlgorithm.NORMAL_DIFF_PERCENTAGE + 0.1)
                .times(oldOrder.pricePerStock)

            val recommendation = algorithm.getRecommendation(
                StockPrice(
                    FOREIGN_EXCHANGE_10X_SEK_STOCK_NAME, currency,
                    newPrice
                ), 10.0, 1.0, setOf(oldOrder.toStockEvent()),
                TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS,
                    TimeUnit.DAYS
                )
            )

            assertNull(recommendation)
        }

    @Test
    fun `getRecommendation - when foreign stock price increased to above limit and commission fee and enough stocks - returns sell recommendation`() =
        runBlocking {
            val currency = Currency.getInstance("NOK")
            val oldOrder = StockOrder(
                "Buy", currency.toString(), 0L, FOREIGN_EXCHANGE_10X_SEK_STOCK_NAME,
                10.0, 10.0, 10
            )
            stockOrderApi.putReplacingAll(FOREIGN_EXCHANGE_10X_SEK_STOCK_NAME, oldOrder)
            val newPrice = oldOrder.pricePerStock + (CromFortuneV1RecommendationAlgorithm.NORMAL_DIFF_PERCENTAGE + 0.1)
                .times(oldOrder.pricePerStock)

            val recommendation = algorithm.getRecommendation(
                StockPrice(
                    FOREIGN_EXCHANGE_10X_SEK_STOCK_NAME, currency,
                    newPrice
                ), 10.0, 0.0, setOf(oldOrder.toStockEvent()),
                TimeUnit.MILLISECONDS.convert(
                    CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS,
                    TimeUnit.DAYS
                )
            )

            assertNotNull(recommendation)
            assertTrue(recommendation.command is SellStockCommand)
            val sellStockCommand = recommendation.command as SellStockCommand
            assertEquals(sellStockCommand.commissionFee, 0.0)
            assertQuantity(7, sellStockCommand.quantity)
            assertStockPrice(13.0, sellStockCommand.pricePerStock)
            assertEquals(sellStockCommand.currency, currency)
        }

    @Test
    fun `getRecommendation - when net quantity is 0 and stock price increases - returns null`() = runBlocking {
        val currency = Currency.getInstance("SEK")
        val buyOrder = StockOrder("Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME, 100.0, 39.0, 10)
        val sellOrder1 = StockOrder("Sell", currency.toString(), 1L, DOMESTIC_STOCK_NAME, 110.0, 39.0, 3)
        val sellOrder2 = StockOrder("Sell", currency.toString(), 2L, DOMESTIC_STOCK_NAME, 120.0, 39.0, 3)
        val sellOrder3 = StockOrder("Sell", currency.toString(), 3L, DOMESTIC_STOCK_NAME, 130.0, 39.0, 2)
        val sellOrder4 = StockOrder("Sell", currency.toString(), 4L, DOMESTIC_STOCK_NAME, 140.0, 39.0, 2)
        val stockEvents = listOf(
            buyOrder.toStockEvent(),
            sellOrder1.toStockEvent(),
            sellOrder2.toStockEvent(),
            sellOrder3.toStockEvent(),
            sellOrder4.toStockEvent()
        )

        val recommendation = algorithm.getRecommendation(
            StockPrice(DOMESTIC_STOCK_NAME, currency, 200.0),
            1.0, 39.0, stockEvents,
            TimeUnit.MILLISECONDS.convert(CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS, TimeUnit.DAYS) + 10L
        )

        assertNull(recommendation)
    }

    @Test
    fun `getRecommendation - sell quantity never exceeds remaining holding`() {
        val currency = Currency.getInstance("SEK")
        val buyOrder = StockOrder("Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME, 10.0, 10.0, 10)
        val recommendation = algorithm.getRecommendation(
            StockPrice(DOMESTIC_STOCK_NAME, currency, 1_000_000.0),
            1.0, 0.0, listOf(buyOrder.toStockEvent()),
            TimeUnit.MILLISECONDS.convert(CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS, TimeUnit.DAYS)
        )

        if (recommendation?.command is SellStockCommand) {
            assertTrue((recommendation.command as SellStockCommand).quantity <= 10)
        }
    }

    @Test
    fun `getRecommendation - invalid price or currency rate terminates safely`() {
        val currency = Currency.getInstance("SEK")
        val buyOrder = StockOrder("Buy", currency.toString(), 0L, DOMESTIC_STOCK_NAME, 10.0, 10.0, 10)
        val events = listOf(buyOrder.toStockEvent())
        val freezePeriod = TimeUnit.MILLISECONDS.convert(
            CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS, TimeUnit.DAYS
        )

        assertNull(algorithm.getRecommendation(StockPrice(DOMESTIC_STOCK_NAME, currency, 0.0), 1.0, 0.0, events, freezePeriod))
        assertNull(algorithm.getRecommendation(StockPrice(DOMESTIC_STOCK_NAME, currency, 10.0), Double.NaN, 0.0, events, freezePeriod))
    }

    private fun assertStockPrice(expected: Double, actual: Double) {
        assertTrue(message = "Expected stock price to be $expected but was $actual", block = { actual == expected })
    }

    private fun assertQuantity(expected: Int, actual: Int) {
        assertTrue(message = "Expected quantity $expected but was $actual", block = { actual == expected })
    }

}
