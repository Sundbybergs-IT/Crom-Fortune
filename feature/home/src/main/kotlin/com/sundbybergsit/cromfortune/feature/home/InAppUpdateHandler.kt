package com.sundbybergsit.cromfortune.feature.home

import com.google.android.play.core.ktx.AppUpdateResult
internal fun handleInAppUpdateResult(
    updateResult: AppUpdateResult,
    downloadedMessage: String,
    installActionLabel: String,
    showSnack: (String, Pair<String, suspend () -> Unit>) -> Unit = { _, _ -> },
    completeUpdate: suspend (AppUpdateResult.Downloaded) -> Unit = { it.completeUpdate() },
) {
    val downloadedUpdate = updateResult as? AppUpdateResult.Downloaded ?: return

    showSnack(
        downloadedMessage,
        Pair(installActionLabel) {
            completeUpdate(downloadedUpdate)
        },
    )
}

