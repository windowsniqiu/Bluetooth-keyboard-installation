package com.example

import com.example.data.AiApiFormat
import com.example.data.AiApiProfileEntity
import com.example.data.AiChatMessageEntity
import com.example.data.AiThinkingLevel
import com.example.data.AppBackupCodec
import com.example.data.AppThemeColor
import com.example.data.AppThemeMode
import com.example.data.CustomPadEntity
import com.example.data.CustomPadLaunchMode
import com.example.data.MacroScriptEntity
import com.example.data.MacroScriptWithSteps
import com.example.data.MacroStepEntity
import com.example.data.MacroStepType
import com.example.data.PadOrientation
import com.example.data.ShortcutEntity
import com.example.data.TouchpadSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppBackupCodecTest {
    @Test
    fun encodeAndDecodeRoundTripPreservesAllConfig() {
        val profile1 = AiApiProfileEntity(
            id = 10L,
            name = "DeepSeek",
            format = AiApiFormat.OPENAI_COMPAT.raw,
            baseUrl = "https://api.deepseek.com",
            apiKey = "sk-test",
            modelName = "deepseek-reasoner",
            importedModelsJson = "[\"deepseek-reasoner\",\"deepseek-chat\"]",
            systemPrompt = "helpful"
        )
        val settings = TouchpadSettings(
            pointerSensitivity = 2.1f,
            scrollSensitivity = 1.6f,
            naturalScroll = true,
            tapToClick = false,
            hapticFeedback = true,
            themeMode = AppThemeMode.DARK,
            themeColor = AppThemeColor.BLUE,
            mcpServerEnabled = true,
            mcpServerPort = 9001,
            customPadLaunchMode = CustomPadLaunchMode.FLOATING,
            aiAssistantEnabled = true,
            aiMcpEnabled = true,
            activeAiApiId = 10L,
            aiThinkingLevel = AiThinkingLevel.HIGH
        )
        val shortcuts = listOf(
            ShortcutEntity(id = 1L, name = "复制", category = "编辑", modifierMask = 1, hidKeyCode = 6)
        )
        val scripts = listOf(
            MacroScriptWithSteps(
                script = MacroScriptEntity(id = 2L, name = "测试宏", description = "desc", repeatCount = 3, speedMultiplier = 1.5f),
                steps = listOf(
                    MacroStepEntity(scriptId = 2L, stepOrder = 0, stepType = MacroStepType.TEXT.raw, label = "文本", textContent = "hi", pauseBefore = true)
                )
            )
        )
        val pads = listOf(
            CustomPadEntity(id = 3L, name = "FPS", orientationMode = PadOrientation.LANDSCAPE.raw, controlsJson = "[]")
        )
        val messages = listOf(
            AiChatMessageEntity(id = 4L, role = "assistant", content = "ok", thinkingContent = "thought")
        )

        val encoded = AppBackupCodec.encode(
            settings = settings,
            shortcuts = shortcuts,
            scripts = scripts,
            customPads = pads,
            aiApiProfiles = listOf(profile1),
            aiChatMessages = messages
        )

        val decodedResult = AppBackupCodec.decode(encoded)
        assertTrue(decodedResult.isSuccess)
        val decoded = decodedResult.getOrThrow()

        assertEquals(2.1f, decoded.settings.pointerSensitivity, 0.01f)
        assertEquals(true, decoded.settings.naturalScroll)
        assertEquals(AppThemeMode.DARK, decoded.settings.themeMode)
        assertEquals(9001, decoded.settings.mcpServerPort)
        assertEquals(CustomPadLaunchMode.FLOATING, decoded.settings.customPadLaunchMode)
        assertEquals(true, decoded.settings.aiAssistantEnabled)
        assertEquals(true, decoded.settings.aiMcpEnabled)
        assertEquals(AiThinkingLevel.HIGH, decoded.settings.aiThinkingLevel)
        assertEquals(0, decoded.activeAiApiIndex)
        assertEquals(1, decoded.shortcuts.size)
        assertEquals(1, decoded.scripts.size)
        assertEquals(1.5f, decoded.scripts.first().first.speedMultiplier, 0.01f)
        assertEquals(1, decoded.scripts.first().second.size)
        assertEquals(true, decoded.scripts.first().second.first().pauseBefore)
        assertEquals(1, decoded.customPads.size)
        assertEquals(1, decoded.aiApiProfiles.size)
        assertEquals("sk-test", decoded.aiApiProfiles.first().apiKey)
        assertEquals("[\"deepseek-reasoner\",\"deepseek-chat\"]", decoded.aiApiProfiles.first().importedModelsJson)
        assertEquals(1, decoded.aiChatMessages.size)
        assertEquals("thought", decoded.aiChatMessages.first().thinkingContent)
    }

    @Test
    fun decodeInvalidJsonReturnsFailure() {
        val result = AppBackupCodec.decode("{\"foo\": 123}")
        assertTrue(result.isFailure)
    }
}
