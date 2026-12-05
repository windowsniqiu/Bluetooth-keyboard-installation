package com.example.hid

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppQosSettings
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

enum class HostConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    DISCONNECTING
}

data class BondedHostDevice(
    val name: String,
    val address: String,
    val isConnected: Boolean = false
)

data class HidLogEntry(
    val timestamp: String,
    val summary: String,
    val isLiveSent: Boolean
)

data class HidConnectionState(
    val hardwareAvailable: Boolean = true,
    val apiSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P,
    val bluetoothEnabled: Boolean = false,
    val hasPermissions: Boolean = false,
    val appRegistered: Boolean = false,
    val connectionStatus: HostConnectionStatus = HostConnectionStatus.DISCONNECTED,
    val connectedHostName: String? = null,
    val connectedHostAddress: String? = null,
    val bondedDevices: List<BondedHostDevice> = emptyList(),
    val lastPacketPreview: String = "等待输入指令",
    val packetCount: Long = 0L,
    val recentLogs: List<HidLogEntry> = emptyList(),
    val statusError: String? = null,
    val hasSessionTarget: Boolean = false
)

class BluetoothHidController(context: Context) {

    private val appContext = context.applicationContext
    private val bluetoothManager: BluetoothManager? =
        appContext.getSystemService(BluetoothManager::class.java)
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter
    private val hidExecutor = Executors.newSingleThreadExecutor()
    private val controllerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val timeFormatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private var hidDeviceProxy: BluetoothHidDevice? = null
    private var connectedDevice: BluetoothDevice? = null
    private var isReceiverRegistered = false
    private var isRegisteringProxy = false

    @Volatile
    private var userRequestedDisconnect = false
    @Volatile
    private var autoReconnectEnabled = true
    @Volatile
    private var lastTargetAddress: String? = null
    @Volatile
    private var lastReportSentAtMs: Long = 0L

    private var reconnectJob: Job? = null

    private val _state = MutableStateFlow(HidConnectionState())
    val state: StateFlow<HidConnectionState> = _state.asStateFlow()

    private val btReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val btState = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    if (btState == BluetoothAdapter.STATE_OFF || btState == BluetoothAdapter.STATE_TURNING_OFF) {
                        reconnectJob?.cancel()
                        hidDeviceProxy = null
                        connectedDevice = null
                        isRegisteringProxy = false
                        _state.update {
                            it.copy(
                                appRegistered = false,
                                connectionStatus = HostConnectionStatus.DISCONNECTED,
                                connectedHostName = null,
                                connectedHostAddress = null,
                                hasSessionTarget = false
                            )
                        }
                    }
                    refreshState()
                    if (bluetoothAdapter?.isEnabled == true && hasBluetoothPermissions() && hidDeviceProxy == null) {
                        registerHidApp()
                    }
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    refreshState()
                    if (bluetoothAdapter?.isEnabled == true && hasBluetoothPermissions() && hidDeviceProxy == null) {
                        registerHidApp()
                    }
                }
            }
        }
    }

    init {
        registerReceivers()
        refreshState()
    }

    private fun registerReceivers() {
        if (isReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        try {
            ContextCompat.registerReceiver(
                appContext,
                btReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
            isReceiverRegistered = true
        } catch (e: Exception) {
            Log.w(TAG, "Failed to register Bluetooth receiver", e)
        }
    }

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
        } else {
            arrayOf(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN
            )
        }
    }

    fun hasBluetoothPermissions(): Boolean {
        return requiredPermissions().all { perm ->
            ContextCompat.checkSelfPermission(appContext, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshState() {
        val adapter = bluetoothAdapter
        val hasPerm = hasBluetoothPermissions()
        val enabled = adapter?.isEnabled == true
        val bonded = if (adapter != null && enabled && hasPerm) {
            try {
                adapter.bondedDevices.orEmpty().map { dev ->
                    BondedHostDevice(
                        name = dev.name?.takeIf { it.isNotBlank() } ?: "未知设备",
                        address = dev.address,
                        isConnected = connectedDevice?.address == dev.address &&
                            _state.value.connectionStatus == HostConnectionStatus.CONNECTED
                    )
                }.sortedByDescending { it.isConnected }
            } catch (e: SecurityException) {
                emptyList()
            }
        } else {
            emptyList()
        }

        _state.update { current ->
            current.copy(
                hardwareAvailable = adapter != null,
                apiSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P,
                bluetoothEnabled = enabled,
                hasPermissions = hasPerm,
                bondedDevices = bonded
            )
        }
    }

    fun setAutoReconnectEnabled(enabled: Boolean) {
        autoReconnectEnabled = enabled
        if (!enabled) {
            reconnectJob?.cancel()
        }
    }

    fun onAppForegrounded() {
        refreshState()
        val adapter = bluetoothAdapter ?: return
        if (!hasBluetoothPermissions() || !adapter.isEnabled) return
        if (hidDeviceProxy == null || !_state.value.appRegistered) {
            registerHidApp()
        } else if (!userRequestedDisconnect &&
            autoReconnectEnabled &&
            lastTargetAddress != null &&
            _state.value.connectionStatus == HostConnectionStatus.DISCONNECTED
        ) {
            scheduleAutoReconnect(initialDelayMs = 400L)
        }
    }

    fun registerHidApp() {
        refreshState()
        val adapter = bluetoothAdapter ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            _state.update { it.copy(statusError = "蓝牙 HID 设备模式需要 Android 9.0 (API 28) 及以上系统") }
            return
        }
        if (!hasBluetoothPermissions() || !adapter.isEnabled) return
        if (hidDeviceProxy != null && _state.value.appRegistered) return
        if (isRegisteringProxy && hidDeviceProxy == null) return

        val existingProxy = hidDeviceProxy
        if (existingProxy != null && !_state.value.appRegistered) {
            registerAppDescriptor(existingProxy)
            return
        }

        isRegisteringProxy = true
        try {
            val requested = adapter.getProfileProxy(appContext, profileListener, BluetoothProfile.HID_DEVICE)
            if (!requested) {
                isRegisteringProxy = false
            }
        } catch (e: SecurityException) {
            isRegisteringProxy = false
            _state.update { it.copy(statusError = "缺少蓝牙连接权限，请授予权限后重试") }
        } catch (e: Exception) {
            isRegisteringProxy = false
            _state.update { it.copy(statusError = "初始化蓝牙 HID 失败: ${e.message}") }
        }
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            isRegisteringProxy = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val hidDevice = proxy as? BluetoothHidDevice ?: return
                hidDeviceProxy = hidDevice
                registerAppDescriptor(hidDevice)
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                isRegisteringProxy = false
                hidDeviceProxy = null
                connectedDevice = null
                _state.update {
                    it.copy(
                        appRegistered = false,
                        connectionStatus = HostConnectionStatus.DISCONNECTED,
                        connectedHostName = null,
                        connectedHostAddress = null
                    )
                }
                if (!userRequestedDisconnect &&
                    autoReconnectEnabled &&
                    lastTargetAddress != null &&
                    bluetoothAdapter?.isEnabled == true &&
                    hasBluetoothPermissions()
                ) {
                    appendLog("HID 通道被系统重置，正在自动恢复连接...", isLive = false)
                    scheduleAutoReconnect(initialDelayMs = 1000L)
                }
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    @SuppressLint("MissingPermission")
    private fun registerAppDescriptor(hidDevice: BluetoothHidDevice) {
        if (!hasBluetoothPermissions()) return
        val sdp = BluetoothHidDeviceAppSdpSettings(
            "BlueDeck HID",
            "Wireless Keyboard & Touchpad",
            "BlueDeck",
            BluetoothHidDevice.SUBCLASS1_COMBO,
            HidReportDescriptor.DESCRIPTOR
        )
        val qosOut = BluetoothHidDeviceAppQosSettings(
            BluetoothHidDeviceAppQosSettings.SERVICE_BEST_EFFORT,
            800,
            9,
            0,
            11250,
            BluetoothHidDeviceAppQosSettings.MAX
        )

        val callback = object : BluetoothHidDevice.Callback() {
            override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
                super.onAppStatusChanged(pluggedDevice, registered)
                if (registered && pluggedDevice != null) {
                    connectedDevice = pluggedDevice
                    lastTargetAddress = pluggedDevice.address
                }
                _state.update {
                    it.copy(
                        appRegistered = registered,
                        statusError = if (registered) null else "HID 服务注册已停止",
                        hasSessionTarget = it.hasSessionTarget || (registered && pluggedDevice != null)
                    )
                }
                appendLog(
                    if (registered) "HID 服务已就绪（键盘+触控板+媒体键）" else "HID 服务未注册",
                    isLive = registered
                )
                refreshState()
                if (registered &&
                    !userRequestedDisconnect &&
                    autoReconnectEnabled &&
                    lastTargetAddress != null &&
                    _state.value.connectionStatus == HostConnectionStatus.DISCONNECTED
                ) {
                    scheduleAutoReconnect(initialDelayMs = 600L)
                }
            }

            override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
                super.onConnectionStateChanged(device, state)
                val status = when (state) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        connectedDevice = device
                        device?.address?.let { lastTargetAddress = it }
                        userRequestedDisconnect = false
                        reconnectJob?.cancel()
                        lastReportSentAtMs = SystemClock.elapsedRealtime()
                        HostConnectionStatus.CONNECTED
                    }
                    BluetoothProfile.STATE_CONNECTING -> HostConnectionStatus.CONNECTING
                    BluetoothProfile.STATE_DISCONNECTING -> HostConnectionStatus.DISCONNECTING
                    else -> {
                        if (connectedDevice?.address == device?.address) {
                            connectedDevice = null
                        }
                        HostConnectionStatus.DISCONNECTED
                    }
                }
                val deviceName = try {
                    device?.name?.takeIf { it.isNotBlank() } ?: device?.address
                } catch (_: SecurityException) {
                    device?.address
                }
                _state.update {
                    it.copy(
                        connectionStatus = status,
                        connectedHostName = if (status == HostConnectionStatus.CONNECTED || status == HostConnectionStatus.CONNECTING) deviceName else null,
                        connectedHostAddress = if (status == HostConnectionStatus.CONNECTED || status == HostConnectionStatus.CONNECTING) device?.address else null,
                        statusError = null,
                        hasSessionTarget = if (status == HostConnectionStatus.CONNECTED || status == HostConnectionStatus.CONNECTING) true else !userRequestedDisconnect && lastTargetAddress != null
                    )
                }
                val logMsg = when (status) {
                    HostConnectionStatus.CONNECTED -> "已连接电脑: ${deviceName ?: "未知主机"}"
                    HostConnectionStatus.CONNECTING -> "正在连接: ${deviceName ?: "未知主机"}"
                    HostConnectionStatus.DISCONNECTING -> "正在断开连接..."
                    HostConnectionStatus.DISCONNECTED -> "已断开蓝牙主机连接"
                }
                appendLog(logMsg, isLive = status == HostConnectionStatus.CONNECTED)
                refreshState()

                if (status == HostConnectionStatus.DISCONNECTED &&
                    !userRequestedDisconnect &&
                    autoReconnectEnabled &&
                    lastTargetAddress != null &&
                    bluetoothAdapter?.isEnabled == true &&
                    hasBluetoothPermissions()
                ) {
                    appendLog("检测到蓝牙意外断开，正在尝试自动重连...", isLive = false)
                    scheduleAutoReconnect(initialDelayMs = 1500L)
                }
            }
        }

        try {
            hidDevice.registerApp(sdp, null, qosOut, hidExecutor, callback)
        } catch (e: SecurityException) {
            _state.update { it.copy(statusError = "注册 HID 服务需要蓝牙连接权限") }
        } catch (e: Exception) {
            _state.update { it.copy(statusError = "注册 HID 服务异常: ${e.message}") }
        }
    }

    @SuppressLint("MissingPermission")
    fun connectHost(address: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val adapter = bluetoothAdapter ?: return
        userRequestedDisconnect = false
        lastTargetAddress = address
        reconnectJob?.cancel()
        val hid = hidDeviceProxy
        if (hid == null || !_state.value.appRegistered) {
            _state.update { it.copy(hasSessionTarget = true, statusError = "正在初始化 HID 服务，已就绪后将自动连接") }
            registerHidApp()
            return
        }
        if (!hasBluetoothPermissions()) return
        try {
            val target = adapter.getRemoteDevice(address)
            _state.update {
                it.copy(
                    connectionStatus = HostConnectionStatus.CONNECTING,
                    connectedHostName = target.name ?: address,
                    connectedHostAddress = address,
                    statusError = null,
                    hasSessionTarget = true
                )
            }
            val initiated = hid.connect(target)
            if (!initiated) {
                _state.update {
                    it.copy(
                        connectionStatus = HostConnectionStatus.DISCONNECTED,
                        statusError = "发起连接失败，请确认电脑蓝牙已开启并处于可连接状态"
                    )
                }
            }
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    connectionStatus = HostConnectionStatus.DISCONNECTED,
                    statusError = "连接失败: ${e.message}"
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnectHost() {
        userRequestedDisconnect = true
        lastTargetAddress = null
        reconnectJob?.cancel()
        _state.update { it.copy(hasSessionTarget = false) }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val hid = hidDeviceProxy ?: return
        val host = connectedDevice ?: return
        if (!hasBluetoothPermissions()) return
        try {
            hid.disconnect(host)
        } catch (e: Exception) {
            Log.w(TAG, "Error disconnecting host", e)
        }
    }

    @SuppressLint("MissingPermission")
    private fun scheduleAutoReconnect(initialDelayMs: Long = 1500L) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val targetAddr = lastTargetAddress ?: return
        if (userRequestedDisconnect || !autoReconnectEnabled) return
        if (reconnectJob?.isActive == true) return

        reconnectJob = controllerScope.launch {
            val backoffDelays = longArrayOf(initialDelayMs, 3000L, 5000L, 8000L, 12000L)
            for (waitMs in backoffDelays) {
                delay(waitMs)
                if (userRequestedDisconnect || !autoReconnectEnabled) return@launch
                if (_state.value.connectionStatus == HostConnectionStatus.CONNECTED ||
                    _state.value.connectionStatus == HostConnectionStatus.CONNECTING
                ) {
                    return@launch
                }
                val adapter = bluetoothAdapter ?: return@launch
                if (!adapter.isEnabled || !hasBluetoothPermissions()) return@launch
                val hid = hidDeviceProxy
                if (hid == null || !_state.value.appRegistered) {
                    registerHidApp()
                    continue
                }
                try {
                    val target = adapter.getRemoteDevice(targetAddr)
                    _state.update {
                        it.copy(
                            connectionStatus = HostConnectionStatus.CONNECTING,
                            connectedHostName = target.name ?: targetAddr,
                            connectedHostAddress = targetAddr,
                            statusError = null
                        )
                    }
                    val initiated = hid.connect(target)
                    if (!initiated) {
                        _state.update { it.copy(connectionStatus = HostConnectionStatus.DISCONNECTED) }
                    }
                } catch (_: Exception) {
                    _state.update { it.copy(connectionStatus = HostConnectionStatus.DISCONNECTED) }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun sendKeyboardReport(modifierMask: Int, keyCodes: IntArray, labelHint: String? = null): Boolean {
        val payload = ByteArray(8)
        payload[0] = (modifierMask and 0xFF).toByte()
        payload[1] = 0x00
        for (i in 0 until minOf(6, keyCodes.size)) {
            payload[2 + i] = (keyCodes[i] and 0xFF).toByte()
        }

        val liveSent = dispatchHidReport(HidReportDescriptor.REPORT_ID_KEYBOARD, payload)
        val primaryKey = keyCodes.firstOrNull() ?: 0
        if (modifierMask != 0 || primaryKey != 0) {
            val desc = labelHint ?: HidKeyCodes.formatShortcutLabel(modifierMask, primaryKey)
            val hexPreview = "KB [${payload[0].toUByte().toString(16).padStart(2, '0')} ${primaryKey.toString(16).padStart(2, '0')}] • $desc"
            recordPacket(hexPreview, liveSent)
        }
        return liveSent
    }

    suspend fun tapKey(modifierMask: Int, keyCode: Int, holdMs: Long = 28L, labelHint: String? = null) {
        sendKeyboardReport(modifierMask, if (keyCode > 0) intArrayOf(keyCode) else intArrayOf(), labelHint)
        delay(holdMs.coerceAtLeast(12L))
        sendKeyboardReport(0, intArrayOf())
    }

    suspend fun sendTextSequential(
        text: String,
        charDelayMs: Long = 35L,
        onBeforeChar: (suspend () -> Boolean)? = null
    ) {
        for (ch in text) {
            if (onBeforeChar != null && !onBeforeChar()) return
            val mapping = HidKeyCodes.charToHidKey(ch) ?: continue
            tapKey(
                modifierMask = mapping.first,
                keyCode = mapping.second,
                holdMs = 20L,
                labelHint = if (ch == '\n') "Enter" else if (ch == ' ') "Space" else ch.toString()
            )
            delay(charDelayMs.coerceAtLeast(15L))
        }
    }

    suspend fun sendConsumerKey(consumerCode: Int, holdMs: Long = 35L) {
        val pressPayload = byteArrayOf(
            (consumerCode and 0xFF).toByte(),
            ((consumerCode shr 8) and 0xFF).toByte()
        )
        val liveSent = dispatchHidReport(HidReportDescriptor.REPORT_ID_CONSUMER, pressPayload)
        val desc = HidKeyCodes.findKeyLabel(0, consumerCode)
        recordPacket("CC [0x${consumerCode.toString(16)}] • $desc", liveSent)
        delay(holdMs.coerceAtLeast(15L))
        dispatchHidReport(HidReportDescriptor.REPORT_ID_CONSUMER, byteArrayOf(0x00, 0x00))
    }

    fun sendMouseReport(buttons: Int, dx: Int, dy: Int, wheel: Int = 0): Boolean {
        val clampedDx = dx.coerceIn(-127, 127)
        val clampedDy = dy.coerceIn(-127, 127)
        val clampedWheel = wheel.coerceIn(-127, 127)
        val payload = byteArrayOf(
            (buttons and 0x07).toByte(),
            clampedDx.toByte(),
            clampedDy.toByte(),
            clampedWheel.toByte()
        )
        val liveSent = dispatchHidReport(HidReportDescriptor.REPORT_ID_MOUSE, payload)
        if (buttons != 0 || clampedWheel != 0) {
            val btnLabel = buildString {
                if ((buttons and HidKeyCodes.MOUSE_LEFT) != 0) append("左键 ")
                if ((buttons and HidKeyCodes.MOUSE_RIGHT) != 0) append("右键 ")
                if ((buttons and HidKeyCodes.MOUSE_MIDDLE) != 0) append("中键 ")
                if (clampedWheel != 0) append("滚轮($clampedWheel)")
            }.trim()
            recordPacket("MS [$btnLabel]", liveSent)
        } else if (clampedDx != 0 || clampedDy != 0) {
            _state.update {
                it.copy(
                    lastPacketPreview = "MS [dx:${if (clampedDx >= 0) "+" else ""}$clampedDx dy:${if (clampedDy >= 0) "+" else ""}$clampedDy]",
                    packetCount = it.packetCount + 1
                )
            }
        }
        return liveSent
    }

    suspend fun clickMouse(buttonMask: Int) {
        sendMouseReport(buttonMask, 0, 0, 0)
        delay(35L)
        sendMouseReport(0, 0, 0, 0)
    }

    fun releaseAll() {
        sendKeyboardReport(0, intArrayOf())
        sendMouseReport(0, 0, 0, 0)
        dispatchHidReport(HidReportDescriptor.REPORT_ID_CONSUMER, byteArrayOf(0x00, 0x00))
        appendLog("已发送全键释放 (Panic Release)", isLive = _state.value.connectionStatus == HostConnectionStatus.CONNECTED)
    }

    fun sendIdleKeepAliveIfNeeded(idleThresholdMs: Long = 20_000L): Boolean {
        if (_state.value.connectionStatus != HostConnectionStatus.CONNECTED) return false
        val now = SystemClock.elapsedRealtime()
        if (now - lastReportSentAtMs < idleThresholdMs) return false
        return dispatchHidReport(HidReportDescriptor.REPORT_ID_MOUSE, byteArrayOf(0, 0, 0, 0))
    }

    @SuppressLint("MissingPermission")
    private fun dispatchHidReport(reportId: Int, payload: ByteArray): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val hid = hidDeviceProxy ?: return false
        val host = connectedDevice ?: return false
        if (_state.value.connectionStatus != HostConnectionStatus.CONNECTED) return false
        if (!hasBluetoothPermissions()) return false
        return try {
            val sent = hid.sendReport(host, reportId, payload)
            if (sent) {
                lastReportSentAtMs = SystemClock.elapsedRealtime()
            }
            sent
        } catch (e: Exception) {
            Log.w(TAG, "sendReport failed", e)
            false
        }
    }

    private fun recordPacket(summary: String, liveSent: Boolean) {
        val tag = if (liveSent) summary else "$summary (离线预览)"
        _state.update { current ->
            val entry = HidLogEntry(
                timestamp = timeFormatter.format(Date()),
                summary = summary,
                isLiveSent = liveSent
            )
            current.copy(
                lastPacketPreview = tag,
                packetCount = current.packetCount + 1,
                recentLogs = (listOf(entry) + current.recentLogs).take(25)
            )
        }
    }

    private fun appendLog(message: String, isLive: Boolean) {
        _state.update { current ->
            val entry = HidLogEntry(
                timestamp = timeFormatter.format(Date()),
                summary = message,
                isLiveSent = isLive
            )
            current.copy(recentLogs = (listOf(entry) + current.recentLogs).take(25))
        }
    }

    @SuppressLint("MissingPermission")
    fun release() {
        reconnectJob?.cancel()
        controllerScope.cancel()
        if (isReceiverRegistered) {
            try {
                appContext.unregisterReceiver(btReceiver)
            } catch (_: Exception) {
            }
            isReceiverRegistered = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val hid = hidDeviceProxy
            if (hid != null) {
                try {
                    if (hasBluetoothPermissions()) {
                        hid.unregisterApp()
                    }
                    bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hid)
                } catch (_: Exception) {
                }
            }
        }
        hidDeviceProxy = null
        connectedDevice = null
        hidExecutor.shutdownNow()
        synchronized(BluetoothHidController::class.java) {
            if (INSTANCE === this) {
                INSTANCE = null
            }
        }
    }

    companion object {
        private const val TAG = "BluetoothHidCtrl"

        @Volatile
        private var INSTANCE: BluetoothHidController? = null

        fun getInstance(context: Context): BluetoothHidController {
            return INSTANCE ?: synchronized(BluetoothHidController::class.java) {
                INSTANCE ?: BluetoothHidController(context.applicationContext).also {
                    INSTANCE = it
                }
            }
        }
    }
}
