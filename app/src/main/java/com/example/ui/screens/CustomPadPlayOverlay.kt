package com.example.ui.screens

import android.content.pm.ActivityInfo
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CustomPadCodec
import com.example.data.CustomPadEntity
import com.example.data.PadControlSpec
import com.example.data.PadControlType
import com.example.data.PadOrientation
import com.example.data.PadTriggerMode
import com.example.hid.HidKeyCodes
import com.example.ui.util.rememberHapticController
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun CustomPadPlayOverlay(
    pad: CustomPadEntity,
    hapticEnabled: Boolean,
    onUpdateKeyboard: (Int, IntArray, String?) -> Unit,
    onUpdateMouse: (Int, Int, Int) -> Unit,
    onReleaseAll: () -> Unit,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) { context.findHostActivity() }
    val haptics = rememberHapticController(hapticEnabled)
    var activeStatusText by remember(pad.id) { mutableStateOf("准备就绪") }
    var releaseSignal by remember(pad.id) { mutableIntStateOf(0) }

    DisposableEffect(activity, view, pad.orientationMode) {
        val originalOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val window = activity?.window
        val prevCutoutMode = if (window != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode
        } else {
            0
        }
        applyRequestedOrientation(activity, PadOrientation.fromRaw(pad.orientationMode))
        if (window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val lp = window.attributes
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                window.attributes = lp
            }
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            onReleaseAll()
            if (window != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val lp = window.attributes
                    lp.layoutInDisplayCutoutMode = prevCutoutMode
                    window.attributes = lp
                }
                WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.systemBars())
            }
            activity?.requestedOrientation = originalOrientation
        }
    }

    BackHandler {
        releaseSignal++
        onReleaseAll()
        onExit()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            CustomPadInteractiveArea(
                pad = pad,
                hapticEnabled = hapticEnabled,
                autoScale = false,
                releaseSignal = releaseSignal,
                onStatusChange = { activeStatusText = it },
                onUpdateKeyboard = onUpdateKeyboard,
                onUpdateMouse = onUpdateMouse,
                onReleaseAll = onReleaseAll,
                modifier = Modifier.fillMaxSize()
            )

            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp, start = 12.dp, end = 12.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${pad.name} · $activeStatusText",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    OutlinedButton(
                        onClick = {
                            haptics.tap()
                            releaseSignal++
                            onReleaseAll()
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("释放", style = MaterialTheme.typography.labelSmall)
                    }
                    FilledTonalButton(
                        onClick = {
                            releaseSignal++
                            onReleaseAll()
                            onExit()
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier
                            .height(32.dp)
                            .testTag("custom_pad_exit_play")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("退出", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
fun CustomPadInteractiveArea(
    pad: CustomPadEntity,
    hapticEnabled: Boolean,
    autoScale: Boolean = false,
    releaseSignal: Int = 0,
    onStatusChange: (String) -> Unit = {},
    onUpdateKeyboard: (Int, IntArray, String?) -> Unit,
    onUpdateMouse: (Int, Int, Int) -> Unit,
    onReleaseAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHapticController(hapticEnabled)
    val controls = remember(pad.controlsJson) { CustomPadCodec.decodeControls(pad.controlsJson) }

    val activeControlKeys = remember(pad.id) { mutableMapOf<String, Pair<Int, Set<Int>>>() }
    val activeControlMouse = remember(pad.id) { mutableMapOf<String, Int>() }
    val pressedUids = remember(pad.id) { mutableStateMapOf<String, Boolean>() }
    val toggledUids = remember(pad.id) { mutableStateMapOf<String, Boolean>() }

    val latestOnUpdateKeyboard by rememberUpdatedState(onUpdateKeyboard)
    val latestOnUpdateMouse by rememberUpdatedState(onUpdateMouse)
    val latestOnReleaseAll by rememberUpdatedState(onReleaseAll)
    val latestOnStatusChange by rememberUpdatedState(onStatusChange)

    fun clearAllInputs() {
        activeControlKeys.clear()
        activeControlMouse.clear()
        pressedUids.clear()
        toggledUids.clear()
        latestOnStatusChange("全键已释放")
        latestOnReleaseAll()
    }

    LaunchedEffect(releaseSignal) {
        if (releaseSignal > 0) {
            clearAllInputs()
        }
    }

    DisposableEffect(pad.id) {
        onDispose {
            activeControlKeys.clear()
            activeControlMouse.clear()
            pressedUids.clear()
            toggledUids.clear()
            latestOnReleaseAll()
        }
    }

    fun syncKeyboard() {
        var modMask = 0
        val keys = linkedSetOf<Int>()
        activeControlKeys.values.forEach { (mods, set) ->
            modMask = modMask or mods
            keys.addAll(set)
        }
        val keyArray = keys.take(6).toIntArray()
        val label = if (modMask == 0 && keyArray.isEmpty()) {
            "释放"
        } else if (keyArray.size <= 1) {
            HidKeyCodes.formatShortcutLabel(modMask, keyArray.firstOrNull() ?: 0)
        } else {
            val prefix = if (modMask != 0) HidKeyCodes.formatShortcutLabel(modMask, 0) + "+" else ""
            prefix + keyArray.joinToString("+") { HidKeyCodes.findKeyLabel(it) }
        }
        latestOnStatusChange(label)
        latestOnUpdateKeyboard(modMask, keyArray, label)
    }

    fun syncMouse(dx: Int = 0, dy: Int = 0) {
        var buttons = 0
        activeControlMouse.values.forEach { mask ->
            buttons = buttons or mask
        }
        if (dx == 0 && dy == 0) {
            val status = when {
                buttons == 0 -> "鼠标释放"
                else -> buildList {
                    if ((buttons and HidKeyCodes.MOUSE_LEFT) != 0) add("左键")
                    if ((buttons and HidKeyCodes.MOUSE_RIGHT) != 0) add("右键")
                    if ((buttons and HidKeyCodes.MOUSE_MIDDLE) != 0) add("中键")
                }.joinToString("+")
            }
            latestOnStatusChange(status)
        }
        latestOnUpdateMouse(buttons, dx.coerceIn(-127, 127), dy.coerceIn(-127, 127))
    }

    BoxWithConstraints(modifier = modifier) {
        val canvasW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val canvasH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val scaleFactor = if (autoScale) {
            minOf(maxWidth.value / 680f, maxHeight.value / 360f).coerceIn(0.45f, 1.0f)
        } else {
            1.0f
        }

        controls.forEach { spec ->
            when (spec.type) {
                PadControlType.KEY_BUTTON -> {
                    PlayKeyButtonControl(
                        spec = spec,
                        scaleFactor = scaleFactor,
                        canvasW = canvasW,
                        canvasH = canvasH,
                        isActive = pressedUids[spec.uid] == true || toggledUids[spec.uid] == true,
                        isPressedForTurbo = pressedUids[spec.uid] == true,
                        onTapHaptic = { haptics.tap() },
                        onSetPressed = { down -> pressedUids[spec.uid] = down },
                        onSetToggled = { next -> toggledUids[spec.uid] = next },
                        isToggled = toggledUids[spec.uid] == true,
                        onApplyKeyActive = { active ->
                            if (active) {
                                val keySet = if (spec.hidKeyCode != 0) setOf(spec.hidKeyCode) else emptySet()
                                activeControlKeys[spec.uid] = spec.modifierMask to keySet
                            } else {
                                activeControlKeys.remove(spec.uid)
                            }
                            syncKeyboard()
                        }
                    )
                }

                PadControlType.MOUSE_BUTTON -> {
                    PlayMouseButtonControl(
                        spec = spec,
                        scaleFactor = scaleFactor,
                        canvasW = canvasW,
                        canvasH = canvasH,
                        isActive = pressedUids[spec.uid] == true || toggledUids[spec.uid] == true,
                        isPressedForTurbo = pressedUids[spec.uid] == true,
                        onTapHaptic = { haptics.tap() },
                        onSetPressed = { down -> pressedUids[spec.uid] = down },
                        onSetToggled = { next -> toggledUids[spec.uid] = next },
                        isToggled = toggledUids[spec.uid] == true,
                        onApplyMouseActive = { active ->
                            if (active) {
                                activeControlMouse[spec.uid] = spec.mouseButtonMask
                            } else {
                                activeControlMouse.remove(spec.uid)
                            }
                            syncMouse(0, 0)
                        }
                    )
                }

                PadControlType.DPAD -> {
                    PlayDpadControl(
                        spec = spec,
                        scaleFactor = scaleFactor,
                        canvasW = canvasW,
                        canvasH = canvasH,
                        onTapHaptic = { haptics.tap() },
                        onUpdateKeys = { keySet ->
                            if (keySet.isEmpty()) {
                                activeControlKeys.remove(spec.uid)
                            } else {
                                activeControlKeys[spec.uid] = 0 to keySet
                            }
                            syncKeyboard()
                        }
                    )
                }

                PadControlType.JOYSTICK -> {
                    PlayJoystickControl(
                        spec = spec,
                        scaleFactor = scaleFactor,
                        canvasW = canvasW,
                        canvasH = canvasH,
                        onTapHaptic = { haptics.tap() },
                        onUpdateKeys = { keySet ->
                            if (keySet.isEmpty()) {
                                activeControlKeys.remove(spec.uid)
                            } else {
                                activeControlKeys[spec.uid] = 0 to keySet
                            }
                            syncKeyboard()
                        },
                        onSendMouseDelta = { dx, dy ->
                            syncMouse(dx, dy)
                        }
                    )
                }

                PadControlType.TOUCH_AIM -> {
                    PlayTouchAimControl(
                        spec = spec,
                        scaleFactor = scaleFactor,
                        canvasW = canvasW,
                        canvasH = canvasH,
                        onSendMouseDelta = { dx, dy ->
                            syncMouse(dx, dy)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayKeyButtonControl(
    spec: PadControlSpec,
    scaleFactor: Float,
    canvasW: Float,
    canvasH: Float,
    isActive: Boolean,
    isPressedForTurbo: Boolean,
    isToggled: Boolean,
    onTapHaptic: () -> Unit,
    onSetPressed: (Boolean) -> Unit,
    onSetToggled: (Boolean) -> Unit,
    onApplyKeyActive: (Boolean) -> Unit
) {
    val density = LocalDensity.current
    val scaledW = (spec.widthDp * scaleFactor).coerceAtLeast(28f)
    val scaledH = (spec.heightDp * scaleFactor).coerceAtLeast(28f)
    val widthPx = with(density) { scaledW.dp.toPx() }
    val heightPx = with(density) { scaledH.dp.toPx() }
    val offsetX = ((spec.xRatio * canvasW) - widthPx / 2f).roundToInt()
    val offsetY = ((spec.yRatio * canvasH) - heightPx / 2f).roundToInt()
    val accent = padAccentColor(spec.colorTag)
    val shape = padControlShape(spec)

    val latestToggled by rememberUpdatedState(isToggled)
    val latestOnTapHaptic by rememberUpdatedState(onTapHaptic)
    val latestOnSetPressed by rememberUpdatedState(onSetPressed)
    val latestOnSetToggled by rememberUpdatedState(onSetToggled)
    val latestOnApplyKeyActive by rememberUpdatedState(onApplyKeyActive)

    if (spec.triggerMode == PadTriggerMode.TURBO) {
        LaunchedEffect(spec.uid, isPressedForTurbo) {
            if (isPressedForTurbo) {
                try {
                    while (true) {
                        latestOnApplyKeyActive(true)
                        delay(34L)
                        latestOnApplyKeyActive(false)
                        delay(34L)
                    }
                } finally {
                    latestOnApplyKeyActive(false)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .offset { IntOffset(offsetX, offsetY) }
            .size(scaledW.dp, scaledH.dp)
            .clip(shape)
            .background(
                if (isActive) accent.copy(alpha = (spec.alpha * 0.85f).coerceIn(0.45f, 0.98f))
                else accent.copy(alpha = spec.alpha * 0.28f)
            )
            .border(
                width = if (isActive) 2.5.dp else 1.5.dp,
                color = if (isActive) Color.White else accent,
                shape = shape
            )
            .pointerInput(spec.uid, spec.triggerMode) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    latestOnTapHaptic()
                    when (spec.triggerMode) {
                        PadTriggerMode.HOLD -> {
                            latestOnSetPressed(true)
                            latestOnApplyKeyActive(true)
                            try {
                                do {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    change?.consume()
                                } while (change != null && change.pressed)
                            } finally {
                                latestOnSetPressed(false)
                                latestOnApplyKeyActive(false)
                            }
                        }

                        PadTriggerMode.TOGGLE -> {
                            latestOnSetPressed(true)
                            try {
                                do {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    change?.consume()
                                } while (change != null && change.pressed)
                            } finally {
                                latestOnSetPressed(false)
                            }
                            val next = !latestToggled
                            latestOnSetToggled(next)
                            latestOnApplyKeyActive(next)
                        }

                        PadTriggerMode.TURBO -> {
                            latestOnSetPressed(true)
                            try {
                                do {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    change?.consume()
                                } while (change != null && change.pressed)
                            } finally {
                                latestOnSetPressed(false)
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = spec.label.ifBlank { HidKeyCodes.formatShortcutLabel(spec.modifierMask, spec.hidKeyCode) },
            style = MaterialTheme.typography.labelMedium.copy(fontSize = (12f * scaleFactor.coerceAtLeast(0.72f)).sp),
            fontWeight = FontWeight.Bold,
            color = if (isActive) Color.White else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(2.dp)
        )
    }
}

@Composable
private fun PlayMouseButtonControl(
    spec: PadControlSpec,
    scaleFactor: Float,
    canvasW: Float,
    canvasH: Float,
    isActive: Boolean,
    isPressedForTurbo: Boolean,
    isToggled: Boolean,
    onTapHaptic: () -> Unit,
    onSetPressed: (Boolean) -> Unit,
    onSetToggled: (Boolean) -> Unit,
    onApplyMouseActive: (Boolean) -> Unit
) {
    val density = LocalDensity.current
    val scaledW = (spec.widthDp * scaleFactor).coerceAtLeast(28f)
    val scaledH = (spec.heightDp * scaleFactor).coerceAtLeast(28f)
    val widthPx = with(density) { scaledW.dp.toPx() }
    val heightPx = with(density) { scaledH.dp.toPx() }
    val offsetX = ((spec.xRatio * canvasW) - widthPx / 2f).roundToInt()
    val offsetY = ((spec.yRatio * canvasH) - heightPx / 2f).roundToInt()
    val accent = padAccentColor(spec.colorTag)
    val shape = padControlShape(spec)

    val latestToggled by rememberUpdatedState(isToggled)
    val latestOnTapHaptic by rememberUpdatedState(onTapHaptic)
    val latestOnSetPressed by rememberUpdatedState(onSetPressed)
    val latestOnSetToggled by rememberUpdatedState(onSetToggled)
    val latestOnApplyMouseActive by rememberUpdatedState(onApplyMouseActive)

    if (spec.triggerMode == PadTriggerMode.TURBO) {
        LaunchedEffect(spec.uid, isPressedForTurbo) {
            if (isPressedForTurbo) {
                try {
                    while (true) {
                        latestOnApplyMouseActive(true)
                        delay(34L)
                        latestOnApplyMouseActive(false)
                        delay(34L)
                    }
                } finally {
                    latestOnApplyMouseActive(false)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .offset { IntOffset(offsetX, offsetY) }
            .size(scaledW.dp, scaledH.dp)
            .clip(shape)
            .background(
                if (isActive) accent.copy(alpha = (spec.alpha * 0.85f).coerceIn(0.45f, 0.98f))
                else accent.copy(alpha = spec.alpha * 0.28f)
            )
            .border(
                width = if (isActive) 2.5.dp else 1.5.dp,
                color = if (isActive) Color.White else accent,
                shape = shape
            )
            .pointerInput(spec.uid, spec.triggerMode) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    latestOnTapHaptic()
                    when (spec.triggerMode) {
                        PadTriggerMode.HOLD -> {
                            latestOnSetPressed(true)
                            latestOnApplyMouseActive(true)
                            try {
                                do {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    change?.consume()
                                } while (change != null && change.pressed)
                            } finally {
                                latestOnSetPressed(false)
                                latestOnApplyMouseActive(false)
                            }
                        }

                        PadTriggerMode.TOGGLE -> {
                            latestOnSetPressed(true)
                            try {
                                do {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    change?.consume()
                                } while (change != null && change.pressed)
                            } finally {
                                latestOnSetPressed(false)
                            }
                            val next = !latestToggled
                            latestOnSetToggled(next)
                            latestOnApplyMouseActive(next)
                        }

                        PadTriggerMode.TURBO -> {
                            latestOnSetPressed(true)
                            try {
                                do {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    change?.consume()
                                } while (change != null && change.pressed)
                            } finally {
                                latestOnSetPressed(false)
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = spec.label.ifBlank { "鼠标" },
            style = MaterialTheme.typography.labelMedium.copy(fontSize = (12f * scaleFactor.coerceAtLeast(0.72f)).sp),
            fontWeight = FontWeight.Bold,
            color = if (isActive) Color.White else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(2.dp)
        )
    }
}

private fun resolveDirectionalKeys(
    offsetFromCenter: Offset,
    halfSize: Float,
    spec: PadControlSpec
): Set<Int> {
    if (halfSize <= 1f) return emptySet()
    val nx = offsetFromCenter.x / halfSize
    val ny = offsetFromCenter.y / halfSize
    val mag = hypot(nx, ny)
    if (mag < 0.24f) return emptySet()
    val ux = nx / mag
    val uy = ny / mag
    val threshold = 0.3827f
    val keys = linkedSetOf<Int>()
    if (uy <= -threshold && spec.upKeyCode != 0) keys.add(spec.upKeyCode)
    if (uy >= threshold && spec.downKeyCode != 0) keys.add(spec.downKeyCode)
    if (ux <= -threshold && spec.leftKeyCode != 0) keys.add(spec.leftKeyCode)
    if (ux >= threshold && spec.rightKeyCode != 0) keys.add(spec.rightKeyCode)
    return keys
}

@Composable
private fun PlayDpadControl(
    spec: PadControlSpec,
    scaleFactor: Float,
    canvasW: Float,
    canvasH: Float,
    onTapHaptic: () -> Unit,
    onUpdateKeys: (Set<Int>) -> Unit
) {
    val density = LocalDensity.current
    val scaledW = (spec.widthDp * scaleFactor).coerceAtLeast(64f)
    val scaledH = (spec.heightDp * scaleFactor).coerceAtLeast(64f)
    val widthPx = with(density) { scaledW.dp.toPx() }
    val heightPx = with(density) { scaledH.dp.toPx() }
    val offsetX = ((spec.xRatio * canvasW) - widthPx / 2f).roundToInt()
    val offsetY = ((spec.yRatio * canvasH) - heightPx / 2f).roundToInt()
    val accent = padAccentColor(spec.colorTag)
    val shape = padControlShape(spec)

    var activeKeys by remember(spec.uid) { mutableStateOf<Set<Int>>(emptySet()) }
    val latestOnTapHaptic by rememberUpdatedState(onTapHaptic)
    val latestOnUpdateKeys by rememberUpdatedState(onUpdateKeys)

    Box(
        modifier = Modifier
            .offset { IntOffset(offsetX, offsetY) }
            .size(scaledW.dp, scaledH.dp)
            .clip(shape)
            .background(accent.copy(alpha = spec.alpha * 0.24f))
            .border(
                width = if (activeKeys.isNotEmpty()) 2.5.dp else 1.5.dp,
                color = if (activeKeys.isNotEmpty()) Color.White else accent,
                shape = shape
            )
            .pointerInput(spec.uid, spec.upKeyCode, spec.downKeyCode, spec.leftKeyCode, spec.rightKeyCode) {
                val half = minOf(size.width, size.height) / 2f
                val center = Offset(size.width / 2f, size.height / 2f)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    var currentKeys = resolveDirectionalKeys(down.position - center, half, spec)
                    activeKeys = currentKeys
                    if (currentKeys.isNotEmpty()) latestOnTapHaptic()
                    latestOnUpdateKeys(currentKeys)
                    try {
                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change != null) {
                                change.consume()
                                if (change.pressed) {
                                    val nextKeys = resolveDirectionalKeys(change.position - center, half, spec)
                                    if (nextKeys != currentKeys) {
                                        if (nextKeys.isNotEmpty() && currentKeys.isEmpty()) {
                                            latestOnTapHaptic()
                                        }
                                        currentKeys = nextKeys
                                        activeKeys = nextKeys
                                        latestOnUpdateKeys(nextKeys)
                                    }
                                }
                            }
                        } while (change != null && change.pressed)
                    } finally {
                        activeKeys = emptySet()
                        latestOnUpdateKeys(emptySet())
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val upActive = spec.upKeyCode != 0 && spec.upKeyCode in activeKeys
        val downActive = spec.downKeyCode != 0 && spec.downKeyCode in activeKeys
        val leftActive = spec.leftKeyCode != 0 && spec.leftKeyCode in activeKeys
        val rightActive = spec.rightKeyCode != 0 && spec.rightKeyCode in activeKeys

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            DpadDirBadge(
                label = HidKeyCodes.findKeyLabel(spec.upKeyCode),
                active = upActive,
                accent = accent
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DpadDirBadge(
                    label = HidKeyCodes.findKeyLabel(spec.leftKeyCode),
                    active = leftActive,
                    accent = accent
                )
                DpadDirBadge(
                    label = HidKeyCodes.findKeyLabel(spec.rightKeyCode),
                    active = rightActive,
                    accent = accent
                )
            }
            DpadDirBadge(
                label = HidKeyCodes.findKeyLabel(spec.downKeyCode),
                active = downActive,
                accent = accent
            )
        }
    }
}

@Composable
private fun DpadDirBadge(label: String, active: Boolean, accent: Color) {
    Surface(
        color = if (active) accent else Color.Transparent,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun PlayJoystickControl(
    spec: PadControlSpec,
    scaleFactor: Float,
    canvasW: Float,
    canvasH: Float,
    onTapHaptic: () -> Unit,
    onUpdateKeys: (Set<Int>) -> Unit,
    onSendMouseDelta: (Int, Int) -> Unit
) {
    val density = LocalDensity.current
    val scaledW = (spec.widthDp * scaleFactor).coerceAtLeast(64f)
    val scaledH = (spec.heightDp * scaleFactor).coerceAtLeast(64f)
    val widthPx = with(density) { scaledW.dp.toPx() }
    val heightPx = with(density) { scaledH.dp.toPx() }
    val offsetX = ((spec.xRatio * canvasW) - widthPx / 2f).roundToInt()
    val offsetY = ((spec.yRatio * canvasH) - heightPx / 2f).roundToInt()
    val accent = padAccentColor(spec.colorTag)

    var knobOffsetPx by remember(spec.uid) { mutableStateOf(Offset.Zero) }
    var normalizedStick by remember(spec.uid) { mutableStateOf(Offset.Zero) }
    var isHeld by remember(spec.uid) { mutableStateOf(false) }

    val latestOnTapHaptic by rememberUpdatedState(onTapHaptic)
    val latestOnUpdateKeys by rememberUpdatedState(onUpdateKeys)
    val latestOnSendMouseDelta by rememberUpdatedState(onSendMouseDelta)

    if (spec.joystickMouseAim) {
        LaunchedEffect(spec.uid, isHeld) {
            if (isHeld) {
                while (true) {
                    val vec = normalizedStick
                    val mag = hypot(vec.x, vec.y)
                    if (mag >= 0.14f) {
                        val dx = (vec.x * 14f * spec.sensitivity).roundToInt()
                        val dy = (vec.y * 14f * spec.sensitivity).roundToInt()
                        if (dx != 0 || dy != 0) {
                            latestOnSendMouseDelta(dx, dy)
                        }
                    }
                    delay(16L)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .offset { IntOffset(offsetX, offsetY) }
            .size(scaledW.dp, scaledH.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = spec.alpha * 0.2f))
            .border(
                width = if (isHeld) 2.5.dp else 1.5.dp,
                color = if (isHeld) Color.White else accent,
                shape = CircleShape
            )
            .pointerInput(
                spec.uid,
                spec.joystickMouseAim,
                spec.upKeyCode,
                spec.downKeyCode,
                spec.leftKeyCode,
                spec.rightKeyCode
            ) {
                val maxR = (minOf(size.width, size.height) / 2f) * 0.62f
                val center = Offset(size.width / 2f, size.height / 2f)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isHeld = true
                    latestOnTapHaptic()

                    fun updateStick(pos: Offset, currentKeys: Set<Int>): Set<Int> {
                        val delta = pos - center
                        val dist = hypot(delta.x, delta.y)
                        val clamped = if (dist > maxR && dist > 0f) delta * (maxR / dist) else delta
                        knobOffsetPx = clamped
                        normalizedStick = if (maxR > 1f) Offset(clamped.x / maxR, clamped.y / maxR) else Offset.Zero
                        if (!spec.joystickMouseAim) {
                            val nextKeys = resolveDirectionalKeys(clamped, maxR, spec)
                            if (nextKeys != currentKeys) {
                                latestOnUpdateKeys(nextKeys)
                            }
                            return nextKeys
                        }
                        return currentKeys
                    }

                    var currentKeys = updateStick(down.position, emptySet())
                    try {
                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change != null) {
                                change.consume()
                                if (change.pressed) {
                                    currentKeys = updateStick(change.position, currentKeys)
                                }
                            }
                        } while (change != null && change.pressed)
                    } finally {
                        isHeld = false
                        knobOffsetPx = Offset.Zero
                        normalizedStick = Offset.Zero
                        if (!spec.joystickMouseAim) {
                            latestOnUpdateKeys(emptySet())
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knobOffsetPx.x.roundToInt(), knobOffsetPx.y.roundToInt()) }
                .size((scaledW * 0.42f).dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = (spec.alpha * 0.85f).coerceIn(0.45f, 0.98f)))
                .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = spec.label.ifBlank { "摇杆" },
                style = MaterialTheme.typography.labelSmall.copy(fontSize = (10f * scaleFactor.coerceAtLeast(0.75f)).sp),
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PlayTouchAimControl(
    spec: PadControlSpec,
    scaleFactor: Float,
    canvasW: Float,
    canvasH: Float,
    onSendMouseDelta: (Int, Int) -> Unit
) {
    val density = LocalDensity.current
    val scaledW = (spec.widthDp * scaleFactor).coerceAtLeast(56f)
    val scaledH = (spec.heightDp * scaleFactor).coerceAtLeast(48f)
    val widthPx = with(density) { scaledW.dp.toPx() }
    val heightPx = with(density) { scaledH.dp.toPx() }
    val offsetX = ((spec.xRatio * canvasW) - widthPx / 2f).roundToInt()
    val offsetY = ((spec.yRatio * canvasH) - heightPx / 2f).roundToInt()
    val accent = padAccentColor(spec.colorTag)
    val shape = padControlShape(spec)

    var isHeld by remember(spec.uid) { mutableStateOf(false) }
    val latestSensitivity by rememberUpdatedState(spec.sensitivity)
    val latestOnSendMouseDelta by rememberUpdatedState(onSendMouseDelta)

    Box(
        modifier = Modifier
            .offset { IntOffset(offsetX, offsetY) }
            .size(scaledW.dp, scaledH.dp)
            .clip(shape)
            .background(accent.copy(alpha = spec.alpha * if (isHeld) 0.34f else 0.16f))
            .border(
                width = if (isHeld) 2.dp else 1.2.dp,
                color = if (isHeld) Color.White.copy(alpha = 0.8f) else accent.copy(alpha = 0.65f),
                shape = shape
            )
            .pointerInput(spec.uid) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isHeld = true
                    var lastPos = down.position
                    var remX = 0f
                    var remY = 0f
                    try {
                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change != null) {
                                change.consume()
                                if (change.pressed) {
                                    val delta = change.position - lastPos
                                    lastPos = change.position
                                    remX += delta.x * latestSensitivity
                                    remY += delta.y * latestSensitivity
                                    val dx = remX.toInt()
                                    val dy = remY.toInt()
                                    if (dx != 0 || dy != 0) {
                                        remX -= dx
                                        remY -= dy
                                        latestOnSendMouseDelta(dx, dy)
                                    }
                                }
                            }
                        } while (change != null && change.pressed)
                    } finally {
                        isHeld = false
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = spec.label.ifBlank { "视角区" },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
