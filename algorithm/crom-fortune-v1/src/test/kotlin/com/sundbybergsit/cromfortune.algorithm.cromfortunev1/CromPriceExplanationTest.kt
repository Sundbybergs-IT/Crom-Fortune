package com.sundbybergsit.cromfortune.algorithm.cromfortunev1

import com.sundbybergsit.cromfortune.domain.StockPrice
import java.util.Currency
import org.junit.Assert.assertTrue
import org.junit.Test

class CromPriceExplanationTest {
    private val algorithm = CromFortuneV1RecommendationAlgorithm()
    private val price = StockPrice("EOLU-B.ST", Currency.getInstance("SEK"), 100.0)

    @Test
    fun `required buy price is read only and returns a bounded value`() {
        val result = algorithm.explainRequiredBuyPrice(price, 1.0, 0.0, emptyList(), 1_000_000L)
        assertTrue(result.requiredPriceAtMost == null || result.requiredPriceAtMost <= result.currentPrice)
    }

    @Test
    fun `required sell price returns a non negative threshold`() {
        val result = algorithm.explainRequiredSellPrice(price, 1.0, 0.0, emptyList(), 1_000_000L)
        assertTrue(result.requiredPriceAtLeast == null || result.requiredPriceAtLeast >= 0.0)
    }
}
