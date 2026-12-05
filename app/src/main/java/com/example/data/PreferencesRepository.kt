package com.example.data

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "bluedeck_prefs")

enum class AppThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("白天模式"),
    DARK("深色模式");

    companion object {
        fun fromName(name: String?): AppThemeMode =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

enum class AppThemeColor(val label: String) {
    SLATE("石板灰"),
    BLUE("沉稳蓝"),
    GREEN("松林绿"),
    AMBER("暖棕黄"),
    INDIGO("靛蓝"),
    CRIMSON("砖红"),
    CUSTOM("自定义");

    companion object {
        fun fromName(name: String?): AppThemeColor =
            entries.firstOrNull { it.name == name } ?: SLATE
    }
}

enum class BackgroundOrientationMode(val label: String) {
    UNIFIED("横竖屏共用"),
    SEPARATE("横竖屏分开");

    companion object {
        fun fromName(name: String?): BackgroundOrientationMode =
            entries.firstOrNull { it.name == name } ?: UNIFIED
    }
}

enum class BackgroundMediaType {
    NONE,
    IMAGE,
    VIDEO;

    companion object {
        fun fromName(name: String?): BackgroundMediaType =
            entries.firstOrNull { it.name == name } ?: NONE
    }
}

enum class BackgroundSlot {
    UNIFIED,
    PORTRAIT,
    LANDSCAPE
}

enum class CustomPadLaunchMode(val label: String) {
    ASK("每次询问"),
    NORMAL("正常模式"),
    FLOATING("小窗模式");

    companion object {
        fun fromName(name: String?): CustomPadLaunchMode =
            entries.firstOrNull { it.name == name } ?: ASK
    }
}

enum class AiThinkingLevel(val label: String, val shortLabel: String, val description: String) {
    OFF("关闭思考", "关闭", "直接输出回答，响应最快"),
    LOW("低思考", "低", "轻量快速推理"),
    MEDIUM("中思考", "中", "均衡思考深度与速度"),
    HIGH("高思考", "高", "深度多步推理，适合复杂任务");

    companion object {
        fun fromName(name: String?): AiThinkingLevel =
            entries.firstOrNull { it.name == name } ?: MEDIUM
    }
}

data class ActiveBackgroundMedia(
    val path: String = "",
    val type: BackgroundMediaType = BackgroundMediaType.NONE
)

const val DEFAULT_CUSTOM_COLOR_ARGB: Int = 0xFF2563EB.toInt()

data class TouchpadSettings(
    val pointerSensitivity: Float = 1.4f,
    val scrollSensitivity: Float = 1.2f,
    val naturalScroll: Boolean = false,
    val tapToClick: Boolean = true,
    val hapticFeedback: Boolean = true,
    val seededInitialData: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val themeColor: AppThemeColor = AppThemeColor.SLATE,
    val customThemeColorArgb: Int = DEFAULT_CUSTOM_COLOR_ARGB,
    val backgroundOrientationMode: BackgroundOrientationMode = BackgroundOrientationMode.UNIFIED,
    val unifiedBackgroundPath: String = "",
    val unifiedBackgroundType: BackgroundMediaType = BackgroundMediaType.NONE,
    val portraitBackgroundPath: String = "",
    val portraitBackgroundType: BackgroundMediaType = BackgroundMediaType.NONE,
    val landscapeBackgroundPath: String = "",
    val landscapeBackgroundType: BackgroundMediaType = BackgroundMediaType.NONE,
    val backgroundOpacity: Float = 0.55f,
    val backgroundBlur: Float = 0f,
    val mcpServerEnabled: Boolean = false,
    val mcpServerPort: Int = 8765,
    val customPadLaunchMode: CustomPadLaunchMode = CustomPadLaunchMode.ASK,
    val backgroundKeepAlive: Boolean = true,
    val autoReconnect: Boolean = true,
    val hidHeartbeatKeepAlive: Boolean = true,
    val aiAssistantEnabled: Boolean = false,
    val aiMcpEnabled: Boolean = true,
    val activeAiApiId: Long = 0L,
    val aiThinkingLevel: AiThinkingLevel = AiThinkingLevel.MEDIUM
) {
    fun resolveBackground(isLandscape: Boolean): ActiveBackgroundMedia {
        val (path, type) = when (backgroundOrientationMode) {
            BackgroundOrientationMode.UNIFIED -> unifiedBackgroundPath to unifiedBackgroundType
            BackgroundOrientationMode.SEPARATE -> {
                if (isLandscape) landscapeBackgroundPath to landscapeBackgroundType
                else portraitBackgroundPath to portraitBackgroundType
            }
        }
        return if (path.isBlank() || type == BackgroundMediaType.NONE) {
            ActiveBackgroundMedia()
        } else {
            ActiveBackgroundMedia(path = path, type = type)
        }
    }
}

class PreferencesRepository(context: Context) {
    private val appContext = context.applicationContext
    private val dataStore = appContext.dataStore

    private object Keys {
        val POINTER_SENSITIVITY = floatPreferencesKey("pointer_sensitivity")
        val SCROLL_SENSITIVITY = floatPreferencesKey("scroll_sensitivity")
        val NATURAL_SCROLL = booleanPreferencesKey("natural_scroll")
        val TAP_TO_CLICK = booleanPreferencesKey("tap_to_click")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val SEEDED_INITIAL = booleanPreferencesKey("seeded_initial_v1")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_COLOR = stringPreferencesKey("theme_color")
        val CUSTOM_THEME_COLOR_ARGB = intPreferencesKey("custom_theme_color_argb")
        val BG_ORIENTATION_MODE = stringPreferencesKey("bg_orientation_mode")
        val BG_UNIFIED_PATH = stringPreferencesKey("bg_unified_path")
        val BG_UNIFIED_TYPE = stringPreferencesKey("bg_unified_type")
        val BG_PORTRAIT_PATH = stringPreferencesKey("bg_portrait_path")
        val BG_PORTRAIT_TYPE = stringPreferencesKey("bg_portrait_type")
        val BG_LANDSCAPE_PATH = stringPreferencesKey("bg_landscape_path")
        val BG_LANDSCAPE_TYPE = stringPreferencesKey("bg_landscape_type")
        val BG_OPACITY = floatPreferencesKey("bg_opacity")
        val BG_BLUR = floatPreferencesKey("bg_blur")
        val MCP_SERVER_ENABLED = booleanPreferencesKey("mcp_server_enabled")
        val MCP_SERVER_PORT = intPreferencesKey("mcp_server_port")
        val CUSTOM_PAD_LAUNCH_MODE = stringPreferencesKey("custom_pad_launch_mode")
        val BACKGROUND_KEEP_ALIVE = booleanPreferencesKey("background_keep_alive")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val HID_HEARTBEAT_KEEP_ALIVE = booleanPreferencesKey("hid_heartbeat_keep_alive")
        val AI_ASSISTANT_ENABLED = booleanPreferencesKey("ai_assistant_enabled")
        val AI_MCP_ENABLED = booleanPreferencesKey("ai_mcp_enabled")
        val ACTIVE_AI_API_ID = androidx.datastore.preferences.core.longPreferencesKey("active_ai_api_id")
        val AI_THINKING_LEVEL = stringPreferencesKey("ai_thinking_level")
    }

    val settingsFlow: Flow<TouchpadSettings> = dataStore.data.map { prefs ->
        TouchpadSettings(
            pointerSensitivity = prefs[Keys.POINTER_SENSITIVITY] ?: 1.4f,
            scrollSensitivity = prefs[Keys.SCROLL_SENSITIVITY] ?: 1.2f,
            naturalScroll = prefs[Keys.NATURAL_SCROLL] ?: false,
            tapToClick = prefs[Keys.TAP_TO_CLICK] ?: true,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            seededInitialData = prefs[Keys.SEEDED_INITIAL] ?: false,
            themeMode = AppThemeMode.fromName(prefs[Keys.THEME_MODE]),
            themeColor = AppThemeColor.fromName(prefs[Keys.THEME_COLOR]),
            customThemeColorArgb = prefs[Keys.CUSTOM_THEME_COLOR_ARGB] ?: DEFAULT_CUSTOM_COLOR_ARGB,
            backgroundOrientationMode = BackgroundOrientationMode.fromName(prefs[Keys.BG_ORIENTATION_MODE]),
            unifiedBackgroundPath = prefs[Keys.BG_UNIFIED_PATH] ?: "",
            unifiedBackgroundType = BackgroundMediaType.fromName(prefs[Keys.BG_UNIFIED_TYPE]),
            portraitBackgroundPath = prefs[Keys.BG_PORTRAIT_PATH] ?: "",
            portraitBackgroundType = BackgroundMediaType.fromName(prefs[Keys.BG_PORTRAIT_TYPE]),
            landscapeBackgroundPath = prefs[Keys.BG_LANDSCAPE_PATH] ?: "",
            landscapeBackgroundType = BackgroundMediaType.fromName(prefs[Keys.BG_LANDSCAPE_TYPE]),
            backgroundOpacity = (prefs[Keys.BG_OPACITY] ?: 0.55f).coerceIn(0.05f, 1.0f),
            backgroundBlur = (prefs[Keys.BG_BLUR] ?: 0f).coerceIn(0f, 25f),
            mcpServerEnabled = prefs[Keys.MCP_SERVER_ENABLED] ?: false,
            mcpServerPort = (prefs[Keys.MCP_SERVER_PORT] ?: 8765).coerceIn(1024, 65535),
            customPadLaunchMode = CustomPadLaunchMode.fromName(prefs[Keys.CUSTOM_PAD_LAUNCH_MODE]),
            backgroundKeepAlive = prefs[Keys.BACKGROUND_KEEP_ALIVE] ?: true,
            autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
            hidHeartbeatKeepAlive = prefs[Keys.HID_HEARTBEAT_KEEP_ALIVE] ?: true,
            aiAssistantEnabled = prefs[Keys.AI_ASSISTANT_ENABLED] ?: false,
            aiMcpEnabled = prefs[Keys.AI_MCP_ENABLED] ?: true,
            activeAiApiId = prefs[Keys.ACTIVE_AI_API_ID] ?: 0L,
            aiThinkingLevel = AiThinkingLevel.fromName(prefs[Keys.AI_THINKING_LEVEL])
        )
    }

    suspend fun updatePointerSensitivity(value: Float) {
        dataStore.edit { it[Keys.POINTER_SENSITIVITY] = value.coerceIn(0.4f, 3.0f) }
    }

    suspend fun updateScrollSensitivity(value: Float) {
        dataStore.edit { it[Keys.SCROLL_SENSITIVITY] = value.coerceIn(0.4f, 3.0f) }
    }

    suspend fun setNaturalScroll(enabled: Boolean) {
        dataStore.edit { it[Keys.NATURAL_SCROLL] = enabled }
    }

    suspend fun setTapToClick(enabled: Boolean) {
        dataStore.edit { it[Keys.TAP_TO_CLICK] = enabled }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        dataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setThemeColor(color: AppThemeColor) {
        dataStore.edit { it[Keys.THEME_COLOR] = color.name }
    }

    suspend fun setCustomThemeColor(argb: Int) {
        dataStore.edit {
            it[Keys.CUSTOM_THEME_COLOR_ARGB] = argb
            it[Keys.THEME_COLOR] = AppThemeColor.CUSTOM.name
        }
    }

    suspend fun setBackgroundOrientationMode(mode: BackgroundOrientationMode) {
        dataStore.edit { it[Keys.BG_ORIENTATION_MODE] = mode.name }
    }

    suspend fun setBackgroundMedia(slot: BackgroundSlot, path: String, type: BackgroundMediaType) {
        dataStore.edit { prefs ->
            when (slot) {
                BackgroundSlot.UNIFIED -> {
                    prefs[Keys.BG_UNIFIED_PATH] = path
                    prefs[Keys.BG_UNIFIED_TYPE] = type.name
                }
                BackgroundSlot.PORTRAIT -> {
                    prefs[Keys.BG_PORTRAIT_PATH] = path
                    prefs[Keys.BG_PORTRAIT_TYPE] = type.name
                }
                BackgroundSlot.LANDSCAPE -> {
                    prefs[Keys.BG_LANDSCAPE_PATH] = path
                    prefs[Keys.BG_LANDSCAPE_TYPE] = type.name
                }
            }
        }
    }

    suspend fun updateBackgroundOpacity(opacity: Float) {
        dataStore.edit { it[Keys.BG_OPACITY] = opacity.coerceIn(0.05f, 1.0f) }
    }

    suspend fun updateBackgroundBlur(blurDp: Float) {
        dataStore.edit { it[Keys.BG_BLUR] = blurDp.coerceIn(0f, 25f) }
    }

    suspend fun setMcpServerEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.MCP_SERVER_ENABLED] = enabled }
    }

    suspend fun setMcpServerPort(port: Int) {
        dataStore.edit { it[Keys.MCP_SERVER_PORT] = port.coerceIn(1024, 65535) }
    }

    suspend fun setCustomPadLaunchMode(mode: CustomPadLaunchMode) {
        dataStore.edit { it[Keys.CUSTOM_PAD_LAUNCH_MODE] = mode.name }
    }

    suspend fun setBackgroundKeepAlive(enabled: Boolean) {
        dataStore.edit { it[Keys.BACKGROUND_KEEP_ALIVE] = enabled }
    }

    suspend fun setAutoReconnect(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_RECONNECT] = enabled }
    }

    suspend fun setHidHeartbeatKeepAlive(enabled: Boolean) {
        dataStore.edit { it[Keys.HID_HEARTBEAT_KEEP_ALIVE] = enabled }
    }

    suspend fun setAiAssistantEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.AI_ASSISTANT_ENABLED] = enabled }
    }

    suspend fun setAiMcpEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.AI_MCP_ENABLED] = enabled }
    }

    suspend fun setActiveAiApiId(id: Long) {
        dataStore.edit { it[Keys.ACTIVE_AI_API_ID] = id }
    }

    suspend fun setAiThinkingLevel(level: AiThinkingLevel) {
        dataStore.edit { it[Keys.AI_THINKING_LEVEL] = level.name }
    }

    suspend fun restoreFromBackup(restored: TouchpadSettings, resolvedActiveAiId: Long) {
        fun validMedia(path: String, type: BackgroundMediaType): Pair<String, BackgroundMediaType> {
            return if (path.isNotBlank() && type != BackgroundMediaType.NONE && File(path).exists()) {
                path to type
            } else {
                "" to BackgroundMediaType.NONE
            }
        }
        val (uPath, uType) = validMedia(restored.unifiedBackgroundPath, restored.unifiedBackgroundType)
        val (pPath, pType) = validMedia(restored.portraitBackgroundPath, restored.portraitBackgroundType)
        val (lPath, lType) = validMedia(restored.landscapeBackgroundPath, restored.landscapeBackgroundType)

        dataStore.edit { prefs ->
            prefs[Keys.POINTER_SENSITIVITY] = restored.pointerSensitivity.coerceIn(0.4f, 3.0f)
            prefs[Keys.SCROLL_SENSITIVITY] = restored.scrollSensitivity.coerceIn(0.4f, 3.0f)
            prefs[Keys.NATURAL_SCROLL] = restored.naturalScroll
            prefs[Keys.TAP_TO_CLICK] = restored.tapToClick
            prefs[Keys.HAPTIC_FEEDBACK] = restored.hapticFeedback
            prefs[Keys.SEEDED_INITIAL] = true
            prefs[Keys.THEME_MODE] = restored.themeMode.name
            prefs[Keys.THEME_COLOR] = restored.themeColor.name
            prefs[Keys.CUSTOM_THEME_COLOR_ARGB] = restored.customThemeColorArgb
            prefs[Keys.BG_ORIENTATION_MODE] = restored.backgroundOrientationMode.name
            prefs[Keys.BG_UNIFIED_PATH] = uPath
            prefs[Keys.BG_UNIFIED_TYPE] = uType.name
            prefs[Keys.BG_PORTRAIT_PATH] = pPath
            prefs[Keys.BG_PORTRAIT_TYPE] = pType.name
            prefs[Keys.BG_LANDSCAPE_PATH] = lPath
            prefs[Keys.BG_LANDSCAPE_TYPE] = lType.name
            prefs[Keys.BG_OPACITY] = restored.backgroundOpacity.coerceIn(0.05f, 1.0f)
            prefs[Keys.BG_BLUR] = restored.backgroundBlur.coerceIn(0f, 25f)
            prefs[Keys.MCP_SERVER_ENABLED] = restored.mcpServerEnabled
            prefs[Keys.MCP_SERVER_PORT] = restored.mcpServerPort.coerceIn(1024, 65535)
            prefs[Keys.CUSTOM_PAD_LAUNCH_MODE] = restored.customPadLaunchMode.name
            prefs[Keys.BACKGROUND_KEEP_ALIVE] = restored.backgroundKeepAlive
            prefs[Keys.AUTO_RECONNECT] = restored.autoReconnect
            prefs[Keys.HID_HEARTBEAT_KEEP_ALIVE] = restored.hidHeartbeatKeepAlive
            prefs[Keys.AI_ASSISTANT_ENABLED] = restored.aiAssistantEnabled
            prefs[Keys.AI_MCP_ENABLED] = restored.aiMcpEnabled
            prefs[Keys.ACTIVE_AI_API_ID] = resolvedActiveAiId
            prefs[Keys.AI_THINKING_LEVEL] = restored.aiThinkingLevel.name
        }
    }

    suspend fun saveBackgroundFromUri(slot: BackgroundSlot, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val resolver = appContext.contentResolver
        val mime = resolver.getType(uri).orEmpty().lowercase()
        val isVideo = mime.startsWith("video/")
        val mediaType = if (isVideo) BackgroundMediaType.VIDEO else BackgroundMediaType.IMAGE
        val ext = MimeTypeMap.getSingleton()
            .getExtensionFromMimeType(mime)
            ?.takeIf { it.isNotBlank() }
            ?: if (isVideo) "mp4" else "jpg"

        val dir = File(appContext.filesDir, "backgrounds").apply { mkdirs() }
        val prefix = "bg_${slot.name.lowercase()}_"
        val destFile = File(dir, "${prefix}${System.currentTimeMillis()}.$ext")

        val copied = try {
            resolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            destFile.exists() && destFile.length() > 0L
        } catch (_: Exception) {
            destFile.delete()
            false
        }

        if (!copied) return@withContext false

        dir.listFiles()?.forEach { file ->
            if (file.name.startsWith(prefix) && file.absolutePath != destFile.absolutePath) {
                file.delete()
            }
        }

        setBackgroundMedia(slot = slot, path = destFile.absolutePath, type = mediaType)
        true
    }

    suspend fun clearBackground(slot: BackgroundSlot) = withContext(Dispatchers.IO) {
        val dir = File(appContext.filesDir, "backgrounds")
        val prefix = "bg_${slot.name.lowercase()}_"
        dir.listFiles()?.forEach { file ->
            if (file.name.startsWith(prefix)) {
                file.delete()
            }
        }
        setBackgroundMedia(slot = slot, path = "", type = BackgroundMediaType.NONE)
    }

    suspend fun markSeeded() {
        dataStore.edit { it[Keys.SEEDED_INITIAL] = true }
    }
}
