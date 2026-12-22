package com.sundbybergsit.cromfortune.algorithm.cromfortunev1

import com.sundbybergsit.cromfortune.algorithm.core.SellStockCommand
import com.sundbybergsit.cromfortune.domain.StockEvent
import com.sundbybergsit.cromfortune.domain.StockPrice

enum class SellPriceStatus {
    ALREADY_ELIGIBLE,
    THRESHOLD_FOUND,
    NO_HOLDING,
    NO_THRESHOLD_FOUND
}

data class CromSellPriceExplanation(
    val assetSymbol: String,
    val evaluatedAtMillis: Long,
    val currentPrice: Double,
    val requiredPriceAtLeast: Double?,
    val status: SellPriceStatus,
    val reason: String
)

fun CromFortuneV1RecommendationAlgorithm.explainRequiredSellPrice(
    stockPrice: StockPrice,
    currencyRateInSek: Double,
    commissionFeeInSek: Double,
    stockEvents: Collection<StockEvent>,
    timeInMillis: Long
): CromSellPriceExplanation {
    val current = stockPrice.price
    val relevantEvents = stockEvents.filter { event ->
        event.stockOrder?.dateInMillis?.let { it <= timeInMillis } ?: true
    }
    val currentRecommendation = getRecommendation(stockPrice, currencyRateInSek, commissionFeeInSek, relevantEvents, timeInMillis)?.command
    if (currentRecommendation is SellStockCommand) {
        return CromSellPriceExplanation(stockPrice.stockSymbol, timeInMillis, current, current, SellPriceStatus.ALREADY_ELIGIBLE, "Säljvillkoren är uppfyllda vid senast hämtade kurs.")
    }

    val netQuantity = stockEvents
        .filter {
            it.stockOrder?.name == stockPrice.stockSymbol &&
                (it.stockOrder?.dateInMillis ?: Long.MIN_VALUE) <= timeInMillis
        }
        .fold(java.math.BigDecimal.ZERO) { quantity, event ->
            val order = event.stockOrder ?: return@fold quantity
            if (order.orderAction == "Buy") quantity + order.quantity else quantity - order.quantity
        }
    val hasHolding = netQuantity > java.math.BigDecimal.ZERO
    if (!hasHolding) {
        return CromSellPriceExplanation(stockPrice.stockSymbol, timeInMillis, current, null, SellPriceStatus.NO_HOLDING, "Ingen nettokvantitet finns att sälja i den tillhandahållna historiken.")
    }

    var low = current.coerceAtLeast(0.000001)
    var high = low
    var thresholdFound = false
    var searchStep = 0
    while (searchStep < 50 && !thresholdFound) {
        high *= 2.0
        val result = getRecommendation(
            stockPrice.copy(price = high),
            currencyRateInSek,
            commissionFeeInSek,
            relevantEvents,
            timeInMillis,
        )?.command
        if (result is SellStockCommand) {
            thresholdFound = true
        }
        searchStep++
    }
    if (!thresholdFound) {
        return CromSellPriceExplanation(stockPrice.stockSymbol, timeInMillis, current, null, SellPriceStatus.NO_THRESHOLD_FOUND, "Ingen säljtröskel hittades inom det beräknade prisintervallet.")
    }

    repeat(50) {
        val candidate = (low + high) / 2.0
        val result = getRecommendation(stockPrice.copy(price = candidate), currencyRateInSek, commissionFeeInSek, relevantEvents, timeInMillis)?.command
        if (result is SellStockCommand) high = candidate else low = candidate
    }
    return CromSellPriceExplanation(stockPrice.stockSymbol, timeInMillis, current, high, SellPriceStatus.THRESHOLD_FOUND, "Sälj blir möjligt vid denna prisnivå om övriga villkor förblir oförändrade.")
}
