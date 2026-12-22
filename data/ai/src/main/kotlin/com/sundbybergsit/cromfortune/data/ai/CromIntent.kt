package com.sundbybergsit.cromfortune.data.ai

import com.sundbybergsit.cromfortune.domain.AssetCatalog
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

enum class CromIntent {
    REQUIRED_BUY_PRICE,
    REQUIRED_SELL_PRICE,
    HISTORICAL_DECISION,
    GENERAL_CHAT
}

data class CromIntentQuery(
    val intent: CromIntent,
    val assetSymbol: String? = null,
    val atTimeMillis: Long? = null,
    val requestedPrice: Double? = null
)

/** Parses only the classifier's constrained JSON; all values are validated locally. */
fun parseCromIntentJson(json: String): CromIntentQuery {
    val intent = Regex("\\\"intent\\\"\\s*:\\s*\\\"([A-Z_]+)\\\"")
        .find(json)?.groupValues?.get(1)
        ?.let { runCatching { CromIntent.valueOf(it) }.getOrNull() }
        ?: CromIntent.GENERAL_CHAT
    val requestedAsset = Regex("\\\"asset\\\"\\s*:\\s*\\\"([^\\\"]*)\\\"")
        .find(json)?.groupValues?.get(1).orEmpty()
    val asset = AssetCatalog.assets.firstOrNull { candidate ->
        val query = requestedAsset.lowercase(Locale.ROOT)
        query == candidate.symbol.lowercase(Locale.ROOT) ||
            query == candidate.displayName.lowercase(Locale.ROOT) ||
            candidate.displayName.lowercase(Locale.ROOT).startsWith(query) && query.length >= 4
    }
    val dateToken = Regex("\\\"date\\\"\\s*:\\s*\\\"([^\\\"]*)\\\"")
        .find(json)?.groupValues?.get(1)?.lowercase(Locale.ROOT)
    val date = dateToken?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val requestedPrice = Regex("\\\"price\\\"\\s*:\\s*\\\"?([0-9]+(?:[.,][0-9]+)?)")
        .find(json)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
    return CromIntentQuery(
        intent = intent,
        assetSymbol = asset?.symbol,
        atTimeMillis = date?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
        requestedPrice = requestedPrice
    )
}

fun cromIntentClassifierPrompt(today: LocalDate = LocalDate.now()): String = """
Classify the user's Swedish question. Return ONLY one JSON object, no markdown.
Today is ${today}.
Resolve relative dates such as idag, i dag, imorgon, i morgon, igår and yesterday using today's date.
Resolve Swedish dates such as 15 juni 2025 to an absolute ISO date.
The date field MUST contain only an absolute YYYY-MM-DD date or an empty string. Never return today, idag, tomorrow or relative words in date.
Schema: {"intent":"REQUIRED_BUY_PRICE|REQUIRED_SELL_PRICE|HISTORICAL_DECISION|GENERAL_CHAT","asset":"symbol or company name or empty","date":"YYYY-MM-DD or empty","price":"optional numeric hypothetical price or empty"}
Use REQUIRED_BUY_PRICE for asking at what price Crom would buy more.
Use REQUIRED_SELL_PRICE for asking at what price Crom would sell.
Use HISTORICAL_DECISION for why Crom bought, did not buy, sold, or did not sell.
Use GENERAL_CHAT otherwise.
""".trimIndent()

