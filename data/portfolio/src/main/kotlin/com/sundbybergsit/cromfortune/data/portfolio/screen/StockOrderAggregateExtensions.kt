package com.sundbybergsit.cromfortune.data.portfolio.screen

import com.sundbybergsit.cromfortune.algorithm.api.RecommendationAlgorithm
import com.sundbybergsit.cromfortune.algorithm.core.BuyStockCommand
import com.sundbybergsit.cromfortune.algorithm.core.SellStockCommand
import com.sundbybergsit.cromfortune.domain.StockEvent
import com.sundbybergsit.cromfortune.domain.StockOrder
import com.sundbybergsit.cromfortune.domain.StockOrderAggregate
import com.sundbybergsit.cromfortune.domain.StockPrice
import com.sundbybergsit.cromfortune.domain.notifications.NotificationMessage
import java.math.BigDecimal

private const val COMMISSION_FEE = 39.0

fun StockOrderAggregate.applyStockOrderForRecommendedEvent(eventToConsider: StockEvent, existingEvents: List<StockEvent>, recommendationAlgorithm: RecommendationAlgorithm, cromCashWallet: SimulatedCashWallet, userSimulatedCashWallet: SimulatedCashWallet): StockEvent? {
    val stockOrder = checkNotNull(eventToConsider.stockOrder)
    when (stockOrder.orderAction) {
        "Buy" -> cromCashWallet.fund(userSimulatedCashWallet.buyWithTopUp(stockOrder.quantity, stockOrder.pricePerStock, rateInSek, stockOrder.commissionFee))
        "Sell" -> {
            userSimulatedCashWallet.sell(stockOrder.quantity, stockOrder.pricePerStock, rateInSek, stockOrder.commissionFee)
            if (stockOrder.pricePerStock == 0.0) {
                val cromQty = getExactQuantity()
                if (cromQty.signum() > 0) {
                    cromCashWallet.sell(cromQty, 0.0, rateInSek, 0.0)
                    return StockEvent(stockOrder.copy(quantity = cromQty, pricePerStock = 0.0, commissionFee = 0.0), null, eventToConsider.dateInMillis)
                }
                return null
            }
        }
        "Dividend" -> {
            userSimulatedCashWallet.dividend(stockOrder.quantity, stockOrder.pricePerStock, rateInSek, stockOrder.commissionFee)
            val cromQty = getExactQuantity()
            if (cromQty.signum() > 0) {
                cromCashWallet.dividend(cromQty, stockOrder.pricePerStock, rateInSek, stockOrder.commissionFee)
                return StockEvent(stockOrder.copy(quantity = cromQty), null, eventToConsider.dateInMillis)
            }
            return null
        }
    }
    return applyRecommendationAt(stockOrder.pricePerStock, eventToConsider.dateInMillis, existingEvents, recommendationAlgorithm, cromCashWallet)
}

fun StockOrderAggregate.applyNotificationForRecommendedEvent(notification: NotificationMessage, existingEvents: List<StockEvent>, recommendationAlgorithm: RecommendationAlgorithm, cromCashWallet: SimulatedCashWallet): StockEvent? =
    applyRecommendationAt(requireNotNull(notification.pricePerStock), notification.dateInMillis, existingEvents, recommendationAlgorithm, cromCashWallet)

private fun StockOrderAggregate.applyRecommendationAt(pricePerStock: Double, dateInMillis: Long, existingEvents: List<StockEvent>, recommendationAlgorithm: RecommendationAlgorithm, cromCashWallet: SimulatedCashWallet): StockEvent? {
    val recommendation = recommendationAlgorithm.getRecommendation(StockPrice(stockSymbol, currency, pricePerStock), rateInSek, COMMISSION_FEE, existingEvents.toSet(), dateInMillis)
    return when (val command = recommendation?.command) {
        is BuyStockCommand -> {
            val quantity = cromCashWallet.maximumAffordableQuantity(pricePerStock, rateInSek, COMMISSION_FEE).coerceAtMost(command.quantity())
            if (quantity == 0) return null
            val order = StockOrder("Buy", currency.toString(), dateInMillis, stockSymbol, pricePerStock, COMMISSION_FEE, quantity)
            cromCashWallet.buy(quantity, pricePerStock, rateInSek, COMMISSION_FEE)
            StockEvent(order, null, dateInMillis)
        }
        is SellStockCommand -> {
            val order = StockOrder("Sell", currency.toString(), dateInMillis, stockSymbol, pricePerStock, COMMISSION_FEE, command.quantity())
            cromCashWallet.sell(command.quantity(), pricePerStock, rateInSek, COMMISSION_FEE)
            StockEvent(order, null, dateInMillis)
        }
        else -> null
    }
}
