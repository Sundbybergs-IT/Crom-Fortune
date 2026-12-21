package com.sundbybergsit.cromfortune.data.ai

import org.junit.Assert.assertTrue
import org.junit.Test

class AiContractsTest {
    @Test
    fun systemPromptIsReadOnlyAndReferencesSourceRepository() {
        assertTrue(CROM_SYSTEM_PROMPT.contains("https://github.com/Sundbybergs-IT/Crom-Fortune"))
        assertTrue(CROM_SYSTEM_PROMPT.contains("read-only-verktyg"))
        assertTrue(CROM_SYSTEM_PROMPT.contains("API-token"))
        assertTrue(CROM_SYSTEM_PROMPT.contains("stoisk grottmänniska"))
        assertTrue(CROM_SYSTEM_PROMPT.contains("Kalla dig aldrig \"assistant\""))
    }

    @Test
    fun providerNamesAreStable() {
        assertTrue(AiProvider.entries.map(AiProvider::name).containsAll(listOf("MISTRAL", "OPENAI")))
    }
}
