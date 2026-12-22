package com.sundbybergsit.cromfortune.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sundbybergsit.cromfortune.data.ai.AiClient
import com.sundbybergsit.cromfortune.data.ai.CromDataTools

@Composable
fun CromChatScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    client: AiClient?,
    token: String?,
    dataTools: CromDataTools? = null,
    viewModel: CromChatViewModel,
) {
    val messages by viewModel.messages.collectAsState()
    val isSending by viewModel.isSending.collectAsState()
    val error by viewModel.error.collectAsState()
    val coreAiAvailable by viewModel.coreAiAvailable.collectAsState()
    val unavailableMessage = stringResource(R.string.dashboard_crom_chat_unavailable)
    val unavailableDetails = stringResource(R.string.dashboard_crom_chat_unavailable_details)
    val userLabel = stringResource(R.string.dashboard_crom_chat_user)
    val assistantLabel = stringResource(R.string.dashboard_crom_chat_assistant)
    val aiSetupMessage = stringResource(R.string.dashboard_crom_chat_setup_required)
    var input by remember { mutableStateOf("") }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.dashboard_crom_chat_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.dashboard_crom_chat_back))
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
                    onClick = { viewModel.sendQuestion(input); input = "" }
                ) { Text(stringResource(R.string.dashboard_crom_chat_send)) }
                if (isSending) {
                    Button(onClick = viewModel::cancelRequest) {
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
                modifier = Modifier.fillMaxWidth().height(312.dp),
                contentAlignment = Alignment.Center
            ) {
                AiCrom(
                    modifier = Modifier
                        .width(180.dp)
                        .aspectRatio(646f / 1120f),
                    mood = AiCromMood.Neutral,
                    userPortfolioIsWorthMore = false,
                    coreAiAvailable = coreAiAvailable,
                )
            }
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(messages) { message ->
                    val label = if (message.role == "user") userLabel else assistantLabel
                    Text(
                        text = "$label: ${message.content}",
                        color = if (message.role == "assistant") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            if (error != null) Text("$unavailableMessage $unavailableDetails")
            if (client == null || token == null) Text(aiSetupMessage, color = MaterialTheme.colorScheme.error)
            if (isSending) CircularProgressIndicator()
        }
    }
}
