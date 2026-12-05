package com.example.mcp

import com.example.data.CustomPadCodec
import com.example.data.MacroStepEntity
import com.example.data.MacroStepType
import com.example.data.PadOrientation
import com.example.hid.HidKeyCodes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class McpServerStatus(
    val isRunning: Boolean = false,
    val port: Int = 8765,
    val endpointUrls: List<String> = emptyList(),
    val activeSessions: Int = 0,
    val recentLogs: List<String> = emptyList(),
    val lastError: String? = null
)

interface McpActionBridge {
    suspend fun getStatusJson(): JSONObject
    suspend fun listScriptsJson(): JSONArray
    suspend fun getScriptJson(scriptId: Long): JSONObject?
    suspend fun saveScript(
        id: Long?,
        name: String,
        description: String,
        repeatCount: Int,
        defaultStepDelayMs: Int,
        steps: List<MacroStepEntity>
    ): Long
    suspend fun deleteScript(scriptId: Long): Boolean
    suspend fun runScript(scriptId: Long, startStepIndex: Int = 0): Boolean
    suspend fun pauseScript(): Boolean
    suspend fun resumeScript(): Boolean
    suspend fun stopScript()
    suspend fun listShortcutsJson(): JSONArray
    suspend fun saveShortcut(
        id: Long?,
        name: String,
        category: String,
        modifierMask: Int,
        hidKeyCode: Int,
        consumerCode: Int,
        colorTag: String
    ): Long
    suspend fun triggerShortcut(shortcutId: Long): Boolean
    suspend fun sendKeys(modifierMask: Int, hidKeyCode: Int, consumerCode: Int, holdMs: Long)
    suspend fun typeText(text: String, charDelayMs: Long)
    suspend fun releaseAllKeys()
    suspend fun listCustomPadsJson(): JSONArray
    suspend fun saveCustomPad(id: Long?, name: String, orientationMode: String, controlsJson: String): Long
}

class LocalMcpServer(
    private val bridge: McpActionBridge
) {
    private val _status = MutableStateFlow(McpServerStatus())
    val status: StateFlow<McpServerStatus> = _status.asStateFlow()

    private var scope: CoroutineScope? = null
    private var acceptJob: Job? = null
    private var serverSocket: ServerSocket? = null
    private val sseClients = ConcurrentHashMap<String, OutputStream>()
    private val timeFormatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    @Synchronized
    fun start(port: Int) {
        if (acceptJob?.isActive == true && _status.value.port == port) return
        stop()

        val serverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = serverScope

        acceptJob = serverScope.launch {
            try {
                val ss = ServerSocket()
                ss.reuseAddress = true
                ss.bind(InetSocketAddress("0.0.0.0", port))
                serverSocket = ss

                val urls = discoverLocalAddresses().map { ip -> "http://$ip:$port/mcp" }
                _status.update {
                    it.copy(
                        isRunning = true,
                        port = port,
                        endpointUrls = urls,
                        activeSessions = 0,
                        lastError = null
                    )
                }
                appendLog("MCP 服务启动，监听端口 $port")

                while (isActive && !ss.isClosed) {
                    val client = try {
                        ss.accept()
                    } catch (_: Exception) {
                        break
                    }
                    serverScope.launch {
                        handleConnection(client)
                    }
                }
            } catch (e: Exception) {
                val msg = e.message ?: "启动失败"
                appendLog("启动失败: $msg")
                _status.update {
                    it.copy(
                        isRunning = false,
                        endpointUrls = emptyList(),
                        lastError = msg
                    )
                }
            }
        }
    }

    @Synchronized
    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        serverSocket = null
        sseClients.values.forEach { stream ->
            try {
                stream.close()
            } catch (_: Exception) {
            }
        }
        sseClients.clear()
        scope?.cancel()
        scope = null
        _status.update {
            it.copy(
                isRunning = false,
                endpointUrls = emptyList(),
                activeSessions = 0
            )
        }
    }

    fun toolsCatalog(): JSONArray = buildToolsCatalog()

    suspend fun callToolForAi(name: String, args: JSONObject): JSONObject {
        appendLog("内置AI调用: $name")
        return executeTool(name, args)
    }

    private fun appendLog(entry: String) {
        val stamped = "[${timeFormatter.format(Date())}] $entry"
        _status.update { current ->
            current.copy(recentLogs = (listOf(stamped) + current.recentLogs).take(30))
        }
    }

    private suspend fun handleConnection(socket: Socket) {
        var keepOpenForSse = false
        try {
            socket.soTimeout = 15000
            val input = BufferedInputStream(socket.getInputStream())
            val output = socket.getOutputStream()

            val headerBytes = readUntilHeaderEnd(input) ?: return
            val headerText = headerBytes.toString(Charsets.ISO_8859_1)
            val lines = headerText.split("\r\n")
            val requestLine = lines.firstOrNull()?.trim().orEmpty()
            val parts = requestLine.split(" ")
            if (parts.size < 2) return

            val method = parts[0].uppercase(Locale.US)
            val rawTarget = parts[1]
            val path = rawTarget.substringBefore("?")
            val query = rawTarget.substringAfter("?", "")

            val headers = mutableMapOf<String, String>()
            for (i in 1 until lines.size) {
                val line = lines[i]
                val colon = line.indexOf(':')
                if (colon > 0) {
                    headers[line.substring(0, colon).trim().lowercase(Locale.US)] =
                        line.substring(colon + 1).trim()
                }
            }

            val contentLength = headers["content-length"]?.toIntOrNull()?.coerceIn(0, 2 * 1024 * 1024) ?: 0
            val bodyBytes = if (contentLength > 0) readExactBytes(input, contentLength) else ByteArray(0)
            val bodyText = bodyBytes.toString(Charsets.UTF_8)

            when {
                method == "OPTIONS" -> {
                    writeHttpResponse(output, 204, "No Content", "text/plain", "")
                }

                method == "GET" && (path == "/" || path == "/health") -> {
                    val info = JSONObject().apply {
                        put("name", "bluedeck-hid-mcp")
                        put("status", "ok")
                        put("protocol", "MCP Streamable HTTP & HTTP+SSE")
                        put("endpoints", JSONObject().apply {
                            put("streamableHttp", "/mcp")
                            put("sse", "/sse")
                            put("message", "/message")
                        })
                    }
                    writeHttpResponse(output, 200, "OK", "application/json", info.toString(2))
                }

                method == "GET" && path == "/sse" -> {
                    val sessionId = UUID.randomUUID().toString()
                    keepOpenForSse = true
                    socket.soTimeout = 0
                    val sseHeader = buildString {
                        append("HTTP/1.1 200 OK\r\n")
                        append("Content-Type: text/event-stream; charset=utf-8\r\n")
                        append("Cache-Control: no-cache\r\n")
                        append("Connection: keep-alive\r\n")
                        append("Access-Control-Allow-Origin: *\r\n")
                        append("\r\n")
                    }
                    output.write(sseHeader.toByteArray(Charsets.UTF_8))
                    output.write("event: endpoint\ndata: /message?sessionId=$sessionId\n\n".toByteArray(Charsets.UTF_8))
                    output.flush()
                    sseClients[sessionId] = output
                    _status.update { it.copy(activeSessions = sseClients.size) }
                    appendLog("SSE 客户端连接 ($sessionId)")
                    while (!socket.isClosed) {
                        val b = input.read()
                        if (b == -1) break
                    }
                    sseClients.remove(sessionId)
                    _status.update { it.copy(activeSessions = sseClients.size) }
                }

                method == "POST" && path == "/message" -> {
                    val sessionId = parseQueryParam(query, "sessionId")
                    val rpcResponse = processJsonRpc(bodyText)
                    if (rpcResponse != null && sessionId != null) {
                        val sseStream = sseClients[sessionId]
                        if (sseStream != null) {
                            synchronized(sseStream) {
                                val event = "event: message\ndata: $rpcResponse\n\n"
                                sseStream.write(event.toByteArray(Charsets.UTF_8))
                                sseStream.flush()
                            }
                        }
                    }
                    writeHttpResponse(output, 202, "Accepted", "application/json", rpcResponse ?: "{}")
                }

                method == "GET" && path == "/mcp" -> {
                    val info = JSONObject().apply {
                        put("name", "bluedeck-hid-mcp")
                        put("status", "ok")
                        put("protocol", "MCP Streamable HTTP")
                        put("tools", buildToolsCatalog())
                    }
                    writeHttpResponse(output, 200, "OK", "application/json", info.toString(2))
                }

                method == "POST" && path == "/mcp" -> {
                    val sessionId = headers["mcp-session-id"] ?: UUID.randomUUID().toString()
                    val rpcResponse = processJsonRpc(bodyText)
                    if (rpcResponse == null) {
                        writeHttpResponse(
                            output,
                            202,
                            "Accepted",
                            "application/json",
                            "",
                            extraHeaders = mapOf("Mcp-Session-Id" to sessionId)
                        )
                    } else {
                        writeHttpResponse(
                            output,
                            200,
                            "OK",
                            "application/json",
                            rpcResponse,
                            extraHeaders = mapOf("Mcp-Session-Id" to sessionId)
                        )
                    }
                }

                method == "DELETE" && path == "/mcp" -> {
                    writeHttpResponse(output, 200, "OK", "application/json", "{}")
                }

                else -> {
                    val err = JSONObject().put("error", "Not Found: $method $path").toString()
                    writeHttpResponse(output, 404, "Not Found", "application/json", err)
                }
            }
        } catch (_: Exception) {
        } finally {
            if (!keepOpenForSse) {
                try {
                    socket.close()
                } catch (_: Exception) {
                }
            }
        }
    }

    private suspend fun processJsonRpc(rawBody: String): String? {
        val trimmed = rawBody.trim()
        if (trimmed.isEmpty()) return null

        if (trimmed.startsWith("[")) {
            val batch = try {
                JSONArray(trimmed)
            } catch (_: Exception) {
                return jsonRpcError(JSONObject.NULL, -32700, "Parse error").toString()
            }
            val responses = JSONArray()
            for (i in 0 until batch.length()) {
                val item = batch.optJSONObject(i) ?: continue
                processSingleJsonRpc(item)?.let { responses.put(it) }
            }
            return if (responses.length() == 0) null else responses.toString()
        }

        val req = try {
            JSONObject(trimmed)
        } catch (_: Exception) {
            return jsonRpcError(JSONObject.NULL, -32700, "Parse error").toString()
        }

        return processSingleJsonRpc(req)?.toString()
    }

    private suspend fun processSingleJsonRpc(req: JSONObject): JSONObject? {

        val id = if (req.has("id")) req.get("id") else null
        val method = req.optString("method")
        val params = req.optJSONObject("params") ?: JSONObject()

        if (id == null || id == JSONObject.NULL) {
            return null
        }

        return try {
            val result: Any = when (method) {
                "initialize" -> {
                    appendLog("AI 客户端初始化握手")
                    JSONObject().apply {
                        put("protocolVersion", params.optString("protocolVersion").ifBlank { "2024-11-05" })
                        put("capabilities", JSONObject().apply {
                            put("tools", JSONObject().put("listChanged", false))
                        })
                        put("serverInfo", JSONObject().apply {
                            put("name", "bluedeck-hid-mcp")
                            put("version", "1.0.0")
                        })
                    }
                }

                "ping" -> JSONObject()

                "tools/list" -> JSONObject().put("tools", buildToolsCatalog())

                "tools/call" -> {
                    val toolName = params.optString("name")
                    val args = params.optJSONObject("arguments") ?: JSONObject()
                    appendLog("调用工具: $toolName")
                    executeTool(toolName, args)
                }

                else -> return jsonRpcError(id, -32601, "Method not found: $method")
            }

            JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", id)
                put("result", result)
            }
        } catch (e: Exception) {
            jsonRpcError(id, -32603, e.message ?: "Internal error")
        }
    }

    private suspend fun executeTool(name: String, args: JSONObject): JSONObject {
        return try {
            val payloadText = when (name) {
                "get_status" -> bridge.getStatusJson().toString(2)

                "list_scripts" -> JSONObject().put("scripts", bridge.listScriptsJson()).toString(2)

                "get_script" -> {
                    val id = args.optLong("scriptId", -1L)
                    val found = bridge.getScriptJson(id)
                        ?: return toolError("未找到 scriptId=$id 的脚本")
                    found.toString(2)
                }

                "create_script" -> {
                    val scriptName = args.optString("name").trim().ifEmpty { "AI 新建脚本" }
                    val desc = args.optString("description", "")
                    val repeat = args.optInt("repeatCount", 1).coerceIn(0, 999)
                    val defaultDelay = args.optInt("defaultStepDelayMs", 120).coerceIn(10, 10000)
                    val stepsArr = resolveJsonArrayArg(args, "steps")
                    val parsedSteps = parseStepsArray(stepsArr, defaultDelay)
                    if (parsedSteps.isEmpty()) {
                        return toolError("steps 不能为空，请至少提供一个步骤")
                    }
                    val savedId = bridge.saveScript(null, scriptName, desc, repeat, defaultDelay, parsedSteps)
                    JSONObject().apply {
                        put("saved", true)
                        put("scriptId", savedId)
                        put("stepCount", parsedSteps.size)
                    }.toString(2)
                }

                "update_script" -> {
                    val scriptId = args.optLong("scriptId", -1L)
                    val existing = bridge.getScriptJson(scriptId)
                        ?: return toolError("未找到 scriptId=$scriptId 的脚本")
                    val scriptName = if (args.has("name")) args.optString("name").trim().ifEmpty { existing.optString("name") } else existing.optString("name")
                    val desc = if (args.has("description")) args.optString("description") else existing.optString("description")
                    val repeat = if (args.has("repeatCount")) args.optInt("repeatCount").coerceIn(0, 999) else existing.optInt("repeatCount", 1)
                    val defaultDelay = if (args.has("defaultStepDelayMs")) args.optInt("defaultStepDelayMs").coerceIn(10, 10000) else existing.optInt("defaultStepDelayMs", 120)
                    val stepsArr = if (args.has("steps")) resolveJsonArrayArg(args, "steps") else existing.optJSONArray("steps")
                    val parsedSteps = parseStepsArray(stepsArr, defaultDelay)
                    val savedId = bridge.saveScript(scriptId, scriptName, desc, repeat, defaultDelay, parsedSteps)
                    JSONObject().apply {
                        put("updated", true)
                        put("scriptId", savedId)
                        put("stepCount", parsedSteps.size)
                    }.toString(2)
                }

                "delete_script" -> {
                    val scriptId = args.optLong("scriptId", -1L)
                    val ok = bridge.deleteScript(scriptId)
                    JSONObject().put("deleted", ok).put("scriptId", scriptId).toString(2)
                }

                "run_script" -> {
                    val scriptId = args.optLong("scriptId", -1L)
                    val startStepIndex = args.optInt("startStepIndex", 0).coerceAtLeast(0)
                    val started = bridge.runScript(scriptId, startStepIndex)
                    if (!started) return toolError("未找到可执行的脚本或步骤为空: $scriptId")
                    JSONObject().apply {
                        put("started", true)
                        put("scriptId", scriptId)
                        put("startStepIndex", startStepIndex)
                    }.toString(2)
                }

                "pause_script" -> {
                    val paused = bridge.pauseScript()
                    JSONObject().put("paused", paused).toString(2)
                }

                "resume_script" -> {
                    val resumed = bridge.resumeScript()
                    JSONObject().put("resumed", resumed).toString(2)
                }

                "stop_script" -> {
                    bridge.stopScript()
                    JSONObject().put("stopped", true).toString(2)
                }

                "list_shortcuts" -> JSONObject().put("shortcuts", bridge.listShortcutsJson()).toString(2)

                "save_shortcut" -> {
                    val id = if (args.has("id") && args.optLong("id", 0L) > 0L) args.optLong("id") else null
                    val scName = args.optString("name").trim().ifEmpty { "AI 快捷键" }
                    val category = args.optString("category").trim().ifEmpty { "AI 生成" }
                    val modMask = parseModifiersMask(args.optJSONArray("modifiers"))
                    val keyName = args.optString("key")
                    val resolved = resolveKeySpec(keyName)
                    val hidCode = if (resolved?.isConsumer == false) resolved.usageId else 0
                    val consumerCode = if (resolved?.isConsumer == true) resolved.usageId else 0
                    val colorTag = args.optString("colorTag", "cyan").ifBlank { "cyan" }
                    val savedId = bridge.saveShortcut(id, scName, category, modMask, hidCode, consumerCode, colorTag)
                    JSONObject().put("saved", true).put("shortcutId", savedId).toString(2)
                }

                "trigger_shortcut" -> {
                    val id = args.optLong("shortcutId", -1L)
                    val ok = bridge.triggerShortcut(id)
                    if (!ok) return toolError("未找到 shortcutId=$id")
                    JSONObject().put("triggered", true).put("shortcutId", id).toString(2)
                }

                "send_keys" -> {
                    val modMask = parseModifiersMask(args.optJSONArray("modifiers"))
                    val keyName = args.optString("key")
                    val resolved = resolveKeySpec(keyName)
                    val hidCode = if (resolved?.isConsumer == false) resolved.usageId else 0
                    val consumerCode = if (resolved?.isConsumer == true) resolved.usageId else 0
                    val holdMs = args.optLong("holdMs", 35L).coerceIn(10L, 3000L)
                    if (modMask == 0 && hidCode == 0 && consumerCode == 0) {
                        return toolError("请提供有效的 key 或 modifiers")
                    }
                    bridge.sendKeys(modMask, hidCode, consumerCode, holdMs)
                    JSONObject().put("sent", true).toString(2)
                }

                "type_text" -> {
                    val text = args.optString("text")
                    val delayMs = args.optLong("charDelayMs", 30L).coerceIn(10L, 500L)
                    if (text.isEmpty()) return toolError("text 不能为空")
                    bridge.typeText(text, delayMs)
                    JSONObject().put("typedLength", text.length).toString(2)
                }

                "release_all_keys" -> {
                    bridge.releaseAllKeys()
                    JSONObject().put("released", true).toString(2)
                }

                "list_custom_pads" -> JSONObject().put("pads", bridge.listCustomPadsJson()).toString(2)

                "save_custom_pad" -> {
                    val id = if (args.has("id") && args.optLong("id", 0L) > 0L) args.optLong("id") else null
                    val padName = args.optString("name").trim().ifEmpty { "AI 自定义手柄" }
                    val orientation = PadOrientation.fromRaw(args.optString("orientationMode")).raw
                    val rawControls = when {
                        args.has("controls") -> resolveJsonArrayArg(args, "controls")?.toString() ?: "[]"
                        args.has("controlsJson") -> args.optString("controlsJson", "[]")
                        else -> "[]"
                    }
                    val validatedControls = CustomPadCodec.encodeControls(CustomPadCodec.decodeControls(rawControls))
                    val savedId = bridge.saveCustomPad(id, padName, orientation, validatedControls)
                    JSONObject().put("saved", true).put("padId", savedId).toString(2)
                }

                else -> return toolError("未知工具: $name")
            }

            JSONObject().apply {
                put("content", JSONArray().put(JSONObject().apply {
                    put("type", "text")
                    put("text", payloadText)
                }))
                put("isError", false)
            }
        } catch (e: Exception) {
            toolError(e.message ?: "工具执行失败")
        }
    }

    private fun resolveJsonArrayArg(args: JSONObject, key: String): JSONArray? {
        val direct = args.optJSONArray(key)
        if (direct != null) return direct
        val asText = args.optString(key, "").trim()
        if (asText.startsWith("[")) {
            return try {
                JSONArray(asText)
            } catch (_: Exception) {
                null
            }
        }
        return null
    }

    private fun parseStepsArray(array: JSONArray?, defaultDelay: Int): List<MacroStepEntity> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val stepType = MacroStepType.fromRaw(obj.optString("stepType"))
                val delayMs = obj.optInt("delayAfterMs", defaultDelay).coerceIn(0, 60000)
                val holdMs = obj.optInt("holdMs", 32).coerceIn(0, 5000)
                val pauseBefore = obj.optBoolean("pauseBefore", false)
                when (stepType) {
                    MacroStepType.TEXT -> {
                        val content = obj.optString("textContent", "")
                        val label = obj.optString("label").ifBlank { "输入 \"$content\"" }
                        add(
                            MacroStepEntity(
                                scriptId = 0L,
                                stepOrder = i,
                                stepType = MacroStepType.TEXT.raw,
                                label = label,
                                textContent = content,
                                delayAfterMs = delayMs,
                                holdMs = holdMs,
                                pauseBefore = pauseBefore
                            )
                        )
                    }

                    MacroStepType.DELAY -> {
                        val label = obj.optString("label").ifBlank { "延时 ${delayMs}ms" }
                        add(
                            MacroStepEntity(
                                scriptId = 0L,
                                stepOrder = i,
                                stepType = MacroStepType.DELAY.raw,
                                label = label,
                                delayAfterMs = delayMs,
                                holdMs = 0,
                                pauseBefore = pauseBefore
                            )
                        )
                    }

                    MacroStepType.MEDIA -> {
                        val consumerKey = obj.optInt("consumerCode", 0).takeIf { it > 0 }
                            ?: resolveKeySpec(obj.optString("key"))?.takeIf { it.isConsumer }?.usageId
                            ?: HidKeyCodes.CONSUMER_PLAY_PAUSE
                        val label = obj.optString("label").ifBlank { HidKeyCodes.findKeyLabel(0, consumerKey) }
                        add(
                            MacroStepEntity(
                                scriptId = 0L,
                                stepOrder = i,
                                stepType = MacroStepType.MEDIA.raw,
                                label = label,
                                consumerCode = consumerCodeOr(consumerKey),
                                delayAfterMs = delayMs,
                                holdMs = holdMs,
                                pauseBefore = pauseBefore
                            )
                        )
                    }

                    MacroStepType.KEY_COMBO -> {
                        val modMask = if (obj.has("modifierMask")) {
                            obj.optInt("modifierMask", 0)
                        } else {
                            parseModifiersMask(obj.optJSONArray("modifiers"))
                        }
                        val hidCode = if (obj.has("hidKeyCode") && obj.optInt("hidKeyCode", 0) > 0) {
                            obj.optInt("hidKeyCode")
                        } else {
                            resolveKeySpec(obj.optString("key"))?.takeIf { !it.isConsumer }?.usageId ?: 0
                        }
                        val label = obj.optString("label").ifBlank {
                            HidKeyCodes.formatShortcutLabel(modMask, hidCode)
                        }
                        add(
                            MacroStepEntity(
                                scriptId = 0L,
                                stepOrder = i,
                                stepType = MacroStepType.KEY_COMBO.raw,
                                label = label,
                                modifierMask = modMask,
                                hidKeyCode = hidCode,
                                delayAfterMs = delayMs,
                                holdMs = holdMs,
                                pauseBefore = pauseBefore
                            )
                        )
                    }
                }
            }
        }
    }

    private fun consumerCodeOr(code: Int): Int = code

    private fun parseModifiersMask(array: JSONArray?): Int {
        if (array == null) return 0
        var mask = 0
        for (i in 0 until array.length()) {
            when (array.optString(i).trim().uppercase(Locale.US)) {
                "CTRL", "CONTROL", "LCTRL" -> mask = mask or HidKeyCodes.MOD_CTRL
                "SHIFT", "LSHIFT" -> mask = mask or HidKeyCodes.MOD_SHIFT
                "ALT", "OPTION", "LALT" -> mask = mask or HidKeyCodes.MOD_ALT
                "WIN", "GUI", "META", "SUPER", "CMD", "COMMAND" -> mask = mask or HidKeyCodes.MOD_GUI
            }
        }
        return mask
    }

    private fun resolveKeySpec(raw: String): com.example.hid.HidKeySpec? {
        val norm = raw.trim().uppercase(Locale.US)
        if (norm.isEmpty()) return null
        val alias = when (norm) {
            "RETURN" -> "ENTER"
            "ESCAPE" -> "ESC"
            "DEL" -> "DELETE"
            "PGUP" -> "PAGEUP"
            "PGDN" -> "PAGEDOWN"
            "PRTSC", "PRINTSCREEN" -> "PRINTSCREEN"
            else -> norm
        }
        HidKeyCodes.ALL_KEYS.firstOrNull {
            it.shortLabel.equals(alias, ignoreCase = true) ||
                it.label.equals(alias, ignoreCase = true)
        }?.let { return it }

        val hex = if (alias.startsWith("0X")) alias.drop(2).toIntOrNull(16) else null
        if (hex != null) {
            return HidKeyCodes.ALL_KEYS.firstOrNull { it.usageId == hex }
        }
        return null
    }

    private fun toolError(message: String): JSONObject {
        return JSONObject().apply {
            put("content", JSONArray().put(JSONObject().apply {
                put("type", "text")
                put("text", message)
            }))
            put("isError", true)
        }
    }

    private fun jsonRpcError(id: Any?, code: Int, message: String): JSONObject {
        return JSONObject().apply {
            put("jsonrpc", "2.0")
            put("id", id ?: JSONObject.NULL)
            put("error", JSONObject().apply {
                put("code", code)
                put("message", message)
            })
        }
    }

    private fun buildToolsCatalog(): JSONArray {
        fun tool(name: String, desc: String, properties: JSONObject, required: List<String> = emptyList()): JSONObject {
            return JSONObject().apply {
                put("name", name)
                put("description", desc)
                put("inputSchema", JSONObject().apply {
                    put("type", "object")
                    put("properties", properties)
                    if (required.isNotEmpty()) {
                        put("required", JSONArray(required))
                    }
                })
            }
        }

        fun prop(type: String, desc: String): JSONObject = JSONObject().put("type", type).put("description", desc)

        val stepSchema = JSONObject().apply {
            put("type", "object")
            put("properties", JSONObject().apply {
                put("stepType", prop("string", "KEY_COMBO | TEXT | DELAY | MEDIA"))
                put("label", prop("string", "Display label for step"))
                put("modifiers", JSONObject().put("type", "array").put("items", JSONObject().put("type", "string")))
                put("key", prop("string", "Key name such as A, ENTER, SPACE, F5, ESC, TAB, UP, PLAY_PAUSE"))
                put("textContent", prop("string", "Text for TEXT stepType"))
                put("delayAfterMs", prop("integer", "Delay in milliseconds after step"))
                put("holdMs", prop("integer", "Hold duration in milliseconds"))
                put("pauseBefore", prop("boolean", "Auto-pause execution right before running this step"))
            })
            put("required", JSONArray(listOf("stepType")))
        }

        return JSONArray().apply {
            put(tool("get_status", "Get Bluetooth HID connection status, paired devices, and workspace summary.", JSONObject()))
            put(tool("list_scripts", "List all saved macro scripts and their execution steps.", JSONObject()))
            put(tool("get_script", "Get one macro script and its ordered steps by scriptId.", JSONObject().put("scriptId", prop("integer", "Script ID")), listOf("scriptId")))
            put(tool("create_script", "Create a new keyboard/macro automation script.", JSONObject().apply {
                put("name", prop("string", "Script name"))
                put("description", prop("string", "Optional description"))
                put("repeatCount", prop("integer", "0 for infinite loop, 1+ for repeat count"))
                put("defaultStepDelayMs", prop("integer", "Default delay in ms"))
                put("steps", JSONObject().put("type", "array").put("items", stepSchema))
            }, listOf("name", "steps")))
            put(tool("update_script", "Edit an existing macro script metadata and/or steps.", JSONObject().apply {
                put("scriptId", prop("integer", "Existing script ID"))
                put("name", prop("string", "Updated name"))
                put("description", prop("string", "Updated description"))
                put("repeatCount", prop("integer", "Updated repeat count (0 = loop)"))
                put("defaultStepDelayMs", prop("integer", "Default step delay ms"))
                put("steps", JSONObject().put("type", "array").put("items", stepSchema))
            }, listOf("scriptId")))
            put(tool("delete_script", "Delete a macro script by scriptId.", JSONObject().put("scriptId", prop("integer", "Script ID")), listOf("scriptId")))
            put(tool("run_script", "Execute a saved macro script over Bluetooth HID, optionally starting from a 0-based step index.", JSONObject().apply {
                put("scriptId", prop("integer", "Script ID"))
                put("startStepIndex", prop("integer", "Optional 0-based step index to start from"))
            }, listOf("scriptId")))
            put(tool("pause_script", "Pause the currently running macro script at its current step.", JSONObject()))
            put(tool("resume_script", "Resume the paused macro script from where it stopped.", JSONObject()))
            put(tool("stop_script", "Stop the currently running macro script.", JSONObject()))
            put(tool("list_shortcuts", "List all quick keyboard/media shortcuts.", JSONObject()))
            put(tool("save_shortcut", "Create or update a quick shortcut.", JSONObject().apply {
                put("id", prop("integer", "Optional existing shortcut ID"))
                put("name", prop("string", "Shortcut name"))
                put("category", prop("string", "Category name"))
                put("modifiers", JSONObject().put("type", "array").put("items", JSONObject().put("type", "string")))
                put("key", prop("string", "Key name"))
                put("colorTag", prop("string", "cyan|amber|emerald|violet|rose"))
            }, listOf("name")))
            put(tool("trigger_shortcut", "Trigger a saved shortcut by shortcutId.", JSONObject().put("shortcutId", prop("integer", "Shortcut ID")), listOf("shortcutId")))
            put(tool("send_keys", "Send a single key or modifier key combination immediately over Bluetooth HID.", JSONObject().apply {
                put("modifiers", JSONObject().put("type", "array").put("items", JSONObject().put("type", "string")))
                put("key", prop("string", "Key name such as C, V, ENTER, TAB, F4"))
                put("holdMs", prop("integer", "Key hold duration ms"))
            }))
            put(tool("type_text", "Sequentially type ASCII text over Bluetooth HID.", JSONObject().apply {
                put("text", prop("string", "Text to type"))
                put("charDelayMs", prop("integer", "Delay per character in ms"))
            }, listOf("text")))
            put(tool("release_all_keys", "Release all currently pressed Bluetooth HID keys and mouse buttons.", JSONObject()))
            put(tool("list_custom_pads", "List all custom gaming controller layouts.", JSONObject()))
            put(tool("save_custom_pad", "Create or update a custom gaming controller layout.", JSONObject().apply {
                put("id", prop("integer", "Optional existing pad ID"))
                put("name", prop("string", "Preset name"))
                put("orientationMode", prop("string", "LANDSCAPE | PORTRAIT | AUTO"))
                put("controlsJson", prop("string", "JSON array string of controls"))
            }, listOf("name")))
        }
    }

    private fun readUntilHeaderEnd(input: BufferedInputStream): ByteArray? {
        val buffer = ByteArrayOutputStream()
        var matched = 0
        while (buffer.size() < 32768) {
            val b = input.read()
            if (b == -1) return if (buffer.size() > 0) buffer.toByteArray() else null
            buffer.write(b)
            matched = when {
                matched == 0 && b == '\r'.code -> 1
                matched == 1 && b == '\n'.code -> 2
                matched == 2 && b == '\r'.code -> 3
                matched == 3 && b == '\n'.code -> 4
                b == '\r'.code -> 1
                else -> 0
            }
            if (matched == 4) {
                return buffer.toByteArray()
            }
        }
        return buffer.toByteArray()
    }

    private fun readExactBytes(input: BufferedInputStream, length: Int): ByteArray {
        val out = ByteArray(length)
        var readTotal = 0
        while (readTotal < length) {
            val count = input.read(out, readTotal, length - readTotal)
            if (count <= 0) break
            readTotal += count
        }
        return if (readTotal == length) out else out.copyOf(readTotal)
    }

    private fun writeHttpResponse(
        output: OutputStream,
        code: Int,
        reason: String,
        contentType: String,
        body: String,
        extraHeaders: Map<String, String> = emptyMap()
    ) {
        val bodyBytes = body.toByteArray(Charsets.UTF_8)
        val headers = buildString {
            append("HTTP/1.1 $code $reason\r\n")
            append("Content-Type: $contentType; charset=utf-8\r\n")
            append("Content-Length: ${bodyBytes.size}\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Access-Control-Allow-Methods: GET, POST, DELETE, OPTIONS\r\n")
            append("Access-Control-Allow-Headers: Content-Type, Accept, Mcp-Session-Id\r\n")
            extraHeaders.forEach { (k, v) ->
                append("$k: $v\r\n")
            }
            append("Connection: close\r\n")
            append("\r\n")
        }
        output.write(headers.toByteArray(Charsets.UTF_8))
        if (bodyBytes.isNotEmpty()) {
            output.write(bodyBytes)
        }
        output.flush()
    }

    private fun parseQueryParam(query: String, key: String): String? {
        if (query.isBlank()) return null
        return query.split("&")
            .mapNotNull { part ->
                val idx = part.indexOf('=')
                if (idx > 0) part.substring(0, idx) to part.substring(idx + 1) else null
            }
            .firstOrNull { it.first == key }
            ?.second
    }

    private fun discoverLocalAddresses(): List<String> {
        val found = linkedSetOf<String>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        addr.hostAddress?.let { found.add(it) }
                    }
                }
            }
        } catch (_: Exception) {
        }
        found.add("127.0.0.1")
        return found.toList()
    }
}
