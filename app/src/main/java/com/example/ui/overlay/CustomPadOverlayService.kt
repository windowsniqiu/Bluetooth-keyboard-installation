package com.example.ui.overlay

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.data.AppThemeColor
import com.example.data.AppThemeMode
import com.example.data.CustomPadEntity
import com.example.data.DEFAULT_CUSTOM_COLOR_ARGB
import com.example.data.PadOrientation
import com.example.data.TouchpadSettings
import com.example.hid.BluetoothHidController
import com.example.ui.screens.CustomPadInteractiveArea
import com.example.ui.theme.BlueDeckTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

class CustomPadOverlayService : Service(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private lateinit var windowManager: WindowManager
    private lateinit var hidController: BluetoothHidController
    private var overlayView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private val activePadFlow = MutableStateFlow(
        CustomPadEntity(
            name = "悬浮键位",
            orientationMode = PadOrientation.LANDSCAPE.raw,
            controlsJson = "[]"
        )
    )
    private val hapticEnabledFlow = MutableStateFlow(true)
    private val themeModeFlow = MutableStateFlow(AppThemeMode.SYSTEM)
    private val themeColorFlow = MutableStateFlow(AppThemeColor.SLATE)
    private val customColorFlow = MutableStateFlow(DEFAULT_CUSTOM_COLOR_ARGB)

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        _runningFlow.value = true
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        hidController = BluetoothHidController.getInstance(applicationContext)
        hidController.registerHidApp()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val padId = intent?.getLongExtra(EXTRA_PAD_ID, 0L) ?: 0L
        val padName = intent?.getStringExtra(EXTRA_PAD_NAME).orEmpty().ifBlank { "悬浮键位" }
        val orientation = intent?.getStringExtra(EXTRA_PAD_ORIENTATION).orEmpty().ifBlank { PadOrientation.LANDSCAPE.raw }
        val controlsJson = intent?.getStringExtra(EXTRA_PAD_CONTROLS_JSON).orEmpty().ifBlank { "[]" }

        activePadFlow.value = CustomPadEntity(
            id = padId,
            name = padName,
            orientationMode = orientation,
            controlsJson = controlsJson
        )
        hapticEnabledFlow.value = intent?.getBooleanExtra(EXTRA_HAPTIC_ENABLED, true) ?: true
        themeModeFlow.value = AppThemeMode.fromName(intent?.getStringExtra(EXTRA_THEME_MODE))
        themeColorFlow.value = AppThemeColor.fromName(intent?.getStringExtra(EXTRA_THEME_COLOR))
        customColorFlow.value = intent?.getIntExtra(EXTRA_CUSTOM_COLOR_ARGB, DEFAULT_CUSTOM_COLOR_ARGB)
            ?: DEFAULT_CUSTOM_COLOR_ARGB

        ensureOverlayAttached()
        return START_NOT_STICKY
    }

    private fun ensureOverlayAttached() {
        if (overlayView != null) return

        val metrics = resources.displayMetrics
        val density = metrics.density
        val initialX = ((metrics.widthPixels - (340f * density)) / 2f).roundToInt().coerceAtLeast(16)
        val initialY = (metrics.heightPixels * 0.22f).roundToInt().coerceAtLeast(48)

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = initialX
            y = initialY
        }
        layoutParams = params

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@CustomPadOverlayService)
            setViewTreeViewModelStoreOwner(this@CustomPadOverlayService)
            setViewTreeSavedStateRegistryOwner(this@CustomPadOverlayService)
            setContent {
                val pad by activePadFlow.collectAsState()
                val hapticEnabled by hapticEnabledFlow.collectAsState()
                val themeMode by themeModeFlow.collectAsState()
                val themeColor by themeColorFlow.collectAsState()
                val customArgb by customColorFlow.collectAsState()

                BlueDeckTheme(
                    themeMode = themeMode,
                    themeColor = themeColor,
                    customThemeColorArgb = customArgb
                ) {
                    FloatingPadWindowContent(
                        pad = pad,
                        hapticEnabled = hapticEnabled,
                        onDragWindow = { dxPx, dyPx ->
                            moveWindowBy(dxPx, dyPx)
                        },
                        onUpdateKeyboard = { modMask, keys, label ->
                            hidController.sendKeyboardReport(modMask, keys, label)
                        },
                        onUpdateMouse = { buttons, dx, dy ->
                            hidController.sendMouseReport(buttons = buttons, dx = dx, dy = dy, wheel = 0)
                        },
                        onReleaseAll = {
                            hidController.releaseAll()
                        },
                        onClose = {
                            stopSelf()
                        }
                    )
                }
            }
        }

        overlayView = view
        try {
            windowManager.addView(view, params)
        } catch (_: Exception) {
            overlayView = null
            stopSelf()
        }
    }

    private fun moveWindowBy(dxPx: Int, dyPx: Int) {
        val view = overlayView ?: return
        val params = layoutParams ?: return
        val metrics = resources.displayMetrics
        val maxX = (metrics.widthPixels - 80).coerceAtLeast(0)
        val maxY = (metrics.heightPixels - 80).coerceAtLeast(0)
        params.x = (params.x + dxPx).coerceIn(0, maxX)
        params.y = (params.y + dyPx).coerceIn(0, maxY)
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        _runningFlow.value = false
        hidController.releaseAll()
        overlayView?.let { view ->
            try {
                windowManager.removeViewImmediate(view)
            } catch (_: Exception) {
            }
        }
        overlayView = null
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        @Volatile
        var isRunning: Boolean = false
            private set

        private val _runningFlow = MutableStateFlow(false)
        val runningFlow: StateFlow<Boolean> = _runningFlow.asStateFlow()

        private const val ACTION_STOP = "com.example.action.STOP_PAD_OVERLAY"
        private const val EXTRA_PAD_ID = "pad_id"
        private const val EXTRA_PAD_NAME = "pad_name"
        private const val EXTRA_PAD_ORIENTATION = "pad_orientation"
        private const val EXTRA_PAD_CONTROLS_JSON = "pad_controls_json"
        private const val EXTRA_HAPTIC_ENABLED = "haptic_enabled"
        private const val EXTRA_THEME_MODE = "theme_mode"
        private const val EXTRA_THEME_COLOR = "theme_color"
        private const val EXTRA_CUSTOM_COLOR_ARGB = "custom_color_argb"

        fun start(context: Context, pad: CustomPadEntity, settings: TouchpadSettings) {
            val intent = Intent(context, CustomPadOverlayService::class.java).apply {
                putExtra(EXTRA_PAD_ID, pad.id)
                putExtra(EXTRA_PAD_NAME, pad.name)
                putExtra(EXTRA_PAD_ORIENTATION, pad.orientationMode)
                putExtra(EXTRA_PAD_CONTROLS_JSON, pad.controlsJson)
                putExtra(EXTRA_HAPTIC_ENABLED, settings.hapticFeedback)
                putExtra(EXTRA_THEME_MODE, settings.themeMode.name)
                putExtra(EXTRA_THEME_COLOR, settings.themeColor.name)
                putExtra(EXTRA_CUSTOM_COLOR_ARGB, settings.customThemeColorArgb)
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            if (!isRunning) return
            val intent = Intent(context, CustomPadOverlayService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}

@Composable
private fun FloatingPadWindowContent(
    pad: CustomPadEntity,
    hapticEnabled: Boolean,
    onDragWindow: (Int, Int) -> Unit,
    onUpdateKeyboard: (Int, IntArray, String?) -> Unit,
    onUpdateMouse: (Int, Int, Int) -> Unit,
    onReleaseAll: () -> Unit,
    onClose: () -> Unit
) {
    var isCollapsed by remember { mutableStateOf(false) }
    var sizePresetIndex by remember { mutableIntStateOf(1) }
    var statusText by remember(pad.id) { mutableStateOf("小窗就绪") }
    var releaseSignal by remember(pad.id) { mutableIntStateOf(0) }

    val (windowWidthDp, windowHeightDp, sizeLabel) = when (sizePresetIndex) {
        0 -> Triple(270.dp, 175.dp, "小")
        2 -> Triple(420.dp, 260.dp, "大")
        else -> Triple(340.dp, 215.dp, "中")
    }

    if (isCollapsed) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
            shape = RoundedCornerShape(24.dp),
            shadowElevation = 6.dp,
            onClick = { isCollapsed = false },
            modifier = Modifier
                .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp))
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onDragWindow(dragAmount.x.roundToInt(), dragAmount.y.roundToInt())
                    }
                }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.SportsEsports,
                    contentDescription = "展开键位小窗",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = pad.name,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        return
    }

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        shape = RoundedCornerShape(14.dp),
        shadowElevation = 8.dp,
        modifier = Modifier
            .size(windowWidthDp, windowHeightDp)
            .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f))
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onDragWindow(dragAmount.x.roundToInt(), dragAmount.y.roundToInt())
                        }
                    }
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.DragIndicator,
                    contentDescription = "拖动小窗",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${pad.name} · $statusText",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    onClick = { sizePresetIndex = (sizePresetIndex + 1) % 3 },
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AspectRatio,
                            contentDescription = "切换尺寸",
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = sizeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(
                    onClick = {
                        releaseSignal++
                        onReleaseAll()
                    },
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "释放全键",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                }
                IconButton(
                    onClick = {
                        releaseSignal++
                        onReleaseAll()
                        isCollapsed = true
                    },
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Minimize,
                        contentDescription = "最小化",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                }
                IconButton(
                    onClick = {
                        releaseSignal++
                        onReleaseAll()
                        onClose()
                    },
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "关闭小窗",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.55f))
            ) {
                CustomPadInteractiveArea(
                    pad = pad,
                    hapticEnabled = hapticEnabled,
                    autoScale = true,
                    releaseSignal = releaseSignal,
                    onStatusChange = { statusText = it },
                    onUpdateKeyboard = onUpdateKeyboard,
                    onUpdateMouse = onUpdateMouse,
                    onReleaseAll = onReleaseAll,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
