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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.TouchpadSettings
import com.example.hid.HidKeyCodes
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
    onUpdatePointerSensitivity: (Float) -> Unit,
    onUpdateScrollSensitivity: (Float) -> Unit,
    onSetNaturalScroll: (Boolean) -> Unit,
    onSetTapToClick: (Boolean) -> Unit,
    onSetHapticFeedback: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var showSettingsSheet by remember { mutableStateOf(false) }
    var gestureHudText by remember { mutableStateOf("单指移动 · 轻触左键 · 双指点击右键 · 双指滑动滚轮") }
    var activeTouchPoint by remember { mutableStateOf<Offset?>(null) }
    var isDragLocked by remember { mutableStateOf(false) }

    val latestSettings by rememberUpdatedState(settings)

    fun hapticTap() {
        if (latestSettings.hapticFeedback) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        val isLandscape = maxWidth > maxHeight && maxHeight < 520.dp

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Plain Hint & Settings Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (isDragLocked) Icons.Filled.Mouse else Icons.Filled.TouchApp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isDragLocked) "拖拽选中中 (按住左键)" else gestureHudText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    IconButton(
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier.testTag("touchpad_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "触控板设置",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Main Area: In landscape, physical mouse buttons sit on the left so touchpad keeps full height
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isLandscape) {
                    Column(
                        modifier = Modifier
                            .width(88.dp)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MousePhysicalButton(
                            label = "左键",
                            onClick = {
                                hapticTap()
                                onClickButton(HidKeyCodes.MOUSE_LEFT)
                                gestureHudText = "左键点击"
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1.3f)
                                .testTag("mouse_left_button")
                        )
                        MousePhysicalButton(
                            label = "中键",
                            onClick = {
                                hapticTap()
                                onClickButton(HidKeyCodes.MOUSE_MIDDLE)
                                gestureHudText = "中键点击"
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.8f)
                                .testTag("mouse_middle_button")
                        )
                        MousePhysicalButton(
                            label = "右键",
                            onClick = {
                                hapticTap()
                                onClickButton(HidKeyCodes.MOUSE_RIGHT)
                                gestureHudText = "右键点击"
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1.3f)
                                .testTag("mouse_right_button")
                        )
                    }
                }
            val touchRingColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            val surfaceBg = MaterialTheme.colorScheme.surface

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(surfaceBg)
                    .border(
                        width = 1.dp,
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

                            activeTouchPoint = firstDown.position

                            if (isDoubleTapHold) {
                                isDragLocked = true
                                onButtonsStateChange(HidKeyCodes.MOUSE_LEFT)
                                hapticTap()
                            }

                            var anyPressed = true
                            while (anyPressed) {
                                val event = awaitPointerEvent()
                                val pressedChanges = event.changes.filter { it.pressed }
                                maxPointers = maxOf(maxPointers, event.changes.size)

                                if (pressedChanges.isEmpty()) {
                                    anyPressed = false
                                } else {
                                    val primary = pressedChanges.first()
                                    activeTouchPoint = primary.position

                                    when (pressedChanges.size) {
                                        1 -> {
                                            val delta = primary.positionChange()
                                            totalMovement += delta.getDistance()
                                            if (delta != Offset.Zero) {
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
                                                        if (isDragLocked) HidKeyCodes.MOUSE_LEFT else 0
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
                                                gestureHudText = "双指滚动"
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
                                                gestureHudText = if (swipeUp) "三指上滑 → Win+Tab" else "三指下滑 → Win+D"
                                            }
                                        }
                                    }
                                    pressedChanges.forEach { it.consume() }
                                }
                            }

                            activeTouchPoint = null

                            if (isDragLocked) {
                                isDragLocked = false
                                onButtonsStateChange(0)
                            } else if (totalMovement < 14f) {
                                if (maxPointers == 1 && latestSettings.tapToClick) {
                                    hapticTap()
                                    onClickButton(HidKeyCodes.MOUSE_LEFT)
                                    lastTapTime = System.currentTimeMillis()
                                    gestureHudText = "左键点击"
                                } else if (maxPointers == 2) {
                                    hapticTap()
                                    onClickButton(HidKeyCodes.MOUSE_RIGHT)
                                    gestureHudText = "右键点击"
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

            // Plain Vertical Scroll Strip
            var scrollAccumulator by remember { mutableStateOf(0f) }
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .width(48.dp)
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
                                    gestureHudText = "滚轮滚动"
                                }
                            },
                            onDragEnd = { scrollAccumulator = 0f },
                            onDragCancel = { scrollAccumulator = 0f }
                        )
                    }
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("▲", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Icon(
                        imageVector = Icons.Filled.SwapVert,
                        contentDescription = "垂直滚动条",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("▼", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

            if (!isLandscape) {
                // Plain Left / Middle / Right Buttons (Portrait)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MousePhysicalButton(
                        label = "左键",
                        onClick = {
                            hapticTap()
                            onClickButton(HidKeyCodes.MOUSE_LEFT)
                            gestureHudText = "左键点击"
                        },
                        modifier = Modifier
                            .weight(1.4f)
                            .height(52.dp)
                            .testTag("mouse_left_button")
                    )
                    MousePhysicalButton(
                        label = "中键",
                        onClick = {
                            hapticTap()
                            onClickButton(HidKeyCodes.MOUSE_MIDDLE)
                            gestureHudText = "中键点击"
                        },
                        modifier = Modifier
                            .weight(0.8f)
                            .height(52.dp)
                            .testTag("mouse_middle_button")
                    )
                    MousePhysicalButton(
                        label = "右键",
                        onClick = {
                            hapticTap()
                            onClickButton(HidKeyCodes.MOUSE_RIGHT)
                            gestureHudText = "右键点击"
                        },
                        modifier = Modifier
                            .weight(1.4f)
                            .height(52.dp)
                            .testTag("mouse_right_button")
                    )
                }
            }
        }
    }

    if (showSettingsSheet) {
        TouchpadSettingsSheet(
            settings = settings,
            onDismiss = { showSettingsSheet = false },
            onUpdatePointerSensitivity = onUpdatePointerSensitivity,
            onUpdateScrollSensitivity = onUpdateScrollSensitivity,
            onSetNaturalScroll = onSetNaturalScroll,
            onSetTapToClick = onSetTapToClick,
            onSetHapticFeedback = onSetHapticFeedback
        )
    }
}

@Composable
private fun MousePhysicalButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TouchpadSettingsSheet(
    settings: TouchpadSettings,
    onDismiss: () -> Unit,
    onUpdatePointerSensitivity: (Float) -> Unit,
    onUpdateScrollSensitivity: (Float) -> Unit,
    onSetNaturalScroll: (Boolean) -> Unit,
    onSetTapToClick: (Boolean) -> Unit,
    onSetHapticFeedback: (Boolean) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "触控板设置",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("指针灵敏度", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = String.format("%.1fx", settings.pointerSensitivity),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Slider(
                    value = settings.pointerSensitivity,
                    onValueChange = onUpdatePointerSensitivity,
                    valueRange = 0.5f..3.0f
                )
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("滚轮速度", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = String.format("%.1fx", settings.scrollSensitivity),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Slider(
                    value = settings.scrollSensitivity,
                    onValueChange = onUpdateScrollSensitivity,
                    valueRange = 0.5f..3.0f
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SettingSwitchRow(
                title = "轻触点击",
                subtitle = "单指轻触为左键，双指轻触为右键，双击按住可拖拽",
                checked = settings.tapToClick,
                onCheckedChange = onSetTapToClick
            )

            SettingSwitchRow(
                title = "自然滚动方向",
                subtitle = "内容跟随手指方向移动",
                checked = settings.naturalScroll,
                onCheckedChange = onSetNaturalScroll
            )

            SettingSwitchRow(
                title = "触感震动反馈",
                subtitle = "操作按键或手势时震动提示",
                checked = settings.hapticFeedback,
                onCheckedChange = onSetHapticFeedback
            )
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
