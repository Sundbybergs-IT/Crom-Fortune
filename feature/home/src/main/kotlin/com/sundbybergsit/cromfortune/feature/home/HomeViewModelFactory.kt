package com.sundbybergsit.cromfortune.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.sundbybergsit.cromfortune.data.portfolio.PortfolioRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

class HomeViewModelFactory(
    private val portfolioRepository: PortfolioRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val cryptoTransactionMigration: (android.content.Context, List<String>, Double) -> Unit = { _, _, _ -> },
    private val refreshActions: HomeRefreshActions = NoOpHomeRefreshActions,
    private val onError: (android.content.Context, Int) -> Unit = { _, _ -> }
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return HomeViewModel(
            ioDispatcher = ioDispatcher,
            portfolioRepository = portfolioRepository,
            cryptoTransactionMigration = cryptoTransactionMigration,
            refreshActions = refreshActions,
            onError = onError
        ) as T
    }

}

