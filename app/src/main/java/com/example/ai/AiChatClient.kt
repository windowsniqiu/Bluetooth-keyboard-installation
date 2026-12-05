package com.example.ai

import com.example.data.AiApiFormat
import com.example.data.AiApiProfileEntity
import com.example.data.AiChatMessageEntity
import com.example.data.AiThinkingLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class AiCompletionResult(
    val content: String,
    val thinkingContent: String
)

class AiChatClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun sendChat(
        profile: AiApiProfileEntity,
        history: List<AiChatMessageEntity>,
        userPrompt: String,
        thinkingLevel: AiThinkingLevel
    ): Result<AiCompletionResult> = withContext(Dispatchers.IO) {
        val cleanUrl = resolveEndpointUrl(profile.baseUrl, AiApiFormat.fromRaw(profile.format), profile.modelName)
        if (!cleanUrl.startsWith("https://", ignoreCase = true) && !cleanUrl.startsWith("http://", ignoreCase = true)) {
            return@withContext Result.failure(IllegalArgumentException("API 地址必须以 https:// 或 http:// 开头"))
        }
        val model = profile.modelName.trim()
        if (model.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("请先填写模型名称"))
        }

        val format = AiApiFormat.fromRaw(profile.format)
        try {
            val result = when (format) {
                AiApiFormat.OPENAI_COMPAT -> callOpenAiCompat(
                    url = cleanUrl,
                    profile = profile,
                    history = history,
                    userPrompt = userPrompt,
                    thinkingLevel = thinkingLevel,
                    includeThinkingParam = thinkingLevel != AiThinkingLevel.OFF
                )
                AiApiFormat.GEMINI -> callGemini(
                    url = cleanUrl,
                    profile = profile,
                    history = history,
                    userPrompt = userPrompt,
                    thinkingLevel = thinkingLevel,
                    includeThinkingConfig = true
                )
                AiApiFormat.ANTHROPIC -> callAnthropic(
                    url = cleanUrl,
                    profile = profile,
                    history = history,
                    userPrompt = userPrompt,
                    thinkingLevel = thinkingLevel,
                    includeThinkingParam = thinkingLevel != AiThinkingLevel.OFF
                )
            }
            Result.success(result)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun testConnection(profile: AiApiProfileEntity): Result<String> {
        val result = sendChat(
            profile = profile,
            history = emptyList(),
            userPrompt = "Reply with OK only.",
            thinkingLevel = AiThinkingLevel.OFF
        )
        return result.map { completion ->
            val preview = completion.content.trim().take(80)
            if (preview.isEmpty()) "连接成功" else "连接成功：$preview"
        }
    }

    private suspend fun callOpenAiCompat(
        url: String,
        profile: AiApiProfileEntity,
        history: List<AiChatMessageEntity>,
        userPrompt: String,
        thinkingLevel: AiThinkingLevel,
        includeThinkingParam: Boolean
    ): AiCompletionResult {
        val messagesArray = JSONArray()
        val sysPrompt = buildEffectiveSystemPrompt(profile.systemPrompt, thinkingLevel, includeThinkingParam)
        if (sysPrompt.isNotBlank()) {
            messagesArray.put(JSONObject().put("role", "system").put("content", sysPrompt))
        }
        history.filter { !it.isError && it.content.isNotBlank() }.takeLast(24).forEach { msg ->
            messagesArray.put(JSONObject().put("role", msg.role).put("content", msg.content))
        }
        messagesArray.put(JSONObject().put("role", "user").put("content", userPrompt))

        val payload = JSONObject().apply {
            put("model", profile.modelName.trim())
            put("messages", messagesArray)
            put("stream", false)
            if (includeThinkingParam && thinkingLevel != AiThinkingLevel.OFF) {
                put(
                    "reasoning_effort",
                    when (thinkingLevel) {
                        AiThinkingLevel.LOW -> "low"
                        AiThinkingLevel.MEDIUM -> "medium"
                        AiThinkingLevel.HIGH -> "high"
                        AiThinkingLevel.OFF -> "none"
                    }
                )
            }
        }

        val requestBuilder = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .header("Content-Type", "application/json")
        if (profile.apiKey.isNotBlank()) {
            requestBuilder.header("Authorization", "Bearer ${profile.apiKey.trim()}")
        }

        val (code, body) = executeRequest(requestBuilder.build())
        if (code in 400..499 && includeThinkingParam && thinkingLevel != AiThinkingLevel.OFF && isThinkingParamRejected(body)) {
            return callOpenAiCompat(
                url = url,
                profile = profile,
                history = history,
                userPrompt = userPrompt,
                thinkingLevel = thinkingLevel,
                includeThinkingParam = false
            )
        }
        if (code !in 200..299) {
            throw IOException(extractApiError(code, body))
        }

        val root = JSONObject(body)
        val choices = root.optJSONArray("choices")
        if (choices == null || choices.length() == 0) {
            throw IOException("接口未返回有效结果")
        }
        val msgObj = choices.getJSONObject(0).optJSONObject("message")
            ?: throw IOException("响应缺少 message 字段")

        val rawContent = extractOpenAiText(msgObj.opt("content"))
        val explicitReasoning = msgObj.optString("reasoning_content", "").ifBlank {
            msgObj.optString("reasoning", "")
        }.trim()
        val (cleanedContent, tagThinking) = splitThinkTags(rawContent)
        val finalThinking = listOf(explicitReasoning, tagThinking)
            .filter { it.isNotBlank() }
            .joinToString("\n\n")
        return AiCompletionResult(
            content = cleanedContent.ifBlank { rawContent.trim() },
            thinkingContent = finalThinking
        )
    }

    private suspend fun callGemini(
        url: String,
        profile: AiApiProfileEntity,
        history: List<AiChatMessageEntity>,
        userPrompt: String,
        thinkingLevel: AiThinkingLevel,
        includeThinkingConfig: Boolean
    ): AiCompletionResult {
        val contentsArray = JSONArray()
        history.filter { !it.isError && it.content.isNotBlank() }.takeLast(24).forEach { msg ->
            val role = if (msg.role == "assistant") "model" else "user"
            contentsArray.put(
                JSONObject()
                    .put("role", role)
                    .put("parts", JSONArray().put(JSONObject().put("text", msg.content)))
            )
        }
        contentsArray.put(
            JSONObject()
                .put("role", "user")
                .put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
        )

        val payload = JSONObject().apply {
            put("contents", contentsArray)
            val sysPrompt = buildEffectiveSystemPrompt(profile.systemPrompt, thinkingLevel, includeThinkingConfig)
            if (sysPrompt.isNotBlank()) {
                put(
                    "systemInstruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sysPrompt)))
                )
            }
            if (includeThinkingConfig) {
                val budget = when (thinkingLevel) {
                    AiThinkingLevel.OFF -> 0
                    AiThinkingLevel.LOW -> 1024
                    AiThinkingLevel.MEDIUM -> 8192
                    AiThinkingLevel.HIGH -> 24576
                }
                val thinkingObj = JSONObject().apply {
                    put("thinkingBudget", budget)
                    if (thinkingLevel != AiThinkingLevel.OFF) {
                        put("includeThoughts", true)
                    }
                }
                put("generationConfig", JSONObject().put("thinkingConfig", thinkingObj))
            }
        }

        val requestBuilder = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .header("Content-Type", "application/json")
        if (profile.apiKey.isNotBlank()) {
            requestBuilder.header("x-goog-api-key", profile.apiKey.trim())
        }

        val (code, body) = executeRequest(requestBuilder.build())
        if (code in 400..499 && includeThinkingConfig && isThinkingParamRejected(body)) {
            return callGemini(
                url = url,
                profile = profile,
                history = history,
                userPrompt = userPrompt,
                thinkingLevel = thinkingLevel,
                includeThinkingConfig = false
            )
        }
        if (code !in 200..299) {
            throw IOException(extractApiError(code, body))
        }

        val root = JSONObject(body)
        val candidates = root.optJSONArray("candidates")
        if (candidates == null || candidates.length() == 0) {
            throw IOException("Gemini 未返回有效内容")
        }
        val parts = candidates.getJSONObject(0)
            .optJSONObject("content")
            ?.optJSONArray("parts")
            ?: throw IOException("响应缺少 parts 字段")

        val thinkingBuilder = StringBuilder()
        val answerBuilder = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            val text = part.optString("text", "")
            if (text.isEmpty()) continue
            if (part.optBoolean("thought", false)) {
                if (thinkingBuilder.isNotEmpty()) thinkingBuilder.append("\n")
                thinkingBuilder.append(text)
            } else {
                answerBuilder.append(text)
            }
        }
        val (cleanedContent, tagThinking) = splitThinkTags(answerBuilder.toString())
        val finalThinking = listOf(thinkingBuilder.toString().trim(), tagThinking)
            .filter { it.isNotBlank() }
            .joinToString("\n\n")
        return AiCompletionResult(
            content = cleanedContent.ifBlank { answerBuilder.toString().trim() },
            thinkingContent = finalThinking
        )
    }

    private suspend fun callAnthropic(
        url: String,
        profile: AiApiProfileEntity,
        history: List<AiChatMessageEntity>,
        userPrompt: String,
        thinkingLevel: AiThinkingLevel,
        includeThinkingParam: Boolean
    ): AiCompletionResult {
        val messagesArray = JSONArray()
        history.filter { !it.isError && it.content.isNotBlank() }.takeLast(24).forEach { msg ->
            messagesArray.put(JSONObject().put("role", msg.role).put("content", msg.content))
        }
        messagesArray.put(JSONObject().put("role", "user").put("content", userPrompt))

        val budgetTokens = when (thinkingLevel) {
            AiThinkingLevel.OFF -> 0
            AiThinkingLevel.LOW -> 1024
            AiThinkingLevel.MEDIUM -> 4096
            AiThinkingLevel.HIGH -> 10240
        }

        val payload = JSONObject().apply {
            put("model", profile.modelName.trim())
            put("messages", messagesArray)
            val sysPrompt = buildEffectiveSystemPrompt(profile.systemPrompt, thinkingLevel, includeThinkingParam)
            if (sysPrompt.isNotBlank()) {
                put("system", sysPrompt)
            }
            if (includeThinkingParam && budgetTokens > 0) {
                put("max_tokens", budgetTokens + 4096)
                put(
                    "thinking",
                    JSONObject()
                        .put("type", "enabled")
                        .put("budget_tokens", budgetTokens)
                )
            } else {
                put("max_tokens", 4096)
            }
        }

        val requestBuilder = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .header("Content-Type", "application/json")
            .header("anthropic-version", "2023-06-01")
        if (profile.apiKey.isNotBlank()) {
            requestBuilder.header("x-api-key", profile.apiKey.trim())
        }

        val (code, body) = executeRequest(requestBuilder.build())
        if (code in 400..499 && includeThinkingParam && budgetTokens > 0 && isThinkingParamRejected(body)) {
            return callAnthropic(
                url = url,
                profile = profile,
                history = history,
                userPrompt = userPrompt,
                thinkingLevel = thinkingLevel,
                includeThinkingParam = false
            )
        }
        if (code !in 200..299) {
            throw IOException(extractApiError(code, body))
        }

        val root = JSONObject(body)
        val contentArray = root.optJSONArray("content")
            ?: throw IOException("Claude 响应缺少 content 字段")

        val thinkingBuilder = StringBuilder()
        val answerBuilder = StringBuilder()
        for (i in 0 until contentArray.length()) {
            val block = contentArray.optJSONObject(i) ?: continue
            when (block.optString("type", "")) {
                "thinking" -> {
                    val t = block.optString("thinking", "")
                    if (t.isNotBlank()) {
                        if (thinkingBuilder.isNotEmpty()) thinkingBuilder.append("\n")
                        thinkingBuilder.append(t)
                    }
                }
                "text" -> {
                    answerBuilder.append(block.optString("text", ""))
                }
            }
        }
        return AiCompletionResult(
            content = answerBuilder.toString().trim(),
            thinkingContent = thinkingBuilder.toString().trim()
        )
    }

    private suspend fun executeRequest(request: Request): Pair<Int, String> =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation {
                call.cancel()
            }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) {
                        val message = e.message.orEmpty()
                        if (message.contains("CLEARTEXT", ignoreCase = true)) {
                            continuation.resumeWithException(
                                IOException("系统安全策略阻止明文 HTTP 请求，请使用 HTTPS 地址")
                            )
                        } else {
                            continuation.resumeWithException(e)
                        }
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        val bodyStr = res.body?.string().orEmpty()
                        if (continuation.isActive) {
                            continuation.resume(res.code to bodyStr)
                        }
                    }
                }
            })
        }

    private fun buildEffectiveSystemPrompt(
        baseSystemPrompt: String,
        thinkingLevel: AiThinkingLevel,
        nativeParamIncluded: Boolean
    ): String {
        val base = baseSystemPrompt.trim()
        if (nativeParamIncluded || thinkingLevel == AiThinkingLevel.OFF) return base
        val hint = when (thinkingLevel) {
            AiThinkingLevel.LOW -> "请保持简洁快速的思考并给出清晰回答。"
            AiThinkingLevel.MEDIUM -> "请在回答前进行有条理的分析思考，再给出准确结论。"
            AiThinkingLevel.HIGH -> "请进行深入、全面、分步骤的推理分析，验证关键细节后再给出高质量回答。"
            AiThinkingLevel.OFF -> ""
        }
        return if (base.isBlank()) hint else "$base\n\n$hint"
    }

    private fun isThinkingParamRejected(body: String): Boolean {
        val lower = body.lowercase()
        return lower.contains("reasoning_effort") ||
            lower.contains("thinkingconfig") ||
            lower.contains("thinking_budget") ||
            lower.contains("thinkingbudget") ||
            lower.contains("includethoughts") ||
            lower.contains("thinking") && (lower.contains("unknown") || lower.contains("unsupported") || lower.contains("invalid") || lower.contains("not allowed"))
    }

    private fun extractOpenAiText(raw: Any?): String {
        return when (raw) {
            is String -> raw
            is JSONArray -> {
                buildString {
                    for (i in 0 until raw.length()) {
                        val obj = raw.optJSONObject(i) ?: continue
                        val text = obj.optString("text", "")
                        if (text.isNotEmpty()) append(text)
                    }
                }
            }
            else -> ""
        }
    }

    private fun splitThinkTags(raw: String): Pair<String, String> {
        val startTag = "<think>"
        val endTag = "</think>"
        val startIdx = raw.indexOf(startTag)
        val endIdx = raw.indexOf(endTag)
        if (startIdx >= 0 && endIdx > startIdx) {
            val thinking = raw.substring(startIdx + startTag.length, endIdx).trim()
            val cleaned = (raw.substring(0, startIdx) + raw.substring(endIdx + endTag.length)).trim()
            return cleaned to thinking
        }
        return raw.trim() to ""
    }

    private fun extractApiError(code: Int, body: String): String {
        val parsed = try {
            val json = JSONObject(body)
            json.optJSONObject("error")?.optString("message").orEmpty()
                .ifBlank { json.optString("message", "") }
        } catch (_: Exception) {
            ""
        }
        val detail = parsed.ifBlank { body.trim().take(200) }
        return if (detail.isBlank()) "HTTP $code 请求失败" else "HTTP $code: $detail"
    }

    companion object {
        fun resolveEndpointUrl(baseUrl: String, format: AiApiFormat, modelName: String): String {
            val trimmed = baseUrl.trim().trimEnd('/')
            if (trimmed.isEmpty()) return ""
            return when (format) {
                AiApiFormat.OPENAI_COMPAT -> {
                    when {
                        trimmed.endsWith("/chat/completions") -> trimmed
                        Regex(".*/v\\d+([a-z0-9]*)?$").matches(trimmed) ||
                            trimmed.endsWith("/openai") -> "$trimmed/chat/completions"
                        else -> "$trimmed/v1/chat/completions"
                    }
                }
                AiApiFormat.GEMINI -> {
                    val cleanModel = modelName.trim().removePrefix("models/")
                    when {
                        trimmed.contains(":generateContent") -> trimmed
                        trimmed.endsWith("/models") -> "$trimmed/$cleanModel:generateContent"
                        trimmed.endsWith("/v1beta") || trimmed.endsWith("/v1") ->
                            "$trimmed/models/$cleanModel:generateContent"
                        else -> "$trimmed/v1beta/models/$cleanModel:generateContent"
                    }
                }
                AiApiFormat.ANTHROPIC -> {
                    when {
                        trimmed.endsWith("/messages") -> trimmed
                        Regex(".*/v\\d+$").matches(trimmed) -> "$trimmed/messages"
                        else -> "$trimmed/v1/messages"
                    }
                }
            }
        }
    }
}
