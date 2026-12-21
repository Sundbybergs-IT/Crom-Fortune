package com.sundbybergsit.cromfortune.data.portfolio.screen

import com.sundbybergsit.cromfortune.domain.AssetEvent
import com.sundbybergsit.cromfortune.domain.StockEvent
import java.math.BigDecimal
import java.util.Currency

data class PortfolioScreenItem(
    val assetId: String,
    val displayName: String,
    val symbol: String,
    val currency: Currency,
    val quantity: BigDecimal,
    val assetEvents: List<AssetEvent> = emptyList(),
    val legacyStockEvents: List<StockEvent> = emptyList(),
)

data class PortfolioScreenState(
    val items: List<PortfolioScreenItem> = emptyList(),
    val cromCreditSek: BigDecimal? = null,
)
