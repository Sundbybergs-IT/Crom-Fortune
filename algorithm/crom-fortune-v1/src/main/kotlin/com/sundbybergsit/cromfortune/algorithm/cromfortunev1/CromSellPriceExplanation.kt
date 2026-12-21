package com.sundbybergsit.cromfortune.algorithm.cromfortunev1

import com.sundbybergsit.cromfortune.algorithm.core.SellStockCommand
import com.sundbybergsit.cromfortune.domain.StockEvent
import com.sundbybergsit.cromfortune.domain.StockPrice

data class CromSellPriceExplanation(
    val assetSymbol: String,
    val evaluatedAtMillis: Long,
    val currentPrice: Double,
    val requiredPriceAtLeast: Double?,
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
    val recommendation = getRecommendation(stockPrice, currencyRateInSek, commissionFeeInSek, stockEvents, timeInMillis)?.command
    if (recommendation is SellStockCommand) {
        return CromSellPriceExplanation(stockPrice.stockSymbol, timeInMillis, current, current, "Croms regler ger sälj vid senast hämtade kurs.")
    }
    var low = current.coerceAtLeast(0.000001)
    var high = low
    repeat(50) {
        high *= 2.0
        val result = getRecommendation(stockPrice.copy(price = high), currencyRateInSek, commissionFeeInSek, stockEvents, timeInMillis)?.command
        if (result is SellStockCommand) return@repeat
    }
    repeat(50) {
        val candidate = (low + high) / 2.0
        val result = getRecommendation(stockPrice.copy(price = candidate), currencyRateInSek, commissionFeeInSek, stockEvents, timeInMillis)?.command
        if (result is SellStockCommand) high = candidate else low = candidate
    }
    return CromSellPriceExplanation(stockPrice.stockSymbol, timeInMillis, current, high, "Sälj blir möjligt vid denna prisnivå, om övriga villkor förblir oförändrade.")
}
