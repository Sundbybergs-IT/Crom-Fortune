package com.sundbybergsit.cromfortune.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sundbybergsit.cromfortune.data.ai.AiClient
import com.sundbybergsit.cromfortune.data.ai.AiMessage
import com.sundbybergsit.cromfortune.data.ai.CROM_SYSTEM_PROMPT
import com.sundbybergsit.cromfortune.data.ai.CromDataTools
import com.sundbybergsit.cromfortune.data.ai.CromIntent
import com.sundbybergsit.cromfortune.data.ai.CromPriceQuestion
import com.sundbybergsit.cromfortune.data.ai.CromReadOnlyTool
import com.sundbybergsit.cromfortune.data.ai.CromReadOnlyToolExecutor
import com.sundbybergsit.cromfortune.data.ai.CromToolCall
import com.sundbybergsit.cromfortune.data.ai.LocalCromIntentClassifier
import com.sundbybergsit.cromfortune.data.ai.LocalCromIntentState
import com.sundbybergsit.cromfortune.data.ai.parseCromDecisionQuestion
import com.sundbybergsit.cromfortune.data.ai.parseCromPriceQuestion
import com.sundbybergsit.cromfortune.data.ai.toPromptContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CromChatViewModel(
    private val client: AiClient?,
    private val token: String?,
    dataTools: CromDataTools?,
    welcomeMessage: String
) : ViewModel() {
    private val classifier = LocalCromIntentClassifier()
    private val toolExecutor = dataTools?.let(::CromReadOnlyToolExecutor)
    private var requestJob: Job? = null
    private var requestId = 0L

    private val _messages = MutableStateFlow(listOf(AiMessage("assistant", welcomeMessage)))
    val messages: StateFlow<List<AiMessage>> = _messages.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _error = MutableStateFlow<ChatError?>(null)
    val error: StateFlow<ChatError?> = _error.asStateFlow()

    private val _coreAiAvailable = MutableStateFlow(false)
    val coreAiAvailable: StateFlow<Boolean> = _coreAiAvailable.asStateFlow()

    init {
        viewModelScope.launch {
            _coreAiAvailable.value = classifier.status() is LocalCromIntentState.Available
        }
    }

    fun sendQuestion(question: String) {
        val trimmedQuestion = question.trim()
        if (trimmedQuestion.isEmpty() || client == null || token == null || _isSending.value) return

        val currentRequestId = ++requestId
        val conversation = _messages.value + AiMessage("user", trimmedQuestion)
        _messages.value = conversation
        _error.value = null
        _isSending.value = true

        requestJob = viewModelScope.launch {
            try {
                val answer = withContext(Dispatchers.IO) {
                    // Include the latest exchange, not only the previous user message.
                    // A follow-up such as "hur många då?" may refer to a price Crom
                    // stated in the preceding answer.
                    val previousContext = conversation.dropLast(1)
                        .takeLast(4)
                        .joinToString(separator = " ") { it.content }
                    val combinedQuestion = "$previousContext $trimmedQuestion"
                    val localIntent = classifier.classify(combinedQuestion)
                    val localQuery = localIntent
                        ?.takeIf { it.assetSymbol != null && it.atTimeMillis != null }
                    val decision = if (localQuery?.intent == CromIntent.HISTORICAL_DECISION) {
                        com.sundbybergsit.cromfortune.data.ai.CromDecisionQuestion(
                            assetSymbol = localQuery.assetSymbol!!,
                            atTimeMillis = localQuery.atTimeMillis!!
                        )
                    } else {
                        parseCromDecisionQuestion(combinedQuestion)
                    }
                    // Parse the complete conversation first so follow-ups such as
                    // "hur många då?" retain the preceding price and asset.
                    val priceQuestion = parseCromPriceQuestion(combinedQuestion)
                        ?: when (localQuery?.intent) {
                            CromIntent.REQUIRED_BUY_PRICE ->
                                CromPriceQuestion(
                                    localQuery.assetSymbol!!,
                                    localQuery.atTimeMillis!!,
                                    false,
                                    localQuery.requestedPrice
                                )
                            CromIntent.REQUIRED_SELL_PRICE ->
                                CromPriceQuestion(
                                    localQuery.assetSymbol!!,
                                    localQuery.atTimeMillis!!,
                                    true,
                                    localQuery.requestedPrice
                                )
                            else -> null
                        }
                    val safeData = toolExecutor?.let { executor ->
                        buildString {
                            appendLine("Appdata från read-only-tools:")
                            if (decision != null) appendLine("Datum och tillgång är fastställda. Be inte om datum igen.")
                            appendLine(executor.execute(CromToolCall(CromReadOnlyTool.PORTFOLIO_SNAPSHOT)).toPromptContext())
                            appendLine(executor.execute(CromToolCall(CromReadOnlyTool.TRANSACTIONS)).toPromptContext())
                            appendLine(executor.execute(CromToolCall(CromReadOnlyTool.CROM_SCORE)).toPromptContext())
                            decision?.let {
                                appendLine(executor.execute(CromToolCall(CromReadOnlyTool.DECISION_EXPLANATION, it.assetSymbol, it.atTimeMillis)).toPromptContext())
                            }
                            priceQuestion?.let {
                                if (it.isSell && it.requestedPrice == null) {
                                    val threshold = executor.execute(
                                        CromToolCall(CromReadOnlyTool.REQUIRED_SELL_PRICE, it.assetSymbol, it.atTimeMillis)
                                    )
                                    appendLine(threshold.toPromptContext())
                                    val thresholdPrice = (threshold as? com.sundbybergsit.cromfortune.data.ai.CromToolResult.SellPrice)
                                        ?.value
                                        ?.requiredPriceAtLeast
                                    if (thresholdPrice != null) {
                                        appendLine(
                                            executor.execute(
                                                CromToolCall(
                                                    CromReadOnlyTool.SELL_QUANTITY_AT_PRICE,
                                                    it.assetSymbol,
                                                    it.atTimeMillis,
                                                    thresholdPrice
                                                )
                                            ).toPromptContext()
                                        )
                                    }
                                } else if (!it.isSell && it.requestedPrice == null) {
                                    val threshold = executor.execute(
                                        CromToolCall(CromReadOnlyTool.REQUIRED_BUY_PRICE, it.assetSymbol, it.atTimeMillis)
                                    )
                                    appendLine(threshold.toPromptContext())
                                    val thresholdPrice = (threshold as? com.sundbybergsit.cromfortune.data.ai.CromToolResult.BuyPrice)
                                        ?.value
                                        ?.requiredPriceAtMost
                                    if (thresholdPrice != null) {
                                        appendLine(
                                            executor.execute(
                                                CromToolCall(
                                                    CromReadOnlyTool.BUY_QUANTITY_AT_PRICE,
                                                    it.assetSymbol,
                                                    it.atTimeMillis,
                                                    thresholdPrice
                                                )
                                            ).toPromptContext()
                                        )
                                    } else {
                                        appendLine(
                                            "Köpmängd kan inte anges eftersom Croms regler inte ger någon giltig köpgräns. " +
                                                "Prisdata finns; hitta inte på ett antal och kalla inte detta saknad prisdata."
                                        )
                                    }
                                } else {
                                    val tool = if (it.isSell) {
                                        CromReadOnlyTool.SELL_QUANTITY_AT_PRICE
                                    } else {
                                        CromReadOnlyTool.BUY_QUANTITY_AT_PRICE
                                    }
                                    appendLine(executor.execute(CromToolCall(tool, it.assetSymbol, it.atTimeMillis, it.requestedPrice)).toPromptContext())
                                }
                            }
                        }
                    }.orEmpty()
                    client.complete(
                        messages = listOf(AiMessage("system", CROM_SYSTEM_PROMPT + safeData)) + conversation,
                        token = token
                    )
                }
                if (currentRequestId == requestId) {
                    _messages.value = _messages.value + AiMessage("assistant", answer)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                if (currentRequestId == requestId) _error.value = ChatError.Unavailable
            } finally {
                if (currentRequestId == requestId) {
                    _isSending.value = false
                    requestJob = null
                }
            }
        }
    }

    fun cancelRequest() {
        if (!_isSending.value) return
        requestId++
        requestJob?.cancel()
        requestJob = null
        _isSending.value = false
    }

    override fun onCleared() {
        requestJob?.cancel()
        classifier.close()
        super.onCleared()
    }

    enum class ChatError { Unavailable }
}
