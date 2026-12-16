package com.sundbybergsit.cromfortune.feature.dashboard

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sundbybergsit.cromfortune.algorithm.cromfortunev1.CromFortuneV1AlgorithmConformanceScoreCalculator
import com.sundbybergsit.cromfortune.algorithm.cromfortunev1.CromFortuneV1RecommendationAlgorithm
import com.sundbybergsit.cromfortune.domain.AssetType
import com.sundbybergsit.cromfortune.domain.StockEvent
import com.sundbybergsit.cromfortune.domain.StockEventApi
import com.sundbybergsit.cromfortune.data.portfolio.PortfolioRepository
import com.sundbybergsit.cromfortune.feature.dashboard.R
import com.sundbybergsit.cromfortune.data.marketdata.currencies.CurrencyRateRepository
import com.sundbybergsit.cromfortune.data.portfolio.stocks.AssetEventRepository
import com.sundbybergsit.cromfortune.data.portfolio.stocks.StockEventRepository
import com.sundbybergsit.cromfortune.data.marketdata.stocks.StockPriceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant

private const val STONK_HAPPINESS_CONFORMITY_THRESHOLD = 75
private const val STONK_NEUTRAL_CONFORMITY_THRESHOLD = 50

class DashboardViewModel : ViewModel() {

    private var lastUpdated: Instant = Instant.ofEpochMilli(0L)

    private val _scoreStateFlow: MutableStateFlow<String> = MutableStateFlow("")

    val scoreStateFlow: StateFlow<String> = _scoreStateFlow
    private val _portfolioSummaryStateFlow = MutableStateFlow("")
    val portfolioSummaryStateFlow: StateFlow<String> = _portfolioSummaryStateFlow

    private val _aiCromMood = MutableStateFlow(AiCromMood.Neutral)
    val aiCromMood: StateFlow<AiCromMood> = _aiCromMood

    fun refresh(context: Context, timestamp: Instant) {
        Log.i("DashboardViewModel", "refresh($timestamp)")
        if (!timestamp.isBefore(lastUpdated)) {
            lastUpdated = timestamp
            viewModelScope.launch {
                val repository =
                    StockEventRepository(context = context, portfolioName = PortfolioRepository.DEFAULT_PORTFOLIO_NAME)
                val recommendationAlgorithm = CromFortuneV1RecommendationAlgorithm()
                val latestScore = CromFortuneV1AlgorithmConformanceScoreCalculator()
                    .getScore(
                        recommendationAlgorithm = recommendationAlgorithm,
                        stockEvents = events(repository).filter { event ->
                            event.stockOrder?.let { order -> recommendationAlgorithm.supports(order.assetType) } ?: true
                        }.toSet(),
                        currencyRateApi = CurrencyRateRepository
                    )
                _aiCromMood.value = if (latestScore.score >= STONK_HAPPINESS_CONFORMITY_THRESHOLD) {
                    AiCromMood.Happy
                } else if (latestScore.score >= STONK_NEUTRAL_CONFORMITY_THRESHOLD) {
                    AiCromMood.Neutral
                } else {
                    AiCromMood.Angry
                }
                _scoreStateFlow.value = context.resources.getQuantityString(
                    R.plurals.dashboard_croms_will_message,
                    latestScore.score, latestScore.score
                )
                updatePortfolioSummary(context)
            }
        } else {
            Log.w("DashboardViewModel", "Ignoring old data...")
        }
    }

    private fun updatePortfolioSummary(context: Context) {
        val repository = AssetEventRepository(context, PortfolioRepository.DEFAULT_PORTFOLIO_NAME)
        var totalInSek = BigDecimal.ZERO
        var cryptoHoldings = 0
        repository.assetIds().forEach { assetId ->
            val events = repository.list(assetId)
            val transaction = events.firstNotNullOfOrNull { event -> event.transaction } ?: return@forEach
            if (transaction.assetType == AssetType.CRYPTO) cryptoHoldings++
            val price = StockPriceRepository.getAssetPrice(assetId)?.price ?: return@forEach
            val rate = CurrencyRateRepository.currencyRates.value
                .find { it.iso4217CurrencySymbol == transaction.quoteCurrencyCode }
                ?.rateInSek?.toBigDecimal() ?: BigDecimal.ONE
            totalInSek += repository.currentQuantity(assetId).multiply(price).multiply(rate)
        }
        _portfolioSummaryStateFlow.value =
            "${repository.assetIds().size} holdings · $cryptoHoldings crypto · " +
                "${totalInSek.setScale(2, RoundingMode.HALF_UP).toPlainString()} SEK"
    }

    private fun events(repository: StockEventApi): List<StockEvent> {
        val events = mutableListOf<StockEvent>()
        for (stockName in repository.listOfStockNames()) {
            for (entry in repository.list(stockName)) {
                events.add(entry)
            }
        }
        return events
    }

}
