package com.sundbybergsit.cromfortune.data.preferences

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Config.OLDEST_SDK])
class StockMuteSettingsRepositoryTest {
    @Before fun setUp() { StockMuteSettingsRepository.init(ApplicationProvider.getApplicationContext()) }
    @Test fun `isMuted - when stock symbol is missing - returns false`() = assertFalse(StockMuteSettingsRepository.isMuted("Unknown stock"))
    @Test fun `isMuted - when stock symbol is unmuted - returns true`() {
        StockMuteSettingsRepository.mute("Unmuted stock")
        StockMuteSettingsRepository.unmute("Unmuted stock")
        assertFalse(StockMuteSettingsRepository.isMuted("Unmuted stock"))
    }
    @Test fun `isMuted - when stock symbol is muted - returns true`() {
        StockMuteSettingsRepository.mute("Muted stock")
        assertTrue(StockMuteSettingsRepository.isMuted("Muted stock"))
    }
}
