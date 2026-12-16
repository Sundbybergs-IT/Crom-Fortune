package com.sundbybergsit.cromfortune.main.ui.home

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sundbybergsit.cromfortune.core.database.CromFortuneDatabase
import com.sundbybergsit.cromfortune.domain.AssetCatalog
import com.sundbybergsit.cromfortune.domain.AssetEvent
import com.sundbybergsit.cromfortune.domain.AssetPrice
import com.sundbybergsit.cromfortune.domain.AssetTransaction
import com.sundbybergsit.cromfortune.domain.StockOrder
import com.sundbybergsit.cromfortune.domain.StockPrice
import com.sundbybergsit.cromfortune.domain.StockSplit
import com.sundbybergsit.cromfortune.domain.TransactionAction
import com.sundbybergsit.cromfortune.domain.notifications.NotificationMessage
import com.sundbybergsit.cromfortune.main.CoroutineScopeTestRule
import com.sundbybergsit.cromfortune.main.CromTestRule
import com.sundbybergsit.cromfortune.data.portfolio.PortfolioRepository
import com.sundbybergsit.cromfortune.main.R
import com.sundbybergsit.cromfortune.data.notifications.NotificationsRepositoryImpl
import com.sundbybergsit.cromfortune.data.portfolio.stocks.AvanzaCsvImporter
import com.sundbybergsit.cromfortune.data.marketdata.stocks.StockPriceRepository
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.util.Currency
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Config.OLDEST_SDK])
class HomeComposablesKtTest {

    @get:Rule
    val cromTestRule = CromTestRule()

    @get:Rule
    val coroutineScopeTestRule = CoroutineScopeTestRule()

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var viewModel: HomeViewModel

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        CromFortuneDatabase.getInstance(context).clearAllTables()
        StockPriceRepository.clear()
        PortfolioRepository.init(context)
        PortfolioRepository.saveNew(TEST_PORTFOLIO_NAME)
        PortfolioRepository.setCurrentPortfolio(TEST_PORTFOLIO_NAME)
        NotificationsRepositoryImpl(context).clear()
        viewModel = HomeViewModel(
            portfolioRepository = PortfolioRepository,
            ioDispatcher = coroutineScopeTestRule.testDispatcher
        )
    }

    @Test
    fun `Home reflects alphabetical sorting changes`() {
        seedPortfolio()
        setContent()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            viewModel.portfoliosStateFlow.value[TEST_PORTFOLIO_NAME]?.items?.size == 2
        }
        composeTestRule.waitForIdle()

        assertEquals(listOf(INTEL_SYMBOL, TESLA_SYMBOL), currentSymbols())

        viewModel.sortNameDescending(TEST_PORTFOLIO_NAME)
        composeTestRule.waitForIdle()

        assertEquals(listOf(TESLA_SYMBOL, INTEL_SYMBOL), currentSymbols())
        assertEquals(
            HomeViewModel.SortOrder.NAME_DESCENDING,
            viewModel.portfoliosStateFlow.value.getValue(TEST_PORTFOLIO_NAME).sortOrder
        )
    }

    @Test
    fun `Home reflects profit sorting changes`() {
        seedPortfolio()
        setContent()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            viewModel.portfoliosStateFlow.value[TEST_PORTFOLIO_NAME]?.items?.size == 2
        }
        composeTestRule.waitForIdle()

        StockPriceRepository.put(
            setOf(
                StockPrice(stockSymbol = "TSLA", currency = Currency.getInstance("USD"), price = 30.0),
                StockPrice(stockSymbol = "INTC", currency = Currency.getInstance("USD"), price = 20.0)
            )
        )
        composeTestRule.waitForIdle()

        assertEquals(listOf(INTEL_SYMBOL, TESLA_SYMBOL), currentSymbols())

        viewModel.sortProfitDescending(TEST_PORTFOLIO_NAME)
        composeTestRule.waitForIdle()

        assertEquals(listOf(TESLA_SYMBOL, INTEL_SYMBOL), currentSymbols())
        assertEquals(
            HomeViewModel.SortOrder.PROFIT_DESCENDING,
            viewModel.portfoliosStateFlow.value.getValue(TEST_PORTFOLIO_NAME).sortOrder
        )
    }

    @Test
    fun `crypto transaction uses asset repository and holding path`() {
        val bitcoin = AssetCatalog.cryptocurrencies.first()
        val transaction = AssetTransaction(
            assetId = bitcoin.id,
            assetType = bitcoin.type,
            symbol = bitcoin.symbol,
            displayName = bitcoin.displayName,
            quoteCurrencyCode = bitcoin.quoteCurrency.currencyCode,
            action = TransactionAction.BUY,
            dateInMillis = 1L,
            unitPrice = BigDecimal("60000.123456"),
            quantity = BigDecimal("0.00000001")
        )

        viewModel.save(context, TEST_PORTFOLIO_NAME, transaction)

        val item = viewModel.portfoliosStateFlow.value.getValue(TEST_PORTFOLIO_NAME).items.single()
        assertEquals(bitcoin.id, item.assetId)
        assertEquals(BigDecimal("0.00000001"), item.quantity)
        assertTrue(item.assetEvents.isNotEmpty())
        assertTrue(item.legacyStockEvents.isEmpty())
        assertEquals(setOf(bitcoin.id), com.sundbybergsit.cromfortune.data.portfolio.stocks.AssetTransactionRepository(context, TEST_PORTFOLIO_NAME).assetIds())
    }

    @Test
    fun `editing first crypto purchase price keeps same-time sale valid`() {
        val bitcoin = AssetCatalog.cryptocurrencies.first()
        val buy = AssetTransaction(
            assetId = bitcoin.id,
            assetType = bitcoin.type,
            symbol = bitcoin.symbol,
            displayName = bitcoin.displayName,
            quoteCurrencyCode = bitcoin.quoteCurrency.currencyCode,
            action = TransactionAction.BUY,
            dateInMillis = 1L,
            unitPrice = BigDecimal("60000"),
            quantity = BigDecimal("0.01")
        )
        val sell = buy.copy(
            action = TransactionAction.SELL,
            unitPrice = BigDecimal("65000"),
            quantity = BigDecimal("0.005")
        )
        viewModel.save(context, TEST_PORTFOLIO_NAME, buy)
        viewModel.save(context, TEST_PORTFOLIO_NAME, sell)

        val updatedBuy = buy.copy(unitPrice = BigDecimal("59000"))
        viewModel.update(context, TEST_PORTFOLIO_NAME, buy, updatedBuy)

        val transactions = viewModel.portfoliosStateFlow.value
            .getValue(TEST_PORTFOLIO_NAME)
            .items.single()
            .assetEvents.mapNotNull { it.transaction }
        assertEquals(setOf(updatedBuy, sell), transactions.toSet())
        assertEquals(
            BigDecimal("0.005"),
            viewModel.portfoliosStateFlow.value.getValue(TEST_PORTFOLIO_NAME).items.single().quantity
        )
    }

    @Test
    fun `portfolio summary remains visible when portfolio is empty`() {
        setContent()

        composeTestRule.onNodeWithText(context.getString(R.string.home_portfolio_profit)).assertIsDisplayed()
    }

    @Test
    fun `new portfolio can be selected after pager page count grows`() {
        setContent()

        viewModel.savePortfolio(context, "Second portfolio")
        composeTestRule.onNodeWithText("Second portfolio").performClick()
        composeTestRule.waitForIdle()

        assertEquals("Second portfolio", PortfolioRepository.selectedPortfolioNameStateFlow.value)
        composeTestRule.onNodeWithText(context.getString(R.string.home_portfolio_profit)).assertIsDisplayed()
    }

    @Test
    fun `Crom portfolio mimics the first crypto purchase`() {
        PortfolioRepository.init(context)
        viewModel = HomeViewModel(PortfolioRepository, coroutineScopeTestRule.testDispatcher)
        val bitcoin = AssetCatalog.cryptocurrencies.first()
        val firstBuy = AssetTransaction(
            assetId = bitcoin.id,
            assetType = bitcoin.type,
            symbol = bitcoin.symbol,
            displayName = bitcoin.displayName,
            quoteCurrencyCode = bitcoin.quoteCurrency.currencyCode,
            action = TransactionAction.BUY,
            dateInMillis = 1L,
            unitPrice = BigDecimal("60000"),
            quantity = BigDecimal("0.01")
        )
        val sameTimeSale = firstBuy.copy(
            action = TransactionAction.SELL,
            unitPrice = BigDecimal("65000"),
            quantity = BigDecimal("0.005")
        )

        val firstPurchase = listOf(sameTimeSale, firstBuy)
            .map { transaction ->
                AssetEvent(
                    assetId = transaction.assetId,
                    assetType = transaction.assetType,
                    transaction = transaction,
                    dateInMillis = transaction.dateInMillis
                )
            }
            .firstCryptoPurchase()
        assertEquals(firstBuy, firstPurchase?.transaction)

        viewModel.save(context, PortfolioRepository.DEFAULT_PORTFOLIO_NAME, firstBuy)
        viewModel.save(context, PortfolioRepository.DEFAULT_PORTFOLIO_NAME, sameTimeSale)

        val cromItem = viewModel.portfoliosStateFlow.value
            .getValue(PortfolioRepository.CROM_PORTFOLIO_NAME).items.single()
        assertEquals(bitcoin.id, cromItem.assetId)
        assertEquals(firstBuy.quantity, cromItem.quantity)
        assertEquals(listOf(firstBuy), cromItem.assetEvents.mapNotNull { it.transaction })
    }

    @Test
    fun `Crom portfolio reflects stock transaction saved in Default portfolio`() {
        configureCromPortfolio()
        val teslaAsset = requireNotNull(AssetCatalog.findBySymbol(com.sundbybergsit.cromfortune.domain.AssetType.STOCK, TESLA_SYMBOL))
        val transaction = AssetTransaction(
            assetId = teslaAsset.id,
            assetType = teslaAsset.type,
            symbol = teslaAsset.symbol,
            displayName = teslaAsset.displayName,
            quoteCurrencyCode = teslaAsset.quoteCurrency.currencyCode,
            action = TransactionAction.BUY,
            dateInMillis = 1L,
            unitPrice = BigDecimal("100"),
            quantity = BigDecimal("25")
        )

        viewModel.save(context, PortfolioRepository.DEFAULT_PORTFOLIO_NAME, transaction)

        val item = cromItem(TESLA_SYMBOL)
        assertEquals(TESLA_SYMBOL, item.symbol)
        assertEquals(BigDecimal("25"), item.quantity)
    }

    @Test
    fun `Crom history keeps reverse split instead of showing a sale`() {
        configureCromPortfolio()
        saveDefaultBuy(TESLA_SYMBOL)
        val split = StockSplit(
            reverse = true,
            dateInMillis = EIGHT_DAYS_IN_MILLIS,
            name = TESLA_SYMBOL,
            quantity = 2
        )

        viewModel.save(context, split)

        val item = cromItem(TESLA_SYMBOL)
        assertEquals(0, item.quantity.compareTo(BigDecimal("25")))
        assertEquals(listOf(null, split), item.legacyStockEvents.map { it.stockSplit })
        assertEquals(listOf("Buy"), item.legacyStockEvents.mapNotNull { it.stockOrder?.orderAction })
    }

    @Test
    fun `Crom history shows the Grace Therapeutics reverse split on the Avanza date`() {
        configureCromPortfolio()
        val csv = """
            Datum;Konto;Typ av transaktion;Värdepapper/beskrivning;Antal;Kurs;Belopp;Transaktionsvaluta;Courtage;Valutakurs;Instrumentvaluta;ISIN;Resultat
            2021-09-15;5011017;Sälj;Grace Therapeutics, Inc.;-200;2,18;3723;SEK;9;8,558899;USD;CA00430K8730;
            2021-09-14;5011017;Sälj;Grace Therapeutics, Inc.;-75;2,2;1407;SEK;9;8,58259;USD;CA00430K8730;
            2021-08-30;5011017;Split inlägg värdepapper;Grace Therapeutics, Inc.;375;41,794912;;;;;SEK;CA00430K8730;
            2021-08-30;5011017;Split uttag värdepapper;Grace Therapeutics, Inc.;-3000;5,224364;;;;;SEK;CA00430K4028;
            2021-04-16;5011017;Köp;Grace Therapeutics, Inc.;500;0,41;-1742;SEK;8;8,457441;USD;CA00430K4028;
            2021-04-12;5011017;Köp;Grace Therapeutics, Inc.;500;0,51;-2185;SEK;9;8,599746;USD;CA00430K4028;
            2021-04-01;5011017;Köp;Grace Therapeutics, Inc.;250;0,6;-1321;SEK;9;8,744412;USD;CA00430K4028;
            2021-03-04;5011017;Köp;Grace Therapeutics, Inc.;750;0,57;-3650;SEK;9;8,518844;USD;CA00430K4028;
            2021-02-16;5011017;Sälj;Grace Therapeutics, Inc.;-500;1,09;4497;SEK;11;8,270821;USD;CA00430K4028;
            2021-02-08;5011017;Sälj;Grace Therapeutics, Inc.;-500;0,89;3724;SEK;9;8,367678;USD;CA00430K4028;
            2021-01-27;5011017;Köp;Grace Therapeutics, Inc.;600;0,68;-3415;SEK;9;8,383958;USD;CA00430K4028;
            2021-01-25;5011017;Köp;Grace Therapeutics, Inc.;400;0,79;-2632;SEK;9;8,303958;USD;CA00430K4028;
            2021-01-21;5011017;Köp;Grace Therapeutics, Inc.;1000;0,9;-7504;SEK;19;8,293683;USD;CA00430K4028;
        """.trimIndent()
        val imported = AvanzaCsvImporter().import(csv.byteInputStream())
        assertTrue(imported.errors.isEmpty())
        val split = imported.splits.single()
        assertEquals("GRCE", split.name)
        assertTrue(split.reverse)
        assertEquals(8, split.quantity)

        val portfolio = PortfolioRepository.DEFAULT_PORTFOLIO_NAME
        val (beforeSplit, afterSplit) = imported.transactions.partition { it.dateInMillis < split.dateInMillis }
        beforeSplit.sortedBy { it.dateInMillis }.forEach { viewModel.save(context, portfolio, it) }
        val quantityBefore = cromItem("GRCE").quantity
        assertTrue(quantityBefore >= BigDecimal(8))
        viewModel.save(context, split)
        assertEquals(0, cromItem("GRCE").quantity.compareTo(quantityBefore.divideToIntegralValue(BigDecimal(8))))
        afterSplit.sortedBy { it.dateInMillis }.forEach { viewModel.save(context, portfolio, it) }

        val eventsOnSplitDate = cromItem("GRCE").legacyStockEvents.filter { it.dateInMillis == split.dateInMillis }
        assertEquals(listOf(split.toStockEvent()), eventsOnSplitDate)
    }

    @Test
    fun `Crom applies a Default notification only to its matching stock`() {
        configureCromPortfolio()
        NotificationsRepositoryImpl(context).add(
            notification(portfolioName = PortfolioRepository.DEFAULT_PORTFOLIO_NAME, symbol = TESLA_SYMBOL)
        )

        saveDefaultBuy(TESLA_SYMBOL)
        saveDefaultBuy(INTEL_SYMBOL)

        assertTrue(cromItem(TESLA_SYMBOL).quantity < BigDecimal("50"))
        assertEquals(BigDecimal("50"), cromItem(INTEL_SYMBOL).quantity)
    }

    @Test
    fun `Crom ignores notifications for another portfolio`() {
        configureCromPortfolio()
        NotificationsRepositoryImpl(context).add(
            notification(portfolioName = TEST_PORTFOLIO_NAME, symbol = TESLA_SYMBOL)
        )

        saveDefaultBuy(TESLA_SYMBOL)

        assertEquals(BigDecimal("50"), cromItem(TESLA_SYMBOL).quantity)
    }

    @Test
    fun `removing a notification removes its derived Crom trade`() {
        configureCromPortfolio()
        val repository = NotificationsRepositoryImpl(context)
        val notification = notification(PortfolioRepository.DEFAULT_PORTFOLIO_NAME, TESLA_SYMBOL)
        repository.add(notification)
        saveDefaultBuy(TESLA_SYMBOL)
        assertTrue(cromItem(TESLA_SYMBOL).quantity < BigDecimal("50"))

        repository.remove(notification)
        viewModel.showCurrent(context)

        assertEquals(BigDecimal("50"), cromItem(TESLA_SYMBOL).quantity)
        assertTrue(
            context.getSharedPreferences(PortfolioRepository.CROM_PORTFOLIO_NAME, Context.MODE_PRIVATE).all.isEmpty()
        )
    }

    @Test
    fun `Crom ignores a notification before the first transaction`() {
        configureCromPortfolio()
        NotificationsRepositoryImpl(context).add(
            notification(
                portfolioName = PortfolioRepository.DEFAULT_PORTFOLIO_NAME,
                symbol = TESLA_SYMBOL,
                dateInMillis = 0L
            )
        )

        saveDefaultBuy(TESLA_SYMBOL)

        assertEquals(BigDecimal("50"), cromItem(TESLA_SYMBOL).quantity)
    }

    @Test
    fun `Crom notification buy uses proceeds from an earlier Crom sale`() {
        configureCromPortfolio()
        NotificationsRepositoryImpl(context).add(
            notification(
                portfolioName = PortfolioRepository.DEFAULT_PORTFOLIO_NAME,
                symbol = TESLA_SYMBOL,
                dateInMillis = SIXTEEN_DAYS_IN_MILLIS,
                price = 70.0
            )
        )
        saveDefaultBuy(TESLA_SYMBOL)
        saveDefaultSell(TESLA_SYMBOL, dateInMillis = EIGHT_DAYS_IN_MILLIS, price = 200.0)

        val actions = cromItem(TESLA_SYMBOL).legacyStockEvents.mapNotNull { event ->
            event.stockOrder?.orderAction
        }

        assertEquals(listOf("Buy", "Sell", "Buy"), actions)
    }

    @Test
    fun `Crom ignores notifications without structured stock data`() {
        configureCromPortfolio()
        NotificationsRepositoryImpl(context).add(
            NotificationMessage(dateInMillis = EIGHT_DAYS_IN_MILLIS, message = "legacy notification")
        )

        saveDefaultBuy(TESLA_SYMBOL)

        assertEquals(BigDecimal("50"), cromItem(TESLA_SYMBOL).quantity)
    }

    @Test
    fun `Litecoin holding displays its name and stale price`() {
        PortfolioRepository.setCurrentPortfolio(TEST_PORTFOLIO_NAME)
        val litecoin = requireNotNull(AssetCatalog.findById("crypto:LTC"))
        viewModel.save(
            context,
            TEST_PORTFOLIO_NAME,
            AssetTransaction(
                assetId = litecoin.id,
                assetType = litecoin.type,
                symbol = litecoin.symbol,
                displayName = litecoin.displayName,
                quoteCurrencyCode = litecoin.quoteCurrency.currencyCode,
                action = TransactionAction.BUY,
                dateInMillis = 1L,
                unitPrice = BigDecimal("85.40"),
                quantity = BigDecimal("0.5")
            )
        )
        StockPriceRepository.updateAssetPrices(
            assetPrices = listOf(AssetPrice(litecoin.id, litecoin.quoteCurrency, BigDecimal("92.25"))),
            requestedAssetIds = setOf(litecoin.id)
        )
        StockPriceRepository.updateAssetPrices(assetPrices = emptyList(), requestedAssetIds = setOf(litecoin.id))
        assertTrue(
            StockPriceRepository.assetPricesStateFlow.value.statuses
                .any { it.assetPrice.assetId == litecoin.id && it.isStale }
        )

        setContent()

        composeTestRule.onNodeWithText(TEST_PORTFOLIO_NAME).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            viewModel.portfoliosStateFlow.value[TEST_PORTFOLIO_NAME]?.items?.size == 1 &&
                StockPriceRepository.assetPricesStateFlow.value.statuses
                    .any { it.assetPrice.assetId == litecoin.id && it.isStale }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Litecoin").assertIsDisplayed()
        composeTestRule.onNodeWithText("(stale)", substring = true).assertIsDisplayed()
    }

    private fun seedPortfolio() {
        StockPriceRepository.put(
            setOf(
                StockPrice(stockSymbol = "TSLA", currency = Currency.getInstance("USD"), price = 10.0),
                StockPrice(stockSymbol = "INTC", currency = Currency.getInstance("USD"), price = 10.0)
            )
        )
        viewModel.save(
            context = context,
            portfolioName = TEST_PORTFOLIO_NAME,
            stockOrder = StockOrder(
                orderAction = "Buy",
                currency = "USD",
                dateInMillis = 1L,
                name = "TSLA",
                pricePerStock = 10.0,
                commissionFee = 0.0,
                quantity = 1
            )
        )
        viewModel.save(
            context = context,
            portfolioName = TEST_PORTFOLIO_NAME,
            stockOrder = StockOrder(
                orderAction = "Buy",
                currency = "USD",
                dateInMillis = 2L,
                name = "INTC",
                pricePerStock = 10.0,
                commissionFee = 0.0,
                quantity = 1
            )
        )
    }

    private fun setContent() {
        composeTestRule.setContent {
            Home(
                viewModel = viewModel,
                onNavigateTo = {},
            )
        }
    }

    private fun currentSymbols(): List<String> = viewModel.portfoliosStateFlow.value
        .getValue(TEST_PORTFOLIO_NAME)
        .items
        .map(PortfolioItem::symbol)

    private fun scrollToHolding(index: Int) {
        composeTestRule.onAllNodes(hasScrollAction())[1].performScrollToIndex(index + 1)
        composeTestRule.waitForIdle()
    }

    private fun configureCromPortfolio() {
        PortfolioRepository.setCurrentPortfolio(PortfolioRepository.DEFAULT_PORTFOLIO_NAME)
        viewModel = HomeViewModel(PortfolioRepository, coroutineScopeTestRule.testDispatcher)
    }

    private fun saveDefaultBuy(symbol: String) {
        viewModel.save(
            context = context,
            portfolioName = PortfolioRepository.DEFAULT_PORTFOLIO_NAME,
            stockOrder = StockOrder(
                orderAction = "Buy",
                currency = "SEK",
                dateInMillis = 1L,
                name = symbol,
                pricePerStock = 100.0,
                commissionFee = 0.0,
                quantity = 50
            )
        )
    }

    private fun saveDefaultSell(symbol: String, dateInMillis: Long, price: Double) {
        viewModel.save(
            context = context,
            portfolioName = PortfolioRepository.DEFAULT_PORTFOLIO_NAME,
            stockOrder = StockOrder(
                orderAction = "Sell",
                currency = "SEK",
                dateInMillis = dateInMillis,
                name = symbol,
                pricePerStock = price,
                commissionFee = 0.0,
                quantity = 1
            )
        )
    }

    private fun notification(
        portfolioName: String,
        symbol: String,
        dateInMillis: Long = EIGHT_DAYS_IN_MILLIS,
        price: Double = 200.0
    ) = NotificationMessage(
        dateInMillis = dateInMillis,
        message = "recommendation",
        portfolioName = portfolioName,
        stockSymbol = symbol,
        currencyCode = "SEK",
        pricePerStock = price
    )

    private fun cromItem(symbol: String) = viewModel.portfoliosStateFlow.value
        .getValue(PortfolioRepository.CROM_PORTFOLIO_NAME)
        .items.single { item -> item.symbol == symbol }

    private companion object {
        const val TEST_CLASS_NAME = "HomeComposablesKtTest"
        const val TEST_PORTFOLIO_NAME = "HomeComposablesKtTestPortfolio"
        const val TESLA_NAME = "Tesla, Inc."
        const val INTEL_NAME = "Intel Corporation"
        const val TESLA_SYMBOL = "TSLA"
        const val EIGHT_DAYS_IN_MILLIS = 8L * 24L * 60L * 60L * 1000L
        const val SIXTEEN_DAYS_IN_MILLIS = 16L * 24L * 60L * 60L * 1000L
        const val INTEL_SYMBOL = "INTC"
    }
}
