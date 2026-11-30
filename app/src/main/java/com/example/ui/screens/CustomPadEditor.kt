package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.CustomPadCodec
import com.example.data.CustomPadEntity
import com.example.data.PadColorTag
import com.example.data.PadControlShape
import com.example.data.PadControlSpec
import com.example.data.PadControlType
import com.example.data.PadOrientation
import com.example.hid.HidKeyCodes
import com.example.ui.util.rememberHapticController
import java.util.UUID
import kotlin.math.roundToInt

internal tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

internal fun applyRequestedOrientation(activity: Activity?, orientation: PadOrientation) {
    activity ?: return
    activity.requestedOrientation = when (orientation) {
        PadOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        PadOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        PadOrientation.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
}

@Composable
fun CustomPadEditorOverlay(
    initialPad: CustomPadEntity,
    hapticEnabled: Boolean,
    onDismiss: () -> Unit,
    onSave: (CustomPadEntity) -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findHostActivity() }
    val haptics = rememberHapticController(hapticEnabled)

    var padName by remember { mutableStateOf(initialPad.name) }
    var orientation by remember { mutableStateOf(PadOrientation.fromRaw(initialPad.orientationMode)) }
    val controls = remember {
        mutableStateListOf<PadControlSpec>().apply {
            addAll(CustomPadCodec.decodeControls(initialPad.controlsJson))
        }
    }

    var selectedUid by remember { mutableStateOf<String?>(controls.firstOrNull()?.uid) }
    var showPropertySheet by remember { mutableStateOf(false) }
    var showAddMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var snapGrid by remember { mutableStateOf(true) }

    DisposableEffect(activity) {
        val originalOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        onDispose {
            activity?.requestedOrientation = originalOrientation
        }
    }

    DisposableEffect(activity, orientation) {
        applyRequestedOrientation(activity, orientation)
        onDispose { }
    }

    fun addControl(type: PadControlType) {
        haptics.tap()
        val offsetIndex = controls.size % 5
        val x = (0.35f + offsetIndex * 0.08f).coerceIn(0.15f, 0.85f)
        val y = (0.45f + (offsetIndex % 3) * 0.1f).coerceIn(0.2f, 0.8f)
        val spec = when (type) {
            PadControlType.KEY_BUTTON -> PadControlSpec(
                type = PadControlType.KEY_BUTTON,
                label = "空格",
                xRatio = x,
                yRatio = y,
                widthDp = 68f,
                heightDp = 68f,
                shape = PadControlShape.CIRCLE,
                colorTag = PadColorTag.PRIMARY,
                hidKeyCode = HidKeyCodes.KEY_SPACE
            )
            PadControlType.MOUSE_BUTTON -> PadControlSpec(
                type = PadControlType.MOUSE_BUTTON,
                label = "左键",
                xRatio = x,
                yRatio = y,
                widthDp = 72f,
                heightDp = 72f,
                shape = PadControlShape.CIRCLE,
                colorTag = PadColorTag.CRIMSON,
                mouseButtonMask = HidKeyCodes.MOUSE_LEFT
            )
            PadControlType.DPAD -> PadControlSpec(
                type = PadControlType.DPAD,
                label = "方向",
                xRatio = 0.22f,
                yRatio = 0.58f,
                widthDp = 148f,
                heightDp = 148f,
                shape = PadControlShape.CIRCLE,
                colorTag = PadColorTag.CYAN,
                upKeyCode = HidKeyCodes.KEY_W,
                downKeyCode = HidKeyCodes.KEY_S,
                leftKeyCode = HidKeyCodes.KEY_A,
                rightKeyCode = HidKeyCodes.KEY_D
            )
            PadControlType.JOYSTICK -> PadControlSpec(
                type = PadControlType.JOYSTICK,
                label = "摇杆",
                xRatio = 0.22f,
                yRatio = 0.58f,
                widthDp = 148f,
                heightDp = 148f,
                shape = PadControlShape.CIRCLE,
                colorTag = PadColorTag.EMERALD,
                upKeyCode = HidKeyCodes.KEY_W,
                downKeyCode = HidKeyCodes.KEY_S,
                leftKeyCode = HidKeyCodes.KEY_A,
                rightKeyCode = HidKeyCodes.KEY_D,
                joystickMouseAim = false
            )
            PadControlType.TOUCH_AIM -> PadControlSpec(
                type = PadControlType.TOUCH_AIM,
                label = "视角区",
                xRatio = 0.72f,
                yRatio = 0.45f,
                widthDp = 170f,
                heightDp = 130f,
                shape = PadControlShape.ROUNDED_RECT,
                colorTag = PadColorTag.SLATE,
                alpha = 0.55f
            )
        }
        controls.add(spec)
        selectedUid = spec.uid
        showAddMenu = false
        showPropertySheet = true
    }

    val selectedControl = controls.firstOrNull { it.uid == selectedUid }

    BackHandler(onBack = onDismiss)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }

                        OutlinedButton(
                            onClick = { showRenameDialog = true },
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text(padName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Filled.Edit, contentDescription = "重命名", modifier = Modifier.size(14.dp))
                        }

                        FilterChip(
                            selected = true,
                            onClick = {
                                val next = when (orientation) {
                                    PadOrientation.LANDSCAPE -> PadOrientation.PORTRAIT
                                    PadOrientation.PORTRAIT -> PadOrientation.AUTO
                                    PadOrientation.AUTO -> PadOrientation.LANDSCAPE
                                }
                                orientation = next
                            },
                            leadingIcon = {
                                Icon(Icons.Filled.ScreenRotation, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = { Text(orientation.label, style = MaterialTheme.typography.labelSmall) }
                        )

                        FilterChip(
                            selected = snapGrid,
                            onClick = { snapGrid = !snapGrid },
                            leadingIcon = {
                                Icon(Icons.Filled.GridOn, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = { Text("网格", style = MaterialTheme.typography.labelSmall) }
                        )

                        FilledTonalButton(
                            onClick = { showAddMenu = true },
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("editor_add_control_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("添加控件", style = MaterialTheme.typography.labelMedium)
                        }

                        Button(
                            onClick = {
                                val finalName = padName.trim().ifEmpty { "自定义游戏键位" }
                                onSave(
                                    initialPad.copy(
                                        name = finalName,
                                        orientationMode = orientation.raw,
                                        controlsJson = CustomPadCodec.encodeControls(controls.toList()),
                                        updatedAt = System.currentTimeMillis()
                                    )
                                )
                            },
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("editor_save_pad_button")
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("保存", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                ) {
                    val canvasW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    val canvasH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

                    if (snapGrid) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cols = 16
                            val rows = 10
                            for (c in 1 until cols) {
                                val x = size.width * c / cols
                                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                            }
                            for (r in 1 until rows) {
                                val y = size.height * r / rows
                                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                            }
                        }
                    }

                    if (controls.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Gamepad,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "画布为空，点击上方「添加控件」自由摆放按键与摇杆",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    controls.forEach { spec ->
                        EditorDraggableControl(
                            spec = spec,
                            isSelected = spec.uid == selectedUid,
                            canvasW = canvasW,
                            canvasH = canvasH,
                            snapGrid = snapGrid,
                            onSelect = { selectedUid = spec.uid },
                            onOpenProperties = {
                                selectedUid = spec.uid
                                showPropertySheet = true
                            },
                            onMove = { newXRatio, newYRatio ->
                                val idx = controls.indexOfFirst { it.uid == spec.uid }
                                if (idx >= 0) {
                                    controls[idx] = controls[idx].copy(
                                        xRatio = newXRatio,
                                        yRatio = newYRatio
                                    )
                                }
                            }
                        )
                    }
                }

                if (selectedControl != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "已选: ${selectedControl.label.ifBlank { selectedControl.type.label }}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { showPropertySheet = true },
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("属性", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val copy = selectedControl.copy(
                                            uid = UUID.randomUUID().toString(),
                                            xRatio = (selectedControl.xRatio + 0.08f).coerceAtMost(0.92f),
                                            yRatio = (selectedControl.yRatio + 0.08f).coerceAtMost(0.92f)
                                        )
                                        controls.add(copy)
                                        selectedUid = copy.uid
                                    },
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                }
                                OutlinedButton(
                                    onClick = {
                                        controls.removeAll { it.uid == selectedControl.uid }
                                        selectedUid = controls.firstOrNull()?.uid
                                    },
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = "删除",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showAddMenu) {
            AlertDialog(
                onDismissRequest = { showAddMenu = false },
                title = { Text("添加游戏控件") },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AddControlMenuRow(
                            icon = Icons.Filled.Keyboard,
                            title = "键盘按键 / 组合键",
                            subtitle = "支持任意单键、Ctrl/Shift组合、连发与锁定",
                            onClick = { addControl(PadControlType.KEY_BUTTON) }
                        )
                        AddControlMenuRow(
                            icon = Icons.Filled.RadioButtonChecked,
                            title = "虚拟摇杆",
                            subtitle = "可映射 WASD/方向键 或 鼠标视角摇杆",
                            onClick = { addControl(PadControlType.JOYSTICK) }
                        )
                        AddControlMenuRow(
                            icon = Icons.Filled.OpenWith,
                            title = "十字方向键 (D-Pad)",
                            subtitle = "支持上下左右与斜向八向输入",
                            onClick = { addControl(PadControlType.DPAD) }
                        )
                        AddControlMenuRow(
                            icon = Icons.Filled.Mouse,
                            title = "鼠标按键",
                            subtitle = "开火左键 / 瞄准右键 / 中键",
                            onClick = { addControl(PadControlType.MOUSE_BUTTON) }
                        )
                        AddControlMenuRow(
                            icon = Icons.Filled.TouchApp,
                            title = "视角滑动区",
                            subtitle = "拖动该区域控制游戏视角镜头",
                            onClick = { addControl(PadControlType.TOUCH_AIM) }
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showAddMenu = false }) {
                        Text("关闭")
                    }
                }
            )
        }

        if (showRenameDialog) {
            var draftName by remember { mutableStateOf(padName) }
            AlertDialog(
                onDismissRequest = { showRenameDialog = false },
                title = { Text("预设名称") },
                text = {
                    OutlinedTextField(
                        value = draftName,
                        onValueChange = { draftName = it },
                        singleLine = true,
                        label = { Text("名称") }
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            padName = draftName.trim().ifEmpty { padName }
                            showRenameDialog = false
                        }
                    ) {
                        Text("确定")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showRenameDialog = false }) {
                        Text("取消")
                    }
                }
            )
        }

        if (showPropertySheet && selectedControl != null) {
            ControlPropertySheet(
                control = selectedControl,
                onUpdate = { updated ->
                    val idx = controls.indexOfFirst { it.uid == updated.uid }
                    if (idx >= 0) {
                        controls[idx] = updated
                    }
                },
                onDuplicate = {
                    val copy = selectedControl.copy(
                        uid = UUID.randomUUID().toString(),
                        xRatio = (selectedControl.xRatio + 0.08f).coerceAtMost(0.92f),
                        yRatio = (selectedControl.yRatio + 0.08f).coerceAtMost(0.92f)
                    )
                    controls.add(copy)
                    selectedUid = copy.uid
                },
                onDelete = {
                    controls.removeAll { it.uid == selectedControl.uid }
                    selectedUid = controls.firstOrNull()?.uid
                    showPropertySheet = false
                },
                onDismiss = { showPropertySheet = false }
            )
        }
}

@Composable
private fun AddControlMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EditorDraggableControl(
    spec: PadControlSpec,
    isSelected: Boolean,
    canvasW: Float,
    canvasH: Float,
    snapGrid: Boolean,
    onSelect: () -> Unit,
    onOpenProperties: () -> Unit,
    onMove: (Float, Float) -> Unit
) {
    val density = LocalDensity.current
    val widthPx = with(density) { spec.widthDp.dp.toPx() }
    val heightPx = with(density) { spec.heightDp.dp.toPx() }

    val latestX by rememberUpdatedState(spec.xRatio)
    val latestY by rememberUpdatedState(spec.yRatio)
    val latestSnap by rememberUpdatedState(snapGrid)

    val offsetX = ((spec.xRatio * canvasW) - widthPx / 2f).roundToInt()
    val offsetY = ((spec.yRatio * canvasH) - heightPx / 2f).roundToInt()

    val accent = padAccentColor(spec.colorTag)
    val shape = padControlShape(spec)

    Box(
        modifier = Modifier
            .offset { IntOffset(offsetX, offsetY) }
            .size(spec.widthDp.dp, spec.heightDp.dp)
            .clip(shape)
            .background(accent.copy(alpha = spec.alpha * 0.35f))
            .border(
                width = if (isSelected) 2.5.dp else 1.5.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else accent,
                shape = shape
            )
            .clickable {
                if (isSelected) onOpenProperties() else onSelect()
            }
            .pointerInput(spec.uid, canvasW, canvasH) {
                var dragX = 0f
                var dragY = 0f
                detectDragGestures(
                    onDragStart = {
                        onSelect()
                        dragX = latestX
                        dragY = latestY
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragX = (dragX + dragAmount.x / canvasW).coerceIn(0.04f, 0.96f)
                        dragY = (dragY + dragAmount.y / canvasH).coerceIn(0.06f, 0.94f)
                        val outX = if (latestSnap) (dragX * 40f).roundToInt() / 40f else dragX
                        val outY = if (latestSnap) (dragY * 40f).roundToInt() / 40f else dragY
                        onMove(outX, outY)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        when (spec.type) {
            PadControlType.JOYSTICK -> {
                Box(
                    modifier = Modifier
                        .size((spec.widthDp * 0.42f).dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = spec.alpha * 0.85f))
                        .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = spec.label.ifBlank { "摇杆" },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
            PadControlType.DPAD -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(HidKeyCodes.findKeyLabel(spec.upKeyCode), style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(HidKeyCodes.findKeyLabel(spec.leftKeyCode), style = MaterialTheme.typography.labelSmall)
                        Text(HidKeyCodes.findKeyLabel(spec.rightKeyCode), style = MaterialTheme.typography.labelSmall)
                    }
                    Text(HidKeyCodes.findKeyLabel(spec.downKeyCode), style = MaterialTheme.typography.labelSmall)
                }
            }
            else -> {
                Text(
                    text = spec.label.ifBlank { spec.type.label },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(4.dp)
                )
            }
        }
    }
}
