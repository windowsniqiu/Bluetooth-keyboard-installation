package com.example.data

import com.example.hid.HidKeyCodes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class InputRepository(
    private val shortcutDao: ShortcutDao,
    private val macroScriptDao: MacroScriptDao,
    private val customPadDao: CustomPadDao,
    private val aiApiProfileDao: AiApiProfileDao,
    private val aiChatMessageDao: AiChatMessageDao,
    val preferencesRepository: PreferencesRepository
) {
    val shortcuts: Flow<List<ShortcutEntity>> = shortcutDao.observeAll()
    val macroScripts: Flow<List<MacroScriptWithSteps>> = macroScriptDao.observeAllWithSteps()
    val customPads: Flow<List<CustomPadEntity>> = customPadDao.observeAll()
    val aiApiProfiles: Flow<List<AiApiProfileEntity>> = aiApiProfileDao.observeAll()
    val aiChatMessages: Flow<List<AiChatMessageEntity>> = aiChatMessageDao.observeAll()

    suspend fun ensureSeededIfFirstLaunch() {
        val prefs = preferencesRepository.settingsFlow.first()
        if (prefs.seededInitialData) return

        if (shortcutDao.count() == 0) {
            shortcutDao.insertAll(defaultShortcuts())
        }
        preferencesRepository.markSeeded()
    }

    suspend fun saveShortcut(shortcut: ShortcutEntity): Long = shortcutDao.upsert(shortcut)

    suspend fun deleteShortcut(id: Long) = shortcutDao.deleteById(id)

    suspend fun saveScript(script: MacroScriptEntity, steps: List<MacroStepEntity>): Long =
        macroScriptDao.saveScriptWithSteps(script, steps)

    suspend fun updateScriptSpeed(scriptId: Long, speed: Float) =
        macroScriptDao.updateSpeedMultiplier(scriptId, speed)

    suspend fun updateStepPauseBefore(stepId: Long, pauseBefore: Boolean) =
        macroScriptDao.updateStepPauseBefore(stepId, pauseBefore)

    suspend fun duplicateScript(source: MacroScriptWithSteps): Long {
        val clonedScript = source.script.copy(
            id = 0L,
            name = "${source.script.name} (副本)"
        )
        val clonedSteps = source.orderedSteps.map {
            it.copy(id = 0L, scriptId = 0L)
        }
        return macroScriptDao.saveScriptWithSteps(clonedScript, clonedSteps)
    }

    suspend fun deleteScript(scriptId: Long) = macroScriptDao.deleteScriptById(scriptId)

    suspend fun saveCustomPad(pad: CustomPadEntity): Long =
        customPadDao.upsert(pad.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deleteCustomPad(id: Long) = customPadDao.deleteById(id)

    suspend fun saveAiApiProfile(profile: AiApiProfileEntity): Long {
        val now = System.currentTimeMillis()
        val normalized = if (profile.id == 0L) {
            profile.copy(createdAt = now, updatedAt = now)
        } else {
            profile.copy(updatedAt = now)
        }
        return aiApiProfileDao.upsert(normalized)
    }

    suspend fun deleteAiApiProfile(id: Long) = aiApiProfileDao.deleteById(id)

    suspend fun insertAiChatMessage(message: AiChatMessageEntity): Long =
        aiChatMessageDao.insert(message)

    suspend fun clearAiChatMessages() = aiChatMessageDao.clearAll()

    suspend fun exportFullBackupJson(): String {
        val settings = preferencesRepository.settingsFlow.first()
        val currentShortcuts = shortcutDao.observeAll().first()
        val currentScripts = macroScriptDao.observeAllWithSteps().first()
        val currentPads = customPadDao.observeAll().first()
        val currentProfiles = aiApiProfileDao.observeAll().first()
        val currentMessages = aiChatMessageDao.observeAll().first()
        return AppBackupCodec.encode(
            settings = settings,
            shortcuts = currentShortcuts,
            scripts = currentScripts,
            customPads = currentPads,
            aiApiProfiles = currentProfiles,
            aiChatMessages = currentMessages
        )
    }

    suspend fun restoreFromBackup(data: AppBackupData): BackupRestoreSummary {
        shortcutDao.deleteAll()
        if (data.shortcuts.isNotEmpty()) {
            shortcutDao.insertAll(data.shortcuts.mapIndexed { index, sc ->
                sc.copy(id = 0L, sortOrder = if (sc.sortOrder == 0) index else sc.sortOrder)
            })
        }

        macroScriptDao.deleteAllSteps()
        macroScriptDao.deleteAllScripts()
        data.scripts.forEach { (script, steps) ->
            macroScriptDao.saveScriptWithSteps(script.copy(id = 0L), steps.map { it.copy(id = 0L, scriptId = 0L) })
        }

        customPadDao.deleteAll()
        data.customPads.forEach { pad ->
            val now = System.currentTimeMillis()
            customPadDao.upsert(pad.copy(id = 0L, createdAt = now, updatedAt = now))
        }

        aiApiProfileDao.deleteAll()
        val restoredProfileIds = mutableListOf<Long>()
        data.aiApiProfiles.forEach { profile ->
            val savedId = saveAiApiProfile(profile.copy(id = 0L))
            restoredProfileIds.add(savedId)
        }
        val resolvedActiveId = when {
            data.activeAiApiIndex in restoredProfileIds.indices -> restoredProfileIds[data.activeAiApiIndex]
            restoredProfileIds.isNotEmpty() -> restoredProfileIds.first()
            else -> 0L
        }

        aiChatMessageDao.clearAll()
        data.aiChatMessages.forEach { msg ->
            aiChatMessageDao.insert(msg.copy(id = 0L))
        }

        preferencesRepository.restoreFromBackup(data.settings, resolvedActiveId)

        return BackupRestoreSummary(
            shortcutCount = data.shortcuts.size,
            scriptCount = data.scripts.size,
            customPadCount = data.customPads.size,
            aiApiCount = data.aiApiProfiles.size,
            aiMessageCount = data.aiChatMessages.size
        )
    }

    private fun defaultShortcuts(): List<ShortcutEntity> = listOf(
        ShortcutEntity(
            name = "复制",
            category = "常用编辑",
            modifierMask = HidKeyCodes.MOD_CTRL,
            hidKeyCode = HidKeyCodes.KEY_C,
            colorTag = "cyan",
            sortOrder = 1
        ),
        ShortcutEntity(
            name = "粘贴",
            category = "常用编辑",
            modifierMask = HidKeyCodes.MOD_CTRL,
            hidKeyCode = HidKeyCodes.KEY_V,
            colorTag = "cyan",
            sortOrder = 2
        ),
        ShortcutEntity(
            name = "撤销",
            category = "常用编辑",
            modifierMask = HidKeyCodes.MOD_CTRL,
            hidKeyCode = HidKeyCodes.KEY_Z,
            colorTag = "amber",
            sortOrder = 3
        ),
        ShortcutEntity(
            name = "全选",
            category = "常用编辑",
            modifierMask = HidKeyCodes.MOD_CTRL,
            hidKeyCode = HidKeyCodes.KEY_A,
            colorTag = "cyan",
            sortOrder = 4
        ),
        ShortcutEntity(
            name = "保存",
            category = "常用编辑",
            modifierMask = HidKeyCodes.MOD_CTRL,
            hidKeyCode = HidKeyCodes.KEY_S,
            colorTag = "emerald",
            sortOrder = 5
        ),
        ShortcutEntity(
            name = "切换窗口",
            category = "窗口标签",
            modifierMask = HidKeyCodes.MOD_ALT,
            hidKeyCode = HidKeyCodes.KEY_TAB,
            colorTag = "violet",
            sortOrder = 6
        ),
        ShortcutEntity(
            name = "新建标签页",
            category = "窗口标签",
            modifierMask = HidKeyCodes.MOD_CTRL,
            hidKeyCode = HidKeyCodes.KEY_T,
            colorTag = "violet",
            sortOrder = 7
        ),
        ShortcutEntity(
            name = "关闭标签页",
            category = "窗口标签",
            modifierMask = HidKeyCodes.MOD_CTRL,
            hidKeyCode = HidKeyCodes.KEY_W,
            colorTag = "rose",
            sortOrder = 8
        ),
        ShortcutEntity(
            name = "区域截图",
            category = "窗口标签",
            modifierMask = HidKeyCodes.MOD_GUI or HidKeyCodes.MOD_SHIFT,
            hidKeyCode = HidKeyCodes.KEY_S,
            colorTag = "amber",
            sortOrder = 9
        ),
        ShortcutEntity(
            name = "命令面板",
            category = "编程效率",
            modifierMask = HidKeyCodes.MOD_CTRL or HidKeyCodes.MOD_SHIFT,
            hidKeyCode = HidKeyCodes.KEY_P,
            colorTag = "cyan",
            sortOrder = 10
        ),
        ShortcutEntity(
            name = "注释/取消",
            category = "编程效率",
            modifierMask = HidKeyCodes.MOD_CTRL,
            hidKeyCode = HidKeyCodes.KEY_SLASH,
            colorTag = "emerald",
            sortOrder = 11
        ),
        ShortcutEntity(
            name = "播放 / 暂停",
            category = "媒体控制",
            modifierMask = 0,
            hidKeyCode = 0,
            consumerCode = HidKeyCodes.CONSUMER_PLAY_PAUSE,
            colorTag = "emerald",
            sortOrder = 12
        ),
        ShortcutEntity(
            name = "系统静音",
            category = "媒体控制",
            modifierMask = 0,
            hidKeyCode = 0,
            consumerCode = HidKeyCodes.CONSUMER_MUTE,
            colorTag = "rose",
            sortOrder = 13
        )
    )
}
