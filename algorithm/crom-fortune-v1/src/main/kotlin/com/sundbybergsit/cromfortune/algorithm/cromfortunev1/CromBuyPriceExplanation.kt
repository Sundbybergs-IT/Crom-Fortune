package com.sundbybergsit.cromfortune.algorithm.cromfortunev1

import com.sundbybergsit.cromfortune.algorithm.core.BuyStockCommand
import com.sundbybergsit.cromfortune.domain.StockEvent
import com.sundbybergsit.cromfortune.domain.StockPrice

/** Read-only estimate of the highest price at which the current rules would buy. */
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

fun CromFortuneV1RecommendationAlgorithm.explainRequiredBuyPrice(
    stockPrice: StockPrice,
    currencyRateInSek: Double,
    commissionFeeInSek: Double,
    stockEvents: Collection<StockEvent>,
    timeInMillis: Long
): CromBuyPriceExplanation {
    val current = stockPrice.price
    val recommendationAtCurrent = getRecommendation(
        stockPrice, currencyRateInSek, commissionFeeInSek, stockEvents, timeInMillis
    )?.command
    if (recommendationAtCurrent is BuyStockCommand) {
        return CromBuyPriceExplanation(
            stockPrice.stockSymbol, timeInMillis, current, current,
            "Croms regler ger köp vid senast hämtade kurs."
        )
    }

    var low = 0.000001
    var high = current.coerceAtLeast(0.000001)
    repeat(50) {
        val candidate = (low + high) / 2.0
        val result = getRecommendation(
            stockPrice.copy(price = candidate),
            currencyRateInSek,
            commissionFeeInSek,
            stockEvents,
            timeInMillis
        )?.command
        if (result is BuyStockCommand) low = candidate else high = candidate
    }
    return CromBuyPriceExplanation(
        stockPrice.stockSymbol,
        timeInMillis,
        current,
        low.takeIf { it > 0.000001 },
        if (low > 0.000001) {
            "Köp blir möjligt vid denna prisnivå, om övriga villkor förblir oförändrade."
        } else {
            "Ingen köpgräns kunde beräknas från tillgänglig historik."
        }
    )
}
