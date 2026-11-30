package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.AppThemeColor
import com.example.data.AppThemeMode
import com.example.data.BackgroundOrientationMode
import com.example.data.BackgroundSlot
import com.example.data.CustomPadEntity
import com.example.data.InputRepository
import com.example.data.MacroScriptEntity
import com.example.data.MacroScriptWithSteps
import com.example.data.MacroStepEntity
import com.example.data.MacroStepType
import com.example.data.PreferencesRepository
import com.example.data.ShortcutEntity
import com.example.data.TouchpadSettings
import com.example.hid.BluetoothHidController
import com.example.hid.HidConnectionState
import com.example.hid.HidKeyCodes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class KeyboardLayoutMode(val title: String) {
    QWERTY("主键盘"),
    NAV_FUNC("功能与方向"),
    NUMPAD("数字小键盘")
}

data class KeyboardUiState(
    val latchedModifiers: Int = 0,
    val lockedModifiers: Int = 0,
    val quickText: String = "",
    val layoutMode: KeyboardLayoutMode = KeyboardLayoutMode.QWERTY,
    val lastKeyLabel: String = "准备就绪",
    val isSendingText: Boolean = false
) {
    val effectiveModifiers: Int
        get() = latchedModifiers or lockedModifiers
}

data class MacroExecutionState(
    val isRunning: Boolean = false,
    val scriptId: Long = 0L,
    val scriptName: String = "",
    val currentLoop: Int = 0,
    val totalLoops: Int = 1,
    val currentStepIndex: Int = 0,
    val totalSteps: Int = 0,
    val currentStepLabel: String = ""
)

class MainViewModel(
    private val hidController: BluetoothHidController,
    private val repository: InputRepository
) : ViewModel() {

    val hidState: StateFlow<HidConnectionState> = hidController.state

    val touchpadSettings: StateFlow<TouchpadSettings> = repository.preferencesRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = TouchpadSettings()
        )

    val shortcuts: StateFlow<List<ShortcutEntity>> = repository.shortcuts
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val macroScripts: StateFlow<List<MacroScriptWithSteps>> = repository.macroScripts
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val customPads: StateFlow<List<CustomPadEntity>> = repository.customPads
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _selectedCustomPadId = MutableStateFlow(0L)
    val selectedCustomPadId: StateFlow<Long> = _selectedCustomPadId.asStateFlow()

    private val _keyboardState = MutableStateFlow(KeyboardUiState())
    val keyboardState: StateFlow<KeyboardUiState> = _keyboardState.asStateFlow()

    private val _macroExecution = MutableStateFlow(MacroExecutionState())
    val macroExecution: StateFlow<MacroExecutionState> = _macroExecution.asStateFlow()

    private var macroJob: Job? = null
    private var textJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureSeededIfFirstLaunch()
        }
        hidController.registerHidApp()
    }

    // ==================== Bluetooth HID Connection ====================

    fun requiredPermissions(): Array<String> = hidController.requiredPermissions()

    fun onPermissionsResult() {
        hidController.refreshState()
        hidController.registerHidApp()
    }

    fun refreshBluetooth() {
        hidController.refreshState()
        hidController.registerHidApp()
    }

    fun connectHost(address: String) {
        hidController.connectHost(address)
    }

    fun disconnectHost() {
        hidController.disconnectHost()
    }

    fun releaseAllKeys() {
        _keyboardState.update { it.copy(latchedModifiers = 0, lockedModifiers = 0, lastKeyLabel = "全键已释放") }
        hidController.releaseAll()
    }

    // ==================== Keyboard Operations ====================

    fun setKeyboardLayoutMode(mode: KeyboardLayoutMode) {
        _keyboardState.update { it.copy(layoutMode = mode) }
    }

    fun updateQuickText(text: String) {
        _keyboardState.update { it.copy(quickText = text) }
    }

    fun tapModifier(modBit: Int, displayLabel: String) {
        val state = _keyboardState.value
        val isActive = ((state.lockedModifiers or state.latchedModifiers) and modBit) != 0
        if (isActive) {
            _keyboardState.update {
                it.copy(
                    lockedModifiers = it.lockedModifiers and modBit.inv(),
                    latchedModifiers = it.latchedModifiers and modBit.inv(),
                    lastKeyLabel = "释放 $displayLabel"
                )
            }
            return
        }

        val combinedMods = state.effectiveModifiers or modBit
        val label = if (state.effectiveModifiers == 0) {
            displayLabel
        } else {
            HidKeyCodes.formatShortcutLabel(combinedMods, 0)
        }
        _keyboardState.update {
            it.copy(
                latchedModifiers = 0,
                lastKeyLabel = label
            )
        }
        viewModelScope.launch {
            hidController.tapKey(combinedMods, keyCode = 0, holdMs = 30L, labelHint = label)
        }
    }

    fun setModifierLockMode(modBit: Int, permanentLock: Boolean) {
        _keyboardState.update { state ->
            if (permanentLock) {
                val nowLocked = state.lockedModifiers xor modBit
                val nowLatched = state.latchedModifiers and modBit.inv()
                state.copy(lockedModifiers = nowLocked, latchedModifiers = nowLatched)
            } else {
                val nowLatched = state.latchedModifiers xor modBit
                val nowLocked = state.lockedModifiers and modBit.inv()
                state.copy(latchedModifiers = nowLatched, lockedModifiers = nowLocked)
            }
        }
    }

    fun tapKey(usageId: Int, displayLabel: String? = null) {
        val currentMods = _keyboardState.value.effectiveModifiers
        val label = HidKeyCodes.formatShortcutLabel(currentMods, usageId)
        _keyboardState.update {
            it.copy(
                latchedModifiers = 0, // clear one-shot latched modifiers after key tap
                lastKeyLabel = displayLabel?.takeIf { currentMods == 0 } ?: label
            )
        }
        viewModelScope.launch {
            hidController.tapKey(currentMods, usageId, holdMs = 28L, labelHint = label)
        }
    }

    fun tapConsumerKey(consumerCode: Int) {
        val label = HidKeyCodes.findKeyLabel(0, consumerCode)
        _keyboardState.update { it.copy(lastKeyLabel = label) }
        viewModelScope.launch {
            hidController.sendConsumerKey(consumerCode)
        }
    }

    fun sendQuickText() {
        val text = _keyboardState.value.quickText
        if (text.isEmpty()) return
        textJob?.cancel()
        textJob = viewModelScope.launch {
            _keyboardState.update { it.copy(isSendingText = true, lastKeyLabel = "逐字发送 (${text.length} 字符)") }
            try {
                hidController.sendTextSequential(text, charDelayMs = 30L)
                _keyboardState.update { it.copy(quickText = "", isSendingText = false, lastKeyLabel = "文本发送完成") }
            } finally {
                _keyboardState.update { it.copy(isSendingText = false) }
            }
        }
    }

    // ==================== Touchpad Operations ====================

    fun sendMouseMove(dx: Int, dy: Int, buttons: Int = 0) {
        if (dx == 0 && dy == 0 && buttons == 0) return
        hidController.sendMouseReport(buttons = buttons, dx = dx, dy = dy, wheel = 0)
    }

    fun sendMouseButtonsState(buttons: Int) {
        hidController.sendMouseReport(buttons = buttons, dx = 0, dy = 0, wheel = 0)
    }

    fun sendScrollWheel(delta: Int) {
        if (delta == 0) return
        val adjusted = if (touchpadSettings.value.naturalScroll) -delta else delta
        hidController.sendMouseReport(buttons = 0, dx = 0, dy = 0, wheel = adjusted)
    }

    fun clickMouseButton(buttonMask: Int) {
        viewModelScope.launch {
            hidController.clickMouse(buttonMask)
        }
    }

    fun triggerThreeFingerSwipe(isUp: Boolean) {
        viewModelScope.launch {
            if (isUp) {
                // Task View (Win + Tab)
                hidController.tapKey(HidKeyCodes.MOD_GUI, HidKeyCodes.KEY_TAB, labelHint = "Win + Tab (多任务视图)")
            } else {
                // Show Desktop (Win + D)
                hidController.tapKey(HidKeyCodes.MOD_GUI, HidKeyCodes.KEY_D, labelHint = "Win + D (显示桌面)")
            }
        }
    }

    fun updatePointerSensitivity(value: Float) {
        viewModelScope.launch { repository.preferencesRepository.updatePointerSensitivity(value) }
    }

    fun updateScrollSensitivity(value: Float) {
        viewModelScope.launch { repository.preferencesRepository.updateScrollSensitivity(value) }
    }

    fun setNaturalScroll(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesRepository.setNaturalScroll(enabled) }
    }

    fun setTapToClick(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesRepository.setTapToClick(enabled) }
    }

    fun setHapticFeedback(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesRepository.setHapticFeedback(enabled) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { repository.preferencesRepository.setThemeMode(mode) }
    }

    fun setThemeColor(color: AppThemeColor) {
        viewModelScope.launch { repository.preferencesRepository.setThemeColor(color) }
    }

    fun setCustomThemeColor(argb: Int) {
        viewModelScope.launch { repository.preferencesRepository.setCustomThemeColor(argb) }
    }

    fun setBackgroundOrientationMode(mode: BackgroundOrientationMode) {
        viewModelScope.launch { repository.preferencesRepository.setBackgroundOrientationMode(mode) }
    }

    fun setBackgroundMediaFromUri(slot: BackgroundSlot, uri: Uri) {
        viewModelScope.launch { repository.preferencesRepository.saveBackgroundFromUri(slot, uri) }
    }

    fun clearBackgroundMedia(slot: BackgroundSlot) {
        viewModelScope.launch { repository.preferencesRepository.clearBackground(slot) }
    }

    fun updateBackgroundOpacity(opacity: Float) {
        viewModelScope.launch { repository.preferencesRepository.updateBackgroundOpacity(opacity) }
    }

    fun updateBackgroundBlur(blurDp: Float) {
        viewModelScope.launch { repository.preferencesRepository.updateBackgroundBlur(blurDp) }
    }

    // ==================== Custom Shortcuts ====================

    fun triggerShortcut(shortcut: ShortcutEntity) {
        viewModelScope.launch {
            if (shortcut.consumerCode > 0) {
                hidController.sendConsumerKey(shortcut.consumerCode)
            } else {
                hidController.tapKey(
                    modifierMask = shortcut.modifierMask,
                    keyCode = shortcut.hidKeyCode,
                    holdMs = 35L,
                    labelHint = "${shortcut.name} (${HidKeyCodes.formatShortcutLabel(shortcut.modifierMask, shortcut.hidKeyCode)})"
                )
            }
        }
    }

    fun saveShortcut(shortcut: ShortcutEntity) {
        viewModelScope.launch {
            repository.saveShortcut(shortcut)
        }
    }

    fun deleteShortcut(id: Long) {
        viewModelScope.launch {
            repository.deleteShortcut(id)
        }
    }

    // ==================== Macro Automation Scripts ====================

    fun runScript(scriptWithSteps: MacroScriptWithSteps) {
        val steps = scriptWithSteps.orderedSteps
        if (steps.isEmpty()) return
        macroJob?.cancel()

        val script = scriptWithSteps.script
        val targetLoops = script.repeatCount

        macroJob = viewModelScope.launch {
            try {
                var loopIndex = 1
                while (targetLoops == 0 || loopIndex <= targetLoops) {
                    steps.forEachIndexed { idx, step ->
                        _macroExecution.value = MacroExecutionState(
                            isRunning = true,
                            scriptId = script.id,
                            scriptName = script.name,
                            currentLoop = loopIndex,
                            totalLoops = targetLoops,
                            currentStepIndex = idx,
                            totalSteps = steps.size,
                            currentStepLabel = step.label
                        )
                        executeSingleMacroStep(step)
                    }
                    loopIndex++
                }
            } catch (e: CancellationException) {
                hidController.releaseAll()
                throw e
            } finally {
                _macroExecution.value = MacroExecutionState()
            }
        }
    }

    private suspend fun executeSingleMacroStep(step: MacroStepEntity) {
        when (MacroStepType.fromRaw(step.stepType)) {
            MacroStepType.KEY_COMBO -> {
                hidController.tapKey(
                    modifierMask = step.modifierMask,
                    keyCode = step.hidKeyCode,
                    holdMs = step.holdMs.toLong().coerceAtLeast(15L),
                    labelHint = step.label
                )
            }
            MacroStepType.TEXT -> {
                hidController.sendTextSequential(
                    text = step.textContent,
                    charDelayMs = step.holdMs.toLong().coerceAtLeast(20L)
                )
            }
            MacroStepType.MEDIA -> {
                if (step.consumerCode > 0) {
                    hidController.sendConsumerKey(
                        consumerCode = step.consumerCode,
                        holdMs = step.holdMs.toLong().coerceAtLeast(20L)
                    )
                }
            }
            MacroStepType.DELAY -> {
                // Pure delay step
            }
        }
        val postDelay = step.delayAfterMs.toLong().coerceAtLeast(0L)
        if (postDelay > 0L) {
            delay(postDelay)
        }
    }

    fun stopScript() {
        macroJob?.cancel()
        macroJob = null
        hidController.releaseAll()
        _macroExecution.value = MacroExecutionState()
    }

    fun saveScript(script: MacroScriptEntity, steps: List<MacroStepEntity>) {
        viewModelScope.launch {
            repository.saveScript(script, steps)
        }
    }

    fun duplicateScript(scriptWithSteps: MacroScriptWithSteps) {
        viewModelScope.launch {
            repository.duplicateScript(scriptWithSteps)
        }
    }

    fun deleteScript(scriptId: Long) {
        if (_macroExecution.value.isRunning && _macroExecution.value.scriptId == scriptId) {
            stopScript()
        }
        viewModelScope.launch {
            repository.deleteScript(scriptId)
        }
    }

    fun selectCustomPad(id: Long) {
        _selectedCustomPadId.value = id
    }

    fun saveCustomPad(pad: CustomPadEntity) {
        viewModelScope.launch {
            val savedId = repository.saveCustomPad(pad)
            _selectedCustomPadId.value = savedId
        }
    }

    fun deleteCustomPad(id: Long) {
        viewModelScope.launch {
            repository.deleteCustomPad(id)
            if (_selectedCustomPadId.value == id) {
                _selectedCustomPadId.value = 0L
            }
        }
    }

    fun updateGamepadKeyboardState(modifierMask: Int, keyCodes: IntArray, labelHint: String?) {
        hidController.sendKeyboardReport(modifierMask, keyCodes, labelHint)
    }

    fun updateGamepadMouseState(buttons: Int, dx: Int = 0, dy: Int = 0) {
        hidController.sendMouseReport(buttons = buttons, dx = dx, dy = dy, wheel = 0)
    }

    fun releaseAllGamepadInput() {
        hidController.releaseAll()
    }

    override fun onCleared() {
        super.onCleared()
        macroJob?.cancel()
        textJob?.cancel()
        hidController.release()
    }

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val appContext = context.applicationContext
                    val db = AppDatabase.getInstance(appContext)
                    val prefs = PreferencesRepository(appContext)
                    val repo = InputRepository(
                        db.shortcutDao(),
                        db.macroScriptDao(),
                        db.customPadDao(),
                        prefs
                    )
                    val hid = BluetoothHidController(appContext)
                    return MainViewModel(hid, repo) as T
                }
            }
    }
}
