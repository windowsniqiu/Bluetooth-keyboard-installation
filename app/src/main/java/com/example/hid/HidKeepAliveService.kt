package com.example.hid

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class HidKeepAliveService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var hidController: BluetoothHidController
    private lateinit var notificationManager: NotificationManager

    private var stateObserverJob: Job? = null
    private var heartbeatJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    @Volatile
    private var heartbeatEnabled: Boolean = true

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        _runningFlow.value = true
        hidController = BluetoothHidController.getInstance(applicationContext)
        notificationManager = getSystemService(NotificationManager::class.java)
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PANIC_RELEASE -> {
                hidController.releaseAll()
                updateNotification(hidController.state.value)
                return START_STICKY
            }
            ACTION_STOP_SERVICE -> {
                if (intent.getBooleanExtra(EXTRA_DISCONNECT_HOST, false)) {
                    hidController.disconnectHost()
                }
                stopSelf()
                return START_NOT_STICKY
            }
        }

        if (intent != null && intent.hasExtra(EXTRA_HEARTBEAT_ENABLED)) {
            heartbeatEnabled = intent.getBooleanExtra(EXTRA_HEARTBEAT_ENABLED, true)
        }

        if (!hidController.hasBluetoothPermissions()) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!promoteToForeground(hidController.state.value)) {
            stopSelf()
            return START_NOT_STICKY
        }

        startLoops()
        return START_STICKY
    }

    private fun promoteToForeground(state: HidConnectionState): Boolean {
        val notification = buildNotification(state)
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun startLoops() {
        if (stateObserverJob?.isActive != true) {
            stateObserverJob = serviceScope.launch {
                hidController.state.collect { state ->
                    syncWakeLock(state.connectionStatus == HostConnectionStatus.CONNECTED)
                    updateNotification(state)
                }
            }
        }
        if (heartbeatJob?.isActive != true) {
            heartbeatJob = serviceScope.launch {
                while (isActive) {
                    delay(10_000L)
                    val current = hidController.state.value
                    if (current.connectionStatus == HostConnectionStatus.CONNECTED) {
                        syncWakeLock(true)
                        if (heartbeatEnabled) {
                            hidController.sendIdleKeepAliveIfNeeded(idleThresholdMs = 20_000L)
                        }
                    } else {
                        syncWakeLock(false)
                    }
                }
            }
        }
    }

    private fun syncWakeLock(shouldHold: Boolean) {
        try {
            if (shouldHold) {
                val lock = wakeLock ?: run {
                    val pm = getSystemService(PowerManager::class.java)
                    pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "BlueDeck:HidKeepAlive")?.apply {
                        setReferenceCounted(false)
                        wakeLock = this
                    }
                }
                if (lock != null && !lock.isHeld) {
                    lock.acquire(10 * 60 * 1000L)
                }
            } else {
                val lock = wakeLock
                if (lock != null && lock.isHeld) {
                    lock.release()
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "蓝牙键鼠后台保活",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "保持蓝牙 HID 与电脑连接在后台不断开"
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(state: HidConnectionState) {
        try {
            notificationManager.notify(NOTIFICATION_ID, buildNotification(state))
        } catch (_: Exception) {
        }
    }

    private fun buildNotification(state: HidConnectionState): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            100,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val releaseIntent = Intent(this, HidKeepAliveService::class.java).apply {
            action = ACTION_PANIC_RELEASE
        }
        val releasePendingIntent = PendingIntent.getService(
            this,
            101,
            releaseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, HidKeepAliveService::class.java).apply {
            action = ACTION_STOP_SERVICE
            putExtra(EXTRA_DISCONNECT_HOST, true)
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            102,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = when (state.connectionStatus) {
            HostConnectionStatus.CONNECTED -> "已连接：${state.connectedHostName ?: "电脑"}"
            HostConnectionStatus.CONNECTING -> "正在连接：${state.connectedHostName ?: "电脑"}"
            HostConnectionStatus.DISCONNECTING -> "正在断开蓝牙连接"
            HostConnectionStatus.DISCONNECTED -> if (state.appRegistered) "蓝牙键鼠后台待命中" else "蓝牙键鼠服务运行中"
        }

        val text = when (state.connectionStatus) {
            HostConnectionStatus.CONNECTED -> "后台保活运行中 · 切换应用不会断开连接"
            HostConnectionStatus.CONNECTING -> "正在建立蓝牙 HID 连接"
            else -> "已保持 HID 服务就绪，随时恢复连接"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_hid_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(contentPendingIntent)
            .addAction(0, "全键释放", releasePendingIntent)
            .addAction(0, "断开停止", stopPendingIntent)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        _runningFlow.value = false
        syncWakeLock(false)
        wakeLock = null
        stateObserverJob?.cancel()
        heartbeatJob?.cancel()
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "bluedeck_hid_keepalive"
        private const val NOTIFICATION_ID = 2048
        private const val ACTION_PANIC_RELEASE = "com.example.action.HID_PANIC_RELEASE"
        private const val ACTION_STOP_SERVICE = "com.example.action.HID_STOP_KEEP_ALIVE"
        private const val EXTRA_HEARTBEAT_ENABLED = "heartbeat_enabled"
        private const val EXTRA_DISCONNECT_HOST = "disconnect_host"

        @Volatile
        var isRunning: Boolean = false
            private set

        private val _runningFlow = MutableStateFlow(false)
        val runningFlow: StateFlow<Boolean> = _runningFlow.asStateFlow()

        fun sync(
            context: Context,
            shouldRun: Boolean,
            heartbeatEnabled: Boolean,
            hasBluetoothPermission: Boolean
        ) {
            if (!shouldRun || !hasBluetoothPermission) {
                stop(context, disconnectHost = false)
                return
            }
            val intent = Intent(context, HidKeepAliveService::class.java).apply {
                putExtra(EXTRA_HEARTBEAT_ENABLED, heartbeatEnabled)
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context, disconnectHost: Boolean = false) {
            if (!isRunning) return
            val intent = Intent(context, HidKeepAliveService::class.java).apply {
                action = ACTION_STOP_SERVICE
                putExtra(EXTRA_DISCONNECT_HOST, disconnectHost)
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }
    }
}
