package com.sundbybergsit.cromfortune.main.navigation

import android.annotation.SuppressLint
import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.SentimentDissatisfied
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePickerState
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberRangeSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.constraintlayout.compose.ConstraintLayout
import androidx.constraintlayout.compose.Dimension
import androidx.core.net.toUri
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.sundbybergsit.cromfortune.algorithm.cromfortunev1.CromFortuneV1RecommendationAlgorithm
import com.sundbybergsit.cromfortune.core.ui.BottomSheetContent
import com.sundbybergsit.cromfortune.core.ui.BottomSheetMenuItem
import com.sundbybergsit.cromfortune.data.ai.AiProvider
import com.sundbybergsit.cromfortune.data.ai.AiTokenStore
import com.sundbybergsit.cromfortune.data.ai.MistralClient
import com.sundbybergsit.cromfortune.data.ai.OpenAiClient
import com.sundbybergsit.cromfortune.data.ai.PortfolioCromDataTools
import com.sundbybergsit.cromfortune.data.marketdata.currencies.CurrencyRateRepository
import com.sundbybergsit.cromfortune.data.portfolio.PortfolioRepository
import com.sundbybergsit.cromfortune.data.portfolio.notes.AssetNoteRepository
import com.sundbybergsit.cromfortune.data.portfolio.notes.MAX_ASSET_NOTE_LENGTH
import com.sundbybergsit.cromfortune.data.portfolio.stocks.AssetTransactionRepository
import com.sundbybergsit.cromfortune.data.portfolio.stocks.AvanzaCsvImporter
import com.sundbybergsit.cromfortune.data.portfolio.stocks.ChronologicalBalanceValidator
import com.sundbybergsit.cromfortune.data.portfolio.stocks.ImportResult
import com.sundbybergsit.cromfortune.data.portfolio.stocks.MontroseCsvImporter
import com.sundbybergsit.cromfortune.data.portfolio.stocks.StockOrderRepository
import com.sundbybergsit.cromfortune.data.portfolio.stocks.StockSplitRepository
import com.sundbybergsit.cromfortune.data.preferences.StockRetrievalSettings
import com.sundbybergsit.cromfortune.domain.AssetEvent
import com.sundbybergsit.cromfortune.domain.AssetTransaction
import com.sundbybergsit.cromfortune.domain.StockEvent
import com.sundbybergsit.cromfortune.domain.StockOrder
import com.sundbybergsit.cromfortune.domain.StockOrderApi
import com.sundbybergsit.cromfortune.domain.StockPrice
import com.sundbybergsit.cromfortune.domain.StockSplit
import com.sundbybergsit.cromfortune.domain.StockSplitApi
import com.sundbybergsit.cromfortune.domain.TransactionAction
import com.sundbybergsit.cromfortune.domain.currencies.CurrencyRateApi
import com.sundbybergsit.cromfortune.feature.dashboard.CromChatScreen
import com.sundbybergsit.cromfortune.feature.dashboard.CromChatViewModel
import com.sundbybergsit.cromfortune.feature.dashboard.CromChatViewModelFactory
import com.sundbybergsit.cromfortune.feature.dashboard.Dashboard
import com.sundbybergsit.cromfortune.feature.dashboard.DashboardPortfolioItem
import com.sundbybergsit.cromfortune.feature.dashboard.DashboardPortfolioState
import com.sundbybergsit.cromfortune.feature.dashboard.DashboardViewModel
import com.sundbybergsit.cromfortune.feature.dashboard.DashboardViewModelFactory
import com.sundbybergsit.cromfortune.feature.notifications.Notifications
import com.sundbybergsit.cromfortune.feature.notifications.NotificationsViewModel
import com.sundbybergsit.cromfortune.feature.notifications.NotificationsViewModelFactory
import com.sundbybergsit.cromfortune.feature.settings.AiSettingsDialog
import com.sundbybergsit.cromfortune.feature.settings.Settings
import com.sundbybergsit.cromfortune.main.AssetRefreshScheduler
import com.sundbybergsit.cromfortune.main.BuildConfig
import com.sundbybergsit.cromfortune.main.DialogHandler
import com.sundbybergsit.cromfortune.main.R
import com.sundbybergsit.cromfortune.main.ShowSnackbarLaunchedEffect
import com.sundbybergsit.cromfortune.main.UpdateTimePickerLaunchedEffect
import com.sundbybergsit.cromfortune.main.activityBoundViewModel
import com.sundbybergsit.cromfortune.main.contentDescription
import com.sundbybergsit.cromfortune.main.theme.AppTheme
import com.sundbybergsit.cromfortune.main.ui.DayPicker
import com.sundbybergsit.cromfortune.main.ui.PortfolioAddAlertDialog
import com.sundbybergsit.cromfortune.main.ui.RegisterAssetTransactionDialog
import com.sundbybergsit.cromfortune.main.ui.RegisterSplitStockAlertDialog
import com.sundbybergsit.cromfortune.feature.home.Home
import com.sundbybergsit.cromfortune.feature.home.HomeActions
import com.sundbybergsit.cromfortune.feature.home.HomeViewModel
import com.sundbybergsit.cromfortune.feature.home.HomeViewModelFactory
import com.sundbybergsit.cromfortune.feature.home.PortfolioItem
import com.sundbybergsit.cromfortune.feature.home.view.OpinionatedStockOrderWrapper
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.DateFormat
import java.text.NumberFormat
import java.time.DayOfWeek
import java.util.Currency
import java.util.Date
import kotlin.math.roundToInt
import androidx.navigation3.runtime.NavKey as androidxNavKey
import com.sundbybergsit.cromfortune.feature.settings.R as SettingsR
import com.sundbybergsit.cromfortune.main.ui.transactions.Transactions as TransactionsScreen

private const val DATE_COLUMN_WEIGHT = 1.25f
private const val QUANTITY_COLUMN_WEIGHT = 0.75f
private const val UNIT_PRICE_COLUMN_WEIGHT = 1.15f
private const val TOTAL_COLUMN_WEIGHT = 1.25f
private val STATUS_COLUMN_WIDTH = 40.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppNavigation(portfolioRepository: PortfolioRepository) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val aiTokenStore = remember { AiTokenStore(context) }
    var showAiSettings by rememberSaveable { mutableStateOf(false) }

    val homeBackStack = rememberNavBackStack(Home)
    val dashboardBackStack = rememberNavBackStack(Dashboard)
    val transactionsBackStack = rememberNavBackStack(Transactions)
    val settingsBackStack = rememberNavBackStack(Settings)

    val backStacks = remember {
        mapOf(
            Home to homeBackStack as MutableList<androidxNavKey>,
            Dashboard to dashboardBackStack as MutableList<androidxNavKey>,
            Transactions to transactionsBackStack as MutableList<androidxNavKey>,
            Settings to settingsBackStack as MutableList<androidxNavKey>
        )
    }

    var currentTabRoute by rememberSaveable { mutableStateOf(Home.toRoute()) }
    val currentTab = currentTabRoute.toNavKey()
    val currentBackStack = backStacks[currentTab]!!
    val portfolioScreenStates = portfolioScreenStates(portfolioRepository)

    val onNavigate: (NavKey) -> Unit = { key ->
        currentBackStack.add(key)
    }

    val onBack: () -> Unit = {
        if (currentBackStack.size > 1) {
            currentBackStack.removeAt(currentBackStack.size - 1)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val view = LocalView.current
    ShowSnackbarLaunchedEffect(
        dialogHandler = DialogHandler,
        snackbarHostState = snackbarHostState,
        view = view
    )

    AddDialogs(dialogHandler = DialogHandler, portfolioRepository = portfolioRepository)
    if (showAiSettings) {
        AiSettingsDialog(
            store = aiTokenStore,
            onDismiss = { showAiSettings = false }
        )
    }

    val entryProvider = remember(currentTabRoute) {
        entryProvider<androidxNavKey> {
            entry<Home> {
                val homeViewModel: HomeViewModel by activityBoundViewModel(factoryProducer = {
                    HomeViewModelFactory(portfolioRepository = portfolioRepository)
                })
                Home(
                    viewModel = homeViewModel,
                    onNavigateTo = { route -> onNavigate(route.toNavKey()) },
                    onOpenNotifications = { onNavigate(Notifications) },
                    onHomeMenu = { onNavigate(BottomSheetsHome) },
                    onAllStocks = { profile -> onNavigate(BottomSheetsHomeAllStocks(profile)) },
                    onStockMenu = { portfolioName, stockSymbol ->
                        onNavigate(BottomSheetsHomeStock(portfolioName, stockSymbol))
                    },
                    homeActions = object : HomeActions {
                        override fun showSnack(message: String) = DialogHandler.showSnack(message)
                        override fun showAssetEvents(item: PortfolioItem, portfolioName: String, readOnly: Boolean) =
                            DialogHandler.showAssetEvents(item, portfolioName, readOnly)
                        override fun showStockEvents(portfolioName: String, symbol: String, events: List<StockEvent>, readOnly: Boolean) =
                            DialogHandler.showStockEvents(portfolioName, symbol, events, readOnly)
                        override fun showBuyStock(stockSymbol: String?) = DialogHandler.showBuyStockDialog(stockSymbol)
                        override fun showSellStock(stockSymbol: String) = DialogHandler.showSellStockDialog(stockSymbol)
                        override fun showRegisterDividend(stockSymbol: String) = DialogHandler.showRegisterDividendDialog(stockSymbol)
                    },
                )
            }

            entry<Dashboard> {
                val dashboardViewModel: DashboardViewModel by activityBoundViewModel(factoryProducer = { DashboardViewModelFactory() })
                Dashboard(
                    onCromClick = { dashboardBackStack.add(CromChat) },
                    viewModel = dashboardViewModel,
                    portfolioState = DashboardPortfolioState(
                        items = portfolioScreenStates[PortfolioRepository.DEFAULT_PORTFOLIO_NAME]
                            ?.items.orEmpty().map { DashboardPortfolioItem(it.assetId, it.currency, it.quantity) },
                        cromCreditSek = portfolioScreenStates[PortfolioRepository.CROM_PORTFOLIO_NAME]
                            ?.cromCreditSek
                    )
                )
            }

            entry<CromChat> {
                val context = LocalContext.current
                val store = remember { AiTokenStore(context) }
                val client = when (store.provider()) {
                    AiProvider.MISTRAL -> MistralClient()
                    AiProvider.OPENAI -> OpenAiClient()
                    null -> null
                }
                val token = store.token()
                val welcomeMessage = stringResource(com.sundbybergsit.cromfortune.feature.dashboard.R.string.dashboard_crom_chat_welcome)
                val chatViewModel: CromChatViewModel by activityBoundViewModel(factoryProducer = {
                    CromChatViewModelFactory(
                        client = client,
                        token = token,
                        dataTools = PortfolioCromDataTools(context),
                        welcomeMessage = welcomeMessage,
                    )
                })
                CromChatScreen(
                    onBack = {
                        if (dashboardBackStack.size > 1) {
                            dashboardBackStack.removeAt(dashboardBackStack.size - 1)
                        }
                    },
                    client = when (store.provider()) {
                        AiProvider.MISTRAL -> MistralClient()
                        AiProvider.OPENAI -> OpenAiClient()
                        null -> null
                    },
                    token = token,
                    dataTools = remember { PortfolioCromDataTools(context) },
                    viewModel = chatViewModel,
                )
            }

            entry<Transactions> {
                TransactionsScreen(portfolios = portfolioScreenStates)
            }

            entry<Notifications> {
                val localContext = LocalContext.current
                val notificationsViewModel: NotificationsViewModel by activityBoundViewModel(factoryProducer = {
                    NotificationsViewModelFactory(context = localContext)
                })
                Notifications(
                    viewModel = notificationsViewModel,
                    onNavigateTo = { route -> onNavigate(route.toNavKey()) },
                    onRecommendationClick = { notification ->
                        if (notification.orderAction == "Buy") {
                            DialogHandler.showBuyStockDialog(
                                stockSymbol = notification.stockSymbol,
                                quantity = notification.quantity,
                                pricePerStock = notification.pricePerStock,
                                commissionFee = notification.commissionFee
                            )
                        } else if (notification.orderAction == "Sell") {
                            DialogHandler.showSellStockDialog(
                                stockSymbol = notification.stockSymbol,
                                quantity = notification.quantity,
                                pricePerStock = notification.pricePerStock,
                                commissionFee = notification.commissionFee
                            )
                        }
                    },
                    onBack = onBack
                )
            }

            entry<Settings> {
                val localContext = LocalContext.current
                val portfolioName = portfolioRepository.selectedPortfolioNameStateFlow.collectAsState().value
                var importReport by remember { mutableStateOf<Pair<Int, List<String>>?>(null) }
                var selectedImporter by remember { mutableStateOf<String?>(null) }
                val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        try {
                            val transactionRepository = AssetTransactionRepository(localContext, portfolioName)
                            val splitRepository = StockSplitRepository(localContext, portfolioName)
                            val existingTransactions =
                                transactionRepository.assetIds().flatMap { transactionRepository.list(it) }
                            val existingSplits = splitRepository.listAll()

                            val importResult = localContext.contentResolver.openInputStream(uri)?.use { inputStream ->
                                if (selectedImporter == "Montrose") {
                                    MontroseCsvImporter().import(inputStream, existingTransactions, existingSplits)
                                } else {
                                    AvanzaCsvImporter().import(inputStream, existingTransactions, existingSplits)
                                }
                            } ?: ImportResult(emptyList(), emptyList())

                            val transactions = importResult.transactions
                            val splits = importResult.splits
                            val importErrors = importResult.errors.toMutableList()

                            if (transactions.isNotEmpty() || splits.isNotEmpty()) {
                                try {
                                    val allTransactions = existingTransactions + transactions
                                    val allSplits = existingSplits + splits
                                    val balancedTransactions = ChronologicalBalanceValidator.ensureChronologicalBalance(
                                        allTransactions,
                                        allSplits
                                    )

                                    val groupedSplits = splits.groupBy { it.name }
                                    for ((symbol, assetSplits) in groupedSplits) {
                                        val existingStockSplits = splitRepository.list(symbol)
                                        val combinedSplits = (existingStockSplits + assetSplits).toSet()
                                        splitRepository.putAll(symbol, combinedSplits)
                                    }

                                    val groupedTransactions = balancedTransactions.groupBy { it.assetId }
                                    for ((assetId, assetTransactions) in groupedTransactions) {
                                        transactionRepository.putAll(assetId, assetTransactions)
                                    }

                                    val totalCount = transactions.size + splits.size
                                    importReport = Pair(totalCount, importErrors)
                                } catch (e: Exception) {
                                    importErrors.add("Valideringsfel vid import: ${e.message ?: e.javaClass.simpleName}")
                                    importReport = Pair(0, importErrors)
                                }
                            } else {
                                // An empty result without importer errors means that the file
                                // was already imported, not that the import failed.
                                importReport = Pair(0, importErrors)
                            }
                        } catch (e: Exception) {
                            importReport = Pair(
                                0,
                                listOf("Oväntat fel vid inläsning av fil: ${e.message ?: e.javaClass.simpleName}")
                            )
                        }
                    }
                }

                if (importReport != null) {
                    val (successCount, reportErrors) = importReport!!
                    AlertDialog(
                        onDismissRequest = { importReport = null },
                        title = { Text(stringResource(SettingsR.string.settings_import_report_title)) },
                        text = {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 300.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = when {
                                        successCount > 0 -> {
                                            stringResource(SettingsR.string.settings_import_success, successCount)
                                        }

                                        reportErrors.isEmpty() -> {
                                            stringResource(SettingsR.string.settings_import_no_new_transactions)
                                        }

                                        else -> {
                                            stringResource(SettingsR.string.settings_import_error)
                                        }
                                    }
                                )
                                if (reportErrors.isNotEmpty()) {
                                    Text(
                                        text = stringResource(SettingsR.string.settings_import_warnings),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    reportErrors.forEach { err ->
                                        Text(text = "• $err", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { importReport = null }) {
                                Text(stringResource(android.R.string.ok))
                            }
                        }
                    )
                }

                Settings(
                    onShowRetrievalIntervals = {
                        DialogHandler.showStockRetrievalTimeIntervalsDialog(StockRetrievalSettings(localContext))
                    },
                    onShowSupportedStocks = { DialogHandler.showSupportedStocksDialog() },
                    onShowSupportedCryptocurrencies = {
                        DialogHandler.showSupportedCryptocurrenciesDialog()
                    },
                    onShowIssues = {
                        val browserIntent = Intent(
                            Intent.ACTION_VIEW,
                            "https://github.com/Sundbybergs-IT/Crom-Fortune/issues".toUri()
                        )
                        localContext.startActivity(browserIntent)
                    },
                    onShowAbout = { DialogHandler.showAboutDialog() },
                    onImportAvanzaCsv = {
                        selectedImporter = "Avanza"
                        importLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "*/*"))
                    },
                    onShowAi = { showAiSettings = true },
                    onImportMontroseCsv = {
                        selectedImporter = "Montrose"
                        importLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "*/*"))
                    }
                )
            }

            entry<BottomSheetsHome> {}
            entry<BottomSheetsHomeAllStocks> {}
            entry<BottomSheetsHomeStock> {}
            entry<BottomSheetsNotifications> {}
            entry<BottomSheetsSettings> {}
        }
    }

    val lastKey = currentBackStack.lastOrNull()
    val isSheet = lastKey?.isBottomSheet() == true
    val visibleBackStack = if (isSheet) {
        currentBackStack.subList(0, currentBackStack.size - 1)
    } else {
        currentBackStack
    }
    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing.only(
                WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
            ),
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { hostData ->
                    val lineColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
                    val backgroundColor: Color = MaterialTheme.colorScheme.primaryContainer
                    val actionLabel = hostData.visuals.actionLabel
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        shape = MaterialTheme.shapes.extraSmall,
                        color = backgroundColor,
                        tonalElevation = 6.dp,
                    ) {
                        ConstraintLayout(
                            modifier = Modifier
                                .fillMaxWidth()
                                .wrapContentHeight(),
                        ) {
                            val (textRef, leftLineRef, actionRef) = createRefs()
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .background(lineColor)
                                    .constrainAs(leftLineRef) {
                                        top.linkTo(parent.top)
                                        bottom.linkTo(parent.bottom)
                                        height = Dimension.fillToConstraints
                                    }
                                    .contentDescription("Left Line"),
                            )
                            Text(
                                text = hostData.visuals.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = lineColor,
                                modifier = Modifier
                                    .constrainAs(textRef) {
                                        top.linkTo(parent.top)
                                        bottom.linkTo(parent.bottom)
                                        start.linkTo(leftLineRef.end, 18.dp)
                                        if (actionLabel != null) {
                                            end.linkTo(actionRef.start)
                                            width = Dimension.fillToConstraints
                                        }
                                    }
                                    .padding(end = if (actionLabel == null) 18.dp else 0.dp)
                                    .contentDescription("Snackbar Message"),
                            )
                            if (actionLabel != null) {
                                TextButton(
                                    onClick = hostData::performAction,
                                    modifier = Modifier.constrainAs(actionRef) {
                                        top.linkTo(parent.top)
                                        bottom.linkTo(parent.bottom)
                                        end.linkTo(parent.end, 6.dp)
                                    },
                                ) {
                                    Text(
                                        text = actionLabel,
                                        color = lineColor,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            bottomBar = {
                if (!isImeVisible) {
                    BottomNavigation(
                        currentTab = currentTab,
                    onNavigationSelected = { selectedTab ->
                        if (currentTab == selectedTab) {
                            if (currentBackStack.size > 1) {
                                currentBackStack.retainAll(listOf(currentBackStack.first()))
                            }
                        } else {
                            currentTabRoute = selectedTab.toRoute()
                        }
                    },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
            ) {
                NavDisplay(
                    backStack = visibleBackStack,
                    onBack = onBack,
                    entryProvider = entryProvider
                )
            }
        }

        if (isSheet) {
            val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
            LaunchedEffect(lastKey) {
                sheetState.show()
            }
            ModalBottomSheet(
                sheetState = sheetState,
                onDismissRequest = {
                    scope.launch {
                        sheetState.hide()
                    }.invokeOnCompletion {
                        onBack()
                    }
                },
                scrimColor = BottomSheetDefaults.ScrimColor,
                dragHandle = { BottomSheetDefaults.DragHandle() }
            ) {
                AppTheme {
                    when (lastKey) {
                        is BottomSheetsHome -> {
                            val homeViewModel: HomeViewModel by activityBoundViewModel(factoryProducer = {
                                HomeViewModelFactory(portfolioRepository = portfolioRepository)
                            })
                            BottomSheetContent {
                                HomeItems(
                                    portfolioRepository = portfolioRepository,
                                    homeViewModel = homeViewModel,
                                    onBuy = {
                                        onBack()
                                        DialogHandler.showBuyStockDialog()
                                    },
                                    onSell = {
                                        onBack()
                                        DialogHandler.showSellStockDialog()
                                    },
                                    onSplit = {
                                        onBack()
                                        DialogHandler.showSplitStockDialog()
                                    },
                                    onAddDividend = {
                                        onBack()
                                        DialogHandler.showRegisterDividendDialog()
                                    },
                                    onAddPortfolio = {
                                        onBack()
                                        DialogHandler.showAddPortfolioDialog()
                                    },
                                    onDeletePortfolio = {
                                        onBack()
                                        DialogHandler.showDeletePortfolioDialog(it)
                                    },
                                )
                            }
                        }

                        is BottomSheetsHomeAllStocks -> {
                            val homeViewModel: HomeViewModel by activityBoundViewModel(factoryProducer = {
                                HomeViewModelFactory(portfolioRepository = portfolioRepository)
                            })
                            BottomSheetContent {
                                BottomSheetMenuItem(
                                    onClick = {
                                        homeViewModel.sortNameAscending(lastKey.profile)
                                        onBack()
                                    },
                                    text = stringResource(id = R.string.home_sort_alphabetical_down)
                                )
                                BottomSheetMenuItem(
                                    onClick = {
                                        homeViewModel.sortNameDescending(lastKey.profile)
                                        onBack()
                                    },
                                    text = stringResource(id = R.string.home_sort_alphabetical_up)
                                )
                                BottomSheetMenuItem(
                                    onClick = {
                                        homeViewModel.sortProfitAscending(lastKey.profile)
                                        onBack()
                                    },
                                    text = stringResource(id = R.string.home_sort_profit_down)
                                )
                                BottomSheetMenuItem(
                                    onClick = {
                                        homeViewModel.sortProfitDescending(lastKey.profile)
                                        onBack()
                                    },
                                    text = stringResource(id = R.string.home_sort_profit_up)
                                )
                            }
                        }

                        is BottomSheetsHomeStock -> {
                            BottomSheetContent {
                                BottomSheetMenuItem(
                                    onClick = {
                                        onBack()
                                        DialogHandler.showAssetNoteDialog(lastKey.portfolioName, lastKey.stockSymbol)
                                    },
                                    text = stringResource(
                                        if (AssetNoteRepository.get(
                                                lastKey.portfolioName,
                                                lastKey.stockSymbol
                                            ) == null
                                        ) {
                                            R.string.action_note_add
                                        } else {
                                            R.string.action_note_edit
                                        }
                                    )
                                )
                                BottomSheetMenuItem(
                                    onClick = {
                                        onBack()
                                        DialogHandler.showDeleteDialog(
                                            portfolioName = lastKey.portfolioName,
                                            stockName = lastKey.stockSymbol
                                        )
                                    },
                                    text = stringResource(id = R.string.action_delete)
                                )
                            }
                        }

                        is BottomSheetsNotifications -> {
                            val localContext = LocalContext.current
                            val notificationsViewModel: NotificationsViewModel by activityBoundViewModel(factoryProducer = {
                                NotificationsViewModelFactory(context = localContext)
                            })
                            BottomSheetContent {
                                NotificationsItems(onClear = { notificationsViewModel.clearNotifications() })
                            }
                        }

                        is BottomSheetsSettings -> {
                            val localContext = LocalContext.current
                            BottomSheetContent {
                                SettingsItems(
                                    onShowSupportedStocks = { DialogHandler.showSupportedStocksDialog() },
                                    onShowSupportedCryptocurrencies = { DialogHandler.showSupportedCryptocurrenciesDialog() },
                                    onShowAbout = { DialogHandler.showAboutDialog() },
                                    onShowStockRetrievalTimeIntervals = {
                                        DialogHandler.showStockRetrievalTimeIntervalsDialog(
                                            StockRetrievalSettings(
                                                localContext
                                            )
                                        )
                                    },
                                    onShowTodo = {
                                        val browserIntent = Intent(
                                            Intent.ACTION_VIEW,
                                            "https://github.com/Sundbybergs-IT/Crom-Fortune/issues".toUri()
                                        )
                                        localContext.startActivity(browserIntent)
                                    }
                                )
                            }
                        }

                        else -> {}
                    }
                }
            }
        }
    }
}

private fun androidxNavKey.isBottomSheet(): Boolean =
    this is BottomSheetsHome ||
        this is BottomSheetsHomeAllStocks ||
        this is BottomSheetsHomeStock ||
        this is BottomSheetsNotifications ||
        this is BottomSheetsSettings

private fun String.toNavKey(): NavKey {
    return when {
        this == "home" -> Home
        this == "dashboard" -> Dashboard
        this == "transactions" -> Transactions
        this == "notifications" -> Notifications
        this == "settings" -> Settings
        this == "bottom-sheet/home" -> BottomSheetsHome
        this.startsWith("bottom-sheet/home/stocks") -> {
            val profile = this.substringAfter("profile=", "default")
            BottomSheetsHomeAllStocks(profile)
        }

        this.startsWith("bottom-sheet/home/stock") -> {
            val portfolioName = this.substringAfter("portfolio_name=").substringBefore("&")
            val stockSymbol = this.substringAfter("stock_symbol=")
            BottomSheetsHomeStock(portfolioName, stockSymbol)
        }

        this == "bottom-sheet/notifications" -> BottomSheetsNotifications
        this == "bottom-sheet/settings" -> BottomSheetsSettings
        else -> throw IllegalArgumentException("Unknown route: $this")
    }
}

private fun NavKey.toRoute(): String {
    return when (this) {
        Home -> "home"
        Dashboard -> "dashboard"
        Transactions -> "transactions"
        Notifications -> "notifications"
        Settings -> "settings"
        CromChat -> "crom-chat"
        BottomSheetsHome -> "bottom-sheet/home"
        is BottomSheetsHomeAllStocks -> "bottom-sheet/home/stocks?profile=$profile"
        is BottomSheetsHomeStock -> "bottom-sheet/home/stock?portfolio_name=$portfolioName&stock_symbol=$stockSymbol"
        BottomSheetsNotifications -> "bottom-sheet/notifications"
        BottomSheetsSettings -> "bottom-sheet/settings"
    }
}

@Composable
fun AddDialogs(
    dialogHandler: DialogHandler,
    portfolioRepository: PortfolioRepository,
) {
    val portfolioNameState = portfolioRepository.selectedPortfolioNameStateFlow.collectAsState()
    when (val dialogViewState = dialogHandler.dialogViewState.collectAsState().value) {
        is DialogHandler.DialogViewState.ShowDeleteDialog -> {
            val localContext = LocalContext.current
            val homeViewModel: HomeViewModel by activityBoundViewModel(factoryProducer = {
                HomeViewModelFactory(portfolioRepository = portfolioRepository)
            })
            DeleteDialog(
                state = dialogViewState,
                onConfirm = {
                    homeViewModel.removeStock(
                        context = localContext,
                        portfolioName = dialogViewState.portfolioName,
                        stockSymbol = dialogViewState.stockName
                    )
                    dialogHandler.dismissDialog()
                },
                onDismiss = { dialogHandler.dismissDialog() }
            )
        }

        is DialogHandler.DialogViewState.ShowDeletePortfolio -> {
            val localContext = LocalContext.current
            val homeViewModel: HomeViewModel by activityBoundViewModel(factoryProducer = {
                HomeViewModelFactory(portfolioRepository = portfolioRepository)
            })
            AlertDialog(
                onDismissRequest = { dialogHandler.dismissDialog() },
                title = { Text(stringResource(R.string.generic_dialog_title_are_you_sure)) },
                text = { Text(stringResource(R.string.home_delete_portfolio, dialogViewState.portfolioName)) },
                confirmButton = {
                    TextButton(onClick = {
                        homeViewModel.removePortfolio(localContext, dialogViewState.portfolioName)
                        dialogHandler.dismissDialog()
                    }) { Text(stringResource(R.string.action_delete)) }
                },
                dismissButton = {
                    TextButton(onClick = { dialogHandler.dismissDialog() }) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            )
        }

        is DialogHandler.DialogViewState.ShowAssetNote -> {
            AssetNoteDialog(
                state = dialogViewState,
                onDismiss = dialogHandler::dismissDialog
            )
        }

        is DialogHandler.DialogViewState.ShowStockRetrievalTimeIntervalsDialog -> {
            StockRetrievalTimeIntervalsDialog(dialogViewState, onDismiss = { dialogHandler.dismissDialog() })
        }

        is DialogHandler.DialogViewState.ShowSupportedStocksDialog -> {
            SupportedStocksDialog(dialogViewState, onDismiss = { dialogHandler.dismissDialog() })
        }

        is DialogHandler.DialogViewState.ShowSupportedCryptocurrenciesDialog -> {
            SupportedCryptocurrenciesDialog(dialogViewState, onDismiss = { dialogHandler.dismissDialog() })
        }

        DialogHandler.DialogViewState.ShowAboutDialog -> {
            AboutDialog(onDismiss = { dialogHandler.dismissDialog() })
        }

        DialogHandler.DialogViewState.Dismissed -> {
            // Do nothing
        }

        is DialogHandler.DialogViewState.ShowStockEvents -> {
            val localContext = LocalContext.current
            val homeViewModel: HomeViewModel by activityBoundViewModel(factoryProducer = {
                HomeViewModelFactory(portfolioRepository = portfolioRepository)
            })
            StockEventsDialog(
                state = dialogViewState,
                opinionatedStockOrders = homeViewModel.getOpinionatedStockOrders(
                    stockEvents = dialogViewState.stockEvents,
                    recommendationAlgorithm = CromFortuneV1RecommendationAlgorithm(),
                ),
                onDismiss = dialogHandler::dismissDialog,
                onUpdateSplit = { original, updated ->
                    homeViewModel.update(localContext, dialogViewState.portfolioName, original, updated)
                    dialogHandler.dismissDialog()
                },
                onRemoveSplit = { split ->
                    homeViewModel.remove(localContext, dialogViewState.portfolioName, split)
                    dialogHandler.dismissDialog()
                }
            )
        }

        is DialogHandler.DialogViewState.ShowAssetEvents -> {
            val localContext = LocalContext.current
            val homeViewModel: HomeViewModel by activityBoundViewModel(factoryProducer = {
                HomeViewModelFactory(portfolioRepository = portfolioRepository)
            })
            AssetEventsDialog(
                state = dialogViewState,
                opinionatedStockOrders = homeViewModel.getOpinionatedStockOrders(
                    dialogViewState.events.map { event ->
                        StockEvent(
                        stockOrder = event.transaction?.toRecommendationOrder(),
                        stockSplit = null,
                        dateInMillis = event.dateInMillis,
                    )
                    },
                    recommendationAlgorithm = CromFortuneV1RecommendationAlgorithm(),
                ).let { wrappers ->
                    dialogViewState.events.mapNotNull { it.transaction }
                        .zip(wrappers)
                        .toMap()
                },
                sharesHeldOnExDate = { assetId, dateInMillis ->
                    homeViewModel.getSharesHeldOnExDate(
                        localContext,
                        dialogViewState.portfolioName,
                        assetId,
                        dateInMillis
                    )
                },
                onDismiss = { dialogHandler.dismissDialog() },
                onUpdate = { original, updated ->
                    homeViewModel.update(
                        context = localContext,
                        portfolioName = dialogViewState.portfolioName,
                        original = original,
                        updated = updated
                    )
                    dialogHandler.dismissDialog()
                },
                onRemove = { transaction ->
                    homeViewModel.remove(
                        context = localContext,
                        portfolioName = dialogViewState.portfolioName,
                        transaction = transaction
                    )
                    dialogHandler.dismissDialog()
                },
                onUpdateSplit = { original, updated ->
                    homeViewModel.update(
                        context = localContext,
                        portfolioName = dialogViewState.portfolioName,
                        original = original,
                        updated = updated
                    )
                    dialogHandler.dismissDialog()
                },
                onRemoveSplit = { split ->
                    homeViewModel.remove(
                        context = localContext,
                        portfolioName = dialogViewState.portfolioName,
                        stockSplit = split
                    )
                    dialogHandler.dismissDialog()
                }
            )
        }

        is DialogHandler.DialogViewState.ShowBuyStockDialog -> {
            val localContext = LocalContext.current
            val savedText = stringResource(id = R.string.generic_saved)
            val homeViewModel: HomeViewModel by activityBoundViewModel(factoryProducer = {
                HomeViewModelFactory(portfolioRepository = portfolioRepository)
            })
            RegisterAssetTransactionDialog(
                action = TransactionAction.BUY,
                initialAssetId = dialogViewState.stockSymbol,
                initialQuantity = dialogViewState.quantity,
                initialUnitPrice = dialogViewState.pricePerStock,
                initialCommissionFee = dialogViewState.commissionFee,
                sharesHeldOnExDate = { assetId, dateInMillis ->
                    homeViewModel.getSharesHeldOnExDate(localContext, portfolioNameState.value, assetId, dateInMillis)
                },
                onDismiss = {
                    dialogHandler.dismissDialog()
                }
            ) { transaction ->
                homeViewModel.save(
                    context = localContext,
                    portfolioName = portfolioNameState.value,
                    transaction = transaction
                )
                Toast.makeText(localContext, savedText, Toast.LENGTH_SHORT).show()
            }
        }

        is DialogHandler.DialogViewState.ShowSellStockDialog -> {
            val localContext = LocalContext.current
            val savedText = stringResource(id = R.string.generic_saved)
            val homeViewModel: HomeViewModel by activityBoundViewModel(factoryProducer = {
                HomeViewModelFactory(portfolioRepository = portfolioRepository)
            })
            RegisterAssetTransactionDialog(
                action = TransactionAction.SELL,
                initialAssetId = dialogViewState.stockSymbol,
                initialQuantity = dialogViewState.quantity,
                initialUnitPrice = dialogViewState.pricePerStock,
                initialCommissionFee = dialogViewState.commissionFee,
                sharesHeldOnExDate = { assetId, dateInMillis ->
                    homeViewModel.getSharesHeldOnExDate(localContext, portfolioNameState.value, assetId, dateInMillis)
                },
                onDismiss = {
                    dialogHandler.dismissDialog()
                },
                onSave = { transaction ->
                    homeViewModel.save(
                        context = localContext,
                        portfolioName = portfolioNameState.value,
                        transaction = transaction
                    )
                    Toast.makeText(localContext, savedText, Toast.LENGTH_SHORT).show()
                }
            )
        }

        is DialogHandler.DialogViewState.ShowRegisterDividendDialog -> {
            val localContext = LocalContext.current
            val savedText = stringResource(id = R.string.generic_saved)
            val homeViewModel: HomeViewModel by activityBoundViewModel(factoryProducer = {
                HomeViewModelFactory(portfolioRepository = portfolioRepository)
            })
            RegisterAssetTransactionDialog(
                action = TransactionAction.DIVIDEND,
                initialAssetId = dialogViewState.stockSymbol,
                sharesHeldOnExDate = { assetId, dateInMillis ->
                    homeViewModel.getSharesHeldOnExDate(localContext, portfolioNameState.value, assetId, dateInMillis)
                },
                onDismiss = {
                    dialogHandler.dismissDialog()
                },
                onSave = { transaction ->
                    homeViewModel.save(
                        context = localContext,
                        portfolioName = portfolioNameState.value,
                        transaction = transaction
                    )
                    Toast.makeText(localContext, savedText, Toast.LENGTH_SHORT).show()
                }
            )
        }

        is DialogHandler.DialogViewState.ShowRegisterSplitStockDialog -> {
            val localContext = LocalContext.current
            val savedText = stringResource(id = R.string.generic_saved)
            val homeViewModel: HomeViewModel by activityBoundViewModel(factoryProducer = {
                HomeViewModelFactory(portfolioRepository = portfolioRepository)
            })
            RegisterSplitStockAlertDialog(
                portfolioNameState = portfolioNameState,
                onDismiss = { DialogHandler.dismissDialog() }, stockSymbolParam = dialogViewState.stockSymbol
            ) { stockSplit ->
                homeViewModel.save(context = localContext, stockSplit = stockSplit)
                Toast.makeText(localContext, savedText, Toast.LENGTH_SHORT).show()
            }
        }

        is DialogHandler.DialogViewState.ShowAddPortfolio -> {
            val localContext = LocalContext.current
            val savedText = stringResource(id = R.string.generic_saved)
            val homeViewModel: HomeViewModel by activityBoundViewModel(factoryProducer = {
                HomeViewModelFactory(portfolioRepository = portfolioRepository)
            })
            PortfolioAddAlertDialog(onDismiss = { DialogHandler.dismissDialog() }) { portfolioName ->
                homeViewModel.savePortfolio(context = localContext, portfolioName = portfolioName)
                Toast.makeText(localContext, savedText, Toast.LENGTH_SHORT).show()
            }
        }
    }
}

@Composable
private fun AssetNoteDialog(
    state: DialogHandler.DialogViewState.ShowAssetNote,
    onDismiss: () -> Unit
) {
    val existingNote = remember(state.portfolioName, state.assetId) {
        AssetNoteRepository.get(state.portfolioName, state.assetId)?.text.orEmpty()
    }
    var text by rememberSaveable(state.portfolioName, state.assetId) { mutableStateOf(existingNote) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (existingNote.isEmpty()) R.string.note_add_title else R.string.note_edit_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { value -> if (value.length <= MAX_ASSET_NOTE_LENGTH) text = value },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.note_label)) },
                supportingText = { Text("${text.length}/$MAX_ASSET_NOTE_LENGTH") },
                minLines = 4,
                maxLines = 8
            )
        },
        confirmButton = {
            TextButton(
                enabled = text.isNotBlank(),
                onClick = {
                    AssetNoteRepository.save(state.portfolioName, state.assetId, text)
                    onDismiss()
                }
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            Row {
                if (existingNote.isNotEmpty()) {
                    TextButton(onClick = {
                        AssetNoteRepository.delete(state.portfolioName, state.assetId)
                        onDismiss()
                    }) { Text(stringResource(R.string.action_delete)) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
            }
        }
    )
}

@Composable
private fun DeleteDialog(
    state: DialogHandler.DialogViewState.ShowDeleteDialog,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        modifier = Modifier,
        title = {
            Text(
                text = stringResource(id = R.string.generic_dialog_title_are_you_sure),
                style = MaterialTheme.typography.titleSmall
            )
        },
        text = {
            Text(
                text = stringResource(id = R.string.home_delete_all_stock_orders, state.stockName),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(id = R.string.action_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(id = R.string.action_close))
            }
        }
    )
}

@Composable
private fun StockRetrievalTimeIntervalsDialog(
    state: DialogHandler.DialogViewState.ShowStockRetrievalTimeIntervalsDialog,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val settingsViewState by state.stockRetrievalSettings.timeInterval.collectAsState()
    val selectedDaysMutableState: MutableState<Set<DayOfWeek>> = remember { mutableStateOf(setOf()) }
    var selectedRefreshInterval by remember(settingsViewState.refreshInterval) {
        mutableStateOf(settingsViewState.refreshInterval)
    }
    val fromTimePickerState: MutableState<TimePickerState?> = remember { mutableStateOf(null) }
    val toTimePickerState: MutableState<TimePickerState?> = remember { mutableStateOf(null) }
    UpdateTimePickerLaunchedEffect(
        settingsViewState, state, selectedDaysMutableState,
        fromTimePickerState, toTimePickerState
    )
    val savedText = stringResource(id = R.string.generic_saved)
    if (fromTimePickerState.value != null && toTimePickerState.value != null) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .widthIn(max = 520.dp)
                    .heightIn(max = 720.dp),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Text(
                        text = stringResource(id = R.string.settings_dialog_time_intervals_title),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = stringResource(R.string.settings_dialog_time_intervals_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.settings_dialog_refresh_interval_label),
                        style = MaterialTheme.typography.titleMedium
                    )
                    StockRefreshIntervalOptions(
                        selected = selectedRefreshInterval,
                        onSelected = { selectedRefreshInterval = it }
                    )
                    TimeSettings(
                        fromState = checkNotNull(fromTimePickerState.value),
                        toState = checkNotNull(toTimePickerState.value)
                    )
                    Text(
                        text = stringResource(R.string.settings_dialog_weekdays_label),
                        style = MaterialTheme.typography.titleMedium
                    )
                    DayPicker(selectedDays = selectedDaysMutableState, onDaySelected = { day ->
                        if (selectedDaysMutableState.value.contains(day)) {
                            selectedDaysMutableState.value -= day
                        } else {
                            selectedDaysMutableState.value += day
                        }
                    })
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(id = android.R.string.cancel))
                        }
                        TextButton(onClick = {
                            val fromState = checkNotNull(fromTimePickerState.value)
                            val toState = checkNotNull(toTimePickerState.value)
                            state.stockRetrievalSettings.set(
                                fromState.hour,
                                fromState.minute,
                                toState.hour,
                                toState.minute,
                                selectedDaysMutableState.value.toList(),
                                selectedRefreshInterval
                            )
                            AssetRefreshScheduler.schedule(
                                context = context,
                                interval = selectedRefreshInterval
                            )
                            onDismiss()
                            DialogHandler.showSnack(savedText)
                        }) {
                            Text(stringResource(id = android.R.string.ok))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StockRefreshIntervalOptions(
    selected: StockRetrievalSettings.RefreshInterval,
    onSelected: (StockRetrievalSettings.RefreshInterval) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = refreshIntervalLabel(selected),
            onValueChange = {},
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            readOnly = true,
            singleLine = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) }
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            StockRetrievalSettings.RefreshInterval.entries.forEach { interval ->
                DropdownMenuItem(
                    text = { Text(refreshIntervalLabel(interval)) },
                    onClick = {
                        onSelected(interval)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun refreshIntervalLabel(interval: StockRetrievalSettings.RefreshInterval): String =
    stringResource(
        when (interval) {
            StockRetrievalSettings.RefreshInterval.FIFTEEN_MINUTES -> R.string.refresh_interval_15_minutes
            StockRetrievalSettings.RefreshInterval.THIRTY_MINUTES -> R.string.refresh_interval_30_minutes
            StockRetrievalSettings.RefreshInterval.ONE_HOUR -> R.string.refresh_interval_1_hour
            StockRetrievalSettings.RefreshInterval.THREE_HOURS -> R.string.refresh_interval_3_hours
            StockRetrievalSettings.RefreshInterval.SIX_HOURS -> R.string.refresh_interval_6_hours
            StockRetrievalSettings.RefreshInterval.TWELVE_HOURS -> R.string.refresh_interval_12_hours
        }
    )

@Composable
private fun TimeSettings(
    fromState: TimePickerState,
    toState: TimePickerState
) {
    val fromLabel = stringResource(R.string.generic_time_start_label)
    val toLabel = stringResource(R.string.generic_time_end_label)
    val initialStartSlot = timeToHalfHourSlot(fromState.hour, fromState.minute).coerceAtMost(47)
    val initialEndSlot = if (toState.hour == 0 && toState.minute == 0) {
        48
    } else {
        timeToHalfHourSlot(toState.hour, toState.minute).coerceIn(initialStartSlot + 1, 48)
    }
    var selectedSlots by remember(fromState, toState) {
        mutableStateOf(initialStartSlot.toFloat()..initialEndSlot.toFloat())
    }

    fun applySlots(range: ClosedFloatingPointRange<Float>) {
        val startSlot = range.start.roundToInt()
        val endSlot = range.endInclusive.roundToInt()
        fromState.hour = startSlot / 2
        fromState.minute = (startSlot % 2) * 30
        if (endSlot == 48) {
            toState.hour = 0
            toState.minute = 0
        } else {
            toState.hour = endSlot / 2
            toState.minute = (endSlot % 2) * 30
        }
    }

    LaunchedEffect(fromState, toState) { applySlots(selectedSlots) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(text = fromLabel, style = MaterialTheme.typography.labelMedium)
                    Text(
                        formatHalfHourSlot(selectedSlots.start.roundToInt()),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(text = toLabel, style = MaterialTheme.typography.labelMedium)
                    Text(
                        formatHalfHourSlot(selectedSlots.endInclusive.roundToInt()),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
            RangeSlider(state = rememberRangeSliderState(
                startValue = selectedSlots.start,
                endValue = selectedSlots.endInclusive,
                steps = 47,
                trackRange = 0f..48f,
            ), onValueChange = { proposed ->
                                val start = proposed.start.roundToInt().coerceIn(0, 47)
                                val end = proposed.endInclusive.roundToInt().coerceIn(1, 48)
                                if (start < end) {
                                    selectedSlots = start.toFloat()..end.toFloat()
                                    applySlots(selectedSlots)
                                }
                            },
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("00:00", style = MaterialTheme.typography.labelSmall)
                Text("24:00", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private fun timeToHalfHourSlot(hour: Int, minute: Int): Int =
    ((hour * 60 + minute) / 30f).roundToInt().coerceIn(0, 48)

private fun formatHalfHourSlot(slot: Int): String =
    if (slot == 48) "24:00" else "%02d:%02d".format(slot / 2, (slot % 2) * 30)

@Composable
private fun SupportedStocksDialog(
    state: DialogHandler.DialogViewState.ShowSupportedStocksDialog,
    onDismiss: () -> Unit
) {
    AlertDialog(
        modifier = Modifier,
        title = {
            Text(
                text = stringResource(id = R.string.action_stocks_supported),
                style = MaterialTheme.typography.titleSmall
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    modifier = Modifier.fillMaxWidth(),
                    text = state.text,
                    style = MaterialTheme.typography.titleSmall
                )
            }
        },
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
            }) {
                Text(stringResource(id = android.R.string.ok))
            }
        }
    )
}

@Composable
private fun SupportedCryptocurrenciesDialog(
    state: DialogHandler.DialogViewState.ShowSupportedCryptocurrenciesDialog,
    onDismiss: () -> Unit
) {
    AlertDialog(
        modifier = Modifier,
        title = {
            Text(
                text = stringResource(id = R.string.action_cryptocurrencies_supported),
                style = MaterialTheme.typography.titleSmall
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    modifier = Modifier.fillMaxWidth(),
                    text = state.text,
                    style = MaterialTheme.typography.titleSmall
                )
            }
        },
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(id = android.R.string.ok))
            }
        }
    )
}

@Composable
private fun StockEventsDialog(
    state: DialogHandler.DialogViewState.ShowStockEvents,
    onDismiss: () -> Unit,
    onUpdateSplit: (StockSplit, StockSplit) -> Unit,
    onRemoveSplit: (StockSplit) -> Unit,
    opinionatedStockOrders: List<OpinionatedStockOrderWrapper>,
) {
    var splitToEdit by remember { mutableStateOf<StockSplit?>(null) }
    splitToEdit?.let { original ->
        RegisterSplitStockAlertDialog(
            portfolioNameState = remember(state.portfolioName) { mutableStateOf(state.portfolioName) },
            stockSplitToEdit = original,
            onDismiss = { splitToEdit = null },
            onDelete = { onRemoveSplit(original) },
            onSave = { updated -> onUpdateSplit(original, updated) }
        )
        return
    }
    val stockEvents = state.stockEvents
    val stockOrderEvents = stockEvents.mapNotNull { it.stockOrder }
    val isCromPortfolio = state.portfolioName == PortfolioRepository.CROM_PORTFOLIO_NAME
    val opinionatedEvents: List<OpinionatedStockOrderWrapper> = if (isCromPortfolio) emptyList() else opinionatedStockOrders
    if (!isCromPortfolio && stockOrderEvents.size != opinionatedEvents.size) {
        Log.e(
            "StockEventsDialog",
            "Mismatch between stock orders (${stockOrderEvents.size}) and opinionated events (${opinionatedEvents.size})"
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { EventDialogTitle(title = state.title, symbol = state.symbol) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
            ) {
                stickyHeader {
                    TransactionTableHeader()
                }
                items(stockEvents.sortedBy(StockEvent::dateInMillis)) { event ->
                    val stockOrder = event.stockOrder
                    if (stockOrder != null) {
                        val orderIndex = stockOrderEvents.indexOf(stockOrder)
                        val opinionatedStockOrder = opinionatedEvents.getOrNull(orderIndex)
                        if (isCromPortfolio || opinionatedStockOrder != null) {
                            StockOrderRow(
                                stockOrder = stockOrder,
                                opinionatedStockOrder = opinionatedStockOrder,
                                readOnly = state.readOnly
                            )
                        }
                    } else {
                        event.stockSplit?.let { split ->
                            StockSplitRow(
                                split = split,
                                readOnly = state.readOnly,
                                onEdit = { splitToEdit = split }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(id = R.string.action_close).uppercase())
            }
        },
    )
}

@Composable
internal fun AboutDialog(onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(32.dp),
            tonalElevation = 8.dp
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer,
                                    MaterialTheme.colorScheme.secondaryContainer
                                )
                            )
                        )
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(id = R.string.action_about),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Surface(
                        modifier = Modifier.size(72.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 6.dp
                    ) {
                        Image(
                            painter = painterResource(id = R.mipmap.ic_launcher_foreground),
                            contentDescription = stringResource(id = R.string.about_app_logo_description),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Text(
                        text = stringResource(id = R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(id = R.string.about_app_tagline),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = stringResource(id = R.string.about_app_version, BuildConfig.VERSION_NAME),
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = stringResource(id = R.string.about_app_created_by),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(id = R.string.action_close))
                    }
                }
            }
        }
    }
}

@Composable
private fun AssetEventsDialog(
    state: DialogHandler.DialogViewState.ShowAssetEvents,
    sharesHeldOnExDate: (String, Long) -> BigDecimal,
    onDismiss: () -> Unit,
    onUpdate: (AssetTransaction, AssetTransaction) -> Unit,
    onRemove: (AssetTransaction) -> Unit,
    onUpdateSplit: (StockSplit, StockSplit) -> Unit,
    onRemoveSplit: (StockSplit) -> Unit,
    opinionatedStockOrders: Map<AssetTransaction, OpinionatedStockOrderWrapper>,
) {
    var transactionToEdit by remember { mutableStateOf<AssetTransaction?>(null) }
    var splitToEdit by remember { mutableStateOf<StockSplit?>(null) }
    transactionToEdit?.let { original ->
        RegisterAssetTransactionDialog(
            action = original.action,
            transactionToEdit = original,
            sharesHeldOnExDate = sharesHeldOnExDate,
            onDismiss = { transactionToEdit = null },
            onDelete = { onRemove(original) },
            onSave = { updated -> onUpdate(original, updated) }
        )
        return
    }
    splitToEdit?.let { original ->
        RegisterSplitStockAlertDialog(
            portfolioNameState = remember(state.portfolioName) { mutableStateOf(state.portfolioName) },
            stockSplitToEdit = original,
            onDismiss = { splitToEdit = null },
            onDelete = { onRemoveSplit(original) },
            onSave = { updated -> onUpdateSplit(original, updated) }
        )
        return
    }
    val opinionatedTransactions = if (state.portfolioName == PortfolioRepository.CROM_PORTFOLIO_NAME) {
        emptyMap()
    } else {
        opinionatedStockOrders
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { EventDialogTitle(title = state.title, symbol = state.symbol) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
            ) {
                stickyHeader {
                    TransactionTableHeader()
                }
                items(state.events.sortedBy { event -> event.dateInMillis }) { event ->
                    val transaction = event.transaction
                    if (transaction != null) {
                        AssetTransactionRow(
                            transaction = transaction,
                            opinionatedStockOrder = opinionatedTransactions[transaction],
                            readOnly = state.readOnly,
                            onEdit = { transactionToEdit = transaction }
                        )
                    } else {
                        event.stockSplit?.let { split ->
                            StockSplitRow(
                                split = split,
                                readOnly = state.readOnly,
                                onEdit = { splitToEdit = split }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } }
    )
}

@Composable
private fun StockSplitRow(
    split: StockSplit,
    readOnly: Boolean,
    onEdit: () -> Unit
) {
    val locale = LocalLocale.current.platformLocale
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !readOnly, onClick = onEdit)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = formatShortDate(split.dateInMillis, locale),
            modifier = Modifier.weight(DATE_COLUMN_WEIGHT),
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.padding(4.dp))
        Text(
            text = stringResource(
                if (split.reverse) R.string.home_stock_reverse_split else R.string.home_stock_split,
                split.name,
                split.quantity
            ),
            modifier = Modifier.weight(
                QUANTITY_COLUMN_WEIGHT + UNIT_PRICE_COLUMN_WEIGHT + TOTAL_COLUMN_WEIGHT
            ),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun EventDialogTitle(title: String, symbol: String) {
    Column {
        Text(
            text = stringResource(R.string.generic_title_stock_orders),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = symbol,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TransactionTableHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            modifier = Modifier.weight(DATE_COLUMN_WEIGHT),
            text = stringResource(R.string.generic_date),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
        Spacer(modifier = Modifier.padding(4.dp))
        Text(
            modifier = Modifier.weight(QUANTITY_COLUMN_WEIGHT),
            text = stringResource(R.string.generic_title_quantity),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
        )
        Spacer(modifier = Modifier.padding(4.dp))
        Text(
            modifier = Modifier.weight(UNIT_PRICE_COLUMN_WEIGHT),
            text = stringResource(R.string.generic_price_per_stock),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
        )
        Spacer(modifier = Modifier.padding(4.dp))
        Text(
            modifier = Modifier.weight(TOTAL_COLUMN_WEIGHT),
            text = stringResource(R.string.generic_title_total_cost),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
        )
        Spacer(modifier = Modifier.width(STATUS_COLUMN_WIDTH))
    }
}

private fun AssetTransaction.toRecommendationOrder() = StockOrder(
    orderAction = when (action) {
        TransactionAction.BUY -> "Buy"
        TransactionAction.SELL -> "Sell"
        TransactionAction.DIVIDEND -> "Dividend"
    },
    currency = quoteCurrencyCode,
    dateInMillis = dateInMillis,
    name = symbol,
    pricePerStock = unitPrice.toDouble(),
    commissionFee = commissionFee.toDouble(),
    quantity = quantity,
    assetId = assetId,
    assetType = assetType
)

@Composable
private fun AssetTransactionRow(
    transaction: AssetTransaction,
    opinionatedStockOrder: OpinionatedStockOrderWrapper?,
    readOnly: Boolean,
    onEdit: () -> Unit
) {
    val locale = LocalLocale.current.platformLocale
    val numberFormatter = NumberFormat.getCurrencyInstance(locale).apply {
        currency = Currency.getInstance(transaction.quoteCurrencyCode)
        maximumFractionDigits = if (transaction.unitPrice < BigDecimal.ONE) 8 else 2
    }
    val backgroundColor = colorResource(
        when (transaction.action) {
            TransactionAction.BUY -> android.R.color.holo_green_light
            TransactionAction.SELL -> android.R.color.holo_red_light
            TransactionAction.DIVIDEND -> android.R.color.holo_purple
        }
    )
    Row(
        modifier = Modifier
            .clickable(enabled = !readOnly, onClick = onEdit)
            .background(backgroundColor)
            .padding(8.dp)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            modifier = Modifier.weight(DATE_COLUMN_WEIGHT),
            text = formatShortDate(transaction.dateInMillis, locale),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.padding(4.dp))
        Text(
            modifier = Modifier.weight(QUANTITY_COLUMN_WEIGHT),
            text = transaction.quantity.stripTrailingZeros().toPlainString(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
        )
        Spacer(modifier = Modifier.padding(4.dp))
        Text(
            modifier = Modifier.weight(UNIT_PRICE_COLUMN_WEIGHT),
            text = numberFormatter.format(transaction.unitPrice),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
        )
        Spacer(modifier = Modifier.padding(4.dp))
        Text(
            modifier = Modifier.weight(TOTAL_COLUMN_WEIGHT),
            text = numberFormatter.format(transaction.unitPrice.multiply(transaction.quantity)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
        )
        Box(
            modifier = Modifier.width(STATUS_COLUMN_WIDTH),
            contentAlignment = Alignment.Center,
        ) {
            if (opinionatedStockOrder != null && transaction.action != TransactionAction.DIVIDEND) {
                Icon(
                    imageVector = if (opinionatedStockOrder.isApprovedByAlgorithm()) {
                        Icons.Outlined.SentimentSatisfied
                    } else {
                        Icons.Outlined.SentimentDissatisfied
                    },
                    contentDescription = "Satisfaction",
                    tint = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
    }
}

@SuppressLint("StateFlowValueCalledInComposition")
@Composable
internal fun StockOrderRow(
    modifier: Modifier = Modifier,
    stockOrder: StockOrder,
    opinionatedStockOrder: OpinionatedStockOrderWrapper?,
    showDeleteDialog: MutableState<Boolean> = remember { mutableStateOf(false) },
    currencyRateApi: CurrencyRateApi = CurrencyRateRepository,
    readOnly: Boolean
) {
    val locale = LocalLocale.current.platformLocale
    val nf: NumberFormat = NumberFormat.getCurrencyInstance()
    if (stockOrder.pricePerStock < 1) {
        nf.maximumFractionDigits = 3
    } else {
        nf.maximumFractionDigits = 2
    }
    nf.currency = Currency.getInstance(stockOrder.currency)
    val backgroundColor = colorResource(
        id = when (stockOrder.orderAction) {
            "Buy" -> android.R.color.holo_green_light
            "Sell" -> android.R.color.holo_red_light
            "Dividend" -> android.R.color.holo_purple
            else -> android.R.color.holo_red_light
        }
    )
    val context = LocalContext.current
    val matchingCurrencyRates = currencyRateApi.currencyRates.value
        .filter { currencyRate -> currencyRate.iso4217CurrencySymbol == stockOrder.currency }
    if (matchingCurrencyRates.size > 1) {
        Log.e(
            "StockOrderRow",
            "Multiple currency rates found for ${stockOrder.currency}: $matchingCurrencyRates"
        )
    } else if (matchingCurrencyRates.isEmpty()) {
        Log.e("StockOrderRow", "No currency rate found for ${stockOrder.currency}, defaulting to 1.0")
    }
    val rateInSek = matchingCurrencyRates.lastOrNull()?.rateInSek ?: 1.0
    val stockEventDate = formatShortDate(stockOrder.dateInMillis, locale)
    if (showDeleteDialog.value) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog.value = false },
            title = {
                Text(
                    text = stringResource(id = R.string.generic_dialog_title_are_you_sure),
                    style = MaterialTheme.typography.titleMedium
                )
            }, text = {
                Text(
                    text = stringResource(id = R.string.home_delete_stock_order, stockEventDate),
                    style = MaterialTheme.typography.titleMedium
                )
            }, confirmButton = {
                TextButton(onClick = {
                    val stockSplitApi: StockSplitApi = StockSplitRepository(
                        context = context,
                        porfolioName = PortfolioRepository.selectedPortfolioNameStateFlow.value
                    )
                    val listOfSplits = stockSplitApi.list(stockOrder.name)
                    var isStockSplit = false
                    for (split in listOfSplits) {
                        if (split.dateInMillis == stockOrder.dateInMillis) {
                            Log.i("DeleteStockOrderDialogFragment", "Assuming stock split... Removing.")
                            // Assume that this entry is a fake stock order and really is a split
                            stockSplitApi.remove(split)
                            isStockSplit = true
                        }
                    }
                    if (!isStockSplit) {
                        val currentPortfolio = PortfolioRepository.selectedPortfolioNameStateFlow.value
                        val stockOrderApi: StockOrderApi =
                            StockOrderRepository(context, portfolioName = currentPortfolio)
                        stockOrderApi.remove(stockOrder)
                    }
                    showDeleteDialog.value = false
                }) {
                    Text(text = stringResource(id = R.string.action_delete).uppercase())
                }
            }, dismissButton = {
                TextButton(onClick = { showDeleteDialog.value = false }) {
                    Text(text = stringResource(id = android.R.string.cancel).uppercase())
                }
            })
    }

    Row(
        modifier = modifier
            .clickable {
                if (!readOnly) {
                    showDeleteDialog.value = true
                }
            }
            .background(backgroundColor)
            .padding(8.dp)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            modifier = Modifier.weight(DATE_COLUMN_WEIGHT),
            text = stockEventDate,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.padding(4.dp))
        Text(
            modifier = Modifier.weight(QUANTITY_COLUMN_WEIGHT),
            text = "${stockOrder.quantity}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
        )
        Spacer(modifier = Modifier.padding(4.dp))
        Text(
            modifier = Modifier.weight(UNIT_PRICE_COLUMN_WEIGHT),
            text = nf.format(stockOrder.pricePerStock),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
        )
        Spacer(modifier = Modifier.padding(4.dp))
        Text(
            modifier = Modifier.weight(TOTAL_COLUMN_WEIGHT),
            text = nf.format(stockOrder.getTotalCost(rateInSek)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
        )
        Box(
            modifier = Modifier.width(STATUS_COLUMN_WIDTH),
            contentAlignment = Alignment.Center,
        ) {
            if (opinionatedStockOrder != null && stockOrder.orderAction != "Dividend") {
                Icon(
                    imageVector = (if (opinionatedStockOrder.isApprovedByAlgorithm()) {
                        Icons.Outlined.SentimentSatisfied
                    } else {
                        Icons.Outlined.SentimentDissatisfied
                    }),
                    contentDescription = "Satisfaction",
                    tint = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
    }
}

internal fun formatShortDate(dateInMillis: Long, locale: java.util.Locale): String =
    DateFormat.getDateInstance(DateFormat.SHORT, locale).format(Date(dateInMillis))

@Composable
internal fun BottomNavigation(
    currentTab: NavKey,
    onNavigationSelected: (NavKey) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBar(
        modifier = modifier.contentDescription("Bottom Navigation"),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = contentColorFor(MaterialTheme.colorScheme.surface),
        tonalElevation = 8.dp,
        windowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
        ),
    ) {
        bottomNavigationItems.forEach { item ->
            val isSelected = currentTab == item.screenKey
            NavigationBarItem(
                icon = { NavigationItemIcon(item = item, selected = isSelected) },
                label = {
                    Text(
                        text = stringResource(item.labelResId),
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                selected = isSelected,
                onClick = { onNavigationSelected(item.screenKey) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurface,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.surfaceVariant
                )
            )
        }
    }
}

@Composable
private fun NavigationItemIcon(item: NavigationItem, selected: Boolean) {
    val painter = when (item) {
        is NavigationItem.ImageVectorIcon -> rememberVectorPainter(item.iconImageVector)
    }
    val selectedPainter = item.selectedImageVector?.let { rememberVectorPainter(it) }

    if (selectedPainter != null) {
        Crossfade(targetState = selected, label = "Navigation Crossfade") {
            Icon(
                tint = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                painter = if (it) selectedPainter else painter,
                contentDescription = stringResource(item.contentDescriptionResId),
            )
        }
    } else {
        Icon(
            tint = MaterialTheme.colorScheme.primary,
            painter = painter,
            contentDescription = stringResource(item.contentDescriptionResId),
        )
    }
}

internal sealed class NavigationItem(
    val screenKey: NavKey,
    @param:StringRes val labelResId: Int,
    @param:StringRes val contentDescriptionResId: Int,
) {

    class ImageVectorIcon(
        screenKey: NavKey,
        labelResId: Int,
        contentDescriptionResId: Int,
        val iconImageVector: ImageVector,
        val selectedImageVector: ImageVector? = null,
    ) : NavigationItem(screenKey, labelResId, contentDescriptionResId)

}

private val bottomNavigationItems = listOf(
    NavigationItem.ImageVectorIcon(
        screenKey = Home,
        labelResId = R.string.home_title,
        contentDescriptionResId = R.string.home_title,
        iconImageVector = Icons.Outlined.Home,
        selectedImageVector = Icons.Filled.Home
    ),
    NavigationItem.ImageVectorIcon(
        screenKey = Dashboard,
        labelResId = R.string.dashboard_title,
        contentDescriptionResId = R.string.dashboard_title,
        iconImageVector = Icons.Outlined.Dashboard,
        selectedImageVector = Icons.Filled.Dashboard
    ),
    NavigationItem.ImageVectorIcon(
        screenKey = Transactions,
        labelResId = R.string.transactions_title,
        contentDescriptionResId = R.string.transactions_title,
        iconImageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
        selectedImageVector = Icons.AutoMirrored.Filled.ReceiptLong
    ),
    NavigationItem.ImageVectorIcon(
        screenKey = Settings,
        labelResId = R.string.navigation_settings,
        contentDescriptionResId = R.string.navigation_settings,
        iconImageVector = Icons.Outlined.Settings,
        selectedImageVector = Icons.Filled.Settings
    )
)

@Composable
private fun NotificationsItems(onClear: () -> Unit) {
    BottomSheetMenuItem(
        onClick = onClear,
        text = stringResource(id = R.string.action_clear)
    )
}

@Composable
internal fun SettingsItems(
    onShowSupportedStocks: () -> Unit,
    onShowSupportedCryptocurrencies: () -> Unit,
    onShowStockRetrievalTimeIntervals: () -> Unit,
    onShowAbout: () -> Unit,
    onShowTodo: () -> Unit,
) {
    BottomSheetMenuItem(
        onClick = onShowStockRetrievalTimeIntervals,
        text = stringResource(id = R.string.action_configure_stock_retrieval_intervals)
    )
    BottomSheetMenuItem(
        onClick = onShowSupportedStocks,
        text = stringResource(id = R.string.action_stocks_supported)
    )
    BottomSheetMenuItem(
        onClick = onShowSupportedCryptocurrencies,
        text = stringResource(id = R.string.action_cryptocurrencies_supported)
    )
    BottomSheetMenuItem(
        onClick = onShowTodo,
        text = stringResource(id = R.string.generic_to_do)
    )
    BottomSheetMenuItem(
        onClick = onShowAbout,
        text = stringResource(id = R.string.action_about)
    )
}

@Composable
private fun HomeItems(
    portfolioRepository: PortfolioRepository,
    onBuy: () -> Unit,
    onSell: () -> Unit,
    onSplit: () -> Unit,
    onAddDividend: () -> Unit,
    onAddPortfolio: () -> Unit,
    onDeletePortfolio: (String) -> Unit,
    homeViewModel: HomeViewModel
) {
    val portfoliosState = homeViewModel.portfoliosStateFlow.collectAsState()
    val currentPortfolioNameState = portfolioRepository.selectedPortfolioNameStateFlow.collectAsState()
    BottomSheetMenuItem(
        onClick = onBuy,
        text = stringResource(id = R.string.action_asset_buy),
        enabled = portfoliosState.value[currentPortfolioNameState.value]?.readOnly == false
    )
    BottomSheetMenuItem(
        onClick = onSell,
        text = stringResource(id = R.string.action_asset_sell),
        enabled = portfoliosState.value[currentPortfolioNameState.value]?.readOnly == false
    )
    BottomSheetMenuItem(
        onClick = onAddDividend,
        text = stringResource(id = R.string.action_stock_add_dividend),
        enabled = portfoliosState.value[currentPortfolioNameState.value]?.readOnly == false
    )
    BottomSheetMenuItem(
        onClick = onSplit,
        text = stringResource(id = R.string.action_stock_add_split),
        enabled = portfoliosState.value[currentPortfolioNameState.value]?.readOnly == false
    )
    BottomSheetMenuItem(
        onClick = onAddPortfolio,
        text = stringResource(id = R.string.action_portfolio_add)
    )
    val currentPortfolioName = currentPortfolioNameState.value
    BottomSheetMenuItem(
        onClick = { onDeletePortfolio(currentPortfolioName) },
        text = stringResource(id = R.string.action_portfolio_delete),
        enabled = currentPortfolioName != PortfolioRepository.DEFAULT_PORTFOLIO_NAME &&
            currentPortfolioName != PortfolioRepository.CROM_PORTFOLIO_NAME
    )
}
