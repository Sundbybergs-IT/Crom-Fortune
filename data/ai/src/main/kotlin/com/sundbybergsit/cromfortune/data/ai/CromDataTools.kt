package com.sundbybergsit.cromfortune.data.ai

import android.content.Context
import com.sundbybergsit.cromfortune.algorithm.cromfortunev1.CromFortuneV1AlgorithmConformanceScoreCalculator
import com.sundbybergsit.cromfortune.algorithm.cromfortunev1.CromFortuneV1RecommendationAlgorithm
import com.sundbybergsit.cromfortune.data.marketdata.currencies.CurrencyRateRepository
import com.sundbybergsit.cromfortune.data.marketdata.stocks.StockPriceRepository
import com.sundbybergsit.cromfortune.data.portfolio.PortfolioRepository
import com.sundbybergsit.cromfortune.data.portfolio.stocks.AssetEventRepository
import com.sundbybergsit.cromfortune.data.portfolio.stocks.StockEventRepository
import com.sundbybergsit.cromfortune.algorithm.cromfortunev1.CromBuyPriceExplanation
import com.sundbybergsit.cromfortune.algorithm.cromfortunev1.CromBuyQuantityExplanation
import com.sundbybergsit.cromfortune.algorithm.cromfortunev1.explainBuyQuantityAtPrice
import com.sundbybergsit.cromfortune.algorithm.cromfortunev1.CromSellQuantityExplanation
import com.sundbybergsit.cromfortune.algorithm.cromfortunev1.explainSellQuantityAtPrice
import com.sundbybergsit.cromfortune.algorithm.cromfortunev1.CromDecisionExplanation
import com.sundbybergsit.cromfortune.algorithm.cromfortunev1.CromSellPriceExplanation
import com.sundbybergsit.cromfortune.algorithm.cromfortunev1.SellPriceStatus
import com.sundbybergsit.cromfortune.algorithm.cromfortunev1.explainDecision
import com.sundbybergsit.cromfortune.algorithm.cromfortunev1.explainRequiredBuyPrice
import com.sundbybergsit.cromfortune.algorithm.cromfortunev1.explainRequiredSellPrice
import com.sundbybergsit.cromfortune.domain.AssetCatalog
import com.sundbybergsit.cromfortune.domain.AssetTransaction
import com.sundbybergsit.cromfortune.domain.StockEvent
import com.sundbybergsit.cromfortune.domain.AssetType
import com.sundbybergsit.cromfortune.domain.StockPrice
import java.util.Currency
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking

/**
 * Explicit allowlist of operations the model may request.
 * There are deliberately no mutation operations in this type.
 */
enum class CromReadOnlyTool {
    PORTFOLIO_SNAPSHOT,
    TRANSACTIONS,
    DECISION_EXPLANATION,
    REQUIRED_BUY_PRICE,
    BUY_QUANTITY_AT_PRICE,
    SELL_QUANTITY_AT_PRICE,
    REQUIRED_SELL_PRICE,
    CROM_SCORE
}

data class CromToolCall(
    val tool: CromReadOnlyTool,
    val assetSymbol: String? = null,
    val atTimeMillis: Long? = null,
    val requestedPrice: Double? = null
)

sealed interface CromToolResult {
    data class Portfolio(val value: PortfolioSnapshot) : CromToolResult
    data class TransactionList(val value: List<TransactionSummary>) : CromToolResult
    data class Decision(val value: CromDecisionExplanation) : CromToolResult
    data class BuyPrice(val value: CromBuyPriceExplanation) : CromToolResult
    data class BuyQuantity(val value: CromBuyQuantityExplanation) : CromToolResult
    data class SellQuantity(val value: CromSellQuantityExplanation) : CromToolResult
    data class SellPrice(val value: CromSellPriceExplanation) : CromToolResult
    data class CromScoreResult(val value: CromScore) : CromToolResult
    data class NotAvailable(val reason: String) : CromToolResult
}

/** Read-only, minimized app data exposed to Crom. Tokens and persistence APIs are intentionally absent. */
interface CromDataTools {
    fun portfolioSnapshot(): PortfolioSnapshot
    fun transactions(): List<TransactionSummary>
    fun cromScore(): CromScore
    fun decisionExplanation(assetSymbol: String, atTimeMillis: Long): CromDecisionExplanation?
    fun requiredBuyPrice(assetSymbol: String, atTimeMillis: Long): CromBuyPriceExplanation?
    fun buyQuantityAtPrice(assetSymbol: String, atTimeMillis: Long, requestedPrice: Double): CromBuyQuantityExplanation? = null
    fun sellQuantityAtPrice(assetSymbol: String, atTimeMillis: Long, requestedPrice: Double): CromSellQuantityExplanation? = null
    fun requiredSellPrice(assetSymbol: String, atTimeMillis: Long): CromSellPriceExplanation?
}

/**
 * Executes only the statically defined read-only tool allowlist. The model cannot supply a method name,
 * repository, file path, or write operation to this dispatcher.
 */
class CromReadOnlyToolExecutor(private val tools: CromDataTools) {
    fun execute(call: CromToolCall): CromToolResult = when (call.tool) {
        CromReadOnlyTool.PORTFOLIO_SNAPSHOT -> CromToolResult.Portfolio(tools.portfolioSnapshot())
        CromReadOnlyTool.TRANSACTIONS -> CromToolResult.TransactionList(tools.transactions())
        CromReadOnlyTool.CROM_SCORE -> CromToolResult.CromScoreResult(tools.cromScore())
        CromReadOnlyTool.REQUIRED_BUY_PRICE -> tools.requiredBuyPrice(call.assetSymbol.orEmpty(), call.atTimeMillis ?: -1L)?.let(CromToolResult::BuyPrice)
            ?: CromToolResult.NotAvailable("Köpgräns kan inte beräknas med tillgängliga data.")
        CromReadOnlyTool.BUY_QUANTITY_AT_PRICE -> tools.buyQuantityAtPrice(call.assetSymbol.orEmpty(), call.atTimeMillis ?: -1L, call.requestedPrice ?: Double.NaN)?.let(CromToolResult::BuyQuantity)
            ?: CromToolResult.NotAvailable("Köpmängd kan inte beräknas med tillgängliga data.")
        CromReadOnlyTool.SELL_QUANTITY_AT_PRICE -> tools.sellQuantityAtPrice(call.assetSymbol.orEmpty(), call.atTimeMillis ?: -1L, call.requestedPrice ?: Double.NaN)?.let(CromToolResult::SellQuantity)
            ?: CromToolResult.NotAvailable("Säljmängd kan inte beräknas med tillgängliga data.")
        CromReadOnlyTool.REQUIRED_SELL_PRICE -> tools.requiredSellPrice(call.assetSymbol.orEmpty(), call.atTimeMillis ?: -1L)?.let(CromToolResult::SellPrice)
            ?: CromToolResult.NotAvailable("Säljgräns kan inte beräknas med tillgängliga data.")
        CromReadOnlyTool.DECISION_EXPLANATION -> {
            val symbol = call.assetSymbol?.trim().orEmpty()
            val atTimeMillis = call.atTimeMillis
            if (symbol.isBlank() || atTimeMillis == null || atTimeMillis < 0L) {
                CromToolResult.NotAvailable("Aktie och ett giltigt datum krävs för beslutsförklaringen.")
            } else {
                tools.decisionExplanation(symbol, atTimeMillis)?.let(CromToolResult::Decision)
                    ?: CromToolResult.NotAvailable("Ingen tillräcklig historik eller prisdata finns för datumet.")
            }
        }
    }
}

fun CromToolResult.toPromptContext(): String = when (this) {
    is CromToolResult.Portfolio -> buildString {
        appendLine("Portfölj: ${value.portfolioName}")
        appendLine("Antal kända priser: ${value.knownPriceCount}")
        value.holdings.forEach { holding ->
            appendLine(
                "Innehav: symbol=${holding.symbol}, kvantitet=${holding.quantity}, " +
                    "pris=${holding.price ?: "okänt"}"
            )
        }
    }

    is CromToolResult.TransactionList -> buildString {
        value.forEach { transaction ->
            appendLine(
                "Transaktion: symbol=${transaction.symbol}, åtgärd=${transaction.action}, " +
                    "kvantitet=${transaction.quantity}, pris=${transaction.unitPrice}, " +
                    "valuta=${transaction.currency}, datum=${transaction.dateInMillis}"
            )
        }
    }

    is CromToolResult.CromScoreResult -> "CROM score: ${value.score} av 100. Detta visar hur väl historiska köp- och säljbeslut i portföljen överensstämmer med CROMs regler."
    is CromToolResult.BuyPrice -> if (value.requiredPriceAtMost != null) {
        "Köpgräns för ${value.assetSymbol}: högst ${value.formattedRequiredPriceAtMost} SEK. " +
            "Aktuell kurs är ${value.currentPrice} SEK. ${value.reason}"
    } else {
        "Ingen köpgräns enligt Croms regler för ${value.assetSymbol}. " +
            "Aktuell kurs är ${value.currentPrice} SEK. ${value.reason} " +
            "Detta betyder att prisdata finns men att ingen giltig köporder hittades; kalla inte detta saknad data."
    }
    is CromToolResult.BuyQuantity -> "Hypotetiskt köp för ${value.assetSymbol}: åtgärd=${value.action}, antal=${value.quantity}, pris=${value.price} SEK. ${value.reason}"
    is CromToolResult.SellQuantity -> "Hypotetisk försäljning för ${value.assetSymbol}: åtgärd=${value.action}, antal=${value.quantity}, pris=${value.price} SEK. ${value.reason}"
    is CromToolResult.SellPrice -> when (value.status) {
        SellPriceStatus.NO_HOLDING -> "Ingen säljkurs för ${value.assetSymbol}: Crom har ingen nettokvantitet att sälja. ${value.reason}"
        SellPriceStatus.NO_THRESHOLD_FOUND -> "Ingen säljkurs hittades för ${value.assetSymbol} med nuvarande regler och historik. ${value.reason}"
        else -> "Säljgräns för ${value.assetSymbol}: minst ${value.requiredPriceAtLeast?.let { "%.2f".format(java.util.Locale.ROOT, it) } ?: "okänd"} SEK. ${value.reason}"
    }

    is CromToolResult.Decision -> buildString {
        appendLine("OBLIGATORISK BESLUTSREKONSTRUKTION:")
        appendLine("Datumet är redan angivet och får inte efterfrågas igen.")
        appendLine("Beslutsrekonstruktion för ${value.assetSymbol} vid ${value.evaluatedAtMillis}:")
        appendLine("Resultat: ${value.recommendation}")
        appendLine("Identifierade hinder eller observationer:")
        value.reasons.forEach { appendLine("- $it") }
        appendLine("Algoritmkriterier:")
        value.criteria.forEach { appendLine("- $it") }
        appendLine("Reglerna finns i Croms algoritm. Ingen historisk beslutslogg finns sparad.")
    }

    is CromToolResult.NotAvailable -> "Data saknas: $reason"
}

data class CromScore(val score: Int)

data class PortfolioSnapshot(
    val portfolioName: String,
    val holdings: List<HoldingSummary>,
    val knownPriceCount: Int
)

data class HoldingSummary(
    val assetId: String,
    val symbol: String,
    val quantity: String,
    val price: String?
)

data class TransactionSummary(
    val assetId: String,
    val symbol: String,
    val action: String,
    val quantity: String,
    val unitPrice: String,
    val currency: String,
    val dateInMillis: Long
)

class PortfolioCromDataTools(
    context: Context,
    private val portfolioName: String = PortfolioRepository.DEFAULT_PORTFOLIO_NAME
) : CromDataTools {
    private val events = AssetEventRepository(context.applicationContext, portfolioName)
    private val stockEvents = StockEventRepository(context.applicationContext, portfolioName)

    override fun cromScore(): CromScore = CromScore(
        runBlocking {
            val algorithm = CromFortuneV1RecommendationAlgorithm()
            CromFortuneV1AlgorithmConformanceScoreCalculator().getScore(
                recommendationAlgorithm = algorithm,
                stockEvents = stockEvents().filter { event ->
                    event.stockOrder?.let { algorithm.supports(it.assetType) } ?: true
                }.toSet(),
                currencyRateApi = CurrencyRateRepository
            ).score
        }
    )

    private fun stockEvents(): List<StockEvent> = stockEvents.listOfStockNames().flatMap { stockName ->
        stockEvents.list(stockName)
    }

    override fun portfolioSnapshot(): PortfolioSnapshot {
        val holdings = events.assetIds().mapNotNull { assetId ->
            val assetEvents = events.list(assetId)
            val transaction = assetEvents.firstNotNullOfOrNull { it.transaction } ?: return@mapNotNull null
            val quantity = events.currentQuantity(assetId)
            if (quantity <= BigDecimal.ZERO) return@mapNotNull null
            HoldingSummary(
                assetId = assetId,
                symbol = transaction.symbol,
                quantity = quantity.toPlainString(),
                price = StockPriceRepository.getAssetPrice(assetId)?.price?.toPlainString()
            )
        }
        return PortfolioSnapshot(
            portfolioName = portfolioName,
            holdings = holdings,
            knownPriceCount = holdings.count { it.price != null }
        )
    }

    private fun resolveAsset(assetSymbol: String) = AssetCatalog.findBySymbol(AssetType.STOCK, assetSymbol)
        ?: AssetCatalog.assets.firstOrNull { it.displayName.contains(assetSymbol, ignoreCase = true) }

    override fun requiredBuyPrice(assetSymbol: String, atTimeMillis: Long): CromBuyPriceExplanation? = explainPrice(assetSymbol, atTimeMillis) { algorithm, price, events ->
        algorithm.explainRequiredBuyPrice(price, 1.0, 0.0, events, atTimeMillis)
    }

    override fun buyQuantityAtPrice(assetSymbol: String, atTimeMillis: Long, requestedPrice: Double): CromBuyQuantityExplanation? = explainPrice(assetSymbol, atTimeMillis) { algorithm, price, events ->
        algorithm.explainBuyQuantityAtPrice(
            stockPrice = price,
            hypotheticalPrice = requestedPrice,
            currencyRateInSek = 1.0,
            commissionFeeInSek = 0.0,
            stockEvents = events,
            timeInMillis = atTimeMillis
        )
    }

    override fun sellQuantityAtPrice(assetSymbol: String, atTimeMillis: Long, requestedPrice: Double): CromSellQuantityExplanation? = explainPrice(assetSymbol, atTimeMillis) { algorithm, price, events ->
        algorithm.explainSellQuantityAtPrice(price, requestedPrice, 1.0, 0.0, events, atTimeMillis)
    }

    override fun requiredSellPrice(assetSymbol: String, atTimeMillis: Long): CromSellPriceExplanation? = explainPrice(assetSymbol, atTimeMillis) { algorithm, price, events ->
        algorithm.explainRequiredSellPrice(price, 1.0, 0.0, events, atTimeMillis)
    }

    private fun <T> explainPrice(assetSymbol: String, atTimeMillis: Long, block: (CromFortuneV1RecommendationAlgorithm, StockPrice, List<com.sundbybergsit.cromfortune.domain.StockEvent>) -> T): T? {
        val asset = resolveAsset(assetSymbol) ?: return null
        val price = StockPriceRepository.getStockPrice(asset.symbol) ?: return null
        val events = events.list(asset.id).mapNotNull { it.transaction?.toStockOrder()?.toStockEvent() ?: it.stockSplit?.toStockEvent() }
        return block(CromFortuneV1RecommendationAlgorithm(), StockPrice(asset.symbol, price.currency, price.price), events)
    }

    override fun decisionExplanation(assetSymbol: String, atTimeMillis: Long): CromDecisionExplanation? {
        val asset = AssetCatalog.findBySymbol(AssetType.STOCK, assetSymbol)
            ?: AssetCatalog.assets.firstOrNull { it.displayName.equals(assetSymbol, ignoreCase = true) }
            ?: return null
        val assetEvents = events.list(asset.id)
        val stockEvents = assetEvents.mapNotNull { event ->
            event.transaction?.toStockOrder()?.toStockEvent()
                ?: event.stockSplit?.toStockEvent()
        }
        val price = StockPriceRepository.getStockPrice(asset.symbol)
        val currency = runCatching {
            Currency.getInstance(price?.currency?.currencyCode ?: asset.quoteCurrency.currencyCode)
        }.getOrNull() ?: return null
        val priceStatus = StockPriceRepository.assetPricesStateFlow.value.statuses
            .firstOrNull { it.assetPrice.assetId == asset.id }
        val requestedDate = LocalDate.ofInstant(
            java.time.Instant.ofEpochMilli(atTimeMillis),
            ZoneId.systemDefault()
        )
        val priceDate = priceStatus?.lastUpdatedAt?.let {
            LocalDate.ofInstant(it, ZoneId.systemDefault())
        }
        val today = LocalDate.now(ZoneId.systemDefault())
        val isCurrentDayAnalysis = requestedDate == today
        if (price == null || (!isCurrentDayAnalysis && priceDate != requestedDate)) {
            return CromDecisionExplanation(
                assetSymbol = asset.symbol,
                evaluatedAtMillis = atTimeMillis,
                recommendation = "kan inte avgöras med tillgänglig prisdata",
                reasons = listOf(
                    "Historiskt pris för datumet saknas eller är inte verifierat.",
                    "Transaktionshistoriken kan fortfarande granskas, men prisbaserade köp- och säljvillkor kan inte rekonstrueras säkert."
                ),
                criteria = listOf(
                    "normal prisavvikelse=${CromFortuneV1RecommendationAlgorithm.NORMAL_DIFF_PERCENTAGE}",
                    "maximalt köp=${CromFortuneV1RecommendationAlgorithm.MAX_PURCHASE_ORDER_IN_SEK} SEK",
                    "frysperiod=${CromFortuneV1RecommendationAlgorithm.MIN_FREEZE_PERIOD_IN_DAYS} dagar",
                    "historiskt pris för datumet=ej verifierat"
                )
            )
        }
        val explanation = CromFortuneV1RecommendationAlgorithm().explainDecision(
            stockPrice = StockPrice(asset.symbol, currency, price.price),
            currencyRateInSek = 1.0,
            commissionFeeInSek = 0.0,
            stockEvents = stockEvents,
            timeInMillis = atTimeMillis
        )
        return if (isCurrentDayAnalysis && priceDate != requestedDate) {
            explanation.copy(
                reasons = explanation.reasons + "Dagens senaste hämtade pris används; priset hämtades $priceDate."
            )
        } else {
            explanation
        }
    }

    override fun transactions(): List<TransactionSummary> = events.assetIds()
        .flatMap { assetId -> events.list(assetId).mapNotNull { it.transaction } }
        .sortedByDescending(AssetTransaction::dateInMillis)
        .map { transaction ->
            TransactionSummary(
                assetId = transaction.assetId,
                symbol = transaction.symbol,
                action = transaction.action.name,
                quantity = transaction.quantity.toPlainString(),
                unitPrice = transaction.unitPrice.toPlainString(),
                currency = transaction.quoteCurrencyCode,
                dateInMillis = transaction.dateInMillis
            )
        }
}
