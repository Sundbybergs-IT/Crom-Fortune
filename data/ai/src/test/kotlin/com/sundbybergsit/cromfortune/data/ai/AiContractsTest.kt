package com.sundbybergsit.cromfortune.data.ai

import org.junit.Assert.assertTrue
import org.junit.Test

class AiContractsTest {
    @Test
    fun systemPromptIsReadOnlyAndReferencesSourceRepository() {
        assertTrue(CROM_SYSTEM_PROMPT.contains("https://github.com/Sundbybergs-IT/Crom-Fortune"))
        assertTrue(CROM_SYSTEM_PROMPT.contains("read-only-verktyg"))
        assertTrue(CROM_SYSTEM_PROMPT.contains("API-token"))
        assertTrue(CROM_SYSTEM_PROMPT.contains("Tala som en gud"))
        assertTrue(CROM_SYSTEM_PROMPT.contains("korthugget, stoiskt"))
        assertTrue(CROM_SYSTEM_PROMPT.contains("Tilltala användaren direkt"))
        assertTrue(CROM_SYSTEM_PROMPT.contains("Oklart. Förtydliga."))
        assertTrue(CROM_SYSTEM_PROMPT.contains("aldrig beskriva dig själv som en grottmänniska"))
        assertTrue(CROM_SYSTEM_PROMPT.contains("Kalla dig aldrig \"assistant\""))
        assertTrue(CROM_SYSTEM_PROMPT.contains("ingen köpgräns finns enligt Croms regler"))
        assertTrue(CROM_SYSTEM_PROMPT.contains("Hitta aldrig på en prisnivå eller köpmängd"))
    }

    @Test
    fun providerNamesAreStable() {
        assertTrue(AiProvider.entries.map(AiProvider::name).containsAll(listOf("MISTRAL", "OPENAI")))
    }
}
