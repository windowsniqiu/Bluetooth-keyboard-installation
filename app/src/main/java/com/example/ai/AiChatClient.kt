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

data class ModelProbeResult(
    val modelName: String,
    val isTesting: Boolean = false,
    val available: Boolean? = null,
    val latencyMs: Long? = null,
    val message: String = ""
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
        thinkingLevel: AiThinkingLevel,
        mcpTools: JSONArray? = null,
        onToolCall: (suspend (String, JSONObject) -> JSONObject)? = null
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
        val hasTools = mcpTools != null && mcpTools.length() > 0 && onToolCall != null
        try {
            val result = when (format) {
                AiApiFormat.OPENAI_COMPAT -> callOpenAiCompat(
                    url = cleanUrl,
                    profile = profile,
                    history = history,
                    userPrompt = userPrompt,
                    thinkingLevel = thinkingLevel,
                    includeThinkingParam = thinkingLevel != AiThinkingLevel.OFF,
                    includeNativeTools = hasTools,
                    mcpTools = mcpTools,
                    onToolCall = onToolCall
                )
                AiApiFormat.GEMINI -> callGemini(
                    url = cleanUrl,
                    profile = profile,
                    history = history,
                    userPrompt = userPrompt,
                    thinkingLevel = thinkingLevel,
                    includeThinkingConfig = true,
                    includeNativeTools = hasTools,
                    mcpTools = mcpTools,
                    onToolCall = onToolCall
                )
                AiApiFormat.ANTHROPIC -> callAnthropic(
                    url = cleanUrl,
                    profile = profile,
                    history = history,
                    userPrompt = userPrompt,
                    thinkingLevel = thinkingLevel,
                    includeThinkingParam = thinkingLevel != AiThinkingLevel.OFF,
                    includeNativeTools = hasTools,
                    mcpTools = mcpTools,
                    onToolCall = onToolCall
                )
            }
            Result.success(result)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun testConnection(profile: AiApiProfileEntity): Result<String> {
        val probe = probeModel(profile, profile.modelName)
        return if (probe.available == true) {
            val latencyText = probe.latencyMs?.let { "${it}ms" } ?: ""
            val suffix = if (probe.message.isNotBlank()) "：${probe.message}" else ""
            Result.success("可用 ($latencyText)$suffix")
        } else {
            Result.failure(IOException(probe.message.ifBlank { "连接失败" }))
        }
    }

    suspend fun probeModel(
        profile: AiApiProfileEntity,
        modelName: String = profile.modelName
    ): ModelProbeResult {
        val targetModel = modelName.trim()
        if (targetModel.isEmpty()) {
            return ModelProbeResult(
                modelName = targetModel,
                isTesting = false,
                available = false,
                latencyMs = null,
                message = "模型名称为空"
            )
        }
        val startNs = System.nanoTime()
        val result = sendChat(
            profile = profile.copy(modelName = targetModel),
            history = emptyList(),
            userPrompt = "Reply with OK only.",
            thinkingLevel = AiThinkingLevel.OFF
        )
        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
        return result.fold(
            onSuccess = { completion ->
                ModelProbeResult(
                    modelName = targetModel,
                    isTesting = false,
                    available = true,
                    latencyMs = elapsedMs,
                    message = completion.content.trim().take(48)
                )
            },
            onFailure = { err ->
                ModelProbeResult(
                    modelName = targetModel,
                    isTesting = false,
                    available = false,
                    latencyMs = elapsedMs,
                    message = err.message ?: "不可用"
                )
            }
        )
    }

    suspend fun fetchModels(
        baseUrl: String,
        format: AiApiFormat,
        apiKey: String
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        val cleanUrl = resolveModelsUrl(baseUrl, format)
        if (!cleanUrl.startsWith("https://", ignoreCase = true) && !cleanUrl.startsWith("http://", ignoreCase = true)) {
            return@withContext Result.failure(IllegalArgumentException("API 地址必须以 https:// 或 http:// 开头"))
        }

        try {
            val requestBuilder = Request.Builder().url(cleanUrl).get()
            val trimmedKey = apiKey.trim()
            when (format) {
                AiApiFormat.OPENAI_COMPAT -> {
                    if (trimmedKey.isNotEmpty()) {
                        requestBuilder.header("Authorization", "Bearer $trimmedKey")
                    }
                }
                AiApiFormat.GEMINI -> {
                    if (trimmedKey.isNotEmpty()) {
                        requestBuilder.header("x-goog-api-key", trimmedKey)
                    }
                }
                AiApiFormat.ANTHROPIC -> {
                    requestBuilder.header("anthropic-version", "2023-06-01")
                    if (trimmedKey.isNotEmpty()) {
                        requestBuilder.header("x-api-key", trimmedKey)
                    }
                }
            }

            val (code, body) = executeRequest(requestBuilder.build())
            if (code !in 200..299) {
                throw IOException(extractApiError(code, body))
            }

            val models = parseModelsResponse(body, format)
            if (models.isEmpty()) {
                throw IOException("未从接口获取到可用模型")
            }
            Result.success(models)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseModelsResponse(body: String, format: AiApiFormat): List<String> {
        val root = JSONObject(body)
        val result = linkedSetOf<String>()

        when (format) {
            AiApiFormat.GEMINI -> {
                val modelsArray = root.optJSONArray("models")
                if (modelsArray != null) {
                    val fallback = mutableListOf<String>()
                    for (i in 0 until modelsArray.length()) {
                        val obj = modelsArray.optJSONObject(i) ?: continue
                        val rawName = obj.optString("name", "").removePrefix("models/").trim()
                        if (rawName.isEmpty()) continue
                        fallback.add(rawName)
                        val methods = obj.optJSONArray("supportedGenerationMethods")
                        if (methods == null || methods.length() == 0) {
                            result.add(rawName)
                        } else {
                            var supportsChat = false
                            for (j in 0 until methods.length()) {
                                if (methods.optString(j) == "generateContent") {
                                    supportsChat = true
                                    break
                                }
                            }
                            if (supportsChat) {
                                result.add(rawName)
                            }
                        }
                    }
                    if (result.isEmpty()) {
                        result.addAll(fallback)
                    }
                }
            }
            AiApiFormat.OPENAI_COMPAT, AiApiFormat.ANTHROPIC -> {
                val dataArray = root.optJSONArray("data")
                if (dataArray != null) {
                    for (i in 0 until dataArray.length()) {
                        when (val entry = dataArray.opt(i)) {
                            is JSONObject -> {
                                val id = entry.optString("id", "").ifBlank {
                                    entry.optString("name", "")
                                }.trim()
                                if (id.isNotEmpty()) result.add(id)
                            }
                            is String -> {
                                val id = entry.trim()
                                if (id.isNotEmpty()) result.add(id)
                            }
                        }
                    }
                }
                val modelsArray = root.optJSONArray("models")
                if (result.isEmpty() && modelsArray != null) {
                    for (i in 0 until modelsArray.length()) {
                        when (val entry = modelsArray.opt(i)) {
                            is JSONObject -> {
                                val id = entry.optString("id", "").ifBlank {
                                    entry.optString("name", "").ifBlank {
                                        entry.optString("model", "")
                                    }
                                }.trim()
                                if (id.isNotEmpty()) result.add(id)
                            }
                            is String -> {
                                val id = entry.trim()
                                if (id.isNotEmpty()) result.add(id)
                            }
                        }
                    }
                }
            }
        }
        return result.toList()
    }

    private suspend fun callOpenAiCompat(
        url: String,
        profile: AiApiProfileEntity,
        history: List<AiChatMessageEntity>,
        userPrompt: String,
        thinkingLevel: AiThinkingLevel,
        includeThinkingParam: Boolean,
        includeNativeTools: Boolean,
        mcpTools: JSONArray?,
        onToolCall: (suspend (String, JSONObject) -> JSONObject)?
    ): AiCompletionResult {
        val mcpEnabled = mcpTools != null && mcpTools.length() > 0 && onToolCall != null
        val messagesArray = JSONArray()
        val sysPrompt = buildEffectiveSystemPrompt(
            baseSystemPrompt = profile.systemPrompt,
            thinkingLevel = thinkingLevel,
            nativeThinkingIncluded = includeThinkingParam,
            mcpTools = if (mcpEnabled) mcpTools else null,
            usePromptToolFallback = mcpEnabled && !includeNativeTools
        )
        if (sysPrompt.isNotBlank()) {
            messagesArray.put(JSONObject().put("role", "system").put("content", sysPrompt))
        }
        history.filter { !it.isError && it.content.isNotBlank() }.takeLast(24).forEach { msg ->
            messagesArray.put(JSONObject().put("role", msg.role).put("content", msg.content))
        }
        messagesArray.put(JSONObject().put("role", "user").put("content", userPrompt))

        val nativeTools = if (mcpEnabled && includeNativeTools) toOpenAiTools(mcpTools) else null
        val traceSections = mutableListOf<String>()
        var lastAnswerText = ""

        for (round in 0 until MAX_TOOL_ROUNDS) {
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
                if (nativeTools != null && nativeTools.length() > 0) {
                    put("tools", nativeTools)
                    put("tool_choice", "auto")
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
            if (code in 400..499 && round == 0) {
                if (includeThinkingParam && thinkingLevel != AiThinkingLevel.OFF && isThinkingParamRejected(body)) {
                    return callOpenAiCompat(
                        url = url,
                        profile = profile,
                        history = history,
                        userPrompt = userPrompt,
                        thinkingLevel = thinkingLevel,
                        includeThinkingParam = false,
                        includeNativeTools = includeNativeTools,
                        mcpTools = mcpTools,
                        onToolCall = onToolCall
                    )
                }
                if (includeNativeTools && nativeTools != null && isToolsParamRejected(body)) {
                    return callOpenAiCompat(
                        url = url,
                        profile = profile,
                        history = history,
                        userPrompt = userPrompt,
                        thinkingLevel = thinkingLevel,
                        includeThinkingParam = includeThinkingParam,
                        includeNativeTools = false,
                        mcpTools = mcpTools,
                        onToolCall = onToolCall
                    )
                }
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

            val (rawText, arrayThinking) = extractOpenAiTextAndThinking(msgObj.opt("content"))
            val explicitReasoning = listOf(
                msgObj.optString("reasoning_content", ""),
                msgObj.optString("reasoning", ""),
                msgObj.optString("thinking", ""),
                arrayThinking
            ).filter { it.isNotBlank() }.joinToString("\n\n").trim()

            val (cleanedText, tagThinking) = splitThinkTags(rawText)
            if (explicitReasoning.isNotBlank()) traceSections.add(explicitReasoning)
            if (tagThinking.isNotBlank()) traceSections.add(tagThinking)
            if (cleanedText.isNotBlank()) lastAnswerText = cleanedText

            val toolCalls = collectOpenAiToolCalls(msgObj)
            if (toolCalls.isNotEmpty() && onToolCall != null) {
                val assistantEntry = JSONObject().apply {
                    put("role", "assistant")
                    if (rawText.isNotEmpty()) {
                        put("content", rawText)
                    } else {
                        put("content", JSONObject.NULL)
                    }
                    if (msgObj.has("reasoning_content") && msgObj.optString("reasoning_content").isNotBlank()) {
                        put("reasoning_content", msgObj.optString("reasoning_content"))
                    }
                    val callsJson = JSONArray()
                    toolCalls.forEach { callsJson.put(it.rawObject) }
                    put("tool_calls", callsJson)
                }
                messagesArray.put(assistantEntry)

                for (call in toolCalls) {
                    val toolResult = onToolCall(call.name, call.arguments)
                    val resultText = extractMcpToolText(toolResult)
                    traceSections.add(formatMcpTrace(call.name, call.arguments, resultText))
                    messagesArray.put(
                        JSONObject().apply {
                            put("role", "tool")
                            put("tool_call_id", call.id)
                            put("name", call.name)
                            put("content", resultText)
                        }
                    )
                }
                continue
            }

            val promptCalls = if (mcpEnabled && !includeNativeTools) extractPromptMcpCalls(cleanedText) else emptyList()
            if (promptCalls.isNotEmpty() && onToolCall != null) {
                messagesArray.put(JSONObject().put("role", "assistant").put("content", rawText))
                val feedback = StringBuilder()
                for ((name, args) in promptCalls) {
                    val toolResult = onToolCall(name, args)
                    val resultText = extractMcpToolText(toolResult)
                    traceSections.add(formatMcpTrace(name, args, resultText))
                    feedback.append("工具 ").append(name).append(" 执行结果：\n").append(resultText).append("\n\n")
                }
                messagesArray.put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", "以下是 MCP 工具执行结果：\n\n$feedback\n如还需继续调用其他工具请继续输出 <mcp_call>，否则请直接用中文向用户总结结果。")
                )
                continue
            }

            val strippedFinal = stripPromptMcpTags(cleanedText).ifBlank { rawText.trim() }
            return AiCompletionResult(
                content = strippedFinal.ifBlank { if (traceSections.isNotEmpty()) "已完成 MCP 工具操作。" else "" },
                thinkingContent = traceSections.filter { it.isNotBlank() }.joinToString("\n\n")
            )
        }

        return AiCompletionResult(
            content = stripPromptMcpTags(lastAnswerText).ifBlank { "已完成 MCP 工具操作。" },
            thinkingContent = traceSections.filter { it.isNotBlank() }.joinToString("\n\n")
        )
    }

    private suspend fun callGemini(
        url: String,
        profile: AiApiProfileEntity,
        history: List<AiChatMessageEntity>,
        userPrompt: String,
        thinkingLevel: AiThinkingLevel,
        includeThinkingConfig: Boolean,
        includeNativeTools: Boolean,
        mcpTools: JSONArray?,
        onToolCall: (suspend (String, JSONObject) -> JSONObject)?
    ): AiCompletionResult {
        val mcpEnabled = mcpTools != null && mcpTools.length() > 0 && onToolCall != null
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

        val sysPrompt = buildEffectiveSystemPrompt(
            baseSystemPrompt = profile.systemPrompt,
            thinkingLevel = thinkingLevel,
            nativeThinkingIncluded = includeThinkingConfig,
            mcpTools = if (mcpEnabled) mcpTools else null,
            usePromptToolFallback = mcpEnabled && !includeNativeTools
        )
        val nativeTools = if (mcpEnabled && includeNativeTools) toGeminiTools(mcpTools) else null
        val traceSections = mutableListOf<String>()
        var lastAnswerText = ""

        for (round in 0 until MAX_TOOL_ROUNDS) {
            val payload = JSONObject().apply {
                put("contents", contentsArray)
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
                if (nativeTools != null) {
                    put("tools", nativeTools)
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
            if (code in 400..499 && round == 0) {
                if (includeThinkingConfig && isThinkingParamRejected(body)) {
                    return callGemini(
                        url = url,
                        profile = profile,
                        history = history,
                        userPrompt = userPrompt,
                        thinkingLevel = thinkingLevel,
                        includeThinkingConfig = false,
                        includeNativeTools = includeNativeTools,
                        mcpTools = mcpTools,
                        onToolCall = onToolCall
                    )
                }
                if (includeNativeTools && nativeTools != null && isToolsParamRejected(body)) {
                    return callGemini(
                        url = url,
                        profile = profile,
                        history = history,
                        userPrompt = userPrompt,
                        thinkingLevel = thinkingLevel,
                        includeThinkingConfig = includeThinkingConfig,
                        includeNativeTools = false,
                        mcpTools = mcpTools,
                        onToolCall = onToolCall
                    )
                }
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
            val functionCalls = mutableListOf<Pair<String, JSONObject>>()

            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                val fc = part.optJSONObject("functionCall")
                if (fc != null) {
                    val fnName = fc.optString("name", "")
                    val fnArgs = fc.optJSONObject("args") ?: JSONObject()
                    if (fnName.isNotBlank()) {
                        functionCalls.add(fnName to fnArgs)
                    }
                }
                val text = part.optString("text", "")
                if (text.isEmpty()) continue
                if (part.optBoolean("thought", false)) {
                    if (thinkingBuilder.isNotEmpty()) thinkingBuilder.append("\n")
                    thinkingBuilder.append(text)
                } else {
                    answerBuilder.append(text)
                }
            }

            val (cleanedText, tagThinking) = splitThinkTags(answerBuilder.toString())
            val roundThinking = thinkingBuilder.toString().trim()
            if (roundThinking.isNotBlank()) traceSections.add(roundThinking)
            if (tagThinking.isNotBlank()) traceSections.add(tagThinking)
            if (cleanedText.isNotBlank()) lastAnswerText = cleanedText

            if (functionCalls.isNotEmpty() && onToolCall != null) {
                contentsArray.put(
                    JSONObject()
                        .put("role", "model")
                        .put("parts", parts)
                )
                val responseParts = JSONArray()
                for ((fnName, fnArgs) in functionCalls) {
                    val toolResult = onToolCall(fnName, fnArgs)
                    val resultText = extractMcpToolText(toolResult)
                    val isErr = toolResult.optBoolean("isError", false)
                    traceSections.add(formatMcpTrace(fnName, fnArgs, resultText))
                    val payloadObj = JSONObject().apply {
                        if (isErr) put("error", resultText) else put("result", resultText)
                    }
                    responseParts.put(
                        JSONObject().put(
                            "functionResponse",
                            JSONObject()
                                .put("name", fnName)
                                .put("response", payloadObj)
                        )
                    )
                }
                contentsArray.put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", responseParts)
                )
                continue
            }

            val promptCalls = if (mcpEnabled && !includeNativeTools) extractPromptMcpCalls(cleanedText) else emptyList()
            if (promptCalls.isNotEmpty() && onToolCall != null) {
                contentsArray.put(
                    JSONObject()
                        .put("role", "model")
                        .put("parts", JSONArray().put(JSONObject().put("text", answerBuilder.toString())))
                )
                val feedback = StringBuilder()
                for ((name, args) in promptCalls) {
                    val toolResult = onToolCall(name, args)
                    val resultText = extractMcpToolText(toolResult)
                    traceSections.add(formatMcpTrace(name, args, resultText))
                    feedback.append("工具 ").append(name).append(" 执行结果：\n").append(resultText).append("\n\n")
                }
                contentsArray.put(
                    JSONObject()
                        .put("role", "user")
                        .put(
                            "parts",
                            JSONArray().put(
                                JSONObject().put(
                                    "text",
                                    "以下是 MCP 工具执行结果：\n\n$feedback\n如还需继续调用其他工具请继续输出 <mcp_call>，否则请直接用中文向用户总结结果。"
                                )
                            )
                        )
                )
                continue
            }

            val strippedFinal = stripPromptMcpTags(cleanedText).ifBlank { answerBuilder.toString().trim() }
            return AiCompletionResult(
                content = strippedFinal.ifBlank { if (traceSections.isNotEmpty()) "已完成 MCP 工具操作。" else "" },
                thinkingContent = traceSections.filter { it.isNotBlank() }.joinToString("\n\n")
            )
        }

        return AiCompletionResult(
            content = stripPromptMcpTags(lastAnswerText).ifBlank { "已完成 MCP 工具操作。" },
            thinkingContent = traceSections.filter { it.isNotBlank() }.joinToString("\n\n")
        )
    }

    private suspend fun callAnthropic(
        url: String,
        profile: AiApiProfileEntity,
        history: List<AiChatMessageEntity>,
        userPrompt: String,
        thinkingLevel: AiThinkingLevel,
        includeThinkingParam: Boolean,
        includeNativeTools: Boolean,
        mcpTools: JSONArray?,
        onToolCall: (suspend (String, JSONObject) -> JSONObject)?
    ): AiCompletionResult {
        val mcpEnabled = mcpTools != null && mcpTools.length() > 0 && onToolCall != null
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
        val sysPrompt = buildEffectiveSystemPrompt(
            baseSystemPrompt = profile.systemPrompt,
            thinkingLevel = thinkingLevel,
            nativeThinkingIncluded = includeThinkingParam,
            mcpTools = if (mcpEnabled) mcpTools else null,
            usePromptToolFallback = mcpEnabled && !includeNativeTools
        )
        val nativeTools = if (mcpEnabled && includeNativeTools) toAnthropicTools(mcpTools) else null
        val traceSections = mutableListOf<String>()
        var lastAnswerText = ""

        for (round in 0 until MAX_TOOL_ROUNDS) {
            val payload = JSONObject().apply {
                put("model", profile.modelName.trim())
                put("messages", messagesArray)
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
                if (nativeTools != null && nativeTools.length() > 0) {
                    put("tools", nativeTools)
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
            if (code in 400..499 && round == 0) {
                if (includeThinkingParam && budgetTokens > 0 && isThinkingParamRejected(body)) {
                    return callAnthropic(
                        url = url,
                        profile = profile,
                        history = history,
                        userPrompt = userPrompt,
                        thinkingLevel = thinkingLevel,
                        includeThinkingParam = false,
                        includeNativeTools = includeNativeTools,
                        mcpTools = mcpTools,
                        onToolCall = onToolCall
                    )
                }
                if (includeNativeTools && nativeTools != null && isToolsParamRejected(body)) {
                    return callAnthropic(
                        url = url,
                        profile = profile,
                        history = history,
                        userPrompt = userPrompt,
                        thinkingLevel = thinkingLevel,
                        includeThinkingParam = includeThinkingParam,
                        includeNativeTools = false,
                        mcpTools = mcpTools,
                        onToolCall = onToolCall
                    )
                }
            }
            if (code !in 200..299) {
                throw IOException(extractApiError(code, body))
            }

            val root = JSONObject(body)
            val contentArray = root.optJSONArray("content")
                ?: throw IOException("Claude 响应缺少 content 字段")

            val thinkingBuilder = StringBuilder()
            val answerBuilder = StringBuilder()
            val toolUses = mutableListOf<Triple<String, String, JSONObject>>()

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
                    "tool_use" -> {
                        val id = block.optString("id", "tool_${round}_$i")
                        val name = block.optString("name", "")
                        val input = block.optJSONObject("input") ?: JSONObject()
                        if (name.isNotBlank()) {
                            toolUses.add(Triple(id, name, input))
                        }
                    }
                }
            }

            val (cleanedText, tagThinking) = splitThinkTags(answerBuilder.toString())
            val roundThinking = thinkingBuilder.toString().trim()
            if (roundThinking.isNotBlank()) traceSections.add(roundThinking)
            if (tagThinking.isNotBlank()) traceSections.add(tagThinking)
            if (cleanedText.isNotBlank()) lastAnswerText = cleanedText

            if (toolUses.isNotEmpty() && onToolCall != null) {
                messagesArray.put(
                    JSONObject()
                        .put("role", "assistant")
                        .put("content", contentArray)
                )
                val toolResults = JSONArray()
                for ((id, name, input) in toolUses) {
                    val toolResult = onToolCall(name, input)
                    val resultText = extractMcpToolText(toolResult)
                    val isErr = toolResult.optBoolean("isError", false)
                    traceSections.add(formatMcpTrace(name, input, resultText))
                    toolResults.put(
                        JSONObject().apply {
                            put("type", "tool_result")
                            put("tool_use_id", id)
                            put("content", resultText)
                            if (isErr) put("is_error", true)
                        }
                    )
                }
                messagesArray.put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", toolResults)
                )
                continue
            }

            val promptCalls = if (mcpEnabled && !includeNativeTools) extractPromptMcpCalls(cleanedText) else emptyList()
            if (promptCalls.isNotEmpty() && onToolCall != null) {
                messagesArray.put(JSONObject().put("role", "assistant").put("content", answerBuilder.toString()))
                val feedback = StringBuilder()
                for ((name, args) in promptCalls) {
                    val toolResult = onToolCall(name, args)
                    val resultText = extractMcpToolText(toolResult)
                    traceSections.add(formatMcpTrace(name, args, resultText))
                    feedback.append("工具 ").append(name).append(" 执行结果：\n").append(resultText).append("\n\n")
                }
                messagesArray.put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", "以下是 MCP 工具执行结果：\n\n$feedback\n如还需继续调用其他工具请继续输出 <mcp_call>，否则请直接用中文向用户总结结果。")
                )
                continue
            }

            val strippedFinal = stripPromptMcpTags(cleanedText).ifBlank { answerBuilder.toString().trim() }
            return AiCompletionResult(
                content = strippedFinal.ifBlank { if (traceSections.isNotEmpty()) "已完成 MCP 工具操作。" else "" },
                thinkingContent = traceSections.filter { it.isNotBlank() }.joinToString("\n\n")
            )
        }

        return AiCompletionResult(
            content = stripPromptMcpTags(lastAnswerText).ifBlank { "已完成 MCP 工具操作。" },
            thinkingContent = traceSections.filter { it.isNotBlank() }.joinToString("\n\n")
        )
    }

    private data class ParsedOpenAiToolCall(
        val id: String,
        val name: String,
        val arguments: JSONObject,
        val rawObject: JSONObject
    )

    private fun collectOpenAiToolCalls(msgObj: JSONObject): List<ParsedOpenAiToolCall> {
        val result = mutableListOf<ParsedOpenAiToolCall>()
        val toolCalls = msgObj.optJSONArray("tool_calls")
        if (toolCalls != null) {
            for (i in 0 until toolCalls.length()) {
                val tc = toolCalls.optJSONObject(i) ?: continue
                val fn = tc.optJSONObject("function") ?: continue
                val name = fn.optString("name", "").trim()
                if (name.isEmpty()) continue
                val id = tc.optString("id", "").ifBlank { "call_$i" }
                val rawArgs = fn.opt("arguments")
                val argsObj = when (rawArgs) {
                    is JSONObject -> rawArgs
                    is String -> parseJsonObjectSafe(rawArgs)
                    null -> JSONObject()
                    else -> JSONObject()
                }
                result.add(ParsedOpenAiToolCall(id = id, name = name, arguments = argsObj, rawObject = tc))
            }
        }
        val legacyFn = msgObj.optJSONObject("function_call")
        if (result.isEmpty() && legacyFn != null) {
            val name = legacyFn.optString("name", "").trim()
            if (name.isNotEmpty()) {
                val argsObj = parseJsonObjectSafe(legacyFn.optString("arguments", "{}"))
                val wrapped = JSONObject().apply {
                    put("id", "call_legacy_0")
                    put("type", "function")
                    put("function", legacyFn)
                }
                result.add(ParsedOpenAiToolCall(id = "call_legacy_0", name = name, arguments = argsObj, rawObject = wrapped))
            }
        }
        return result
    }

    private fun toOpenAiTools(mcpTools: JSONArray): JSONArray {
        val out = JSONArray()
        for (i in 0 until mcpTools.length()) {
            val t = mcpTools.optJSONObject(i) ?: continue
            val name = t.optString("name", "").trim()
            if (name.isEmpty()) continue
            val schema = t.optJSONObject("inputSchema") ?: JSONObject().put("type", "object").put("properties", JSONObject())
            out.put(
                JSONObject().apply {
                    put("type", "function")
                    put(
                        "function",
                        JSONObject().apply {
                            put("name", name)
                            put("description", t.optString("description", ""))
                            put("parameters", schema)
                        }
                    )
                }
            )
        }
        return out
    }

    private fun toGeminiTools(mcpTools: JSONArray): JSONArray {
        val declarations = JSONArray()
        for (i in 0 until mcpTools.length()) {
            val t = mcpTools.optJSONObject(i) ?: continue
            val name = t.optString("name", "").trim()
            if (name.isEmpty()) continue
            val schema = t.optJSONObject("inputSchema")
            val props = schema?.optJSONObject("properties")
            val decl = JSONObject().apply {
                put("name", name)
                put("description", t.optString("description", ""))
                if (schema != null && props != null && props.length() > 0) {
                    put("parameters", sanitizeGeminiSchema(schema))
                }
            }
            declarations.put(decl)
        }
        return JSONArray().put(JSONObject().put("functionDeclarations", declarations))
    }

    private fun sanitizeGeminiSchema(obj: JSONObject): JSONObject {
        val copy = JSONObject()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = obj.opt(key)
            when (value) {
                is JSONObject -> copy.put(key, sanitizeGeminiSchema(value))
                is JSONArray -> {
                    val arr = JSONArray()
                    for (i in 0 until value.length()) {
                        val item = value.opt(i)
                        arr.put(if (item is JSONObject) sanitizeGeminiSchema(item) else item)
                    }
                    copy.put(key, arr)
                }
                null -> Unit
                else -> copy.put(key, value)
            }
        }
        return copy
    }

    private fun toAnthropicTools(mcpTools: JSONArray): JSONArray {
        val out = JSONArray()
        for (i in 0 until mcpTools.length()) {
            val t = mcpTools.optJSONObject(i) ?: continue
            val name = t.optString("name", "").trim()
            if (name.isEmpty()) continue
            val schema = t.optJSONObject("inputSchema") ?: JSONObject().put("type", "object").put("properties", JSONObject())
            out.put(
                JSONObject().apply {
                    put("name", name)
                    put("description", t.optString("description", ""))
                    put("input_schema", schema)
                }
            )
        }
        return out
    }

    private fun extractMcpToolText(toolResult: JSONObject): String {
        val contentArr = toolResult.optJSONArray("content")
        val text = if (contentArr != null) {
            buildString {
                for (i in 0 until contentArr.length()) {
                    val obj = contentArr.optJSONObject(i) ?: continue
                    val partText = obj.optString("text", "")
                    if (partText.isNotEmpty()) {
                        if (isNotEmpty()) append("\n")
                        append(partText)
                    }
                }
            }
        } else {
            toolResult.toString()
        }
        return text.ifBlank { toolResult.toString() }
    }

    private fun formatMcpTrace(name: String, args: JSONObject, resultText: String): String {
        val argsStr = if (args.length() == 0) "{}" else args.toString()
        val trimmedResult = resultText.trim()
        val displayResult = if (trimmedResult.length > 600) {
            trimmedResult.take(600) + "\n..."
        } else {
            trimmedResult
        }
        return "[MCP 调用] $name($argsStr)\n[MCP 返回] $displayResult"
    }

    private fun extractPromptMcpCalls(text: String): List<Pair<String, JSONObject>> {
        val regex = Regex("<mcp_call>\\s*(\\{.*?\\})\\s*</mcp_call>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val matches = regex.findAll(text)
        val out = mutableListOf<Pair<String, JSONObject>>()
        for (m in matches) {
            val json = parseJsonObjectSafe(m.groupValues[1])
            val name = json.optString("name", "").trim()
            if (name.isNotEmpty()) {
                val args = json.optJSONObject("arguments") ?: JSONObject()
                out.add(name to args)
            }
        }
        return out
    }

    private fun stripPromptMcpTags(text: String): String {
        val regex = Regex("<mcp_call>\\s*\\{.*?\\}\\s*</mcp_call>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        return regex.replace(text, "").trim()
    }

    private fun parseJsonObjectSafe(raw: String): JSONObject {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return JSONObject()
        return try {
            JSONObject(trimmed)
        } catch (_: Exception) {
            JSONObject()
        }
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
        nativeThinkingIncluded: Boolean,
        mcpTools: JSONArray?,
        usePromptToolFallback: Boolean
    ): String {
        val parts = mutableListOf<String>()
        val base = baseSystemPrompt.trim()
        if (base.isNotEmpty()) {
            parts.add(base)
        }
        if (mcpTools != null && mcpTools.length() > 0) {
            val baseMcpPrompt = buildString {
                append("你已接入 BlueDeck 蓝牙键鼠与脚本应用的本地 MCP 控制工具，可直接查询连接状态、读写与运行自动化脚本、管理快捷键与自定义手柄按键，并向已连接的电脑发送键盘按键或输入文本。")
                append("当用户要求查看状态、创建/修改/运行脚本、新建快捷键或发送按键操作时，请优先调用对应的 MCP 工具完成，再向用户反馈实际执行结果。")
                if (usePromptToolFallback) {
                    append("\n当前模型未开启原生函数调用，如需调用工具，请输出 <mcp_call>{\"name\":\"工具名\",\"arguments\":{...}}</mcp_call>。\n可用工具列表：\n")
                    for (i in 0 until mcpTools.length()) {
                        val t = mcpTools.optJSONObject(i) ?: continue
                        append("- ").append(t.optString("name")).append("：").append(t.optString("description"))
                        val schema = t.optJSONObject("inputSchema")?.optJSONObject("properties")
                        if (schema != null && schema.length() > 0) {
                            append(" 参数=").append(schema.keys().asSequence().joinToString(", "))
                        }
                        append("\n")
                    }
                }
            }
            parts.add(baseMcpPrompt.trim())
        }
        if (!nativeThinkingIncluded && thinkingLevel != AiThinkingLevel.OFF) {
            val hint = when (thinkingLevel) {
                AiThinkingLevel.LOW -> "请保持简洁快速的思考并给出清晰回答。"
                AiThinkingLevel.MEDIUM -> "请在回答前进行有条理的分析思考，再给出准确结论。"
                AiThinkingLevel.HIGH -> "请进行深入、全面、分步骤的推理分析，验证关键细节后再给出高质量回答。"
                AiThinkingLevel.OFF -> ""
            }
            if (hint.isNotEmpty()) parts.add(hint)
        }
        return parts.joinToString("\n\n")
    }

    private fun isThinkingParamRejected(body: String): Boolean {
        val lower = body.lowercase()
        return lower.contains("reasoning_effort") ||
            lower.contains("thinkingconfig") ||
            lower.contains("thinking_budget") ||
            lower.contains("thinkingbudget") ||
            lower.contains("includethoughts") ||
            (lower.contains("thinking") && (lower.contains("unknown") || lower.contains("unsupported") || lower.contains("invalid") || lower.contains("not allowed")))
    }

    private fun isToolsParamRejected(body: String): Boolean {
        val lower = body.lowercase()
        return (lower.contains("tools") || lower.contains("tool_choice") || lower.contains("function")) &&
            (lower.contains("unknown") || lower.contains("unsupported") || lower.contains("not support") || lower.contains("invalid") || lower.contains("unrecognized"))
    }

    private fun extractOpenAiTextAndThinking(raw: Any?): Pair<String, String> {
        return when (raw) {
            is String -> raw to ""
            is JSONArray -> {
                val textBuilder = StringBuilder()
                val thinkBuilder = StringBuilder()
                for (i in 0 until raw.length()) {
                    val obj = raw.optJSONObject(i) ?: continue
                    val partType = obj.optString("type", "").lowercase()
                    if (partType == "thinking" || partType == "reasoning") {
                        val t = obj.optString("thinking", "").ifBlank {
                            obj.optString("reasoning", "").ifBlank { obj.optString("text", "") }
                        }
                        if (t.isNotBlank()) {
                            if (thinkBuilder.isNotEmpty()) thinkBuilder.append("\n")
                            thinkBuilder.append(t)
                        }
                    } else {
                        val text = obj.optString("text", "")
                        if (text.isNotEmpty()) textBuilder.append(text)
                    }
                }
                textBuilder.toString() to thinkBuilder.toString().trim()
            }
            else -> "" to ""
        }
    }

    private fun splitThinkTags(raw: String): Pair<String, String> {
        val regex = Regex("<(?:think|thought)>(.*?)</(?:think|thought)>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val thoughts = mutableListOf<String>()
        val cleaned = regex.replace(raw) { match ->
            val inner = match.groupValues[1].trim()
            if (inner.isNotEmpty()) thoughts.add(inner)
            ""
        }.trim()
        return cleaned to thoughts.joinToString("\n\n")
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
        private const val MAX_TOOL_ROUNDS = 8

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

        fun resolveModelsUrl(baseUrl: String, format: AiApiFormat): String {
            val trimmed = baseUrl.trim().trimEnd('/')
            if (trimmed.isEmpty()) return ""
            return when (format) {
                AiApiFormat.OPENAI_COMPAT -> {
                    val base = trimmed.removeSuffix("/chat/completions").trimEnd('/')
                    when {
                        base.endsWith("/models") -> base
                        Regex(".*/v\\d+([a-z0-9]*)?$").matches(base) ||
                            base.endsWith("/openai") -> "$base/models"
                        else -> "$base/v1/models"
                    }
                }
                AiApiFormat.GEMINI -> {
                    val withoutGen = trimmed.replace(Regex("/models/[^/]+:generateContent$"), "")
                        .removeSuffix(":generateContent")
                        .trimEnd('/')
                    when {
                        withoutGen.endsWith("/models") -> withoutGen
                        withoutGen.endsWith("/v1beta") || withoutGen.endsWith("/v1") ->
                            "$withoutGen/models"
                        else -> "$withoutGen/v1beta/models"
                    }
                }
                AiApiFormat.ANTHROPIC -> {
                    val base = trimmed.removeSuffix("/messages").trimEnd('/')
                    when {
                        base.endsWith("/models") -> base
                        Regex(".*/v\\d+$").matches(base) -> "$base/models"
                        else -> "$base/v1/models"
                    }
                }
            }
        }

        fun decodeImportedModels(profile: AiApiProfileEntity): List<String> {
            val list = linkedSetOf<String>()
            try {
                val arr = JSONArray(profile.importedModelsJson)
                for (i in 0 until arr.length()) {
                    val m = arr.optString(i, "").trim()
                    if (m.isNotEmpty()) list.add(m)
                }
            } catch (_: Exception) {
            }
            val current = profile.modelName.trim()
            if (current.isNotEmpty()) {
                list.add(current)
            }
            return list.toList()
        }

        fun encodeImportedModels(models: List<String>, activeModel: String = ""): String {
            val set = linkedSetOf<String>()
            models.forEach { raw ->
                val clean = raw.trim()
                if (clean.isNotEmpty()) set.add(clean)
            }
            val active = activeModel.trim()
            if (active.isNotEmpty()) {
                set.add(active)
            }
            val arr = JSONArray()
            set.forEach { arr.put(it) }
            return arr.toString()
        }
    }
}
