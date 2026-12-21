package com.sundbybergsit.cromfortune.main

import android.util.Log
import com.sundbybergsit.cromfortune.domain.AssetCatalog
import com.sundbybergsit.cromfortune.domain.AssetEvent
import com.sundbybergsit.cromfortune.domain.AssetType
import com.sundbybergsit.cromfortune.domain.StockEvent
import com.sundbybergsit.cromfortune.data.preferences.StockRetrievalSettings
import com.sundbybergsit.cromfortune.feature.home.PortfolioItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object DialogHandler {

    private const val TAG = "DialogHandler"

    private val _snackbarFlow: MutableStateFlow<Pair<String, Pair<String, suspend () -> Unit>?>?> =
        MutableStateFlow(null)
    val snackbarFlow = _snackbarFlow as StateFlow<Pair<String, Pair<String, suspend () -> Unit>?>?>

    private val _dialogViewState: MutableStateFlow<DialogViewState> = MutableStateFlow(DialogViewState.Dismissed)

    val dialogViewState: StateFlow<DialogViewState> = _dialogViewState.asStateFlow()

    fun showSnack(text: String, action: Pair<String, suspend () -> Unit>? = null) {
        if (action == null) {
            Log.i(TAG, "showSnack(text=[${text}])")
        } else {
            Log.i(TAG, "showSnack(text=[${text}], action=[${action.first}, ${action.second}])")
        }
        _snackbarFlow.value = Pair(text, action)
    }

    @JvmStatic
    fun acknowledgeSnack() {
        Log.i(TAG, "acknowledgeSnack()")
        _snackbarFlow.value = null
    }

    fun showDeleteDialog(portfolioName: String, stockName: String) {
        _dialogViewState.value = DialogViewState.ShowDeleteDialog(
            portfolioName = portfolioName,
            stockName = stockName
        )
    }

    fun dismissDialog() {
        _dialogViewState.value = DialogViewState.Dismissed
    }

    fun showStockRetrievalTimeIntervalsDialog(stockRetrievalSettings: StockRetrievalSettings) {
        _dialogViewState.value =
            DialogViewState.ShowStockRetrievalTimeIntervalsDialog(stockRetrievalSettings = stockRetrievalSettings)
    }

    fun showSupportedStocksDialog() {
        _dialogViewState.value = DialogViewState.ShowSupportedStocksDialog(
            text = AssetCatalog.activeStocks.joinToString { asset -> "${asset.displayName} (${asset.symbol})" }
        )
    }

    fun showSupportedCryptocurrenciesDialog() {
        _dialogViewState.value = DialogViewState.ShowSupportedCryptocurrenciesDialog(
            text = AssetCatalog.cryptocurrencies.joinToString { asset -> "${asset.displayName} (${asset.symbol})" }
        )
    }

    fun showAboutDialog() {
        _dialogViewState.value = DialogViewState.ShowAboutDialog
    }

    fun showBuyStockDialog(
        stockSymbol: String? = null,
        quantity: Int? = null,
        pricePerStock: Double? = null,
        commissionFee: Double? = null
    ) {
        _dialogViewState.value = DialogViewState.ShowBuyStockDialog(
            stockSymbol = stockSymbol?.let(::assetId),
            quantity = quantity,
            pricePerStock = pricePerStock,
            commissionFee = commissionFee
        )
    }

    fun showStockEvents(
        portfolioName: String,
        stockSymbol: String,
        stockEvents: List<StockEvent>,
        readOnly: Boolean
    ) {
        Log.d(TAG, "showStockEvents(stockSymbol=[$stockSymbol], events=${stockEvents.size}, readOnly=$readOnly)")
        _dialogViewState.value = DialogViewState.ShowStockEvents(
            title = AssetCatalog.findBySymbol(AssetType.STOCK, stockSymbol)?.displayName ?: stockSymbol,
            symbol = stockSymbol,
            stockEvents = stockEvents,
            portfolioName = portfolioName,
            readOnly = readOnly
        )
    }

    fun showSellStockDialog(
        stockSymbol: String? = null,
        quantity: Int? = null,
        pricePerStock: Double? = null,
        commissionFee: Double? = null
    ) {
        _dialogViewState.value = DialogViewState.ShowSellStockDialog(
            stockSymbol = stockSymbol?.let(::assetId), quantity, pricePerStock, commissionFee
        )
    }

    fun showRegisterDividendDialog(stockSymbol: String? = null) {
        _dialogViewState.value = DialogViewState.ShowRegisterDividendDialog(stockSymbol = stockSymbol?.let(::assetId))
    }

    fun showSplitStockDialog(stockSymbol: String? = null) {
        _dialogViewState.value = DialogViewState.ShowRegisterSplitStockDialog(stockSymbol = stockSymbol)
    }

    fun showAddPortfolioDialog() {
        _dialogViewState.value = DialogViewState.ShowAddPortfolio
    }

    fun showDeletePortfolioDialog(portfolioName: String) {
        _dialogViewState.value = DialogViewState.ShowDeletePortfolio(portfolioName)
    }

    fun showAssetNoteDialog(portfolioName: String, assetId: String) {
        _dialogViewState.value = DialogViewState.ShowAssetNote(portfolioName, assetId)
    }

    fun showAssetEvents(item: PortfolioItem, portfolioName: String, readOnly: Boolean) {
        _dialogViewState.value = DialogViewState.ShowAssetEvents(
            title = item.displayName.removeSuffix(" (${item.symbol})"),
            symbol = item.symbol,
            events = item.assetEvents,
            portfolioName = portfolioName,
            readOnly = readOnly
        )
    }

    fun showAssetEvents(
        item: com.sundbybergsit.cromfortune.main.ui.home.PortfolioItem,
        portfolioName: String,
        readOnly: Boolean,
    ) {
        _dialogViewState.value = DialogViewState.ShowAssetEvents(
            title = item.displayName.removeSuffix(" (${item.symbol})"),
            symbol = item.symbol,
            events = item.assetEvents,
            portfolioName = portfolioName,
            readOnly = readOnly,
        )
    }

    private fun assetId(symbolOrId: String): String = if (symbolOrId.contains(':')) {
        symbolOrId
    } else {
        AssetCatalog.findBySymbol(AssetType.STOCK, symbolOrId)?.id ?: "stock:$symbolOrId"
    }

    sealed class DialogViewState {

        data object Dismissed : DialogViewState()

        data class ShowDeleteDialog(
            val portfolioName: String,
            val stockName: String
        ) : DialogViewState()

        class ShowStockRetrievalTimeIntervalsDialog(val stockRetrievalSettings: StockRetrievalSettings) :
            DialogViewState() {

        }

        data class ShowSupportedStocksDialog(val text: String) : DialogViewState()

        data class ShowSupportedCryptocurrenciesDialog(val text: String) : DialogViewState()

        data object ShowAboutDialog : DialogViewState()

        data class ShowStockEvents(
            val title: String,
            val symbol: String,
            val stockEvents: List<StockEvent>,
            val portfolioName: String,
            val readOnly: Boolean
        ) :
            DialogViewState()

        data class ShowAssetEvents(
            val title: String,
            val symbol: String,
            val events: List<AssetEvent>,
            val portfolioName: String,
            val readOnly: Boolean
        ) :
            DialogViewState()

        data class ShowBuyStockDialog(
            val stockSymbol: String? = null,
            val quantity: Int? = null,
            val pricePerStock: Double? = null,
            val commissionFee: Double? = null
        ) : DialogViewState()

        data class ShowSellStockDialog(
            val stockSymbol: String? = null,
            val quantity: Int? = null,
            val pricePerStock: Double? = null,
            val commissionFee: Double? = null
        ) : DialogViewState()

        data class ShowRegisterDividendDialog(val stockSymbol: String? = null) : DialogViewState()

        data class ShowRegisterSplitStockDialog(val stockSymbol: String? = null) : DialogViewState()

        data object ShowAddPortfolio : DialogViewState()

        data class ShowDeletePortfolio(val portfolioName: String) : DialogViewState()

        data class ShowAssetNote(val portfolioName: String, val assetId: String) : DialogViewState()

    }

}
