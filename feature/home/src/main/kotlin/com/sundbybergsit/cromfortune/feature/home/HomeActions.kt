package com.sundbybergsit.cromfortune.feature.home

import com.sundbybergsit.cromfortune.domain.StockEvent

interface HomeActions {
    fun showSnack(message: String)
    fun showAssetEvents(item: PortfolioItem, portfolioName: String, readOnly: Boolean)
    fun showStockEvents(
        portfolioName: String,
        symbol: String,
        events: List<StockEvent>,
        readOnly: Boolean,
    )
    fun showBuyStock(stockSymbol: String? = null)
    fun showSellStock(stockSymbol: String)
    fun showRegisterDividend(stockSymbol: String)
}

object NoOpHomeActions : HomeActions {
    override fun showSnack(message: String) = Unit
    override fun showAssetEvents(item: PortfolioItem, portfolioName: String, readOnly: Boolean) = Unit
    override fun showStockEvents(
        portfolioName: String,
        symbol: String,
        events: List<StockEvent>,
        readOnly: Boolean,
    ) = Unit
    override fun showBuyStock(stockSymbol: String?) = Unit
    override fun showSellStock(stockSymbol: String) = Unit
    override fun showRegisterDividend(stockSymbol: String) = Unit
}
