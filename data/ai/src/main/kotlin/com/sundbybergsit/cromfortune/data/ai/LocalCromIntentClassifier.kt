package com.sundbybergsit.cromfortune.data.ai

import android.util.Log
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface LocalCromIntentState {
    data object Available : LocalCromIntentState
    data object Downloadable : LocalCromIntentState
    data object Downloading : LocalCromIntentState
    data object Unavailable : LocalCromIntentState
}

class LocalCromIntentClassifier : AutoCloseable {
    private val model: GenerativeModel = Generation.getClient()
    private val availabilityMutex = Mutex()
    private var isClosed = false

    private companion object {
        const val TAG = "LocalCromIntent"
    }

    suspend fun status(): LocalCromIntentState = try {
        when (model.checkStatus()) {
            FeatureStatus.AVAILABLE -> LocalCromIntentState.Available
            FeatureStatus.DOWNLOADABLE -> LocalCromIntentState.Downloadable
            FeatureStatus.DOWNLOADING -> LocalCromIntentState.Downloading
            else -> LocalCromIntentState.Unavailable
        }
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Throwable) {
        Log.w(TAG, "Gemini Nano status check failed; Kotlin fallback will be used", error)
        LocalCromIntentState.Unavailable
    }

    /**
     * Ensures the model is available before inference. The mutex prevents multiple chat requests
     * from starting duplicate downloads. Cancellation propagates through the download flow.
     */
    private suspend fun ensureAvailable(): Boolean = availabilityMutex.withLock {
        check(!isClosed) { "Classifier is closed" }

        when (status()) {
            LocalCromIntentState.Available -> true
            LocalCromIntentState.Downloadable -> {
                Log.i(TAG, "Gemini Nano download started")
                try {
                    model.download().collect { progress ->
                        Log.d(TAG, "Gemini Nano download update=$progress")
                    }
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (error: Throwable) {
                    Log.w(TAG, "Gemini Nano download failed; Kotlin fallback will be used", error)
                    return@withLock false
                }
                status() == LocalCromIntentState.Available
            }
            LocalCromIntentState.Downloading -> {
                Log.i(TAG, "Gemini Nano is already downloading; Kotlin fallback will be used")
                false
            }
            LocalCromIntentState.Unavailable -> false
        }
    }

    suspend fun classify(question: String): CromIntentQuery? {
        if (!ensureAvailable()) return null
        return try {
            val response = model.generateContent(
                "${cromIntentClassifierPrompt(LocalDate.now())}\nQuestion: $question"
            )
            parseCromIntentJson(response.candidates.firstOrNull()?.text.orEmpty())
                .also { Log.i(TAG, "Gemini Nano classification succeeded") }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Throwable) {
            Log.w(TAG, "Gemini Nano classification failed; Kotlin fallback will be used", error)
            null
        }
    }

    override fun close() {
        if (isClosed) return
        isClosed = true
        model.close()
    }
}
