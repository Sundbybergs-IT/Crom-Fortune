package com.sundbybergsit.cromfortune.data.ai

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class LocalCromIntentClassifier(context: Context) : AutoCloseable {
    private val modelFile = File(context.filesDir, "qwen3-0.6b.litertlm")
    private val executor = Executors.newSingleThreadExecutor()
    private val scope = CoroutineScope(SupervisorJob() + executor.asCoroutineDispatcher())
    private var engine: Engine? = null
    private var conversation: com.google.ai.edge.litertlm.Conversation? = null

    suspend fun classify(question: String): CromIntentQuery? = suspendCancellableCoroutine { continuation ->
        scope.launch {
            try {
                if (!modelFile.exists()) {
                    continuation.resume(null)
                    return@launch
                }
                if (conversation == null) {
                    val newEngine = Engine(
                        EngineConfig(
                            modelPath = modelFile.absolutePath,
                            backend = Backend.CPU(),
                            cacheDir = File(modelFile.parentFile, "qwen-cache").absolutePath
                        )
                    )
                    newEngine.initialize()
                    engine = newEngine
                    conversation = newEngine.createConversation(
                        ConversationConfig(systemInstruction = Contents.of(cromIntentClassifierPrompt()))
                    )
                }
                val response = buildString {
                    checkNotNull(conversation).sendMessageAsync(question).collect { append(it.toString()) }
                }
                continuation.resume(parseCromIntentJson(response))
            } catch (error: Throwable) {
                continuation.resumeWithException(error)
            }
        }
    }

    override fun close() {
        conversation?.close()
        conversation = null
        engine?.close()
        engine = null
        executor.shutdown()
    }
}
