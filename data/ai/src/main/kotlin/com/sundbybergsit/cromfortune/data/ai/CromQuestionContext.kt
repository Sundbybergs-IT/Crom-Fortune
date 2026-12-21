package com.sundbybergsit.cromfortune.data.ai

import com.sundbybergsit.cromfortune.domain.AssetCatalog
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

data class CromDecisionQuestion(
    val assetSymbol: String,
    val atTimeMillis: Long
)

/** Deterministic extraction; the model never chooses repositories or tool names. */
fun parseCromDecisionQuestion(
    question: String,
    today: LocalDate = LocalDate.now(ZoneId.systemDefault())
): CromDecisionQuestion? {
    val date = extractDate(question, today) ?: return null
    val normalized = question.normalizeForSearch()
    val asset = AssetCatalog.assets.firstOrNull { candidate ->
        val symbol = candidate.symbol.lowercase(Locale.ROOT)
        val displayName = candidate.displayName.normalizeForSearch()
        val shortName = displayName.substringBefore(" ")
        normalized.contains(symbol) || normalized.contains(displayName) ||
            (shortName.length >= 4 && normalized.contains(shortName))
    } ?: return null
    return CromDecisionQuestion(
        assetSymbol = asset.symbol,
        atTimeMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    )
}

private fun extractDate(question: String, today: LocalDate): LocalDate? {
    val normalized = question.lowercase(Locale.ROOT)
    if (Regex("\\b(i dag|idag)\\b").containsMatchIn(normalized)) return today
    if (Regex("\\b(igår|igar)\\b").containsMatchIn(normalized)) return today.minusDays(1)

    val isoDate = Regex("\\b20\\d{2}-\\d{2}-\\d{2}\\b").find(normalized)?.value
    if (isoDate != null) {
        return runCatching { LocalDate.parse(isoDate) }.getOrNull()
    }

    val swedishDate = Regex("\\b(\\d{1,2})[./ -](\\d{1,2})[./ -](20\\d{2})\\b").find(normalized)
    if (swedishDate != null) {
        val (day, month, year) = swedishDate.destructured
        return runCatching { LocalDate.of(year.toInt(), month.toInt(), day.toInt()) }.getOrNull()
    }

    val monthDate = Regex(
        "\\b(\\d{1,2})\\s+([a-zåäö]+)\\s+(20\\d{2})\\b"
    ).find(normalized)
    if (monthDate != null) {
        val (day, monthName, year) = monthDate.destructured
        val month = listOf(
            "januari", "februari", "mars", "april", "maj", "juni",
            "juli", "augusti", "september", "oktober", "november", "december"
        ).indexOf(monthName) + 1
        if (month > 0) return runCatching { LocalDate.of(year.toInt(), month, day.toInt()) }.getOrNull()
    }
    return null
}

private fun String.normalizeForSearch(): String = lowercase(Locale.ROOT)
    .replace("å", "a")
    .replace("ä", "a")
    .replace("ö", "o")
    .replace(Regex("[^a-z0-9.-]"), " ")
    .replace(Regex("\\s+"), " ")
    .trim()
