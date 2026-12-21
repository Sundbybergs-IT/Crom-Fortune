package com.sundbybergsit.cromfortune.data.ai

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CromIntentTest {
    @Test
    fun `buy intent resolves SaltX and absolute date`() {
        val result = parseCromIntentJson(
            """{"intent":"REQUIRED_BUY_PRICE","asset":"SaltX","date":"2026-10-21"}"""
        )
        assertEquals(CromIntent.REQUIRED_BUY_PRICE, result.intent)
        assertEquals("SALT-B.ST", result.assetSymbol)
        assertEquals(LocalDate.of(2026, 10, 21).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(), result.atTimeMillis)
    }

    @Test
    fun `sell intent resolves symbol`() {
        val result = parseCromIntentJson(
            """{"intent":"REQUIRED_SELL_PRICE","asset":"SALT-B.ST","date":"2026-10-20"}"""
        )
        assertEquals(CromIntent.REQUIRED_SELL_PRICE, result.intent)
        assertEquals("SALT-B.ST", result.assetSymbol)
    }

    @Test
    fun `relative date is rejected from classifier output`() {
        val result = parseCromIntentJson(
            """{"intent":"REQUIRED_BUY_PRICE","asset":"SaltX","date":"imorgon"}"""
        )
        assertEquals(CromIntent.REQUIRED_BUY_PRICE, result.intent)
        assertNull(result.atTimeMillis)
    }

    @Test
    fun `invalid intent and unknown asset fall back safely`() {
        val result = parseCromIntentJson(
            """{"intent":"RUN_TRADE","asset":"Unknown","date":"2026-10-20"}"""
        )
        assertEquals(CromIntent.GENERAL_CHAT, result.intent)
        assertNull(result.assetSymbol)
    }
}
