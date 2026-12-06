package com.sundbybergsit.cromfortune.main

import com.sundbybergsit.cromfortune.domain.AssetTransaction
import com.sundbybergsit.cromfortune.domain.AssetTransactionApi
import com.sundbybergsit.cromfortune.domain.AssetType
import com.sundbybergsit.cromfortune.domain.TransactionAction
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CryptoTransactionMigrationTest {
    @Test
    fun `converts legacy crypto prices and preserves commission`() {
        val repository = FakeRepository(legacyCrypto())

        val migrated = CryptoTransactionMigration { repository }.migrate(listOf("Main"), 10.5)

        assertTrue(migrated)
        assertEquals("SEK", repository.transaction.quoteCurrencyCode)
        assertEquals(BigDecimal("105.0"), repository.transaction.unitPrice)
        assertEquals(BigDecimal("2.5"), repository.transaction.commissionFee)
        assertEquals(AssetTransaction.CURRENT_SCHEMA_VERSION, repository.transaction.schemaVersion)
        assertFalse(CryptoTransactionMigration { repository }.migrate(listOf("Main"), 10.5))
    }

    @Test
    fun `does nothing when usd rate is unavailable`() {
        val repository = FakeRepository(legacyCrypto())

        assertFalse(CryptoTransactionMigration { repository }.migrate(listOf("Main"), 0.0))
        assertEquals("USD", repository.transaction.quoteCurrencyCode)

        assertFalse(CryptoTransactionMigration { repository }.migrate(listOf("Main"), Double.NaN))
    }

    private fun legacyCrypto() = AssetTransaction(
        assetId = "crypto:BTC",
        assetType = AssetType.CRYPTO,
        symbol = "BTC",
        displayName = "Bitcoin",
        quoteCurrencyCode = "USD",
        action = TransactionAction.BUY,
        dateInMillis = 1L,
        unitPrice = BigDecimal("10"),
        commissionFee = BigDecimal("2.5"),
        quantity = BigDecimal.ONE,
        schemaVersion = AssetTransaction.CURRENT_SCHEMA_VERSION - 1
    )

    private class FakeRepository(initial: AssetTransaction) : AssetTransactionApi {
        var transaction = initial
        override fun currentQuantity(assetId: String) = transaction.quantity
        override fun assetIds() = setOf(transaction.assetId)
        override fun isEmpty() = false
        override fun list(assetId: String) = listOf(transaction)
        override fun putAll(assetId: String, transactions: Collection<AssetTransaction>) {
            transaction = transactions.single()
        }
        override fun putReplacingAll(assetId: String, transaction: AssetTransaction) {
            this.transaction = transaction
        }
        override fun remove(assetId: String) = Unit
        override fun remove(transaction: AssetTransaction) = Unit
    }
}
