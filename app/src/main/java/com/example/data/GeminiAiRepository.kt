package com.example.data

import android.util.Log
import com.example.model.RoomMessage
import com.example.util.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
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
import org.json.JSONObject

private const val TAG = "GeminiAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class ModerationAssessment(
    val status: String,
    val severity: String,
    val note: String
)

class GeminiAiRepository {

    private fun createChatModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemPrompt) },
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val moderationSchema = Schema.obj(
        properties = mapOf(
            "status" to Schema.enumeration(
                values = listOf("CLEAN", "FLAGGED"),
                description = "CLEAN if friendly/safe, FLAGGED if abusive, explicit, or harassing."
            ),
            "severity" to Schema.enumeration(
                values = listOf("LOW", "MEDIUM", "HIGH"),
                description = "Safety risk severity."
            ),
            "note" to Schema.string(description = "Brief 1-sentence moderation summary.")
        )
    )

    private fun createModerationModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = moderationSchema
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryLoungeModel by lazy {
        createChatModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            systemPrompt = "You are Aanya, a warm, upbeat, 18+ safety-conscious conversation host on the Milap Live video chat app. Keep replies concise (1-2 friendly sentences), natural, and respectful. Match the user's preferred language (Hindi, Hinglish, English, Tamil, Marathi, or Spanish). Never use markdown formatting."
        )
    }

    private val fallbackLoungeModel by lazy {
        createChatModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemPrompt = "You are Aanya, a warm, upbeat, 18+ safety-conscious conversation host on the Milap Live video chat app. Keep replies concise (1-2 friendly sentences), natural, and respectful. Match the user's preferred language (Hindi, Hinglish, English, Tamil, Marathi, or Spanish). Never use markdown formatting."
        )
    }

    private val primaryTranslateModel by lazy {
        createChatModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            systemPrompt = "You are a crisp real-time chat translator. Output ONLY the translated message text in the requested language without quotes or commentary."
        )
    }

    private val fallbackTranslateModel by lazy {
        createChatModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemPrompt = "You are a crisp real-time chat translator. Output ONLY the translated message text in the requested language without quotes or commentary."
        )
    }

    private val primaryModerationModel by lazy {
        createModerationModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModerationModel by lazy {
        createModerationModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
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

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI timed out; falling back to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary AI transient error; falling back to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateLoungeReply(
        userMessage: String,
        targetLanguage: AppLanguage,
        recentMessages: List<RoomMessage>,
        onStreamingChunk: (String) -> Unit = {}
    ): Result<String> {
        return try {
            val history: List<Content> = recentMessages.takeLast(8).map { msg ->
                val role = if (msg.senderRole == "AI_HOST") "model" else "user"
                content(role) { text("${msg.senderName}: ${msg.text}") }
            }
            val promptText = "Reply naturally in ${targetLanguage.label} to: \"$userMessage\""
            val reply = runWithFallback(primaryLoungeModel, fallbackLoungeModel) { model ->
                val chat = model.startChat(history = history)
                val sb = StringBuilder()
                chat.sendMessageStream(promptText).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        sb.append(delta)
                        onStreamingChunk(sb.toString())
                    }
                }
                sb.toString().trim()
            }
            if (reply.isBlank()) {
                Result.failure(IllegalStateException("AI host returned an empty reply."))
            } else {
                Result.success(reply)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI reply timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI reply failed", e)
            Result.failure(e)
        }
    }

    suspend fun translateMessage(
        text: String,
        targetLanguage: AppLanguage
    ): Result<String> {
        return try {
            val prompt = "Translate this live chat message into ${targetLanguage.label} (${targetLanguage.nativeLabel}): $text"
            val translated = runWithFallback(primaryTranslateModel, fallbackTranslateModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) sb.append(delta)
                }
                sb.toString().trim()
            }
            if (translated.isBlank()) Result.failure(IllegalStateException("Empty translation"))
            else Result.success(translated)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Translation timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Translation failed", e)
            Result.failure(e)
        }
    }

    suspend fun assessSafety(contentText: String): Result<ModerationAssessment> {
        return try {
            val prompt = "Assess this 18+ social video chat message or report for harassment, hate, explicit abuse, or scams: \"$contentText\""
            val jsonRaw = runWithFallback(primaryModerationModel, fallbackModerationModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
            if (jsonRaw.isBlank()) {
                return Result.failure(IllegalStateException("Moderation returned empty JSON."))
            }
            val json = JSONObject(jsonRaw)
            Result.success(
                ModerationAssessment(
                    status = json.optString("status", "CLEAN"),
                    severity = json.optString("severity", "LOW"),
                    note = json.optString("note", "Checked by 24/7 AI moderation.")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Moderation timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Moderation assessment failed", e)
            Result.failure(e)
        }
    }

    suspend fun suggestIcebreaker(language: AppLanguage): Result<String> {
        return try {
            val prompt = "Give 1 short, fun, respectful video-chat icebreaker question in ${language.label} (max 15 words, no quotes)."
            val text = runWithFallback(primaryLoungeModel, fallbackLoungeModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) sb.append(delta)
                }
                sb.toString().trim()
            }
            if (text.isBlank()) Result.failure(IllegalStateException("Empty icebreaker"))
            else Result.success(text)
        } catch (e: TimeoutCancellationException) {
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Icebreaker generation failed", e)
            Result.failure(e)
        }
    }
}
