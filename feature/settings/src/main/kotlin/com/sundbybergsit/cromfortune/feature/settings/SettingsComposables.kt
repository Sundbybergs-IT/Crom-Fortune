package com.sundbybergsit.cromfortune.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.sundbybergsit.cromfortune.data.ai.AiProvider
import com.sundbybergsit.cromfortune.data.ai.AiTokenStore
import androidx.compose.ui.unit.dp

@Composable
fun Settings(
    onShowRetrievalIntervals: () -> Unit,
    onShowSupportedStocks: () -> Unit,
    onShowSupportedCryptocurrencies: () -> Unit,
    onShowIssues: () -> Unit,
    onShowAbout: () -> Unit,
    onImportAvanzaCsv: () -> Unit,
    onImportMontroseCsv: () -> Unit,
    onShowAi: () -> Unit = {}
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    titleContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                windowInsets = WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                )
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            item {
                SettingsSectionTitle(stringResource(R.string.settings_section_data_updates))
                SettingsRow(
                    title = stringResource(R.string.settings_retrieval_intervals),
                    supportingText = stringResource(R.string.settings_retrieval_intervals_description),
                    onClick = onShowRetrievalIntervals
                )
                SettingsRow(
                    title = stringResource(R.string.settings_import_avanza),
                    supportingText = stringResource(R.string.settings_import_avanza_description),
                    onClick = onImportAvanzaCsv
                )
                SettingsRow(
                    title = stringResource(R.string.settings_ai),
                    supportingText = stringResource(R.string.settings_ai_description),
                    onClick = onShowAi
                )
                SettingsRow(
                    title = stringResource(R.string.settings_import_montrose),
                    supportingText = stringResource(R.string.settings_import_montrose_description),
                    onClick = onImportMontroseCsv
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            }
            item {
                SettingsSectionTitle(stringResource(R.string.settings_section_supported_assets))
                SettingsRow(
                    title = stringResource(R.string.settings_supported_stocks),
                    onClick = onShowSupportedStocks
                )
                SettingsRow(
                    title = stringResource(R.string.settings_supported_cryptocurrencies),
                    onClick = onShowSupportedCryptocurrencies
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            }
            item {
                SettingsSectionTitle(stringResource(R.string.settings_section_application))
                SettingsRow(
                    title = stringResource(R.string.settings_issues),
                    supportingText = stringResource(R.string.settings_issues_description),
                    onClick = onShowIssues
                )
                SettingsRow(
                    title = stringResource(R.string.settings_about),
                    onClick = onShowAbout
                )
            }
        }
    }
}

@Composable
fun AiSettingsDialog(
    modifier: Modifier = Modifier,
    store: AiTokenStore,
    onDismiss: () -> Unit
) {
    var provider by remember { mutableStateOf(store.provider() ?: AiProvider.MISTRAL) }
    var token by remember { mutableStateOf("") }
    var hasToken by remember { mutableStateOf(store.hasToken()) }

    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_ai_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.settings_ai_disclosure))
                Text(stringResource(R.string.settings_ai_provider))
                AiProvider.values().forEach { option ->
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        RadioButton(selected = provider == option, onClick = { provider = option })
                        Text(option.name)
                    }
                }
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text(stringResource(R.string.settings_ai_token)) },
                    placeholder = { if (hasToken) Text(stringResource(R.string.settings_ai_token_saved)) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                if (hasToken) Text(stringResource(R.string.settings_ai_token_status, store.maskedToken()))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (token.isNotBlank()) {
                    store.save(provider, token)
                    token = ""
                    hasToken = true
                }
                onDismiss()
            }) { Text(stringResource(R.string.settings_ai_save)) }
        },
        dismissButton = {
            Row {
                if (hasToken) TextButton(onClick = {
                    store.clear()
                    token = ""
                    hasToken = false
                }) { Text(stringResource(R.string.settings_ai_clear)) }
                TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
            }
        }
    )
}

@Composable
private fun SettingsSectionTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun SettingsRow(
    title: String,
    onClick: () -> Unit,
    supportingText: String? = null
) {
    ListItem(
        headlineContent = {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        supportingContent = supportingText?.let { text ->
            {
                Text(
                    text = text,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        trailingContent = {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    )
}
