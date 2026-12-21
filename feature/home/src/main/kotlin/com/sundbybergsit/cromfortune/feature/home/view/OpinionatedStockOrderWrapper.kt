package com.sundbybergsit.cromfortune.feature.home.view

import com.sundbybergsit.cromfortune.algorithm.api.Recommendation
import com.sundbybergsit.cromfortune.algorithm.core.BuyStockCommand
import com.sundbybergsit.cromfortune.domain.StockOrder

class OpinionatedStockOrderWrapper(val stockOrder: StockOrder, val recommendation: Recommendation?) {

    fun isApprovedByAlgorithm(): Boolean {
        return recommendation != null &&
                ((recommendation.command is BuyStockCommand) == (stockOrder.orderAction == "Buy"))
    }

}

