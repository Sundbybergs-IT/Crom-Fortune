package com.sundbybergsit.cromfortune.feature.home

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant

data class HomeRefreshStatus(
    val isRefreshing: Boolean = false,
    val lastSuccessfulAt: Instant? = null,
    val failedAssets: Int = 0,
    val lastError: String? = null,
)

interface HomeRefreshActions {
    val status: StateFlow<HomeRefreshStatus>
    fun shouldRefreshAutomatically(context: Context): Boolean
    fun refresh(context: Context, background: Boolean)
}

object NoOpHomeRefreshActions : HomeRefreshActions {
    private val state = MutableStateFlow(HomeRefreshStatus())
    override val status: StateFlow<HomeRefreshStatus> = state.asStateFlow()
    override fun shouldRefreshAutomatically(context: Context) = false
    override fun refresh(context: Context, background: Boolean) = Unit
}
