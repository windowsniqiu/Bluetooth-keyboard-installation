package com.example.data

import com.example.hid.HidKeyCodes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class InputRepository(
    private val shortcutDao: ShortcutDao,
    private val macroScriptDao: MacroScriptDao,
    val preferencesRepository: PreferencesRepository
) {
    val shortcuts: Flow<List<ShortcutEntity>> = shortcutDao.observeAll()
    val macroScripts: Flow<List<MacroScriptWithSteps>> = macroScriptDao.observeAllWithSteps()

    suspend fun ensureSeededIfFirstLaunch() {
        val prefs = preferencesRepository.settingsFlow.first()
        if (prefs.seededInitialData) return

        if (shortcutDao.count() == 0) {
            shortcutDao.insertAll(defaultShortcuts())
        }
        if (macroScriptDao.count() == 0) {
            seedDefaultScripts()
        }
        preferencesRepository.markSeeded()
    }

    suspend fun saveShortcut(shortcut: ShortcutEntity): Long = shortcutDao.upsert(shortcut)

    suspend fun deleteShortcut(id: Long) = shortcutDao.deleteById(id)

    suspend fun saveScript(script: MacroScriptEntity, steps: List<MacroStepEntity>): Long =
        macroScriptDao.saveScriptWithSteps(script, steps)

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

    private suspend fun seedDefaultScripts() {
        macroScriptDao.saveScriptWithSteps(
            script = MacroScriptEntity(
                name = "打开终端并查看 Git 状态",
                description = "按预设步骤依次调出运行框、打开终端并输入 git status 回车",
                repeatCount = 1,
                defaultStepDelayMs = 200
            ),
            steps = listOf(
                MacroStepEntity(
                    scriptId = 0,
                    stepOrder = 0,
                    stepType = MacroStepType.KEY_COMBO.raw,
                    label = "Win + R",
                    modifierMask = HidKeyCodes.MOD_GUI,
                    hidKeyCode = HidKeyCodes.KEY_R,
                    delayAfterMs = 450,
                    holdMs = 40
                ),
                MacroStepEntity(
                    scriptId = 0,
                    stepOrder = 1,
                    stepType = MacroStepType.TEXT.raw,
                    label = "输入 \"cmd\"",
                    textContent = "cmd",
                    delayAfterMs = 150,
                    holdMs = 25
                ),
                MacroStepEntity(
                    scriptId = 0,
                    stepOrder = 2,
                    stepType = MacroStepType.KEY_COMBO.raw,
                    label = "Enter",
                    hidKeyCode = HidKeyCodes.KEY_ENTER,
                    delayAfterMs = 700,
                    holdMs = 35
                ),
                MacroStepEntity(
                    scriptId = 0,
                    stepOrder = 3,
                    stepType = MacroStepType.TEXT.raw,
                    label = "输入 \"git status\"",
                    textContent = "git status",
                    delayAfterMs = 120,
                    holdMs = 25
                ),
                MacroStepEntity(
                    scriptId = 0,
                    stepOrder = 4,
                    stepType = MacroStepType.KEY_COMBO.raw,
                    label = "Enter",
                    hidKeyCode = HidKeyCodes.KEY_ENTER,
                    delayAfterMs = 100,
                    holdMs = 35
                )
            )
        )

        macroScriptDao.saveScriptWithSteps(
            script = MacroScriptEntity(
                name = "自动翻页与截屏连拍",
                description = "每隔 800ms 依次按下右方向键，适合演示文档自动切换",
                repeatCount = 3,
                defaultStepDelayMs = 300
            ),
            steps = listOf(
                MacroStepEntity(
                    scriptId = 0,
                    stepOrder = 0,
                    stepType = MacroStepType.KEY_COMBO.raw,
                    label = "Right →",
                    hidKeyCode = HidKeyCodes.KEY_RIGHT,
                    delayAfterMs = 800,
                    holdMs = 35
                ),
                MacroStepEntity(
                    scriptId = 0,
                    stepOrder = 1,
                    stepType = MacroStepType.DELAY.raw,
                    label = "延时 300ms",
                    delayAfterMs = 300,
                    holdMs = 0
                )
            )
        )
    }
}
