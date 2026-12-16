package com.sundbybergsit.cromfortune.feature.dashboard

import java.math.BigDecimal
import java.util.Currency

data class DashboardPortfolioItem(
    val assetId: String,
    val currency: Currency,
    val quantity: BigDecimal,
)

data class DashboardPortfolioState(
    val items: List<DashboardPortfolioItem> = emptyList(),
    val cromCreditSek: BigDecimal? = null,
)
