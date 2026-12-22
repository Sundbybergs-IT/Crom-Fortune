package com.sundbybergsit.cromfortune.algorithm.cromfortunev1

import com.sundbybergsit.cromfortune.algorithm.core.BuyStockCommand
import com.sundbybergsit.cromfortune.domain.StockEvent
import com.sundbybergsit.cromfortune.domain.StockPrice

/** Read-only estimate of the threshold or recommendation at a hypothetical price. */
data class CromBuyPriceExplanation(
    val assetSymbol: String,
    val evaluatedAtMillis: Long,
    val currentPrice: Double,
    val requiredPriceAtMost: Double?,
    val reason: String
) {
    val formattedRequiredPriceAtMost: String
        get() = requiredPriceAtMost?.let { "%.2f".format(java.util.Locale.ROOT, it) } ?: "okänd"
}

data class CromBuyQuantityExplanation(
    val assetSymbol: String,
    val evaluatedAtMillis: Long,
    val action: String,
    val quantity: Int,
    val price: Double,
    val reason: String
)

fun CromFortuneV1RecommendationAlgorithm.explainBuyQuantityAtPrice(
    stockPrice: StockPrice,
    hypotheticalPrice: Double,
    currencyRateInSek: Double,
    commissionFeeInSek: Double,
    stockEvents: Collection<StockEvent>,
    timeInMillis: Long
): CromBuyQuantityExplanation {
    val recommendation = if (hypotheticalPrice.isFinite() && hypotheticalPrice > 0.0) {
        getRecommendation(stockPrice.copy(price = hypotheticalPrice), currencyRateInSek, commissionFeeInSek, stockEvents, timeInMillis)?.command
    } else null
    val buy = recommendation as? BuyStockCommand
    return CromBuyQuantityExplanation(
        assetSymbol = stockPrice.stockSymbol,
        evaluatedAtMillis = timeInMillis,
        action = if (buy != null) "köp" else "ingen åtgärd",
        quantity = buy?.quantity ?: 0,
        price = hypotheticalPrice,
        reason = if (buy != null) "Croms regler ger en köp­rekommendation vid det hypotetiska priset." else "Croms regler ger ingen köp­rekommendation vid det hypotetiska priset."
    )
}

fun CromFortuneV1RecommendationAlgorithm.explainRequiredBuyPrice(
    stockPrice: StockPrice,
    currencyRateInSek: Double,
    commissionFeeInSek: Double,
    stockEvents: Collection<StockEvent>,
    timeInMillis: Long
): CromBuyPriceExplanation {
    val current = stockPrice.price
    val recommendationAtCurrent = getRecommendation(stockPrice, currencyRateInSek, commissionFeeInSek, stockEvents, timeInMillis)?.command
    if (recommendationAtCurrent is BuyStockCommand) {
        return CromBuyPriceExplanation(stockPrice.stockSymbol, timeInMillis, current, current, "Croms regler ger köp vid senast hämtade kurs.")
    }
    var low = 0.000001
    var high = current.coerceAtLeast(0.000001)
    repeat(50) {
        val candidate = (low + high) / 2.0
        val result = getRecommendation(stockPrice.copy(price = candidate), currencyRateInSek, commissionFeeInSek, stockEvents, timeInMillis)?.command
        if (result is BuyStockCommand) low = candidate else high = candidate
    }
    return CromBuyPriceExplanation(
        assetSymbol = stockPrice.stockSymbol,
        evaluatedAtMillis = timeInMillis,
        currentPrice = current,
        requiredPriceAtMost = low.takeIf { it > 0.000001 },
        reason = if (low > 0.000001) {
            "Köp blir möjligt vid denna prisnivå, om övriga villkor förblir oförändrade."
        } else {
            "Prisdata och historik finns, men Croms regler ger ingen giltig köporder vid någon lägre prisnivå."
        }
    )
}
