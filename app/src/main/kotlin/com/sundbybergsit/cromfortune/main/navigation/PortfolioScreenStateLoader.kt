package com.sundbybergsit.cromfortune.main.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import com.sundbybergsit.cromfortune.data.portfolio.PortfolioRepository
import com.sundbybergsit.cromfortune.data.portfolio.screen.PortfolioScreenState
import com.sundbybergsit.cromfortune.data.portfolio.screen.PortfolioScreenStateReader

@Composable
internal fun portfolioScreenStates(
    portfolioRepository: PortfolioRepository,
): Map<String, PortfolioScreenState> {
    val context = LocalContext.current
    val portfolios by produceState<Map<String, PortfolioScreenState>>(initialValue = emptyMap(), portfolioRepository) {
        value = PortfolioScreenStateReader(context).read()
    }
    return portfolios
}
