package com.sundbybergsit.cromfortune.data.ai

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
