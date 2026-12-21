package com.sundbybergsit.cromfortune.data.portfolio.screen

import android.content.Context
import com.sundbybergsit.cromfortune.algorithm.api.RecommendationAlgorithm
import com.sundbybergsit.cromfortune.algorithm.cromfortunev1.CromFortuneV1RecommendationAlgorithm
import com.sundbybergsit.cromfortune.data.marketdata.currencies.CurrencyRateRepository
import com.sundbybergsit.cromfortune.data.notifications.NotificationsRepositoryImpl
import com.sundbybergsit.cromfortune.data.portfolio.PortfolioRepository
import com.sundbybergsit.cromfortune.data.portfolio.stocks.AssetEventRepository
import com.sundbybergsit.cromfortune.data.portfolio.stocks.StockEventRepository
import com.sundbybergsit.cromfortune.data.portfolio.stocks.StockOrderRepository
import com.sundbybergsit.cromfortune.data.portfolio.stocks.StockSplitRepository
import com.sundbybergsit.cromfortune.domain.AssetCatalog
import com.sundbybergsit.cromfortune.domain.AssetEvent
import com.sundbybergsit.cromfortune.domain.AssetHolding
import com.sundbybergsit.cromfortune.domain.AssetType
import com.sundbybergsit.cromfortune.domain.StockEvent
import com.sundbybergsit.cromfortune.domain.StockOrder
import com.sundbybergsit.cromfortune.domain.StockOrderAggregate
import com.sundbybergsit.cromfortune.domain.TransactionAction
import com.sundbybergsit.cromfortune.domain.assetEventChronologicalComparator
import com.sundbybergsit.cromfortune.domain.notifications.NotificationMessage
import java.math.BigDecimal
import java.util.Currency

/** Reads portfolio presentation data without creating or depending on HomeViewModel. */
class PortfolioScreenStateReader(private val context: Context) {
    fun read(showAll: Boolean = false): Map<String, PortfolioScreenState> {
        val names = PortfolioRepository.portfolioNamesStateFlow.value
        val states = linkedMapOf<String, PortfolioScreenState>()
        names.filterNot { it == PortfolioRepository.CROM_PORTFOLIO_NAME }.forEach { name ->
            val items = assetHoldings(name).filter { showAll || it.quantity.signum() != 0 }
            states[name] = PortfolioScreenState(items = items)
            if (name == PortfolioRepository.DEFAULT_PORTFOLIO_NAME) {
                val cash = SimulatedCashWallet()
                val userCash = SimulatedCashWallet()
                val algorithm = CromFortuneV1RecommendationAlgorithm()
                val notifications = NotificationsRepositoryImpl(context).list().filter {
                    it.portfolioName == name && it.stockSymbol != null && it.pricePerStock != null
                }
                val cromItems = cromStocks(name, algorithm) { events ->
                    replayStock(
                        stockEvents = events,
                        notifications = notifications.filter { notification ->
                            notification.stockSymbol == events.firstNotNullOfOrNull { it.stockOrder }?.name
                        },
                        recommendationAlgorithm = algorithm,
                        cromCashWallet = cash,
                        userSimulatedCashWallet = userCash
                    )
                } + cromCryptoFirstPurchases()
                states[PortfolioRepository.CROM_PORTFOLIO_NAME] = PortfolioScreenState(
                    items = cromItems.filter { showAll || it.quantity.signum() != 0 },
                    cromCreditSek = cash.creditSek
                )
            }
        }
        return states
    }

    private fun assetHoldings(portfolioName: String): List<PortfolioScreenItem> {
        val repository = AssetEventRepository(context, portfolioName)
        return repository.assetIds().mapNotNull { assetId ->
            val events = repository.list(assetId).sortedWith(assetEventChronologicalComparator)
            val transaction = events.firstNotNullOfOrNull { it.transaction } ?: return@mapNotNull null
            val rate = CurrencyRateRepository.currencyRates.value.find {
                it.iso4217CurrencySymbol == transaction.quoteCurrencyCode && it.rateInSek.isFinite() && it.rateInSek > 0.0
            }?.rateInSek?.toBigDecimal() ?: if (transaction.assetType == AssetType.CRYPTO && transaction.quoteCurrencyCode == "USD") return@mapNotNull null else BigDecimal.ONE
            val holding = AssetHolding(assetId, transaction.assetType, transaction.symbol, AssetCatalog.findById(assetId)?.displayName ?: transaction.displayName, transaction.quoteCurrency, rate)
            events.forEach(holding::aggregate)
            itemFromHolding(holding)
        }.sortedBy { it.displayName }
    }

    private fun cromCryptoFirstPurchases(): List<PortfolioScreenItem> {
        val repository = AssetEventRepository(context, PortfolioRepository.DEFAULT_PORTFOLIO_NAME)
        return repository.assetIds().mapNotNull { assetId ->
            val event = repository.list(assetId).filter { it.assetType == AssetType.CRYPTO && it.transaction?.action == TransactionAction.BUY }.minWithOrNull(assetEventChronologicalComparator) ?: return@mapNotNull null
            val transaction = checkNotNull(event.transaction)
            val rate = CurrencyRateRepository.currencyRates.value.find { it.iso4217CurrencySymbol == transaction.quoteCurrencyCode && it.rateInSek.isFinite() && it.rateInSek > 0.0 }?.rateInSek?.toBigDecimal() ?: if (transaction.quoteCurrencyCode == "USD") return@mapNotNull null else BigDecimal.ONE
            val holding = AssetHolding(assetId, transaction.assetType, transaction.symbol, AssetCatalog.findById(assetId)?.displayName ?: transaction.displayName, transaction.quoteCurrency, rate)
            holding.aggregate(event)
            itemFromHolding(holding)
        }.sortedBy { it.displayName }
    }

    private fun replayStock(
        stockEvents: List<StockEvent>,
        notifications: List<NotificationMessage>,
        recommendationAlgorithm: RecommendationAlgorithm,
        cromCashWallet: SimulatedCashWallet,
        userSimulatedCashWallet: SimulatedCashWallet,
    ): ReplayItem {
        val moments = (stockEvents.map { CromDecisionMoment(it.dateInMillis, stockEvent = it) } +
            notifications.map { CromDecisionMoment(it.dateInMillis, notification = it) })
            .sortedBy { it.dateInMillis }
        var aggregate: StockOrderAggregate? = null
        val replayed = mutableListOf<StockEvent>()
        moments.forEach { moment ->
            val notification = moment.notification
            if (notification != null) {
                val current = aggregate ?: return@forEach
                current.applyNotificationForRecommendedEvent(notification, replayed, recommendationAlgorithm, cromCashWallet)?.let {
                    replayed += it
                    current.aggregate(it)
                }
                return@forEach
            }
            val event = checkNotNull(moment.stockEvent)
            if (aggregate == null) {
                val order = checkNotNull(event.stockOrder)
                if (order.orderAction == "Buy") {
                    val rate = CurrencyRateRepository.currencyRates.value.find { it.iso4217CurrencySymbol == order.currency }?.rateInSek ?: 1.0
                    cromCashWallet.fund(userSimulatedCashWallet.buyWithTopUp(order.quantity, order.pricePerStock, rate, order.commissionFee))
                }
                aggregate = StockOrderAggregate(
                    rateInSek = CurrencyRateRepository.currencyRates.value.find { it.iso4217CurrencySymbol == order.currency }?.rateInSek ?: 1.0,
                    displayName = "${AssetCatalog.findById(order.assetId)?.displayName ?: order.name} (${order.name})",
                    stockSymbol = order.name,
                    currency = Currency.getInstance(order.currency)
                )
                replayed += event
                aggregate.aggregate(event)
            } else {
                val order = event.stockOrder
                if (order?.orderAction == "Dividend") {
                    val quantity = aggregate.getExactQuantity()
                    if (quantity.signum() > 0) {
                        val dividend = StockEvent(order.copy(quantity = quantity), null, event.dateInMillis)
                        replayed += dividend
                        aggregate.aggregate(dividend)
                        cromCashWallet.dividend(quantity, order.pricePerStock, aggregate.rateInSek, order.commissionFee)
                    }
                } else if (order != null) {
                    val possible = aggregate.applyStockOrderForRecommendedEvent(event, replayed, recommendationAlgorithm, cromCashWallet, userSimulatedCashWallet)
                    if (possible != null) { replayed += possible; aggregate.aggregate(possible) }
                } else {
                    replayed += event
                    aggregate.aggregate(event)
                }
            }
        }
        val result = checkNotNull(aggregate)
        return ReplayItem("stock:${result.stockSymbol}", result.displayName, result.stockSymbol, result.currency, result.getExactQuantity(), replayed)
    }

    private data class CromDecisionMoment(val dateInMillis: Long, val stockEvent: StockEvent? = null, val notification: NotificationMessage? = null)

    private fun cromStocks(portfolioName: String, algorithm: RecommendationAlgorithm, replay: (List<StockEvent>) -> ReplayItem): List<PortfolioScreenItem> {
        val eventsApi = StockEventRepository(context, portfolioName, StockOrderRepository(context, portfolioName), StockSplitRepository(context, porfolioName = portfolioName))
        return eventsApi.listOfStockNames().sorted().mapNotNull { symbol ->
            val events = eventsApi.list(symbol).sortedBy { it.dateInMillis }
            if (events.isEmpty()) return@mapNotNull null
            val first = events.firstNotNullOfOrNull { it.stockOrder } ?: return@mapNotNull null
            if (!algorithm.supports(first.assetType)) return@mapNotNull null
            replay(events).toScreenItem()
        }.sortedBy { it.displayName }
    }

    private fun itemFromHolding(holding: AssetHolding) = PortfolioScreenItem(
        assetId = holding.assetId,
        displayName = (if (holding.assetType == AssetType.CRYPTO) "[CRYPTO] " else "") + "${holding.displayName} (${holding.symbol})",
        symbol = holding.symbol,
        currency = holding.quoteCurrency,
        quantity = holding.quantity,
        assetEvents = holding.events
    )
}

internal data class ReplayItem(
    val assetId: String,
    val displayName: String,
    val symbol: String,
    val currency: Currency,
    val quantity: BigDecimal,
    val events: List<StockEvent>
) {
    fun toScreenItem() = PortfolioScreenItem(assetId, displayName, symbol, currency, quantity, legacyStockEvents = events)
}

