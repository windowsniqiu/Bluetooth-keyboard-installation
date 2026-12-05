package com.example.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "shortcuts")
data class ShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String,
    val modifierMask: Int,
    val hidKeyCode: Int,
    val consumerCode: Int = 0,
    val colorTag: String = "cyan",
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "macro_scripts")
data class MacroScriptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    val repeatCount: Int = 1,
    val defaultStepDelayMs: Int = 120,
    val speedMultiplier: Float = 1.0f,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

enum class MacroStepType(val raw: String, val label: String) {
    KEY_COMBO("KEY_COMBO", "按键/组合键"),
    TEXT("TEXT", "逐字文本"),
    DELAY("DELAY", "延时等待"),
    MEDIA("MEDIA", "媒体控制");

    companion object {
        fun fromRaw(raw: String): MacroStepType =
            entries.firstOrNull { it.raw == raw } ?: KEY_COMBO
    }
}

@Entity(
    tableName = "macro_steps",
    foreignKeys = [
        ForeignKey(
            entity = MacroScriptEntity::class,
            parentColumns = ["id"],
            childColumns = ["scriptId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["scriptId"])]
)
data class MacroStepEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scriptId: Long,
    val stepOrder: Int,
    val stepType: String,
    val label: String,
    val modifierMask: Int = 0,
    val hidKeyCode: Int = 0,
    val consumerCode: Int = 0,
    val textContent: String = "",
    val delayAfterMs: Int = 120,
    val holdMs: Int = 35,
    val pauseBefore: Boolean = false
)

data class MacroScriptWithSteps(
    @Embedded val script: MacroScriptEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "scriptId"
    )
    val steps: List<MacroStepEntity>
) {
    val orderedSteps: List<MacroStepEntity>
        get() = steps.sortedBy { it.stepOrder }
}

@Entity(tableName = "custom_pads")
data class CustomPadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val orientationMode: String = PadOrientation.LANDSCAPE.raw,
    val controlsJson: String = "[]",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

enum class AiApiFormat(val raw: String, val label: String) {
    OPENAI_COMPAT("OPENAI_COMPAT", "OpenAI 兼容"),
    GEMINI("GEMINI", "Gemini 原生"),
    ANTHROPIC("ANTHROPIC", "Claude");

    companion object {
        fun fromRaw(raw: String): AiApiFormat =
            entries.firstOrNull { it.raw == raw } ?: OPENAI_COMPAT
    }
}

@Entity(tableName = "ai_api_profiles")
data class AiApiProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val format: String = AiApiFormat.OPENAI_COMPAT.raw,
    val baseUrl: String,
    val apiKey: String,
    val modelName: String,
    val importedModelsJson: String = "[]",
    val systemPrompt: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ai_chat_messages")
data class AiChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String,
    val content: String,
    val thinkingContent: String = "",
    val modelLabel: String = "",
    val thinkingLevelLabel: String = "",
    val isError: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
