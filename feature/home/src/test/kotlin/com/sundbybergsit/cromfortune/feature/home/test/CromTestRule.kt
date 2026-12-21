package com.sundbybergsit.cromfortune.feature.home.test

import com.sundbybergsit.cromfortune.data.marketdata.currencies.CurrencyRateRepository
import com.sundbybergsit.cromfortune.data.marketdata.stocks.StockPriceRepository
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

class CromTestRule : TestRule {
    override fun apply(base: Statement, description: Description) = object : Statement() {
        override fun evaluate() {
            StockPriceRepository.clear()
            CurrencyRateRepository.clear()
            try {
                base.evaluate()
            } finally {
                StockPriceRepository.clear()
                CurrencyRateRepository.clear()
            }
        }
    }
}
