package com.sundbybergsit.cromfortune.algorithm.cromfortunev1

import com.sundbybergsit.cromfortune.domain.StockEvent
import com.sundbybergsit.cromfortune.domain.StockPrice
import java.util.concurrent.TimeUnit

data class CromDecisionExplanation(
    val assetSymbol: String,
    val evaluatedAtMillis: Long,
    val recommendation: String,
    val reasons: List<String>,
    val criteria: List<String>
)

/**
 * Replays the public V1 rules at a historical point without placing an order or mutating data.
 * It intentionally reports criteria and blockers rather than claiming to recover an unrecorded
 * historical decision.
 */
fun CromFortuneV1RecommendationAlgorithm.explainDecision(
    stockPrice: StockPrice,
    currencyRateInSek: Double,
    commissionFeeInSek: Double,
    stockEvents: Collection<StockEvent>,
    timeInMillis: Long
): CromDecisionExplanation {
    val orders = stockEvents.mapNotNull { it.stockOrder }
        .filter { it.name == stockPrice.stockSymbol && it.dateInMillis <= timeInMillis }
        .sortedBy { it.dateInMillis }
    val criteria = listOf(
        "normal prisavvikelse=${CromFortuneV1RecommendationAlgorithm.NORMAL_DIFF_PERCENTAGE}",
        "maximalt köp=${CromFortuneV1RecommendationAlgorithm.MAX_PURCHASE_ORDER_IN_SEK} SEK",
        "frysperiod=${CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS} dagar",
        "courtage=${commissionFeeInSek} SEK",
        "valutakurs=${currencyRateInSek} SEK per ${stockPrice.currency.currencyCode}"
    )
    if (orders.isEmpty()) {
        return CromDecisionExplanation(
            stockPrice.stockSymbol,
            timeInMillis,
            "första köp kan vara möjligt",
            listOf("Ingen tidigare order för aktien finns i den tillhandahållna historiken."),
            criteria
        )
    }

    val lastOrder = orders.last()
    val daysSinceLastOrder = TimeUnit.MILLISECONDS.toDays(timeInMillis - lastOrder.dateInMillis)
    val reasons = mutableListOf<String>()
    if (daysSinceLastOrder < CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS) {
        reasons += "frysperioden är inte uppfylld (${daysSinceLastOrder} dagar sedan senaste order)"
    }
    val lastBuy = orders.lastOrNull { it.orderAction == "Buy" }
    if (lastBuy != null && stockPrice.price >= lastBuy.pricePerStock *
        (1 + CromFortuneV1RecommendationAlgorithm.NORMAL_DIFF_PERCENTAGE)
    ) {
        reasons += "priset ligger inte tillräckligt under relevant tidigare köpnivå"
    }
    if (reasons.isEmpty()) {
        reasons += "den exakta historiska orsaken kan inte fastställas utan sparad rekommendationslogg"
    }
    return CromDecisionExplanation(
        stockPrice.stockSymbol,
        timeInMillis,
        if (reasons.size == 1 && reasons.first().startsWith("den exakta")) "okänd" else "ingen köp-rekommendation enligt identifierade hinder",
        reasons,
        criteria
    )
}
