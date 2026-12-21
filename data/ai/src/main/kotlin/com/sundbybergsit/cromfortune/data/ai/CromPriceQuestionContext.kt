package com.sundbybergsit.cromfortune.data.ai

import com.sundbybergsit.cromfortune.domain.AssetCatalog
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

data class CromPriceQuestion(val assetSymbol: String, val atTimeMillis: Long, val isSell: Boolean)

fun parseCromPriceQuestion(question: String, today: LocalDate = LocalDate.now(ZoneId.systemDefault())): CromPriceQuestion? {
    val text = question.lowercase(Locale.ROOT)
    val asksBuy = text.contains("köp") || text.contains("köpa") || text.contains("köper") || text.contains("köpte")
    val asksSell = text.contains("sälj") || text.contains("sälja") || text.contains("säljer") || text.contains("sålde")
    if (!asksBuy && !asksSell) return null
    val normalized = text.replace("å", "a").replace("ä", "a").replace("ö", "o")
    val asset = AssetCatalog.assets.firstOrNull { asset ->
        val name = asset.displayName.lowercase(Locale.ROOT)
        normalized.contains(asset.symbol.lowercase(Locale.ROOT)) ||
            normalized.contains(name.substringBefore(" ")) ||
            normalized.contains(name)
    } ?: return null
    return CromPriceQuestion(
        asset.symbol,
        today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        asksSell && !asksBuy
    )
}
