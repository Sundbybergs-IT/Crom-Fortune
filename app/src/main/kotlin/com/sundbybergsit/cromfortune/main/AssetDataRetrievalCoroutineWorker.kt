package com.sundbybergsit.cromfortune.main

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.sundbybergsit.cromfortune.algorithm.api.Recommendation
import com.sundbybergsit.cromfortune.algorithm.core.BuyStockCommand
import com.sundbybergsit.cromfortune.algorithm.core.SellStockCommand
import com.sundbybergsit.cromfortune.algorithm.cromfortunev1.CromFortuneV1RecommendationAlgorithm
import com.sundbybergsit.cromfortune.domain.AssetCatalog
import com.sundbybergsit.cromfortune.domain.AssetType
import com.sundbybergsit.cromfortune.domain.StockPrice
import com.sundbybergsit.cromfortune.domain.TradableAsset
import com.sundbybergsit.cromfortune.domain.currencies.CurrencyRate
import com.sundbybergsit.cromfortune.domain.notifications.NotificationMessage
import com.sundbybergsit.cromfortune.domain.util.roundTo
import com.sundbybergsit.cromfortune.data.marketdata.currencies.CurrencyRateRepository
import com.sundbybergsit.cromfortune.main.notifications.NotificationUtil
import com.sundbybergsit.cromfortune.data.notifications.NotificationsRepositoryImpl
import com.sundbybergsit.cromfortune.data.preferences.StockMuteSettingsRepository
import com.sundbybergsit.cromfortune.data.preferences.StockRetrievalSettings
import com.sundbybergsit.cromfortune.data.portfolio.PortfolioRepository
import com.sundbybergsit.cromfortune.data.portfolio.stocks.StockEventRepository
import com.sundbybergsit.cromfortune.data.marketdata.stocks.StockPriceRepository
import java.io.IOException
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.roundToInt

class AssetDataRetrievalCoroutineWorker(
    private val context: Context,
    workerParameters: WorkerParameters,
    private val marketDataClient: MarketDataClient = YahooMarketDataClient
) :
    CoroutineWorker(context, workerParameters) {

    companion object {

        const val TAG = "StockRetrievalCoroutineWorker"
        const val COMMISSION_FEE = 39.0

        fun refreshFromYahoo(
            context: Context,
            portfolioRepository: PortfolioRepository,
            marketDataClient: MarketDataClient = YahooMarketDataClient,
            assets: Collection<TradableAsset> = AssetCatalog.activeAssets,
            notificationsAllowed: Boolean = isWithinNotificationWindow(context)
        ): RefreshOutcome {
            val refreshableAssets = assets.filter(TradableAsset::isActive)
            val currencyRates: MutableSet<CurrencyRate> = mutableSetOf()
            currencyRates.add(CurrencyRate("SEK", 1.0))
            val quoteCurrencies = refreshableAssets.map { asset -> asset.quoteCurrency }.distinct()
            for (currency in quoteCurrencies.filterNot { it.currencyCode == "SEK" }) {
                currencyRates.add(CurrencyRate(currency.currencyCode, marketDataClient.getRateInSek(currency)))
            }
            CurrencyRateRepository.addAll(currencyRates)
            val marketDataResult = marketDataClient.getPrices(refreshableAssets)
            marketDataResult.failures.forEach { (assetId, reason) ->
                Log.w(TAG, "Price refresh failed for [$assetId]: $reason")
            }

            val activePortfolios = portfolioRepository.portfolioNamesStateFlow.value
                .filterNot { name -> name == PortfolioRepository.CROM_PORTFOLIO_NAME }

            for (asset in refreshableAssets.filter { asset -> asset.type == AssetType.STOCK }) {
                val assetPrice = marketDataResult.prices[asset.id]
                if (assetPrice == null) {
                    Log.w(TAG, "Skipping ${asset.symbol} as it cannot be found in the market-data API.")
                } else {
                    val stockPrice = StockPrice(
                        stockSymbol = asset.symbol,
                        currency = asset.quoteCurrency,
                        price = assetPrice.price.toDouble().roundTo(3)
                    )
                    val isStockMuted = StockMuteSettingsRepository.isMuted(asset.symbol)
                    if (isStockMuted) {
                        Log.i(
                            TAG,
                            "Skipping recommendation for stock [${asset.symbol}] as it has been muted."
                        )
                        continue
                    }
                    for (portfolioName in activePortfolios) {
                        val stockEvents = StockEventRepository(context, portfolioName).list(asset.symbol)
                        if (stockEvents.isNotEmpty()) {
                            val recommendation = CromFortuneV1RecommendationAlgorithm()
                                .getRecommendation(
                                    stockPrice = stockPrice,
                                    currencyRateInSek = currencyRates.find { currencyRate -> currencyRate.iso4217CurrencySymbol == stockPrice.currency.currencyCode }!!.rateInSek,
                                    commissionFee = COMMISSION_FEE,
                                    stockEvents = stockEvents,
                                    timeInMillis = System.currentTimeMillis()
                                )
                            if (recommendation != null) {
                                if (notificationsAllowed) {
                                    notifyRecommendation(
                                        context = context,
                                        portfolioName = portfolioName,
                                        recommendation = recommendation
                                    )
                                } else {
                                    Log.i(
                                        TAG,
                                        "Skipping recommendation notification for portfolio [$portfolioName] " +
                                        "for stock [${asset.symbol}] outside configured time interval."
                                    )
                                }
                            }
                        }
                    }
                }
            }
            StockPriceRepository.updateAssetPrices(
                assetPrices = marketDataResult.prices.values,
                requestedAssetIds = refreshableAssets.mapTo(mutableSetOf()) { asset -> asset.id }
            )
            return RefreshOutcome(
                successfulAssets = marketDataResult.prices.size,
                failedAssets = marketDataResult.failures.size
            )
        }

        private val notificationLock = Any()

        private fun notifyRecommendation(context: Context, recommendation: Recommendation, portfolioName: String) {
            synchronized(notificationLock) {
                val notificationsRepository = NotificationsRepositoryImpl(context)
                val stockSymbol = recommendation.command.stockSymbol()
                val orderAction = if (recommendation.command is BuyStockCommand) "Buy" else "Sell"
                val today = LocalDate.now()
                val hasAlreadyNotifiedToday = notificationsRepository.list().any { notification ->
                    notification.portfolioName == portfolioName &&
                    notification.stockSymbol == stockSymbol &&
                    notification.orderAction == orderAction &&
                    Instant.ofEpochMilli(notification.dateInMillis).atZone(ZoneId.systemDefault()).toLocalDate() == today
                }
                if (hasAlreadyNotifiedToday) {
                    Log.i(TAG, "Skipping duplicate recommendation notification for portfolio [$portfolioName] for stock [$stockSymbol] ($orderAction) already sent today.")
                    return
                }

                val message = when (recommendation.command) {
                    is BuyStockCommand -> {
                        context.getString(
                            R.string.notification_recommendation_body_buy,
                            portfolioName,
                            (recommendation.command as BuyStockCommand).quantity,
                            (recommendation.command as BuyStockCommand).name,
                            (recommendation.command as BuyStockCommand).pricePerStock.roundTo(3).toString(),
                            (recommendation.command as BuyStockCommand).currency.currencyCode,
                            (recommendation.command as BuyStockCommand).commissionFee.roundToInt()
                        )
                    }

                    is SellStockCommand -> {
                        context.getString(
                            R.string.notification_recommendation_body_sell,
                            portfolioName,
                            (recommendation.command as SellStockCommand).quantity,
                            (recommendation.command as SellStockCommand).name,
                            (recommendation.command as SellStockCommand).pricePerStock.roundTo(3).toString(),
                            (recommendation.command as SellStockCommand).currency.currencyCode,
                            (recommendation.command as SellStockCommand).commissionFee.roundToInt()
                        )
                    }

                    else -> {
                        ""
                    }
                }

                val notification = NotificationMessage(
                    dateInMillis = System.currentTimeMillis(),
                    message = message,
                    portfolioName = portfolioName,
                    stockSymbol = recommendation.command.stockSymbol(),
                    currencyCode = recommendation.command.currency().currencyCode,
                    pricePerStock = recommendation.command.price(),
                    quantity = recommendation.command.quantity(),
                    commissionFee = recommendation.command.commissionFee(),
                    orderAction = orderAction
                )

                // TODO: Move repository logic
                notificationsRepository.add(notification)
                val shortText: String =
                    when (recommendation.command) {
                        is BuyStockCommand -> context.getString(
                            R.string.generic_urge_buy,
                            recommendation.command.stockSymbol()
                        )

                        is SellStockCommand -> context.getString(
                            R.string.generic_urge_sell,
                            recommendation.command.stockSymbol()
                        )

                        else -> ""
                    }
                NotificationUtil.doPostRegularNotification(
                    context,
                    context.getString(R.string.notification_recommendation_title),
                    shortText,
                    notification.message
                )
            }
        }

        internal fun isWithinNotificationWindow(
            context: Context,
            currentDayOfWeek: DayOfWeek = LocalDate.now().dayOfWeek,
            currentTime: LocalTime = LocalTime.now()
        ): Boolean {
            val timeInterval = StockRetrievalSettings(context).timeInterval.value
            val fromTime = LocalTime.of(timeInterval.fromTimeHours, timeInterval.fromTimeMinutes)
            val toTime = LocalTime.of(timeInterval.toTimeHours, timeInterval.toTimeMinutes)
            return timeInterval.weekDays.isWithinConfiguredTimeInterval(
                currentDayOfWeek = currentDayOfWeek,
                currentTime = currentTime,
                fromTime = fromTime,
                toTime = toTime
            )
        }

        internal fun assetsToRefresh(
            context: Context,
            currentDayOfWeek: DayOfWeek = LocalDate.now().dayOfWeek,
            currentTime: LocalTime = LocalTime.now()
        ): List<TradableAsset> = if (isWithinNotificationWindow(context, currentDayOfWeek, currentTime)) {
            AssetCatalog.activeAssets
        } else {
            AssetCatalog.activeCryptocurrencies
        }

    }

    override suspend fun doWork(): Result {
        Log.i(TAG, "doWork()")
        return try {
            val outcome = AssetRefreshCoordinator.refresh(
                context = context,
                portfolioRepository = PortfolioRepository,
                trigger = RefreshTrigger.BACKGROUND,
                marketDataClient = marketDataClient
            )
            Log.i(TAG, "Refresh completed: ${outcome.successfulAssets} succeeded, ${outcome.failedAssets} failed.")
            Result.success()
        } catch (error: IOException) {
            Log.e(TAG, "Temporary network failure while refreshing market data", error)
            Result.retry()
        } catch (error: AssetRefreshException) {
            Log.e(TAG, "Market data refresh returned no prices; retrying", error)
            Result.retry()
        } catch (error: Throwable) {
            Log.e(TAG, "Permanent failure while refreshing market data", error)
            Result.failure()
        }
    }

}
