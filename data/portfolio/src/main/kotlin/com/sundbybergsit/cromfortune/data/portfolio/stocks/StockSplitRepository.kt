package com.sundbybergsit.cromfortune.data.portfolio.stocks

import android.content.Context
import com.sundbybergsit.cromfortune.domain.AssetCatalog
import com.sundbybergsit.cromfortune.domain.StockSplit
import com.sundbybergsit.cromfortune.domain.StockSplitApi
import com.sundbybergsit.cromfortune.core.database.AssetTransactionDao
import com.sundbybergsit.cromfortune.core.database.CromFortuneDatabase
import com.sundbybergsit.cromfortune.core.database.StockSplitDao
import com.sundbybergsit.cromfortune.core.database.StockSplitEntity

class StockSplitRepository(
    context: Context,
    private val porfolioName: String,
    private val dao: StockSplitDao = CromFortuneDatabase.getInstance(context).stockSplitDao(),
    private val transactionDao: AssetTransactionDao = CromFortuneDatabase.getInstance(context).assetTransactionDao()
) : StockSplitApi {

    override fun update(original: StockSplit, updated: StockSplit) {
        val originalSplits = list(original.name)
        require(original in originalSplits) { "Stock split to update no longer exists" }

        val remainingOriginals = originalSplits - original
        if (original.name == updated.name) {
            putAll(original.name, remainingOriginals + updated)
        } else {
            if (remainingOriginals.isEmpty()) {
                remove(original.name)
            } else {
                putAll(original.name, remainingOriginals)
            }
            putAll(updated.name, list(updated.name) + updated)
        }
    }

    override fun remove(stockSplit: StockSplit) {
        val stockSplits = list(stockSplit.name).toMutableSet()
        stockSplits.remove(stockSplit)
        if (stockSplits.isEmpty()) {
            remove(stockSplit.name)
        } else {
            putAll(stockSplit.name, stockSplits)
        }
    }

    override fun remove(stockName: String) {
        dao.deleteForStock(porfolioName, stockName)
    }

    override fun list(stockName: String): Set<StockSplit> {
        return dao.getSplitsForStock(porfolioName, stockName).map { it.toDomain() }.toSet()
    }

    override fun listAll(): Set<StockSplit> {
        return dao.getSplitsForPortfolio(porfolioName).map { it.toDomain() }.toSet()
    }

    override fun putAll(stockName: String, stockSplits: Set<StockSplit>) {
        val assetId = AssetCatalog.stocks.find { it.symbol.equals(stockName, ignoreCase = true) }?.id ?: "stock:$stockName"
        val transactions = transactionDao.getTransactionsForAsset(porfolioName, assetId).map { it.toDomain() }
        ChronologicalBalanceValidator.validate(transactions, stockSplits)
        dao.deleteForStock(porfolioName, stockName)
        val entities = stockSplits.map { StockSplitEntity.fromDomain(porfolioName, it) }
        dao.insertAll(entities)
    }

    override fun putReplacingAll(stockName: String, stockSplit: StockSplit) {
        putAll(stockName, setOf(stockSplit))
    }

}
