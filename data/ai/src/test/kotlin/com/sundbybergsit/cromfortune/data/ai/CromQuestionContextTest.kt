package com.sundbybergsit.cromfortune.data.ai

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class CromQuestionContextTest {
    private val today = LocalDate.of(2025, 6, 15)

    @Test
    fun `today and partial Eolus name are resolved`() {
        val result = parseCromDecisionQuestion("Varför köpte Crom inte mer Eolus idag?", today)
        assertNotNull(result)
        assertEquals("EOLU-B.ST", result!!.assetSymbol)
        assertEquals(today.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(), result.atTimeMillis)
    }

    @Test
    fun `Swedish and ISO dates are resolved`() {
        assertNotNull(parseCromDecisionQuestion("Varför Eolus 15 juni 2025?", today))
        assertNotNull(parseCromDecisionQuestion("Varför EOLU-B.ST 2025-06-15?", today))
        assertNotNull(parseCromDecisionQuestion("Varför Eolus 15/06/2025?", today))
    }

    @Test
    fun `yesterday is resolved relative to supplied today`() {
        val result = parseCromDecisionQuestion("Varför mer Eolus igår?", today)
        assertNotNull(result)
        assertEquals(today.minusDays(1).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(), result!!.atTimeMillis)
    }

    @Test
    fun `without date parser returns no decision question`() {
        assertEquals(null, parseCromDecisionQuestion("Varför köpte du inte mer Eolus?", today))
    }
}
