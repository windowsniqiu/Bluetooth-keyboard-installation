package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.AiChatClient
import com.example.ai.ModelProbeResult
import com.example.data.AiApiFormat
import com.example.data.AiApiProfileEntity
import com.example.data.AiChatMessageEntity
import com.example.data.AiThinkingLevel
import com.example.data.AppBackupCodec
import com.example.data.AppDatabase
import com.example.data.AppThemeColor
import com.example.data.AppThemeMode
import com.example.data.BackgroundOrientationMode
import com.example.data.BackgroundSlot
import com.example.data.CustomPadEntity
import com.example.data.CustomPadLaunchMode
import com.example.data.InputRepository
import com.example.data.MacroScriptEntity
import com.example.data.MacroScriptWithSteps
import com.example.data.MacroStepEntity
import com.example.data.MacroStepType
import com.example.data.PreferencesRepository
import com.example.data.ScriptCodec
import com.example.data.ShortcutEntity
import com.example.data.TouchpadSettings
import com.example.hid.BluetoothHidController
import com.example.hid.HidConnectionState
import com.example.hid.HidKeepAliveService
import com.example.hid.HidKeyCodes
import com.example.hid.HostConnectionStatus
import com.example.mcp.LocalMcpServer
import com.example.mcp.McpActionBridge
import com.example.mcp.McpServerStatus
import com.example.ui.overlay.CustomPadOverlayService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToLong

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
    val isPaused: Boolean = false,
    val scriptId: Long = 0L,
    val scriptName: String = "",
    val currentLoop: Int = 0,
    val totalLoops: Int = 1,
    val currentStepIndex: Int = 0,
    val totalSteps: Int = 0,
    val currentStepLabel: String = ""
)

data class AiChatUiState(
    val isSending: Boolean = false,
    val errorMessage: String? = null
)

class MainViewModel(
    private val appContext: Context,
    private val hidController: BluetoothHidController,
    private val repository: InputRepository
) : ViewModel() {

    val hidState: StateFlow<HidConnectionState> = hidController.state
    val isKeepAliveRunning: StateFlow<Boolean> = HidKeepAliveService.runningFlow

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

    val aiApiProfiles: StateFlow<List<AiApiProfileEntity>> = repository.aiApiProfiles
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val aiChatMessages: StateFlow<List<AiChatMessageEntity>> = repository.aiChatMessages
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _selectedCustomPadId = MutableStateFlow(0L)
    val selectedCustomPadId: StateFlow<Long> = _selectedCustomPadId.asStateFlow()

    private val _editingCustomPad = MutableStateFlow<CustomPadEntity?>(null)
    val editingCustomPad: StateFlow<CustomPadEntity?> = _editingCustomPad.asStateFlow()

    private val _playingCustomPad = MutableStateFlow<CustomPadEntity?>(null)
    val playingCustomPad: StateFlow<CustomPadEntity?> = _playingCustomPad.asStateFlow()

    private val _keyboardState = MutableStateFlow(KeyboardUiState())
    val keyboardState: StateFlow<KeyboardUiState> = _keyboardState.asStateFlow()

    private val _macroExecution = MutableStateFlow(MacroExecutionState())
    val macroExecution: StateFlow<MacroExecutionState> = _macroExecution.asStateFlow()

    private val _aiChatState = MutableStateFlow(AiChatUiState())
    val aiChatState: StateFlow<AiChatUiState> = _aiChatState.asStateFlow()

    private val _aiModelProbes = MutableStateFlow<Map<String, ModelProbeResult>>(emptyMap())
    val aiModelProbes: StateFlow<Map<String, ModelProbeResult>> = _aiModelProbes.asStateFlow()

    private val _isAppReady = MutableStateFlow(false)
    val isAppReady: StateFlow<Boolean> = _isAppReady.asStateFlow()

    private var macroJob: Job? = null
    private var textJob: Job? = null
    private var aiChatJob: Job? = null
    private val aiChatClient = AiChatClient()
    private val liveScriptSpeeds = ConcurrentHashMap<Long, Float>()
    private val isMacroPausedFlow = MutableStateFlow(false)
    @Volatile
    private var pendingJumpStepIndex: Int? = null

    private val mcpBridge = object : McpActionBridge {
        override suspend fun getStatusJson(): JSONObject {
            val hid = hidState.value
            val currentScripts = repository.macroScripts.first()
            val currentShortcuts = repository.shortcuts.first()
            val currentPads = repository.customPads.first()
            return JSONObject().apply {
                put("bluetoothEnabled", hid.bluetoothEnabled)
                put("hasPermissions", hid.hasPermissions)
                put("connectionStatus", hid.connectionStatus.name)
                put("connectedHostName", hid.connectedHostName ?: JSONObject.NULL)
                put("scriptCount", currentScripts.size)
                put("shortcutCount", currentShortcuts.size)
                put("customPadCount", currentPads.size)
                put("isMacroRunning", _macroExecution.value.isRunning)
                put("isMacroPaused", _macroExecution.value.isPaused)
            }
        }

        override suspend fun listScriptsJson(): JSONArray {
            val list = repository.macroScripts.first()
            return JSONArray().apply {
                list.forEach { put(ScriptCodec.scriptToJson(it)) }
            }
        }

        override suspend fun getScriptJson(scriptId: Long): JSONObject? {
            val found = repository.macroScripts.first().firstOrNull { it.script.id == scriptId } ?: return null
            return ScriptCodec.scriptToJson(found)
        }

        override suspend fun saveScript(
            id: Long?,
            name: String,
            description: String,
            repeatCount: Int,
            defaultStepDelayMs: Int,
            steps: List<MacroStepEntity>
        ): Long {
            val existing = id?.let { targetId ->
                repository.macroScripts.first().firstOrNull { it.script.id == targetId }?.script
            }
            val entity = if (existing != null) {
                existing.copy(
                    name = name,
                    description = description,
                    repeatCount = repeatCount,
                    defaultStepDelayMs = defaultStepDelayMs
                )
            } else {
                MacroScriptEntity(
                    name = name,
                    description = description,
                    repeatCount = repeatCount,
                    defaultStepDelayMs = defaultStepDelayMs
                )
            }
            return repository.saveScript(entity, steps)
        }

        override suspend fun deleteScript(scriptId: Long): Boolean {
            val exists = repository.macroScripts.first().any { it.script.id == scriptId }
            if (!exists) return false
            if (_macroExecution.value.isRunning && _macroExecution.value.scriptId == scriptId) {
                stopScript()
            }
            repository.deleteScript(scriptId)
            return true
        }

        override suspend fun runScript(scriptId: Long, startStepIndex: Int): Boolean {
            val target = repository.macroScripts.first().firstOrNull { it.script.id == scriptId } ?: return false
            if (target.orderedSteps.isEmpty()) return false
            this@MainViewModel.runScript(target, startStepIndex)
            return true
        }

        override suspend fun pauseScript(): Boolean {
            val running = _macroExecution.value.isRunning && !_macroExecution.value.isPaused
            if (running) {
                this@MainViewModel.pauseScript()
            }
            return running
        }

        override suspend fun resumeScript(): Boolean {
            val paused = _macroExecution.value.isRunning && _macroExecution.value.isPaused
            if (paused) {
                this@MainViewModel.resumeScript()
            }
            return paused
        }

        override suspend fun stopScript() {
            this@MainViewModel.stopScript()
        }

        override suspend fun listShortcutsJson(): JSONArray {
            val items = repository.shortcuts.first()
            return JSONArray().apply {
                items.forEach { sc ->
                    put(
                        JSONObject().apply {
                            put("id", sc.id)
                            put("name", sc.name)
                            put("category", sc.category)
                            put("modifierMask", sc.modifierMask)
                            put("hidKeyCode", sc.hidKeyCode)
                            put("consumerCode", sc.consumerCode)
                            put("label", HidKeyCodes.formatShortcutLabel(sc.modifierMask, sc.hidKeyCode, sc.consumerCode))
                            put("colorTag", sc.colorTag)
                        }
                    )
                }
            }
        }

        override suspend fun saveShortcut(
            id: Long?,
            name: String,
            category: String,
            modifierMask: Int,
            hidKeyCode: Int,
            consumerCode: Int,
            colorTag: String
        ): Long {
            val entity = ShortcutEntity(
                id = id ?: 0L,
                name = name,
                category = category,
                modifierMask = modifierMask,
                hidKeyCode = hidKeyCode,
                consumerCode = consumerCode,
                colorTag = colorTag
            )
            return repository.saveShortcut(entity)
        }

        override suspend fun triggerShortcut(shortcutId: Long): Boolean {
            val target = repository.shortcuts.first().firstOrNull { it.id == shortcutId } ?: return false
            this@MainViewModel.triggerShortcut(target)
            return true
        }

        override suspend fun sendKeys(modifierMask: Int, hidKeyCode: Int, consumerCode: Int, holdMs: Long) {
            if (consumerCode > 0) {
                hidController.sendConsumerKey(consumerCode, holdMs = holdMs)
            } else {
                hidController.tapKey(
                    modifierMask = modifierMask,
                    keyCode = hidKeyCode,
                    holdMs = holdMs,
                    labelHint = HidKeyCodes.formatShortcutLabel(modifierMask, hidKeyCode)
                )
            }
        }

        override suspend fun typeText(text: String, charDelayMs: Long) {
            hidController.sendTextSequential(text, charDelayMs = charDelayMs)
        }

        override suspend fun releaseAllKeys() {
            this@MainViewModel.releaseAllKeys()
        }

        override suspend fun listCustomPadsJson(): JSONArray {
            val list = repository.customPads.first()
            return JSONArray().apply {
                list.forEach { pad ->
                    put(
                        JSONObject().apply {
                            put("id", pad.id)
                            put("name", pad.name)
                            put("orientationMode", pad.orientationMode)
                            put("controlsJson", pad.controlsJson)
                        }
                    )
                }
            }
        }

        override suspend fun saveCustomPad(
            id: Long?,
            name: String,
            orientationMode: String,
            controlsJson: String
        ): Long {
            val existing = id?.let { targetId ->
                repository.customPads.first().firstOrNull { it.id == targetId }
            }
            val entity = if (existing != null) {
                existing.copy(
                    name = name,
                    orientationMode = orientationMode,
                    controlsJson = controlsJson
                )
            } else {
                CustomPadEntity(
                    name = name,
                    orientationMode = orientationMode,
                    controlsJson = controlsJson
                )
            }
            return repository.saveCustomPad(entity)
        }
    }

    private val mcpServer = LocalMcpServer(mcpBridge)
    val mcpStatus: StateFlow<McpServerStatus> = mcpServer.status

    init {
        viewModelScope.launch {
            try {
                repository.ensureSeededIfFirstLaunch()
                repository.preferencesRepository.settingsFlow.first()
            } finally {
                _isAppReady.value = true
            }
        }
        viewModelScope.launch {
            repository.preferencesRepository.settingsFlow
                .map { it.mcpServerEnabled to it.mcpServerPort }
                .distinctUntilChanged()
                .collect { (enabled, port) ->
                    if (enabled) {
                        mcpServer.start(port)
                    } else {
                        mcpServer.stop()
                    }
                }
        }
        viewModelScope.launch {
            repository.preferencesRepository.settingsFlow
                .map { it.autoReconnect }
                .distinctUntilChanged()
                .collect { enabled ->
                    hidController.setAutoReconnectEnabled(enabled)
                }
        }
        viewModelScope.launch {
            combine(
                repository.preferencesRepository.settingsFlow,
                hidController.state,
                mcpServer.status,
                CustomPadOverlayService.runningFlow
            ) { settings, hid, mcp, overlayRunning ->
                val sessionActive = hid.hasSessionTarget ||
                    hid.connectionStatus == HostConnectionStatus.CONNECTED ||
                    hid.connectionStatus == HostConnectionStatus.CONNECTING ||
                    overlayRunning ||
                    mcp.isRunning
                val shouldRun = settings.backgroundKeepAlive &&
                    hid.hasPermissions &&
                    hid.bluetoothEnabled &&
                    sessionActive
                Triple(shouldRun, settings.hidHeartbeatKeepAlive, hid.hasPermissions)
            }
                .distinctUntilChanged()
                .collect { (shouldRun, heartbeatEnabled, hasPerm) ->
                    HidKeepAliveService.sync(
                        context = appContext,
                        shouldRun = shouldRun,
                        heartbeatEnabled = heartbeatEnabled,
                        hasBluetoothPermission = hasPerm
                    )
                }
        }
        hidController.registerHidApp()
    }

    // ==================== Bluetooth HID Connection ====================

    fun requiredPermissions(): Array<String> = hidController.requiredPermissions()

    fun onAppForegrounded() {
        hidController.onAppForegrounded()
    }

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

    fun setMcpServerEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesRepository.setMcpServerEnabled(enabled) }
    }

    fun setMcpServerPort(port: Int) {
        viewModelScope.launch { repository.preferencesRepository.setMcpServerPort(port) }
    }

    fun setCustomPadLaunchMode(mode: CustomPadLaunchMode) {
        viewModelScope.launch { repository.preferencesRepository.setCustomPadLaunchMode(mode) }
    }

    fun setBackgroundKeepAlive(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesRepository.setBackgroundKeepAlive(enabled) }
    }

    fun setAutoReconnect(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesRepository.setAutoReconnect(enabled) }
    }

    fun setHidHeartbeatKeepAlive(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesRepository.setHidHeartbeatKeepAlive(enabled) }
    }

    fun setAiAssistantEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesRepository.setAiAssistantEnabled(enabled) }
    }

    fun setAiMcpEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesRepository.setAiMcpEnabled(enabled) }
    }

    fun selectAiApiProfile(id: Long) {
        viewModelScope.launch { repository.preferencesRepository.setActiveAiApiId(id) }
    }

    fun setAiThinkingLevel(level: AiThinkingLevel) {
        viewModelScope.launch { repository.preferencesRepository.setAiThinkingLevel(level) }
    }

    fun saveAiApiProfile(profile: AiApiProfileEntity) {
        viewModelScope.launch {
            val normalizedModelsJson = AiChatClient.encodeImportedModels(
                models = AiChatClient.decodeImportedModels(profile),
                activeModel = profile.modelName
            )
            val savedId = repository.saveAiApiProfile(
                profile.copy(importedModelsJson = normalizedModelsJson)
            )
            if (profile.id == 0L || touchpadSettings.value.activeAiApiId == 0L) {
                repository.preferencesRepository.setActiveAiApiId(savedId)
            }
        }
    }

    fun switchAiModel(profileId: Long, modelName: String) {
        val cleanModel = modelName.trim()
        if (cleanModel.isEmpty()) return
        val profile = aiApiProfiles.value.firstOrNull { it.id == profileId } ?: return
        viewModelScope.launch {
            val updatedJson = AiChatClient.encodeImportedModels(
                models = AiChatClient.decodeImportedModels(profile),
                activeModel = cleanModel
            )
            repository.saveAiApiProfile(
                profile.copy(
                    modelName = cleanModel,
                    importedModelsJson = updatedJson
                )
            )
            if (touchpadSettings.value.activeAiApiId != profileId) {
                repository.preferencesRepository.setActiveAiApiId(profileId)
            }
        }
    }

    fun importAiModels(profileId: Long, models: List<String>, activeModel: String? = null) {
        val cleanList = models.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanList.isEmpty()) return
        val profile = aiApiProfiles.value.firstOrNull { it.id == profileId } ?: return
        viewModelScope.launch {
            val existing = AiChatClient.decodeImportedModels(profile)
            val merged = (existing + cleanList).distinct()
            val targetModel = activeModel?.trim()?.takeIf { it.isNotEmpty() }
                ?: profile.modelName.trim().ifEmpty { merged.first() }
            val updatedJson = AiChatClient.encodeImportedModels(merged, targetModel)
            repository.saveAiApiProfile(
                profile.copy(
                    modelName = targetModel,
                    importedModelsJson = updatedJson
                )
            )
        }
    }

    fun probeAiModel(profile: AiApiProfileEntity, modelName: String = profile.modelName) {
        val targetModel = modelName.trim()
        if (targetModel.isEmpty()) return
        val key = "${profile.id}::$targetModel"
        _aiModelProbes.update { current ->
            current + (key to ModelProbeResult(modelName = targetModel, isTesting = true))
        }
        viewModelScope.launch {
            val res = aiChatClient.probeModel(profile, targetModel)
            _aiModelProbes.update { current ->
                current + (key to res)
            }
        }
    }

    fun probeAllAiModels(profile: AiApiProfileEntity) {
        val models = AiChatClient.decodeImportedModels(profile)
        if (models.isEmpty()) return
        _aiModelProbes.update { current ->
            val next = current.toMutableMap()
            models.forEach { m ->
                next["${profile.id}::$m"] = ModelProbeResult(modelName = m, isTesting = true)
            }
            next
        }
        viewModelScope.launch {
            val semaphore = Semaphore(3)
            coroutineScope {
                models.map { m ->
                    async {
                        semaphore.withPermit {
                            val res = aiChatClient.probeModel(profile, m)
                            _aiModelProbes.update { current ->
                                current + ("${profile.id}::$m" to res)
                            }
                        }
                    }
                }.awaitAll()
            }
        }
    }

    fun deleteAiApiProfile(id: Long) {
        viewModelScope.launch {
            repository.deleteAiApiProfile(id)
            if (touchpadSettings.value.activeAiApiId == id) {
                val fallback = repository.aiApiProfiles.first().firstOrNull { it.id != id }?.id ?: 0L
                repository.preferencesRepository.setActiveAiApiId(fallback)
            }
        }
    }

    fun testAiApiProfile(profile: AiApiProfileEntity, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val probe = aiChatClient.probeModel(profile, profile.modelName)
            if (profile.id != 0L && profile.modelName.isNotBlank()) {
                _aiModelProbes.update { current ->
                    current + ("${profile.id}::${profile.modelName.trim()}" to probe)
                }
            }
            if (probe.available == true) {
                val latencyText = probe.latencyMs?.let { "${it}ms" } ?: ""
                val msg = if (probe.message.isNotBlank()) "可用 ($latencyText)：${probe.message}" else "可用 ($latencyText)"
                onResult(true, msg)
            } else {
                onResult(false, probe.message.ifBlank { "连接失败" })
            }
        }
    }

    fun fetchAiModels(
        baseUrl: String,
        format: AiApiFormat,
        apiKey: String,
        onResult: (Result<List<String>>) -> Unit
    ) {
        viewModelScope.launch {
            val res = aiChatClient.fetchModels(baseUrl = baseUrl, format = format, apiKey = apiKey)
            onResult(res)
        }
    }

    fun sendAiMessage(prompt: String) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty() || _aiChatState.value.isSending) return
        val profiles = aiApiProfiles.value
        val activeId = touchpadSettings.value.activeAiApiId
        val activeProfile = profiles.firstOrNull { it.id == activeId } ?: profiles.firstOrNull()
        if (activeProfile == null) {
            _aiChatState.value = AiChatUiState(isSending = false, errorMessage = "请先添加至少一个自定义 AI API")
            return
        }
        val thinkingLevel = touchpadSettings.value.aiThinkingLevel
        val useMcpTools = touchpadSettings.value.aiMcpEnabled
        val previousHistory = aiChatMessages.value

        aiChatJob?.cancel()
        aiChatJob = viewModelScope.launch {
            _aiChatState.value = AiChatUiState(isSending = true, errorMessage = null)
            repository.insertAiChatMessage(
                AiChatMessageEntity(
                    role = "user",
                    content = cleanPrompt,
                    thinkingLevelLabel = thinkingLevel.label
                )
            )
            try {
                val result = aiChatClient.sendChat(
                    profile = activeProfile,
                    history = previousHistory,
                    userPrompt = cleanPrompt,
                    thinkingLevel = thinkingLevel,
                    mcpTools = if (useMcpTools) mcpServer.toolsCatalog() else null,
                    onToolCall = if (useMcpTools) {
                        { toolName, args -> mcpServer.callToolForAi(toolName, args) }
                    } else {
                        null
                    }
                )
                result.fold(
                    onSuccess = { completion ->
                        repository.insertAiChatMessage(
                            AiChatMessageEntity(
                                role = "assistant",
                                content = completion.content.ifBlank { "(空回复)" },
                                thinkingContent = completion.thinkingContent,
                                modelLabel = activeProfile.modelName,
                                thinkingLevelLabel = thinkingLevel.label,
                                isError = false
                            )
                        )
                        _aiChatState.value = AiChatUiState(isSending = false, errorMessage = null)
                    },
                    onFailure = { err ->
                        val msg = err.message ?: "请求失败"
                        repository.insertAiChatMessage(
                            AiChatMessageEntity(
                                role = "assistant",
                                content = "请求失败：$msg",
                                modelLabel = activeProfile.modelName,
                                thinkingLevelLabel = thinkingLevel.label,
                                isError = true
                            )
                        )
                        _aiChatState.value = AiChatUiState(isSending = false, errorMessage = msg)
                    }
                )
            } catch (e: CancellationException) {
                _aiChatState.value = AiChatUiState(isSending = false, errorMessage = null)
                throw e
            }
        }
    }

    fun stopAiGeneration() {
        aiChatJob?.cancel()
        aiChatJob = null
        _aiChatState.value = AiChatUiState(isSending = false, errorMessage = null)
    }

    fun clearAiChat() {
        stopAiGeneration()
        viewModelScope.launch {
            repository.clearAiChatMessages()
        }
    }

    fun sendAiTextToHost(text: String) {
        if (text.isBlank()) return
        textJob?.cancel()
        textJob = viewModelScope.launch {
            hidController.sendTextSequential(text, charDelayMs = 24L)
        }
    }

    fun exportFullBackup(onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            try {
                val json = repository.exportFullBackupJson()
                onResult(Result.success(json))
            } catch (e: Exception) {
                onResult(Result.failure(e))
            }
        }
    }

    fun importFullBackup(rawJson: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val parsed = AppBackupCodec.decode(rawJson)
            parsed.fold(
                onSuccess = { data ->
                    try {
                        stopScript()
                        stopAiGeneration()
                        val summary = repository.restoreFromBackup(data)
                        onResult(
                            true,
                            "恢复完成：快捷键 ${summary.shortcutCount} 个、脚本 ${summary.scriptCount} 个、自定义键位 ${summary.customPadCount} 个、AI 接口 ${summary.aiApiCount} 个"
                        )
                    } catch (e: Exception) {
                        onResult(false, "恢复失败：${e.message ?: "写入配置出错"}")
                    }
                },
                onFailure = { err ->
                    onResult(false, err.message ?: "备份格式无效")
                }
            )
        }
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

    fun updateScriptSpeed(scriptId: Long, speed: Float, persist: Boolean = true) {
        val clamped = ((speed.coerceIn(0.2f, 5.0f) * 10f).toInt().coerceIn(2, 50)) / 10f
        liveScriptSpeeds[scriptId] = clamped
        if (persist) {
            viewModelScope.launch {
                repository.updateScriptSpeed(scriptId, clamped)
            }
        }
    }

    private suspend fun awaitIfMacroPaused() {
        if (isMacroPausedFlow.value) {
            isMacroPausedFlow.first { !it }
        }
    }

    private suspend fun delayInterruptibly(totalMs: Long): Boolean {
        var remaining = totalMs
        while (remaining > 0L) {
            awaitIfMacroPaused()
            if (pendingJumpStepIndex != null) return false
            val slice = minOf(remaining, 40L)
            delay(slice)
            remaining -= slice
        }
        return pendingJumpStepIndex == null
    }

    fun runScript(scriptWithSteps: MacroScriptWithSteps, startStepIndex: Int = 0) {
        val steps = scriptWithSteps.orderedSteps
        if (steps.isEmpty()) return
        macroJob?.cancel()
        isMacroPausedFlow.value = false
        pendingJumpStepIndex = null

        val script = scriptWithSteps.script
        val targetLoops = script.repeatCount

        macroJob = viewModelScope.launch {
            try {
                var loopIndex = 1
                var nextStartStep = startStepIndex.coerceIn(0, steps.lastIndex)
                var skipPauseOnEntry = startStepIndex > 0
                while (targetLoops == 0 || loopIndex <= targetLoops) {
                    val loopSteps = macroScripts.value
                        .firstOrNull { it.script.id == script.id }
                        ?.orderedSteps
                        ?.takeIf { it.isNotEmpty() }
                        ?: steps
                    var stepIdx = nextStartStep.coerceIn(0, loopSteps.lastIndex)
                    nextStartStep = 0
                    while (stepIdx < loopSteps.size) {
                        val initialJump = pendingJumpStepIndex
                        if (initialJump != null) {
                            pendingJumpStepIndex = null
                            stepIdx = initialJump.coerceIn(0, loopSteps.lastIndex)
                            skipPauseOnEntry = true
                        }
                        val liveSteps = macroScripts.value
                            .firstOrNull { it.script.id == script.id }
                            ?.orderedSteps
                            ?.takeIf { it.isNotEmpty() }
                            ?: loopSteps
                        if (stepIdx >= liveSteps.size) break
                        val step = liveSteps[stepIdx]
                        if (step.pauseBefore && !skipPauseOnEntry) {
                            isMacroPausedFlow.value = true
                            hidController.releaseAll()
                        }
                        skipPauseOnEntry = false
                        _macroExecution.value = MacroExecutionState(
                            isRunning = true,
                            isPaused = isMacroPausedFlow.value,
                            scriptId = script.id,
                            scriptName = script.name,
                            currentLoop = loopIndex,
                            totalLoops = targetLoops,
                            currentStepIndex = stepIdx,
                            totalSteps = liveSteps.size,
                            currentStepLabel = step.label
                        )
                        awaitIfMacroPaused()
                        val postPauseJump = pendingJumpStepIndex
                        if (postPauseJump != null) {
                            pendingJumpStepIndex = null
                            stepIdx = postPauseJump.coerceIn(0, liveSteps.lastIndex)
                            skipPauseOnEntry = true
                            continue
                        }
                        val activeSpeed = (
                            liveScriptSpeeds[script.id]
                                ?: macroScripts.value.firstOrNull { it.script.id == script.id }?.script?.speedMultiplier
                                ?: script.speedMultiplier
                            ).coerceIn(0.2f, 5.0f)
                        executeSingleMacroStep(step, activeSpeed)
                        val postStepJump = pendingJumpStepIndex
                        if (postStepJump != null) {
                            pendingJumpStepIndex = null
                            stepIdx = postStepJump.coerceIn(0, liveSteps.lastIndex)
                            skipPauseOnEntry = true
                            continue
                        }
                        stepIdx++
                    }
                    loopIndex++
                }
            } catch (e: CancellationException) {
                hidController.releaseAll()
                throw e
            } finally {
                isMacroPausedFlow.value = false
                pendingJumpStepIndex = null
                _macroExecution.value = MacroExecutionState()
            }
        }
    }

    private suspend fun executeSingleMacroStep(step: MacroStepEntity, speed: Float) {
        val safeSpeed = speed.coerceIn(0.2f, 5.0f)
        val scaledHoldMs = (step.holdMs / safeSpeed).roundToLong().coerceAtLeast(10L)
        when (MacroStepType.fromRaw(step.stepType)) {
            MacroStepType.KEY_COMBO -> {
                hidController.tapKey(
                    modifierMask = step.modifierMask,
                    keyCode = step.hidKeyCode,
                    holdMs = scaledHoldMs.coerceAtLeast(15L),
                    labelHint = step.label
                )
            }
            MacroStepType.TEXT -> {
                hidController.sendTextSequential(
                    text = step.textContent,
                    charDelayMs = scaledHoldMs,
                    onBeforeChar = {
                        awaitIfMacroPaused()
                        pendingJumpStepIndex == null
                    }
                )
            }
            MacroStepType.MEDIA -> {
                if (step.consumerCode > 0) {
                    hidController.sendConsumerKey(
                        consumerCode = step.consumerCode,
                        holdMs = scaledHoldMs.coerceAtLeast(15L)
                    )
                }
            }
            MacroStepType.DELAY -> {
            }
        }
        val postDelay = (step.delayAfterMs / safeSpeed).roundToLong().coerceAtLeast(0L)
        if (postDelay > 0L) {
            delayInterruptibly(postDelay)
        }
    }

    fun pauseScript() {
        val current = _macroExecution.value
        if (!current.isRunning || current.isPaused) return
        isMacroPausedFlow.value = true
        hidController.releaseAll()
        _macroExecution.value = current.copy(isPaused = true)
    }

    fun resumeScript() {
        val current = _macroExecution.value
        if (!current.isRunning || !current.isPaused) return
        _macroExecution.value = current.copy(isPaused = false)
        isMacroPausedFlow.value = false
    }

    fun jumpToScriptStep(stepIndex: Int, autoResume: Boolean = true) {
        val current = _macroExecution.value
        if (!current.isRunning) return
        val targetSteps = macroScripts.value
            .firstOrNull { it.script.id == current.scriptId }
            ?.orderedSteps
            ?: return
        if (targetSteps.isEmpty()) return
        val clamped = stepIndex.coerceIn(0, targetSteps.lastIndex)
        pendingJumpStepIndex = clamped
        _macroExecution.value = current.copy(
            isPaused = !autoResume,
            currentStepIndex = clamped,
            totalSteps = targetSteps.size,
            currentStepLabel = targetSteps[clamped].label
        )
        if (autoResume) {
            isMacroPausedFlow.value = false
        } else {
            isMacroPausedFlow.value = true
            hidController.releaseAll()
        }
    }

    fun toggleStepPauseBefore(stepId: Long, pauseBefore: Boolean) {
        if (stepId <= 0L) return
        viewModelScope.launch {
            repository.updateStepPauseBefore(stepId, pauseBefore)
        }
    }

    fun stopScript() {
        isMacroPausedFlow.value = false
        pendingJumpStepIndex = null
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

    fun openCustomPadEditor(pad: CustomPadEntity) {
        _editingCustomPad.value = pad
    }

    fun closeCustomPadEditor() {
        _editingCustomPad.value = null
    }

    fun launchCustomPad(pad: CustomPadEntity) {
        _playingCustomPad.value = pad
    }

    fun exitCustomPadPlay() {
        _playingCustomPad.value = null
    }

    fun saveCustomPad(pad: CustomPadEntity) {
        viewModelScope.launch {
            val savedId = repository.saveCustomPad(pad)
            _selectedCustomPadId.value = savedId
        }
    }

    fun importCustomPads(pads: List<CustomPadEntity>) {
        if (pads.isEmpty()) return
        viewModelScope.launch {
            var lastId = _selectedCustomPadId.value
            pads.forEach { pad ->
                lastId = repository.saveCustomPad(pad)
            }
            if (lastId != 0L) {
                _selectedCustomPadId.value = lastId
            }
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
        mcpServer.stop()
        macroJob?.cancel()
        textJob?.cancel()
        aiChatJob?.cancel()
        if (!CustomPadOverlayService.isRunning && !HidKeepAliveService.isRunning) {
            hidController.release()
        }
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
                        db.aiApiProfileDao(),
                        db.aiChatMessageDao(),
                        prefs
                    )
                    val hid = BluetoothHidController.getInstance(appContext)
                    return MainViewModel(appContext, hid, repo) as T
                }
            }
    }
}
