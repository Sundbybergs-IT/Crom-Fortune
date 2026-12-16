package com.sundbybergsit.cromfortune.data.portfolio.stocks

import android.content.Context
import com.sundbybergsit.cromfortune.domain.AssetCatalog
import com.sundbybergsit.cromfortune.domain.AssetEvent
import com.sundbybergsit.cromfortune.domain.AssetEventApi
import com.sundbybergsit.cromfortune.domain.AssetTransactionApi
import com.sundbybergsit.cromfortune.domain.AssetType
import com.sundbybergsit.cromfortune.domain.StockSplitApi
import com.sundbybergsit.cromfortune.domain.TransactionAction
import com.sundbybergsit.cromfortune.domain.assetEventChronologicalComparator
import java.math.BigDecimal

class AssetEventRepository(
    context: Context,
    portfolioName: String,
    private val transactionApi: AssetTransactionApi = AssetTransactionRepository(context, portfolioName),
    private val stockSplitApi: StockSplitApi = StockSplitRepository(context, porfolioName = portfolioName)
) : AssetEventApi {

    override fun currentQuantity(assetId: String): BigDecimal {
        var quantity = BigDecimal.ZERO
        list(assetId).sortedWith(assetEventChronologicalComparator).forEach { event ->
            event.transaction?.let { transaction ->
                quantity = when (transaction.action) {
                    TransactionAction.BUY -> quantity + transaction.quantity
                    TransactionAction.SELL -> quantity - transaction.quantity
                    TransactionAction.DIVIDEND -> quantity
                }
                require(quantity >= BigDecimal.ZERO) { "Sale exceeds available quantity for $assetId" }
            }
            event.stockSplit?.let { split ->
                quantity = if (split.reverse) {
                    quantity.divideToIntegralValue(split.quantity.toBigDecimal())
                } else {
                    quantity.multiply(split.quantity.toBigDecimal())
                }
            }
        }
        return quantity
    }

    override fun assetIds(): Set<String> = transactionApi.assetIds()

    override fun isEmpty(): Boolean = transactionApi.isEmpty()

    override fun list(assetId: String): List<AssetEvent> {
        val transactions = transactionApi.list(assetId)
        val type = transactions.firstOrNull()?.assetType ?: AssetCatalog.findById(assetId)?.type ?: return emptyList()
        val events = transactions.map { transaction ->
            AssetEvent(assetId, type, transaction = transaction, dateInMillis = transaction.dateInMillis)
        }.toMutableList()
        if (type == AssetType.STOCK) {
            val symbol = transactions.firstOrNull()?.symbol ?: AssetCatalog.findById(assetId)?.symbol
            symbol?.let {
                events += stockSplitApi.list(it).map { split ->
                    AssetEvent(assetId, type, stockSplit = split, dateInMillis = split.dateInMillis)
                }
            }
        }
        return events
    }

    override fun remove(assetId: String) {
        val resolvedAsset = AssetCatalog.findById(assetId)
            ?: AssetCatalog.findBySymbol(AssetType.STOCK, assetId)
            ?: AssetCatalog.findBySymbol(AssetType.CRYPTO, assetId)
        val resolvedAssetId = resolvedAsset?.id
            ?: if (assetId.contains(":")) assetId else "stock:$assetId"

        val persistedTransaction = transactionApi.list(resolvedAssetId).firstOrNull()
            ?: transactionApi.list(assetId).firstOrNull()

        transactionApi.remove(resolvedAssetId)
        if (resolvedAssetId != assetId) {
            transactionApi.remove(assetId)
        }

        val assetType = resolvedAsset?.type ?: persistedTransaction?.assetType
        val symbol = resolvedAsset?.symbol ?: persistedTransaction?.symbol
            ?: assetId.removePrefix("stock:").removePrefix("crypto:")
        if (assetType == AssetType.STOCK && symbol.isNotBlank()) stockSplitApi.remove(symbol)
    }
}
