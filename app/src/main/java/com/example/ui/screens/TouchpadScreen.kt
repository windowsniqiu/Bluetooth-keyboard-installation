package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.TouchpadSettings
import com.example.hid.HidKeyCodes
import com.example.ui.util.rememberHapticController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun TouchpadScreen(
    settings: TouchpadSettings,
    onMovePointer: (dx: Int, dy: Int, buttons: Int) -> Unit,
    onButtonsStateChange: (buttons: Int) -> Unit,
    onScrollWheel: (delta: Int) -> Unit,
    onClickButton: (buttonMask: Int) -> Unit,
    onThreeFingerSwipe: (isUp: Boolean) -> Unit,
    hasCustomBackground: Boolean = false,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHapticController(settings.hapticFeedback)
    val gestureScope = rememberCoroutineScope()
    var activeTouchPoint by remember { mutableStateOf<Offset?>(null) }
    var isDragLocked by remember { mutableStateOf(false) }
    var physicalHeldButtons by remember { mutableIntStateOf(0) }

    val latestSettings by rememberUpdatedState(settings)
    val effectiveButtons = physicalHeldButtons or (if (isDragLocked) HidKeyCodes.MOUSE_LEFT else 0)
    val latestEffectiveButtons by rememberUpdatedState(effectiveButtons)
    val latestPhysicalHeldButtons by rememberUpdatedState(physicalHeldButtons)

    fun hapticTap() {
        haptics.tap()
    }

    fun hapticLongPress() {
        haptics.longPress()
    }

    fun updatePhysicalButton(mask: Int, pressed: Boolean) {
        val next = if (pressed) {
            if ((physicalHeldButtons and mask) == 0) hapticTap()
            physicalHeldButtons or mask
        } else {
            physicalHeldButtons and mask.inv()
        }
        if (next != physicalHeldButtons) {
            physicalHeldButtons = next
            val combined = next or (if (isDragLocked) HidKeyCodes.MOUSE_LEFT else 0)
            onButtonsStateChange(combined)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        val isLandscape = maxWidth > maxHeight && maxHeight < 520.dp
        val isCompactHeight = maxHeight < 480.dp

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isLandscape) {
                    Column(
                        modifier = Modifier
                            .width(84.dp)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MousePhysicalButton(
                            label = "左键",
                            isHeld = (physicalHeldButtons and HidKeyCodes.MOUSE_LEFT) != 0,
                            onPressChanged = { pressed -> updatePhysicalButton(HidKeyCodes.MOUSE_LEFT, pressed) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1.3f)
                                .testTag("mouse_left_button")
                        )
                        MousePhysicalButton(
                            label = "中键",
                            isHeld = (physicalHeldButtons and HidKeyCodes.MOUSE_MIDDLE) != 0,
                            onPressChanged = { pressed -> updatePhysicalButton(HidKeyCodes.MOUSE_MIDDLE, pressed) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.8f)
                                .testTag("mouse_middle_button")
                        )
                        MousePhysicalButton(
                            label = "右键",
                            isHeld = (physicalHeldButtons and HidKeyCodes.MOUSE_RIGHT) != 0,
                            onPressChanged = { pressed -> updatePhysicalButton(HidKeyCodes.MOUSE_RIGHT, pressed) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1.3f)
                                .testTag("mouse_right_button")
                        )
                    }
                }

                val touchRingColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                val surfaceBg = if (hasCustomBackground) {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.76f)
                } else {
                    MaterialTheme.colorScheme.surface
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .background(surfaceBg)
                        .border(
                            width = if (isDragLocked) 2.dp else 1.dp,
                            color = if (isDragLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .testTag("touchpad_surface")
                        .pointerInput(Unit) {
                            var lastTapTime = 0L
                            awaitEachGesture {
                                val firstDown = awaitFirstDown(requireUnconsumed = false)
                                val now = System.currentTimeMillis()
                                val isDoubleTapHold = (now - lastTapTime) < 260L && latestSettings.tapToClick

                                var maxPointers = 1
                                var totalMovement = 0f
                                var accumX = 0f
                                var accumY = 0f
                                var accumScroll = 0f
                                var threeFingerDeltaY = 0f
                                var threeFingerTriggered = false
                                var longPressTriggered = false
                                var longPressJob: Job? = null

                                activeTouchPoint = firstDown.position

                                if (isDoubleTapHold && latestPhysicalHeldButtons == 0) {
                                    isDragLocked = true
                                    onButtonsStateChange(latestPhysicalHeldButtons or HidKeyCodes.MOUSE_LEFT)
                                    hapticTap()
                                } else if (latestPhysicalHeldButtons == 0) {
                                    longPressJob = gestureScope.launch {
                                        delay(450L)
                                        if (maxPointers == 1 && totalMovement < 14f && !isDragLocked && latestPhysicalHeldButtons == 0) {
                                            longPressTriggered = true
                                            hapticLongPress()
                                            onClickButton(HidKeyCodes.MOUSE_RIGHT)
                                        }
                                    }
                                }

                                try {
                                    var anyPressed = true
                                    while (anyPressed) {
                                        val event = awaitPointerEvent()
                                        val pressedChanges = event.changes.filter { it.pressed }
                                        maxPointers = maxOf(maxPointers, event.changes.size)
                                        if (maxPointers > 1) {
                                            longPressJob?.cancel()
                                        }

                                        if (pressedChanges.isEmpty()) {
                                            anyPressed = false
                                        } else {
                                            val primary = pressedChanges.first()
                                            activeTouchPoint = primary.position

                                            when (pressedChanges.size) {
                                                1 -> {
                                                    val delta = primary.positionChange()
                                                    totalMovement += delta.getDistance()
                                                    if (totalMovement >= 14f) {
                                                        longPressJob?.cancel()
                                                    }
                                                    if (!longPressTriggered && delta != Offset.Zero) {
                                                        val sens = latestSettings.pointerSensitivity
                                                        accumX += delta.x * sens
                                                        accumY += delta.y * sens
                                                        val sendX = accumX.roundToInt()
                                                        val sendY = accumY.roundToInt()
                                                        if (sendX != 0 || sendY != 0) {
                                                            accumX -= sendX
                                                            accumY -= sendY
                                                            onMovePointer(
                                                                sendX,
                                                                sendY,
                                                                latestEffectiveButtons
                                                            )
                                                        }
                                                    }
                                                }
                                                2 -> {
                                                    val avgDy = pressedChanges.map { it.positionChange().y }.average().toFloat()
                                                    val avgDx = pressedChanges.map { it.positionChange().x }.average().toFloat()
                                                    totalMovement += abs(avgDy) + abs(avgDx)
                                                    accumScroll += avgDy * latestSettings.scrollSensitivity * 0.14f
                                                    val wheelSteps = accumScroll.toInt()
                                                    if (wheelSteps != 0) {
                                                        accumScroll -= wheelSteps
                                                        onScrollWheel(-wheelSteps)
                                                    }
                                                }
                                                else -> {
                                                    val avgDy = pressedChanges.map { it.positionChange().y }.average().toFloat()
                                                    threeFingerDeltaY += avgDy
                                                    totalMovement += abs(avgDy)
                                                    if (!threeFingerTriggered && abs(threeFingerDeltaY) > 65f) {
                                                        threeFingerTriggered = true
                                                        val swipeUp = threeFingerDeltaY < 0f
                                                        hapticTap()
                                                        onThreeFingerSwipe(swipeUp)
                                                    }
                                                }
                                            }
                                            pressedChanges.forEach { it.consume() }
                                        }
                                    }
                                } finally {
                                    longPressJob?.cancel()
                                    activeTouchPoint = null
                                }

                                if (longPressTriggered) {
                                    lastTapTime = 0L
                                } else if (isDragLocked) {
                                    isDragLocked = false
                                    onButtonsStateChange(latestPhysicalHeldButtons)
                                } else if (totalMovement < 14f && latestPhysicalHeldButtons == 0) {
                                    if (maxPointers == 1 && latestSettings.tapToClick) {
                                        hapticTap()
                                        onClickButton(HidKeyCodes.MOUSE_LEFT)
                                        lastTapTime = System.currentTimeMillis()
                                    } else if (maxPointers == 2) {
                                        hapticTap()
                                        onClickButton(HidKeyCodes.MOUSE_RIGHT)
                                    }
                                }
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        activeTouchPoint?.let { pos ->
                            drawCircle(
                                color = touchRingColor,
                                radius = 12.dp.toPx(),
                                center = pos,
                                style = Stroke(width = 1.5.dp.toPx())
                            )
                        }
                    }
                }

                // Vertical Scroll Strip
                var scrollAccumulator by remember { mutableStateOf(0f) }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .width(46.dp)
                        .fillMaxHeight()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                        .testTag("touchpad_scroll_strip")
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    scrollAccumulator += dragAmount * latestSettings.scrollSensitivity * 0.16f
                                    val wheel = scrollAccumulator.toInt()
                                    if (wheel != 0) {
                                        scrollAccumulator -= wheel
                                        onScrollWheel(-wheel)
                                    }
                                },
                                onDragEnd = { scrollAccumulator = 0f },
                                onDragCancel = { scrollAccumulator = 0f }
                            )
                        }
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SwapVert,
                            contentDescription = "垂直滚动条",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!isLandscape) {
                val btnHeight = if (isCompactHeight) 42.dp else 50.dp
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MousePhysicalButton(
                        label = "左键",
                        isHeld = (physicalHeldButtons and HidKeyCodes.MOUSE_LEFT) != 0,
                        onPressChanged = { pressed -> updatePhysicalButton(HidKeyCodes.MOUSE_LEFT, pressed) },
                        modifier = Modifier
                            .weight(1.4f)
                            .height(btnHeight)
                            .testTag("mouse_left_button")
                    )
                    MousePhysicalButton(
                        label = "中键",
                        isHeld = (physicalHeldButtons and HidKeyCodes.MOUSE_MIDDLE) != 0,
                        onPressChanged = { pressed -> updatePhysicalButton(HidKeyCodes.MOUSE_MIDDLE, pressed) },
                        modifier = Modifier
                            .weight(0.8f)
                            .height(btnHeight)
                            .testTag("mouse_middle_button")
                    )
                    MousePhysicalButton(
                        label = "右键",
                        isHeld = (physicalHeldButtons and HidKeyCodes.MOUSE_RIGHT) != 0,
                        onPressChanged = { pressed -> updatePhysicalButton(HidKeyCodes.MOUSE_RIGHT, pressed) },
                        modifier = Modifier
                            .weight(1.4f)
                            .height(btnHeight)
                            .testTag("mouse_right_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun MousePhysicalButton(
    label: String,
    isHeld: Boolean,
    onPressChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(8.dp)
    val latestOnPressChanged by rememberUpdatedState(onPressChanged)
    Surface(
        shape = shape,
        color = if (isHeld) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        modifier = modifier
            .clip(shape)
            .border(
                width = if (isHeld) 1.5.dp else 1.dp,
                color = if (isHeld) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape = shape
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    latestOnPressChanged(true)
                    try {
                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            change?.consume()
                        } while (change != null && change.pressed)
                    } finally {
                        latestOnPressChanged(false)
                    }
                }
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = if (isHeld) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
