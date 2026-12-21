package com.sundbybergsit.cromfortune.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sundbybergsit.cromfortune.data.ai.AiClient
import com.sundbybergsit.cromfortune.data.ai.AiMessage
import com.sundbybergsit.cromfortune.data.ai.CROM_SYSTEM_PROMPT
import com.sundbybergsit.cromfortune.data.ai.CromDataTools
import com.sundbybergsit.cromfortune.data.ai.CromReadOnlyTool
import com.sundbybergsit.cromfortune.data.ai.CromReadOnlyToolExecutor
import com.sundbybergsit.cromfortune.data.ai.CromToolCall
import com.sundbybergsit.cromfortune.data.ai.parseCromDecisionQuestion
import com.sundbybergsit.cromfortune.data.ai.parseCromPriceQuestion
import com.sundbybergsit.cromfortune.data.ai.toPromptContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CromChatScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    client: AiClient?,
    token: String?,
    dataTools: CromDataTools? = null
) {
    val toolExecutor = remember(dataTools) { dataTools?.let(::CromReadOnlyToolExecutor) }
    val unavailableMessage = stringResource(R.string.dashboard_crom_chat_unavailable)
    val unavailableDetails = stringResource(R.string.dashboard_crom_chat_unavailable_details)
    val welcomeMessage = stringResource(R.string.dashboard_crom_chat_welcome)
    val userLabel = stringResource(R.string.dashboard_crom_chat_user)
    val assistantLabel = stringResource(R.string.dashboard_crom_chat_assistant)
    val aiSetupMessage = stringResource(R.string.dashboard_crom_chat_setup_required)
    var input by remember { mutableStateOf("") }
    var messages by remember { mutableStateOf(listOf(AiMessage("assistant", welcomeMessage))) }
    var isSending by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var requestJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val localClassifier = remember { com.sundbybergsit.cromfortune.data.ai.LocalCromIntentClassifier(context) }
    DisposableEffect(localClassifier) {
        onDispose { localClassifier.close() }
    }
    fun sendQuestion() {
        val question = input.trim()
        if (question.isEmpty() || client == null || token == null || isSending) return
        input = ""
        errorMessage = null
        messages = messages + AiMessage("user", question)
        isSending = true
        requestJob = scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val previousQuestion = messages.dropLast(1).lastOrNull { it.role == "user" }?.content.orEmpty()
                    val combinedQuestion = "$previousQuestion $question"
                    val localIntent = runCatching { localClassifier.classify(combinedQuestion) }.getOrNull()
                    android.util.Log.i("CromChat", "Intent source=${if (localIntent != null) "GEMINI_NANO" else "KOTLIN_FALLBACK"}")
                    val localQuery = localIntent
                        ?.takeIf { it.assetSymbol != null && it.atTimeMillis != null }
                    val decision = if (localQuery?.intent == com.sundbybergsit.cromfortune.data.ai.CromIntent.HISTORICAL_DECISION) {
                        com.sundbybergsit.cromfortune.data.ai.CromDecisionQuestion(
                            assetSymbol = localQuery.assetSymbol!!,
                            atTimeMillis = localQuery.atTimeMillis!!
                        )
                    } else {
                        parseCromDecisionQuestion(combinedQuestion)
                    }
                    val priceQuestion = when (localQuery?.intent) {
                        com.sundbybergsit.cromfortune.data.ai.CromIntent.REQUIRED_BUY_PRICE ->
                            com.sundbybergsit.cromfortune.data.ai.CromPriceQuestion(localQuery.assetSymbol!!, localQuery.atTimeMillis!!, false)
                        com.sundbybergsit.cromfortune.data.ai.CromIntent.REQUIRED_SELL_PRICE ->
                            com.sundbybergsit.cromfortune.data.ai.CromPriceQuestion(localQuery.assetSymbol!!, localQuery.atTimeMillis!!, true)
                        else -> parseCromPriceQuestion(combinedQuestion)
                    }
                    val safeData = toolExecutor?.let { executor ->
                        buildString {
                            appendLine("Appdata från read-only-tools:")
                            if (decision != null) appendLine("Datum och tillgång är fastställda. Be inte om datum igen.")
                            appendLine(executor.execute(CromToolCall(CromReadOnlyTool.PORTFOLIO_SNAPSHOT)).toPromptContext())
                            appendLine(executor.execute(CromToolCall(CromReadOnlyTool.TRANSACTIONS)).toPromptContext())
                            decision?.let {
                                appendLine(executor.execute(CromToolCall(CromReadOnlyTool.DECISION_EXPLANATION, it.assetSymbol, it.atTimeMillis)).toPromptContext())
                            }
                            priceQuestion?.let {
                                val tool = if (it.isSell) CromReadOnlyTool.REQUIRED_SELL_PRICE else CromReadOnlyTool.REQUIRED_BUY_PRICE
                                appendLine(executor.execute(CromToolCall(tool, it.assetSymbol, it.atTimeMillis)).toPromptContext())
                            }
                        }
                    }.orEmpty()
                    client.complete(
                        messages = listOf(AiMessage("system", CROM_SYSTEM_PROMPT + safeData)) + messages,
                        token = token
                    )
                }
            }.onSuccess { answer -> messages = messages + AiMessage("assistant", answer) }
                .onFailure { errorMessage = "$unavailableMessage $unavailableDetails" }
            isSending = false
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.dashboard_crom_chat_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.dashboard_crom_chat_back)
                        )
                    }
                }
            )
        },
        bottomBar = {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp, max = 128.dp),
                    value = input,
                    onValueChange = { input = it },
                    enabled = !isSending,
                    minLines = 1,
                    maxLines = 4,
                    label = { Text(stringResource(R.string.dashboard_crom_chat_message_label)) }
                )
                Button(
                    enabled = input.isNotBlank() && client != null && token != null && !isSending,
                    onClick = ::sendQuestion
                ) { Text(stringResource(R.string.dashboard_crom_chat_send)) }
                if (isSending) {
                    Button(onClick = { requestJob?.cancel(); isSending = false }) {
                        Text(stringResource(R.string.dashboard_crom_chat_cancel))
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 220.dp, max = 220.dp),
                contentAlignment = Alignment.Center
            ) {
                AiCrom(
                    modifier = Modifier
                        .width(180.dp)
                        .heightIn(min = 220.dp, max = 220.dp),
                    mood = AiCromMood.Neutral,
                    userPortfolioIsWorthMore = false
                )
            }
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(messages) { message ->
                    val label = if (message.role == "user") userLabel else assistantLabel
                    Text(
                        text = "$label: ${message.content}",
                        color = if (message.role == "assistant") {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
            errorMessage?.let { Text(it) }
            if (client == null || token == null) {
                Text(aiSetupMessage, color = MaterialTheme.colorScheme.error)
            }
            if (isSending) CircularProgressIndicator()
        }
    }
}
