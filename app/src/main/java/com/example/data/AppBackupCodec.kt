package com.example.data

import org.json.JSONArray
import org.json.JSONObject

data class AppBackupData(
    val settings: TouchpadSettings,
    val activeAiApiIndex: Int,
    val shortcuts: List<ShortcutEntity>,
    val scripts: List<Pair<MacroScriptEntity, List<MacroStepEntity>>>,
    val customPads: List<CustomPadEntity>,
    val aiApiProfiles: List<AiApiProfileEntity>,
    val aiChatMessages: List<AiChatMessageEntity>
)

data class BackupRestoreSummary(
    val shortcutCount: Int,
    val scriptCount: Int,
    val customPadCount: Int,
    val aiApiCount: Int,
    val aiMessageCount: Int
)

object AppBackupCodec {
    fun encode(
        settings: TouchpadSettings,
        shortcuts: List<ShortcutEntity>,
        scripts: List<MacroScriptWithSteps>,
        customPads: List<CustomPadEntity>,
        aiApiProfiles: List<AiApiProfileEntity>,
        aiChatMessages: List<AiChatMessageEntity>
    ): String {
        val activeIndex = aiApiProfiles.indexOfFirst { it.id == settings.activeAiApiId }
        val root = JSONObject()
        root.put("app", "BlueDeck")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val prefsObj = JSONObject().apply {
            put("pointerSensitivity", settings.pointerSensitivity.toDouble())
            put("scrollSensitivity", settings.scrollSensitivity.toDouble())
            put("naturalScroll", settings.naturalScroll)
            put("tapToClick", settings.tapToClick)
            put("hapticFeedback", settings.hapticFeedback)
            put("themeMode", settings.themeMode.name)
            put("themeColor", settings.themeColor.name)
            put("customThemeColorArgb", settings.customThemeColorArgb)
            put("backgroundOrientationMode", settings.backgroundOrientationMode.name)
            put("unifiedBackgroundPath", settings.unifiedBackgroundPath)
            put("unifiedBackgroundType", settings.unifiedBackgroundType.name)
            put("portraitBackgroundPath", settings.portraitBackgroundPath)
            put("portraitBackgroundType", settings.portraitBackgroundType.name)
            put("landscapeBackgroundPath", settings.landscapeBackgroundPath)
            put("landscapeBackgroundType", settings.landscapeBackgroundType.name)
            put("backgroundOpacity", settings.backgroundOpacity.toDouble())
            put("backgroundBlur", settings.backgroundBlur.toDouble())
            put("mcpServerEnabled", settings.mcpServerEnabled)
            put("mcpServerPort", settings.mcpServerPort)
            put("customPadLaunchMode", settings.customPadLaunchMode.name)
            put("backgroundKeepAlive", settings.backgroundKeepAlive)
            put("autoReconnect", settings.autoReconnect)
            put("hidHeartbeatKeepAlive", settings.hidHeartbeatKeepAlive)
            put("aiAssistantEnabled", settings.aiAssistantEnabled)
            put("aiMcpEnabled", settings.aiMcpEnabled)
            put("activeAiApiIndex", activeIndex)
            put("aiThinkingLevel", settings.aiThinkingLevel.name)
        }
        root.put("preferences", prefsObj)

        val shortcutsArr = JSONArray()
        shortcuts.forEach { sc ->
            shortcutsArr.put(
                JSONObject().apply {
                    put("name", sc.name)
                    put("category", sc.category)
                    put("modifierMask", sc.modifierMask)
                    put("hidKeyCode", sc.hidKeyCode)
                    put("consumerCode", sc.consumerCode)
                    put("colorTag", sc.colorTag)
                    put("sortOrder", sc.sortOrder)
                }
            )
        }
        root.put("shortcuts", shortcutsArr)

        val scriptsArr = JSONArray()
        scripts.forEach { scriptsArr.put(ScriptCodec.scriptToJson(it)) }
        root.put("scripts", scriptsArr)

        val padsArr = JSONArray()
        customPads.forEach { padsArr.put(CustomPadCodec.padToJson(it)) }
        root.put("customPads", padsArr)

        val profilesArr = JSONArray()
        aiApiProfiles.forEach { p ->
            profilesArr.put(
                JSONObject().apply {
                    put("name", p.name)
                    put("format", p.format)
                    put("baseUrl", p.baseUrl)
                    put("apiKey", p.apiKey)
                    put("modelName", p.modelName)
                    put("importedModelsJson", p.importedModelsJson)
                    put("systemPrompt", p.systemPrompt)
                }
            )
        }
        root.put("aiApiProfiles", profilesArr)

        val msgsArr = JSONArray()
        aiChatMessages.forEach { m ->
            msgsArr.put(
                JSONObject().apply {
                    put("role", m.role)
                    put("content", m.content)
                    put("thinkingContent", m.thinkingContent)
                    put("modelLabel", m.modelLabel)
                    put("thinkingLevelLabel", m.thinkingLevelLabel)
                    put("isError", m.isError)
                    put("createdAt", m.createdAt)
                }
            )
        }
        root.put("aiChatMessages", msgsArr)

        return root.toString(2)
    }

    fun decode(rawJson: String): Result<AppBackupData> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("备份内容为空"))
        }
        return try {
            val root = JSONObject(trimmed)
            val hasRecognizedSection = root.has("preferences") ||
                root.has("shortcuts") ||
                root.has("scripts") ||
                root.has("customPads") ||
                root.has("aiApiProfiles") ||
                root.has("aiChatMessages")
            if (!hasRecognizedSection) {
                return Result.failure(IllegalArgumentException("不是有效的 BlueDeck 全部配置备份文件"))
            }

            val prefsObj = root.optJSONObject("preferences") ?: JSONObject()
            val activeIndex = prefsObj.optInt("activeAiApiIndex", -1)
            val settings = TouchpadSettings(
                pointerSensitivity = prefsObj.optDouble("pointerSensitivity", 1.4).toFloat().coerceIn(0.4f, 3.0f),
                scrollSensitivity = prefsObj.optDouble("scrollSensitivity", 1.2).toFloat().coerceIn(0.4f, 3.0f),
                naturalScroll = prefsObj.optBoolean("naturalScroll", false),
                tapToClick = prefsObj.optBoolean("tapToClick", true),
                hapticFeedback = prefsObj.optBoolean("hapticFeedback", true),
                seededInitialData = true,
                themeMode = AppThemeMode.fromName(prefsObj.optString("themeMode", AppThemeMode.SYSTEM.name)),
                themeColor = AppThemeColor.fromName(prefsObj.optString("themeColor", AppThemeColor.SLATE.name)),
                customThemeColorArgb = prefsObj.optInt("customThemeColorArgb", DEFAULT_CUSTOM_COLOR_ARGB),
                backgroundOrientationMode = BackgroundOrientationMode.fromName(
                    prefsObj.optString("backgroundOrientationMode", BackgroundOrientationMode.UNIFIED.name)
                ),
                unifiedBackgroundPath = prefsObj.optString("unifiedBackgroundPath", ""),
                unifiedBackgroundType = BackgroundMediaType.fromName(prefsObj.optString("unifiedBackgroundType", "")),
                portraitBackgroundPath = prefsObj.optString("portraitBackgroundPath", ""),
                portraitBackgroundType = BackgroundMediaType.fromName(prefsObj.optString("portraitBackgroundType", "")),
                landscapeBackgroundPath = prefsObj.optString("landscapeBackgroundPath", ""),
                landscapeBackgroundType = BackgroundMediaType.fromName(prefsObj.optString("landscapeBackgroundType", "")),
                backgroundOpacity = prefsObj.optDouble("backgroundOpacity", 0.55).toFloat().coerceIn(0.05f, 1.0f),
                backgroundBlur = prefsObj.optDouble("backgroundBlur", 0.0).toFloat().coerceIn(0f, 25f),
                mcpServerEnabled = prefsObj.optBoolean("mcpServerEnabled", false),
                mcpServerPort = prefsObj.optInt("mcpServerPort", 8765).coerceIn(1024, 65535),
                customPadLaunchMode = CustomPadLaunchMode.fromName(
                    prefsObj.optString("customPadLaunchMode", CustomPadLaunchMode.ASK.name)
                ),
                backgroundKeepAlive = prefsObj.optBoolean("backgroundKeepAlive", true),
                autoReconnect = prefsObj.optBoolean("autoReconnect", true),
                hidHeartbeatKeepAlive = prefsObj.optBoolean("hidHeartbeatKeepAlive", true),
                aiAssistantEnabled = prefsObj.optBoolean("aiAssistantEnabled", false),
                aiMcpEnabled = prefsObj.optBoolean("aiMcpEnabled", true),
                activeAiApiId = 0L,
                aiThinkingLevel = AiThinkingLevel.fromName(prefsObj.optString("aiThinkingLevel", AiThinkingLevel.MEDIUM.name))
            )

            val shortcutsArr = root.optJSONArray("shortcuts") ?: JSONArray()
            val shortcuts = buildList {
                for (i in 0 until shortcutsArr.length()) {
                    val obj = shortcutsArr.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "").trim()
                    if (name.isEmpty()) continue
                    add(
                        ShortcutEntity(
                            name = name,
                            category = obj.optString("category", "常用").ifBlank { "常用" },
                            modifierMask = obj.optInt("modifierMask", 0),
                            hidKeyCode = obj.optInt("hidKeyCode", 0),
                            consumerCode = obj.optInt("consumerCode", 0),
                            colorTag = obj.optString("colorTag", "cyan").ifBlank { "cyan" },
                            sortOrder = obj.optInt("sortOrder", i)
                        )
                    )
                }
            }

            val scriptsArr = root.optJSONArray("scripts")
            val scripts = if (scriptsArr != null) {
                ScriptCodec.decodeScripts(JSONObject().put("scripts", scriptsArr).toString())
            } else {
                emptyList()
            }

            val padsArr = root.optJSONArray("customPads")
            val customPads = if (padsArr != null) {
                CustomPadCodec.decodePads(JSONObject().put("pads", padsArr).toString())
            } else {
                emptyList()
            }

            val profilesArr = root.optJSONArray("aiApiProfiles") ?: JSONArray()
            val aiApiProfiles = buildList {
                for (i in 0 until profilesArr.length()) {
                    val obj = profilesArr.optJSONObject(i) ?: continue
                    val baseUrl = obj.optString("baseUrl", "").trim()
                    val modelName = obj.optString("modelName", "").trim()
                    if (baseUrl.isEmpty() && modelName.isEmpty()) continue
                    add(
                        AiApiProfileEntity(
                            name = obj.optString("name", "").trim().ifEmpty { modelName.ifEmpty { "AI API" } },
                            format = AiApiFormat.fromRaw(obj.optString("format")).raw,
                            baseUrl = baseUrl,
                            apiKey = obj.optString("apiKey", ""),
                            modelName = modelName,
                            importedModelsJson = obj.optString("importedModelsJson", "[]").ifBlank { "[]" },
                            systemPrompt = obj.optString("systemPrompt", "")
                        )
                    )
                }
            }

            val msgsArr = root.optJSONArray("aiChatMessages") ?: JSONArray()
            val aiChatMessages = buildList {
                for (i in 0 until msgsArr.length()) {
                    val obj = msgsArr.optJSONObject(i) ?: continue
                    val role = obj.optString("role", "user").ifBlank { "user" }
                    val content = obj.optString("content", "")
                    if (content.isBlank()) continue
                    add(
                        AiChatMessageEntity(
                            role = role,
                            content = content,
                            thinkingContent = obj.optString("thinkingContent", ""),
                            modelLabel = obj.optString("modelLabel", ""),
                            thinkingLevelLabel = obj.optString("thinkingLevelLabel", ""),
                            isError = obj.optBoolean("isError", false),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            Result.success(
                AppBackupData(
                    settings = settings,
                    activeAiApiIndex = activeIndex,
                    shortcuts = shortcuts,
                    scripts = scripts,
                    customPads = customPads,
                    aiApiProfiles = aiApiProfiles,
                    aiChatMessages = aiChatMessages
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("备份文件解析失败：${e.message ?: "格式错误"}"))
        }
    }
}
