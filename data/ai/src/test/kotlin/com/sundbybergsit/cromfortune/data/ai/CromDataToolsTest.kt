package com.sundbybergsit.cromfortune.data.ai

import com.sundbybergsit.cromfortune.algorithm.cromfortunev1.CromBuyPriceExplanation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CromDataToolsTest {
    @Test
    fun publicToolContractHasOnlyReadOperations() {
        val methodNames = CromDataTools::class.java.methods.map { it.name }.toSet()
        assertTrue(methodNames.contains("portfolioSnapshot"))
        assertTrue(methodNames.contains("transactions"))
        assertFalse(methodNames.contains("save"))
        assertFalse(methodNames.contains("delete"))
        assertFalse(methodNames.contains("write"))
    }

    @Test
    fun executorOnlyAcceptsReadOnlyToolEnum() {
        val tools = object : CromDataTools {
            override fun portfolioSnapshot() = PortfolioSnapshot("test", emptyList(), 0)
            override fun transactions() = emptyList<TransactionSummary>()
            override fun cromScore() = CromScore(88)
            override fun decisionExplanation(assetSymbol: String, atTimeMillis: Long) = null
            override fun requiredBuyPrice(assetSymbol: String, atTimeMillis: Long) = null
            override fun requiredSellPrice(assetSymbol: String, atTimeMillis: Long) = null
        }
        val executor = CromReadOnlyToolExecutor(tools)
        assertEquals(
            CromToolResult.Portfolio(PortfolioSnapshot("test", emptyList(), 0)),
            executor.execute(CromToolCall(CromReadOnlyTool.PORTFOLIO_SNAPSHOT))
        )
        assertEquals(
            CromToolResult.TransactionList(emptyList()),
            executor.execute(CromToolCall(CromReadOnlyTool.TRANSACTIONS))
        )
        assertEquals(
            CromToolResult.CromScoreResult(CromScore(88)),
            executor.execute(CromToolCall(CromReadOnlyTool.CROM_SCORE))
        )
    }

    @Test
    fun scorePromptIsDirectAndBilingualNeutral() {
        val context = CromToolResult.CromScoreResult(CromScore(72)).toPromptContext()
        assertTrue(context.contains("72"))
        assertTrue(context.contains("CROM score"))
    }

    @Test
    fun unavailableBuyThresholdExplainsThatRulesBlockedTheOrder() {
        val context = CromToolResult.BuyPrice(
            CromBuyPriceExplanation(
                assetSymbol = "SALT-B.ST",
                evaluatedAtMillis = 1L,
                currentPrice = 4.25,
                requiredPriceAtMost = null,
                reason = "Prisdata och historik finns, men Croms regler ger ingen giltig köporder vid någon lägre prisnivå."
            )
        ).toPromptContext()

        assertTrue(context.contains("Ingen köpgräns enligt Croms regler"))
        assertTrue(context.contains("4.25"))
        assertTrue(context.contains("Prisdata och historik finns"))
        assertFalse(context.contains("Data saknas"))
    }

    @Test
    fun availableBuyThresholdIncludesCurrentPrice() {
        val context = CromToolResult.BuyPrice(
            CromBuyPriceExplanation(
                assetSymbol = "SALT-B.ST",
                evaluatedAtMillis = 1L,
                currentPrice = 4.25,
                requiredPriceAtMost = 3.40,
                reason = "Köp blir möjligt vid denna prisnivå."
            )
        ).toPromptContext()

        assertTrue(context.contains("Köpgräns för SALT-B.ST"))
        assertTrue(context.contains("3.40"))
        assertTrue(context.contains("Aktuell kurs är 4.25 SEK"))
    }

    @Test
    fun promptFormattingContainsOnlyApprovedDataFields() {
        val result = CromToolResult.Portfolio(
            PortfolioSnapshot(
                portfolioName = "Default",
                holdings = listOf(HoldingSummary("stock:ABC", "ABC", "2", "10.5")),
                knownPriceCount = 1
            )
        )
        val context = result.toPromptContext()
        assertTrue(context.contains("Default"))
        assertTrue(context.contains("ABC"))
        assertFalse(context.contains("token"))
        assertFalse(context.contains("repository"))
        assertFalse(context.contains("save"))
    }
}
