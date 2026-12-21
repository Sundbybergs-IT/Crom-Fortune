package com.sundbybergsit.cromfortune.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.sundbybergsit.cromfortune.data.ai.AiClient
import com.sundbybergsit.cromfortune.data.ai.CromDataTools

class CromChatViewModelFactory(
    private val client: AiClient?,
    private val token: String?,
    private val dataTools: CromDataTools?,
    private val welcomeMessage: String,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(CromChatViewModel::class.java))
        return CromChatViewModel(client, token, dataTools, welcomeMessage) as T
    }
}
