package com.derrex.universalcompiler.data.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "DrxAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val DEEP_THINK_TIMEOUT_MS = 55_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

class FirebaseAiService {

    private val drxSystemInstruction = content {
        text(
            """
            You are DRX AI Build Assistant inside DRX UNIVERSAL COMPILER (v3.0.0 by DerreX).
            Your expertise covers:
            - Google Cloud Run API, Google Cloud Build (drx-build-worker), Google Cloud Storage & Firestore build pipeline
            - Android SDK, Gradle, Kotlin, Java, Jetpack Compose, APK/AAB packaging & signing
            - Android NDK, Clang/LLVM, CMake, Ninja, C/C++ JNI, shared libraries (.so), CLEO/AML plugins
            - Pawn scripting (.pwn / .inc -> .amx) and SA-MP server gamemodes
            - Arduino (.ino) embedded C++ sketches, pinouts, memory optimization, ESP32/AVR
            - Web development (HTML, CSS, JavaScript)
            Formatting & accuracy rules:
            1. Use clean Markdown: concise headings, **bold** emphasis for key terms, `inline code` for files/commands, bullet lists, and fenced code blocks (e.g. ```kotlin or ```bash).
            2. NEVER claim a build succeeded or an output artifact (.apk/.aab/.so/.amx) is valid unless verified Cloud Build output was provided.
            3. Clearly distinguish on-device static checks or Arduino SIMULATION MODE from real Cloud Build worker compilation.
            4. Give actionable, concise root-cause analyses, missing dependency fixes (including exit code 127), and exact code/config patches.
            """.trimIndent()
        )
    }

    private fun createGeneralModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = drxSystemInstruction
        )

    // High Thinking mode per requirements: gemini-4-carbon with ThinkingLevel.HIGH and NO maxOutputTokens set.
    private val deepThinkingModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-carbon",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                }
            },
            systemInstruction = drxSystemInstruction
        )
    }

    private val primaryGeneralModel: GenerativeModel by lazy {
        createGeneralModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackFastModel: GenerativeModel by lazy {
        createGeneralModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    suspend fun streamChatTurn(
        history: List<Content>,
        userPrompt: String,
        useHighThinking: Boolean,
        onModelSelected: (String) -> Unit,
        onChunk: (String) -> Unit
    ): String {
        val primary = if (useHighThinking) deepThinkingModel else primaryGeneralModel
        val primaryName = if (useHighThinking) "gemini-4-carbon (High Thinking)" else "gemini-4-hydrogen"
        val primaryTimeout = if (useHighThinking) DEEP_THINK_TIMEOUT_MS else PRIMARY_TIMEOUT_MS

        try {
            onModelSelected(primaryName)
            return withTimeout(primaryTimeout) {
                val chat = primary.startChat(history = history)
                val acc = StringBuilder()
                chat.sendMessageStream(userPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        acc.append(delta)
                        onChunk(acc.toString())
                    }
                }
                acc.toString()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "$primaryName timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "$primaryName transient failure; falling back to gemini-3.5-flash-lite", e)
        }

        onModelSelected("gemini-3.5-flash-lite (Fallback)")
        return withTimeout(FALLBACK_TIMEOUT_MS) {
            val chat = fallbackFastModel.startChat(history = history)
            val acc = StringBuilder()
            chat.sendMessageStream(userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    acc.append(delta)
                    onChunk(acc.toString())
                }
            }
            acc.toString()
        }
    }
}
