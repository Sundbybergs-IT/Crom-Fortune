package com.sundbybergsit.cromfortune.main.ui.home

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sundbybergsit.cromfortune.algorithm.api.RecommendationAlgorithm
import com.sundbybergsit.cromfortune.algorithm.cromfortunev1.CromFortuneV1RecommendationAlgorithm
import com.sundbybergsit.cromfortune.domain.AssetCatalog
import com.sundbybergsit.cromfortune.domain.AssetEvent
import com.sundbybergsit.cromfortune.domain.AssetHolding
import com.sundbybergsit.cromfortune.domain.AssetTransaction
import com.sundbybergsit.cromfortune.domain.AssetType
import com.sundbybergsit.cromfortune.domain.StockEvent
import com.sundbybergsit.cromfortune.domain.StockEventApi
import com.sundbybergsit.cromfortune.domain.StockOrder
import com.sundbybergsit.cromfortune.domain.StockPrice
import com.sundbybergsit.cromfortune.main.ui.home.view.OpinionatedStockOrderWrapper
import com.sundbybergsit.cromfortune.data.portfolio.screen.SimulatedCashWallet
import com.sundbybergsit.cromfortune.data.portfolio.screen.applyNotificationForRecommendedEvent
import com.sundbybergsit.cromfortune.data.portfolio.screen.applyStockOrderForRecommendedEvent
import com.sundbybergsit.cromfortune.domain.StockOrderAggregate
import com.sundbybergsit.cromfortune.domain.StockOrderApi
import com.sundbybergsit.cromfortune.domain.StockSplit
import com.sundbybergsit.cromfortune.domain.AssetTransactionApi
import com.sundbybergsit.cromfortune.domain.StockSplitApi
import com.sundbybergsit.cromfortune.domain.TransactionAction
import com.sundbybergsit.cromfortune.domain.assetEventChronologicalComparator
import com.sundbybergsit.cromfortune.domain.notifications.NotificationMessage
import com.sundbybergsit.cromfortune.domain.notifications.NotificationsRepository
import com.sundbybergsit.cromfortune.main.AssetRefreshCoordinator
import com.sundbybergsit.cromfortune.main.AssetRefreshStatusRepository
import com.sundbybergsit.cromfortune.main.CryptoTransactionMigration
import com.sundbybergsit.cromfortune.main.DialogHandler
import com.sundbybergsit.cromfortune.data.portfolio.PortfolioRepository
import com.sundbybergsit.cromfortune.main.R
import com.sundbybergsit.cromfortune.main.RefreshTrigger
import com.sundbybergsit.cromfortune.data.marketdata.currencies.CurrencyRateRepository
import com.sundbybergsit.cromfortune.data.notifications.NotificationsRepositoryImpl
import com.sundbybergsit.cromfortune.data.portfolio.stocks.AssetEventRepository
import com.sundbybergsit.cromfortune.data.portfolio.stocks.AssetTransactionRepository
import com.sundbybergsit.cromfortune.data.portfolio.stocks.StockEventRepository
import com.sundbybergsit.cromfortune.data.portfolio.stocks.StockOrderRepository
import com.sundbybergsit.cromfortune.data.marketdata.stocks.StockPriceRepository
import com.sundbybergsit.cromfortune.data.portfolio.stocks.StockSplitRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.util.Currency

class HomeViewModel(
    private val portfolioRepository: PortfolioRepository,
    private val ioDispatcher: CoroutineDispatcher,
    private val assetTransactionRepositoryFactory: (Context, String) -> AssetTransactionApi = { ctx, name -> AssetTransactionRepository(ctx, name) },
    private val stockOrderRepositoryFactory: (Context, String) -> StockOrderApi = { ctx, name -> StockOrderRepository(ctx, name) },
    private val stockSplitRepositoryFactory: (Context, String) -> StockSplitApi = { ctx, name -> StockSplitRepository(ctx, porfolioName = name) },
    private val notificationsRepositoryFactory: (Context) -> NotificationsRepository = { ctx -> NotificationsRepositoryImpl(ctx) },
    private val cryptoTransactionMigrationFactory: (Context) -> CryptoTransactionMigration = { ctx ->
        CryptoTransactionMigration { portfolioName -> AssetTransactionRepository(ctx, portfolioName) }
    }
) : ViewModel() {

    companion object {

        const val TAG: String = "HomeViewModel"

    }

    internal fun getOpinionatedStockOrders(
        stockEvents: List<StockEvent>,
        recommendationAlgorithm: RecommendationAlgorithm,
    ): List<OpinionatedStockOrderWrapper> {
        val stockOrderEvents = stockEvents.filter { it.stockOrder != null }
        if (stockOrderEvents.isEmpty()) return emptyList()
        val currencyRateInSek = CurrencyRateRepository.currencyRates.value
            .find { rate -> rate.iso4217CurrencySymbol == stockOrderEvents.first().stockOrder!!.currency }
            ?.rateInSek ?: 1.0
        return stockOrderEvents.map { event ->
            val order = checkNotNull(event.stockOrder)
            OpinionatedStockOrderWrapper(
                stockOrder = order,
                recommendation = recommendationAlgorithm.getRecommendation(
                    stockPrice = StockPrice(
                        stockSymbol = order.name,
                        currency = Currency.getInstance(order.currency),
                        price = order.pricePerStock,
                    ),
                    currencyRateInSek = currencyRateInSek,
                    commissionFee = order.commissionFee,
                    stockEvents = stockOrderEvents.subList(0, stockOrderEvents.indexOf(event)).toSet(),
                    timeInMillis = event.dateInMillis,
                ),
            )
        }
    }

    private val _portfoliosStateFlow: MutableStateFlow<MutableMap<String, ViewState>> = MutableStateFlow(mutableMapOf())
    internal val portfoliosStateFlow: StateFlow<Map<String, ViewState>> = _portfoliosStateFlow.asStateFlow()

    private var showAll = false

    val changedPagerMutableStateFlow: MutableStateFlow<Boolean> = MutableStateFlow(false)

    val refreshStatusStateFlow = AssetRefreshStatusRepository.status

    init {

        val allPortfolioNames = PortfolioRepository.portfolioNamesStateFlow.value
        val portfolioViewStates: MutableMap<String, ViewState> = mutableMapOf()
        for (portfolioName in allPortfolioNames.iterator()) {
            Log.d(TAG, "Adding portfolio $portfolioName")
            portfolioViewStates[portfolioName] =
                ViewState(listOf(), readOnly = portfolioName == PortfolioRepository.CROM_PORTFOLIO_NAME)
        }
        _portfoliosStateFlow.value = portfolioViewStates
    }

    private fun replayCromStock(
        stockEvents: List<StockEvent>,
        notifications: List<NotificationMessage>,
        recommendationAlgorithm: RecommendationAlgorithm,
        cromCashWallet: SimulatedCashWallet,
        userSimulatedCashWallet: SimulatedCashWallet,
    ): PortfolioItem {
        val decisionMoments = (
            stockEvents.map { event -> CromDecisionMoment(event.dateInMillis, stockEvent = event) } +
                notifications.map { notification ->
                    CromDecisionMoment(notification.dateInMillis, notification = notification)
                }
            ).sortedBy(CromDecisionMoment::dateInMillis)
        var stockOrderAggregate: StockOrderAggregate? = null
        val cromSortedStockEvents: MutableList<StockEvent> = mutableListOf()
        for (moment in decisionMoments) {
            val notification = moment.notification
            if (notification != null) {
                val aggregate = stockOrderAggregate ?: continue
                val possibleNewStockEvent = aggregate.applyNotificationForRecommendedEvent(
                    notification = notification,
                    existingEvents = cromSortedStockEvents,
                    recommendationAlgorithm = recommendationAlgorithm,
                    cromCashWallet = cromCashWallet
                )
                if (possibleNewStockEvent != null) {
                    cromSortedStockEvents.add(possibleNewStockEvent)
                    aggregate.aggregate(possibleNewStockEvent)
                }
                continue
            }
            val stockEvent = checkNotNull(moment.stockEvent)
            if (stockOrderAggregate == null && stockEvent.stockSplit != null) {
                // Ignore splits before first stock order
            } else if (stockOrderAggregate == null) {
                val stockOrder = checkNotNull(stockEvent.stockOrder)
                if (stockOrder.orderAction == "Buy") {
                    val rateInSek = CurrencyRateRepository.currencyRates.value
                        .find { currencyRate -> currencyRate.iso4217CurrencySymbol == stockOrder.currency }
                        ?.rateInSek ?: 1.0
                    val outsideCapital = userSimulatedCashWallet.buyWithTopUp(
                        quantity = stockOrder.quantity,
                        pricePerStock = stockOrder.pricePerStock,
                        rateInSek = rateInSek,
                        commissionFeeSek = stockOrder.commissionFee
                    )
                    cromCashWallet.fund(amountSek = outsideCapital)
                }
                Log.d(TAG, "Creating Crom aggregate for [${stockOrder.name}] with ${decisionMoments.size} decision moment(s)")
                val stockName = AssetCatalog.findById(stockOrder.assetId)?.displayName ?: stockOrder.name
                stockOrderAggregate = StockOrderAggregate(
                    rateInSek = CurrencyRateRepository.currencyRates.value
                        .find { currencyRate -> currencyRate.iso4217CurrencySymbol == stockOrder.currency }?.rateInSek
                        ?: 1.0,
                    displayName = "$stockName (${stockOrder.name})", stockSymbol = stockOrder.name,
                    currency = Currency.getInstance(stockOrder.currency)
                )
                cromSortedStockEvents.add(stockEvent)
                stockOrderAggregate.aggregate(stockEvent)
            } else if (stockEvent.stockOrder != null) {
                val stockOrder = stockEvent.stockOrder!!
                if (stockOrder.orderAction == "Dividend") {
                    val cromQty = stockOrderAggregate.getExactQuantity()
                    if (cromQty.signum() > 0) {
                        val cromDividendOrder = stockOrder.copy(quantity = cromQty)
                        val cromDividendEvent = StockEvent(cromDividendOrder, null, stockEvent.dateInMillis)
                        cromSortedStockEvents.add(cromDividendEvent)
                        stockOrderAggregate.aggregate(cromDividendEvent)
                        cromCashWallet.dividend(
                            quantity = cromQty,
                            pricePerStock = stockOrder.pricePerStock,
                            rateInSek = stockOrderAggregate.rateInSek,
                            commissionFeeSek = stockOrder.commissionFee
                        )
                    }
                } else {
                    val possibleNewStockEvent: StockEvent? =
                        stockOrderAggregate.applyStockOrderForRecommendedEvent(
                            eventToConsider = stockEvent,
                            existingEvents = cromSortedStockEvents,
                            recommendationAlgorithm = recommendationAlgorithm,
                            cromCashWallet = cromCashWallet,
                            userSimulatedCashWallet = userSimulatedCashWallet
                        )
                    if (possibleNewStockEvent != null) {
                        cromSortedStockEvents.add(possibleNewStockEvent)
                        stockOrderAggregate.aggregate(possibleNewStockEvent)
                    }
                }
            } else {
                cromSortedStockEvents.add(stockEvent)
                stockOrderAggregate.aggregate(stockEvent)
            }
        }
        return PortfolioItem.fromStockCompatibility(checkNotNull(stockOrderAggregate), cromSortedStockEvents)
    }

    fun selectPortfolio(portfolioName: String) {
        PortfolioRepository.setCurrentPortfolio(portfolioName)
    }

    private fun refresh(context: Context) {
        val allPortfolioNames = PortfolioRepository.portfolioNamesStateFlow.value
        CurrencyRateRepository.currencyRates.value
            .find { it.iso4217CurrencySymbol == "USD" && it.rateInSek.isFinite() && it.rateInSek > 0.0 }
            ?.let { usdRate ->
                cryptoTransactionMigrationFactory(context).migrate(allPortfolioNames, usdRate.rateInSek)
            }
        val portfolioViewStates: MutableMap<String, ViewState> = mutableMapOf()
        for (portfolioName in allPortfolioNames) {
            if (portfolioName == PortfolioRepository.CROM_PORTFOLIO_NAME) {
                // This will be populated through the default portfolio which is used as reference
                continue
            }
            Log.d(TAG, "Adding $portfolioName portfolio")
            val allHoldings = assetHoldings(context, portfolioName)
            val visibleHoldings = allHoldings.filter { item -> showAll || item.quantity.signum() != 0 }
            portfolioViewStates[portfolioName] = ViewState(
                items = visibleHoldings,
                allItems = allHoldings,
                readOnly = false
            )
            if (portfolioName == PortfolioRepository.DEFAULT_PORTFOLIO_NAME) {
                Log.d(TAG, "Adding Crom portfolio")
                val recommendationAlgorithm = CromFortuneV1RecommendationAlgorithm()
                val cromCashWallet = SimulatedCashWallet()
                val userSimulatedCashWallet = SimulatedCashWallet()
                val cromNotifications = notificationsRepositoryFactory(context).list().filter { notification ->
                    notification.portfolioName == PortfolioRepository.DEFAULT_PORTFOLIO_NAME &&
                        notification.stockSymbol != null && notification.pricePerStock != null
                }
                val allCromStocks = cromStocks(
                    context = context,
                    portfolioName = PortfolioRepository.DEFAULT_PORTFOLIO_NAME,
                    includeAsset = { order -> recommendationAlgorithm.supports(order.assetType) },
                    replay = { stockEvents ->
                        replayCromStock(
                            stockEvents = stockEvents,
                            notifications = cromNotifications.filter { notification ->
                                notification.stockSymbol == stockEvents.firstNotNullOfOrNull { it.stockOrder }?.name
                            },
                            recommendationAlgorithm = recommendationAlgorithm,
                            cromCashWallet = cromCashWallet,
                            userSimulatedCashWallet = userSimulatedCashWallet
                        )
                    }) + cromCryptoFirstPurchases(context)

                val visibleCromStocks = allCromStocks.filter { item -> showAll || item.quantity.signum() != 0 }

                portfolioViewStates[PortfolioRepository.CROM_PORTFOLIO_NAME] = ViewState(
                    items = visibleCromStocks,
                    allItems = allCromStocks,
                    readOnly = true,
                    cromCreditSek = cromCashWallet.creditSek
                )
            }
        }
        _portfoliosStateFlow.value = portfolioViewStates
    }

    fun save(context: Context, stockSplit: StockSplit) {
        Log.i(TAG, "save(stockSplit=[$stockSplit])")
        val selectedPortfolioName = PortfolioRepository.selectedPortfolioNameStateFlow.value
        val stockSplitRepository = stockSplitRepositoryFactory(context, selectedPortfolioName)
        if (stockSplitRepository.list(stockSplit.name).isNotEmpty()) {
            val existingSplits = stockSplitRepository.list(stockSplit.name)
            stockSplitRepository.putAll(stockSplit.name, existingSplits.toMutableSet() + stockSplit)
        } else {
            stockSplitRepository.putReplacingAll(stockSplit.name, stockSplit)
        }
        refresh(context)
    }

    fun save(context: Context, portfolioName: String, stockOrder: StockOrder) {
        Log.i(TAG, "save(portfolioName=[$portfolioName], stockOrder=[$stockOrder])")
        val assetTransactionRepository = assetTransactionRepositoryFactory(context, portfolioName)
        val transaction = AssetTransaction.fromStockOrder(stockOrder)
        val existingTransactions = assetTransactionRepository.list(transaction.assetId)
        assetTransactionRepository.putAll(transaction.assetId, existingTransactions + transaction)
        refresh(context)
    }

    fun save(context: Context, portfolioName: String, transaction: AssetTransaction) {
        Log.i(TAG, "save(portfolioName=[$portfolioName], transaction=[$transaction])")
        val repository = assetTransactionRepositoryFactory(context, portfolioName)
        repository.putAll(transaction.assetId, repository.list(transaction.assetId) + transaction)
        refresh(context)
    }

    fun remove(context: Context, portfolioName: String, transaction: AssetTransaction) {
        Log.i(TAG, "remove(portfolioName=[$portfolioName], transaction=[$transaction])")
        assetTransactionRepositoryFactory(context, portfolioName).remove(transaction)
        refresh(context)
    }

    fun removeStock(context: Context, portfolioName: String, stockSymbol: String) {
        Log.i(TAG, "removeStock(portfolioName=[$portfolioName], stockSymbol=[$stockSymbol])")
        val assetEventRepository = AssetEventRepository(context = context, portfolioName = portfolioName)
        assetEventRepository.remove(stockSymbol)
        refresh(context)
    }

    fun update(context: Context, portfolioName: String, original: StockSplit, updated: StockSplit) {
        Log.i(TAG, "update(portfolioName=[$portfolioName], original=[$original], updated=[$updated])")
        stockSplitRepositoryFactory(context, portfolioName).update(original, updated)
        refresh(context)
    }

    fun remove(context: Context, portfolioName: String, stockSplit: StockSplit) {
        Log.i(TAG, "remove(portfolioName=[$portfolioName], stockSplit=[$stockSplit])")
        stockSplitRepositoryFactory(context, portfolioName).remove(stockSplit)
        refresh(context)
    }

    fun update(
        context: Context,
        portfolioName: String,
        original: AssetTransaction,
        updated: AssetTransaction
    ) {
        Log.i(TAG, "update(portfolioName=[$portfolioName], original=[$original], updated=[$updated])")
        assetTransactionRepositoryFactory(context, portfolioName).update(original, updated)
        refresh(context)
    }

    private fun cromStocks(
        context: Context,
        portfolioName: String,
        includeAsset: (StockOrder) -> Boolean,
        replay: (List<StockEvent>) -> PortfolioItem
    ): List<PortfolioItem> {
        val stockEventApi: StockEventApi = StockEventRepository(
            context = context,
            portfolioName = portfolioName,
            stockOrderApi = stockOrderRepositoryFactory(context, portfolioName),
            stockSplitApi = stockSplitRepositoryFactory(context, portfolioName)
        )
        val items: MutableList<PortfolioItem> = mutableListOf()
        for (stockSymbol in stockEventApi.listOfStockNames().sorted()) {
            val stockEvents: List<StockEvent> = stockEventApi.list(stockSymbol)
            if (stockEvents.isEmpty()) {
                // Preventive cleanup, https://github.com/Sundbybergs-IT/Crom-Fortune/issues/20
                stockEventApi.remove(stockSymbol)
            } else {
                val sortedStockOrders: List<StockEvent> = stockEvents.sortedBy { event -> event.dateInMillis }
                val firstOrder = sortedStockOrders.firstNotNullOfOrNull(StockEvent::stockOrder)
                if (firstOrder != null && !includeAsset(firstOrder)) {
                    continue
                }
                val item = replay(sortedStockOrders)
                if (!showAll && item.quantity.signum() == 0) {
                    Log.i(TAG, "Hiding this stock because of the filter option.")
                } else {
                    items.add(item)
                }
            }
        }
        return items.sortedBy(PortfolioItem::displayName)
    }

    private fun assetHoldings(context: Context, portfolioName: String): List<PortfolioItem> {
        val repository = AssetEventRepository(
            context = context,
            portfolioName = portfolioName,
            transactionApi = assetTransactionRepositoryFactory(context, portfolioName),
            stockSplitApi = stockSplitRepositoryFactory(context, portfolioName)
        )
        return repository.assetIds().mapNotNull { assetId ->
            val events = repository.list(assetId).sortedWith(assetEventChronologicalComparator)
            val firstTransaction = events.firstNotNullOfOrNull { event -> event.transaction } ?: return@mapNotNull null
            val catalogAsset = AssetCatalog.findById(assetId)
            val rate = CurrencyRateRepository.currencyRates.value
                .find { it.iso4217CurrencySymbol == firstTransaction.quoteCurrencyCode && it.rateInSek.isFinite() && it.rateInSek > 0.0 }
                ?.rateInSek?.toBigDecimal()
                ?: if (firstTransaction.assetType == AssetType.CRYPTO && firstTransaction.quoteCurrencyCode == "USD") {
                    return@mapNotNull null
                } else BigDecimal.ONE
            val holding = AssetHolding(
                assetId = assetId,
                assetType = firstTransaction.assetType,
                symbol = firstTransaction.symbol,
                displayName = catalogAsset?.displayName ?: firstTransaction.displayName,
                quoteCurrency = firstTransaction.quoteCurrency,
                rateInSek = rate
            )
            events.forEach(holding::aggregate)
            PortfolioItem.fromAssetHolding(holding)
        }.sortedBy(PortfolioItem::displayName)
    }

    fun getSharesHeldOnExDate(context: Context, portfolioName: String, assetId: String, dateInMillis: Long): BigDecimal {
        val repository = AssetEventRepository(
            context = context,
            portfolioName = portfolioName,
            transactionApi = assetTransactionRepositoryFactory(context, portfolioName),
            stockSplitApi = stockSplitRepositoryFactory(context, portfolioName)
        )
        val events = repository.list(assetId).sortedWith(assetEventChronologicalComparator)
        val firstTransaction = events.firstNotNullOfOrNull { event -> event.transaction } ?: return BigDecimal.ZERO
        val catalogAsset = AssetCatalog.findById(assetId)
        val rate = CurrencyRateRepository.currencyRates.value
            .find { it.iso4217CurrencySymbol == firstTransaction.quoteCurrencyCode && it.rateInSek.isFinite() && it.rateInSek > 0.0 }
            ?.rateInSek?.toBigDecimal()
            ?: if (firstTransaction.assetType == AssetType.CRYPTO && firstTransaction.quoteCurrencyCode == "USD") {
                return BigDecimal.ZERO
            } else BigDecimal.ONE
        val holding = AssetHolding(
            assetId = assetId,
            assetType = firstTransaction.assetType,
            symbol = firstTransaction.symbol,
            displayName = catalogAsset?.displayName ?: firstTransaction.displayName,
            quoteCurrency = firstTransaction.quoteCurrency,
            rateInSek = rate
        )
        events.forEach(holding::aggregate)
        return holding.quantityAtExDate(dateInMillis)
    }

    private fun cromCryptoFirstPurchases(context: Context): List<PortfolioItem> {
        val repository = AssetEventRepository(
            context = context,
            portfolioName = PortfolioRepository.DEFAULT_PORTFOLIO_NAME,
            transactionApi = assetTransactionRepositoryFactory(context, PortfolioRepository.DEFAULT_PORTFOLIO_NAME),
            stockSplitApi = stockSplitRepositoryFactory(context, PortfolioRepository.DEFAULT_PORTFOLIO_NAME)
        )
        return repository.assetIds().mapNotNull { assetId ->
            val firstEvent = repository.list(assetId).firstCryptoPurchase() ?: return@mapNotNull null
            val transaction = checkNotNull(firstEvent.transaction)
            val catalogAsset = AssetCatalog.findById(assetId)
            val rate = CurrencyRateRepository.currencyRates.value
                .find { it.iso4217CurrencySymbol == transaction.quoteCurrencyCode && it.rateInSek.isFinite() && it.rateInSek > 0.0 }
                ?.rateInSek?.toBigDecimal()
                ?: if (transaction.assetType == AssetType.CRYPTO && transaction.quoteCurrencyCode == "USD") {
                    return@mapNotNull null
                } else BigDecimal.ONE
            val holding = AssetHolding(
                assetId = assetId,
                assetType = transaction.assetType,
                symbol = transaction.symbol,
                displayName = catalogAsset?.displayName ?: transaction.displayName,
                quoteCurrency = transaction.quoteCurrency,
                rateInSek = rate
            )
            holding.aggregate(firstEvent)
            PortfolioItem.fromAssetHolding(holding)
        }.sortedBy(PortfolioItem::displayName)
    }

    fun refreshAutomatically(context: Context) {
        viewModelScope.launch(ioDispatcher) {
            refresh(context)
            if (!AssetRefreshCoordinator.shouldRefreshAutomatically(context)) {
                Log.i(TAG, "Skipping automatic refresh because current data is recent.")
                return@launch
            }
            try {
                refreshDataInternal(context, RefreshTrigger.BACKGROUND)
            } catch (error: Exception) {
                Log.e(TAG, "Automatic refresh failed", error)
            }
        }
    }

    fun refreshData(context: Context, onFinished: () -> Unit = {}) {
        viewModelScope.launch(ioDispatcher) {
            refresh(context)
            try {
                refreshDataInternal(context, RefreshTrigger.MANUAL)
                onFinished.invoke()
            } catch (e: Exception) {
                Log.e(TAG, "refreshData failed", e)
                DialogHandler.showSnack(context.getString(R.string.generic_error_network))
            }
        }
    }

    private fun refreshDataInternal(context: Context, trigger: RefreshTrigger) {
        val outcome = AssetRefreshCoordinator.refresh(
            context = context,
            portfolioRepository = portfolioRepository,
            trigger = trigger
        )
        refresh(context)
        Log.i(TAG, "Refresh completed: $outcome")
    }

    fun showAll(context: Context) {
        showAll = true
        refresh(context)
    }

    fun showCurrent(context: Context) {
        showAll = false
        refresh(context)
    }

    fun sortNameAscending(portfolioName: String) {
        updatePortfolioState(portfolioName, SortOrder.NAME_ASCENDING) { oldViewState ->
            oldViewState.items.sortedBy { item -> item.displayName }
        }
    }

    fun sortNameDescending(portfolioName: String) {
        updatePortfolioState(portfolioName, SortOrder.NAME_DESCENDING) { oldViewState ->
            oldViewState.items.sortedByDescending { item -> item.displayName }
        }
    }

    fun sortProfitAscending(portfolioName: String) {
        updatePortfolioState(portfolioName, SortOrder.PROFIT_ASCENDING) { oldViewState ->
            oldViewState.items.sortedBy { item ->
                StockPriceRepository.getAssetPrice(item.assetId)?.let { price -> item.profit(price.price) }
            }
        }
    }

    fun sortProfitDescending(portfolioName: String) {
        updatePortfolioState(portfolioName, SortOrder.PROFIT_DESCENDING) { oldViewState ->
            oldViewState.items.sortedByDescending { item ->
                StockPriceRepository.getAssetPrice(item.assetId)?.let { price -> item.profit(price.price) }
            }
        }
    }

    private fun updatePortfolioState(
        portfolioName: String,
        sortOrder: SortOrder,
        updateItems: (ViewState) -> List<PortfolioItem>
    ) {
        val currentState = _portfoliosStateFlow.value
        val oldViewState = checkNotNull(currentState[portfolioName])
        _portfoliosStateFlow.value = currentState.toMutableMap().apply {
            put(
                portfolioName,
                ViewState(
                    items = updateItems(oldViewState),
                    readOnly = oldViewState.readOnly,
                    cromCreditSek = oldViewState.cromCreditSek,
                    sortOrder = sortOrder
                )
            )
        }
    }

    fun savePortfolio(context: Context, portfolioName: String) {
        Log.i(TAG, "Save new portfolio: $portfolioName")
        PortfolioRepository.saveNew(portfolioName = portfolioName)
        refresh(context)
    }

    fun removePortfolio(context: Context, portfolioName: String): Boolean {
        Log.i(TAG, "Remove portfolio: $portfolioName")
        val removed = portfolioRepository.remove(context, portfolioName)
        if (removed) refresh(context)
        return removed
    }

    internal class ViewState(
        val items: List<PortfolioItem>,
        val allItems: List<PortfolioItem> = items,
        val readOnly: Boolean,
        val cromCreditSek: BigDecimal? = null,
        val sortOrder: SortOrder = SortOrder.NAME_ASCENDING
    )

    enum class SortOrder {
        NAME_ASCENDING,
        NAME_DESCENDING,
        PROFIT_ASCENDING,
        PROFIT_DESCENDING
    }

    private data class CromDecisionMoment(
        val dateInMillis: Long,
        val stockEvent: StockEvent? = null,
        val notification: NotificationMessage? = null
    )

}

internal fun Iterable<AssetEvent>.firstCryptoPurchase(): AssetEvent? =
    filter { event ->
        event.assetType == AssetType.CRYPTO &&
            event.transaction?.action == TransactionAction.BUY
    }.minWithOrNull(assetEventChronologicalComparator)
