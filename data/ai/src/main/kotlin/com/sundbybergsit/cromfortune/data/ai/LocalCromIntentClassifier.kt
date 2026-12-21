package com.sundbybergsit.cromfortune.data.ai

import android.content.Context
import android.util.Log
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import java.time.LocalDate

sealed interface LocalCromIntentState {
    data object Available : LocalCromIntentState
    data object Downloadable : LocalCromIntentState
    data object Downloading : LocalCromIntentState
    data object Unavailable : LocalCromIntentState
}

class LocalCromIntentClassifier(
    @Suppress("UNUSED_PARAMETER") context: Context
) : AutoCloseable {
    private val model: GenerativeModel = Generation.getClient()

    private companion object {
        const val TAG = "LocalCromIntent"
    }

    suspend fun status(): LocalCromIntentState = runCatching {
        when (model.checkStatus()) {
            FeatureStatus.AVAILABLE -> LocalCromIntentState.Available
            FeatureStatus.DOWNLOADABLE -> LocalCromIntentState.Downloadable
            FeatureStatus.DOWNLOADING -> LocalCromIntentState.Downloading
            else -> LocalCromIntentState.Unavailable
        }
    }.onSuccess { state ->
        Log.i(TAG, "Gemini Nano status=$state")
    }.onFailure { error ->
        Log.w(TAG, "Gemini Nano unavailable; Kotlin fallback will be used", error)
    }.getOrDefault(LocalCromIntentState.Unavailable)

    suspend fun classify(question: String): CromIntentQuery? = runCatching {
        if (status() != LocalCromIntentState.Available) return null
        val response = model.generateContent(
            "${cromIntentClassifierPrompt(LocalDate.now())}\nQuestion: $question"
        )
        parseCromIntentJson(response.candidates.firstOrNull()?.text.orEmpty())
    }.onSuccess {
        Log.i(TAG, "Gemini Nano classification succeeded")
    }.onFailure { error ->
        Log.w(TAG, "Gemini Nano classification failed; Kotlin fallback will be used", error)
    }.getOrNull()

    override fun close() {
        model.close()
    }
}
