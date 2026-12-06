package com.sundbybergsit.cromfortune.main

import com.sundbybergsit.cromfortune.domain.AssetTransaction
import com.sundbybergsit.cromfortune.domain.AssetTransactionApi
import com.sundbybergsit.cromfortune.domain.AssetType
import java.math.BigDecimal

/** Converts legacy USD crypto transactions to the SEK-only crypto model. */
class CryptoTransactionMigration(
    private val transactionRepositoryFactory: (String) -> AssetTransactionApi
) {
    fun migrate(portfolioNames: Iterable<String>, usdToSekRate: Double): Boolean {
        if (!usdToSekRate.isFinite() || usdToSekRate <= 0.0) return false
        val rate = BigDecimal.valueOf(usdToSekRate)
        var migrated = false
        portfolioNames.forEach { portfolioName ->
            val repository = transactionRepositoryFactory(portfolioName)
            repository.assetIds().forEach { assetId ->
                val transactions = repository.list(assetId)
                if (transactions.any { it.assetType == AssetType.CRYPTO && it.quoteCurrencyCode == "USD" }) {
                    val converted = transactions.map { transaction ->
                        if (transaction.assetType == AssetType.CRYPTO &&
                            transaction.quoteCurrencyCode == "USD" &&
                            transaction.schemaVersion < AssetTransaction.CURRENT_SCHEMA_VERSION
                        ) {
                            migrated = true
                            transaction.copy(
                                quoteCurrencyCode = "SEK",
                                unitPrice = transaction.unitPrice.multiply(rate),
                                schemaVersion = AssetTransaction.CURRENT_SCHEMA_VERSION
                            )
                        } else {
                            transaction
                        }
                    }
                    repository.putAll(assetId, converted)
                }
            }
        }
        return migrated
    }
}
