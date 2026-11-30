package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.PadColorTag
import com.example.data.PadControlShape
import com.example.data.PadControlSpec
import com.example.data.PadControlType
import com.example.data.PadTriggerMode
import com.example.hid.HidKeyCodes
import com.example.hid.KeyCategory
import kotlin.math.roundToInt

private enum class DirectionSlot {
    PRIMARY,
    UP,
    DOWN,
    LEFT,
    RIGHT
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ControlPropertySheet(
    control: PadControlSpec,
    onUpdate: (PadControlSpec) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var pickingKeyFor by remember { mutableStateOf<DirectionSlot?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "编辑控件 · ${control.type.label}",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onDuplicate,
                        modifier = Modifier.heightIn(min = 38.dp)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("复制", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.heightIn(min = 38.dp)
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("删除", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            OutlinedTextField(
                value = control.label,
                onValueChange = { onUpdate(control.copy(label = it)) },
                label = { Text("按钮显示文字") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            when (control.type) {
                PadControlType.KEY_BUTTON -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("绑定按键", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = HidKeyCodes.formatShortcutLabel(control.modifierMask, control.hidKeyCode),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Button(onClick = { pickingKeyFor = DirectionSlot.PRIMARY }) {
                                Text("选择按键")
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                HidKeyCodes.MOD_CTRL to "Ctrl",
                                HidKeyCodes.MOD_SHIFT to "Shift",
                                HidKeyCodes.MOD_ALT to "Alt",
                                HidKeyCodes.MOD_GUI to "Win"
                            ).forEach { (bit, title) ->
                                val selected = (control.modifierMask and bit) != 0
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        val nextMask = control.modifierMask xor bit
                                        onUpdate(control.copy(modifierMask = nextMask))
                                    },
                                    label = { Text(title) }
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("触发模式", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PadTriggerMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = control.triggerMode == mode,
                                    onClick = { onUpdate(control.copy(triggerMode = mode)) },
                                    label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                PadControlType.MOUSE_BUTTON -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("鼠标按键", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                HidKeyCodes.MOUSE_LEFT to "左键",
                                HidKeyCodes.MOUSE_RIGHT to "右键",
                                HidKeyCodes.MOUSE_MIDDLE to "中键"
                            ).forEach { (mask, title) ->
                                FilterChip(
                                    selected = control.mouseButtonMask == mask,
                                    onClick = {
                                        onUpdate(control.copy(mouseButtonMask = mask, label = title))
                                    },
                                    label = { Text(title) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Text("触发模式", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PadTriggerMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = control.triggerMode == mode,
                                    onClick = { onUpdate(control.copy(triggerMode = mode)) },
                                    label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                PadControlType.DPAD, PadControlType.JOYSTICK -> {
                    if (control.type == PadControlType.JOYSTICK) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("摇杆用于鼠标视角移动", style = MaterialTheme.typography.titleSmall)
                            Switch(
                                checked = control.joystickMouseAim,
                                onCheckedChange = { onUpdate(control.copy(joystickMouseAim = it)) }
                            )
                        }
                    }

                    if (control.type == PadControlType.DPAD || !control.joystickMouseAim) {
                        Text("四方向键值绑定", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onUpdate(
                                        control.copy(
                                            upKeyCode = HidKeyCodes.KEY_W,
                                            downKeyCode = HidKeyCodes.KEY_S,
                                            leftKeyCode = HidKeyCodes.KEY_A,
                                            rightKeyCode = HidKeyCodes.KEY_D
                                        )
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("设为 WASD", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = {
                                    onUpdate(
                                        control.copy(
                                            upKeyCode = HidKeyCodes.KEY_UP,
                                            downKeyCode = HidKeyCodes.KEY_DOWN,
                                            leftKeyCode = HidKeyCodes.KEY_LEFT,
                                            rightKeyCode = HidKeyCodes.KEY_RIGHT
                                        )
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("设为方向键", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(onClick = { pickingKeyFor = DirectionSlot.UP }) {
                                Text("上: ${HidKeyCodes.findKeyLabel(control.upKeyCode)}")
                            }
                            OutlinedButton(onClick = { pickingKeyFor = DirectionSlot.DOWN }) {
                                Text("下: ${HidKeyCodes.findKeyLabel(control.downKeyCode)}")
                            }
                            OutlinedButton(onClick = { pickingKeyFor = DirectionSlot.LEFT }) {
                                Text("左: ${HidKeyCodes.findKeyLabel(control.leftKeyCode)}")
                            }
                            OutlinedButton(onClick = { pickingKeyFor = DirectionSlot.RIGHT }) {
                                Text("右: ${HidKeyCodes.findKeyLabel(control.rightKeyCode)}")
                            }
                        }
                    } else {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("摇杆视角灵敏度", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${((control.sensitivity * 10).roundToInt() / 10f)}x",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = control.sensitivity,
                                onValueChange = { onUpdate(control.copy(sensitivity = it)) },
                                valueRange = 0.5f..4.0f
                            )
                        }
                    }
                }

                PadControlType.TOUCH_AIM -> {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("视角滑动灵敏度", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${((control.sensitivity * 10).roundToInt() / 10f)}x",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = control.sensitivity,
                            onValueChange = { onUpdate(control.copy(sensitivity = it)) },
                            valueRange = 0.4f..4.0f
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (control.type == PadControlType.KEY_BUTTON || control.type == PadControlType.MOUSE_BUTTON) {
                Text("外观形状", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PadControlShape.entries.forEach { shape ->
                        FilterChip(
                            selected = control.shape == shape,
                            onClick = { onUpdate(control.copy(shape = shape)) },
                            label = { Text(shape.label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("宽度", style = MaterialTheme.typography.titleSmall)
                    Text("${control.widthDp.roundToInt()} dp", style = MaterialTheme.typography.labelMedium)
                }
                Slider(
                    value = control.widthDp,
                    onValueChange = { w ->
                        val nextH = if (control.type == PadControlType.JOYSTICK || control.type == PadControlType.DPAD || control.shape == PadControlShape.CIRCLE) {
                            w
                        } else {
                            control.heightDp
                        }
                        onUpdate(control.copy(widthDp = w, heightDp = nextH))
                    },
                    valueRange = 42f..240f
                )
            }

            if (control.type != PadControlType.JOYSTICK && control.type != PadControlType.DPAD && control.shape != PadControlShape.CIRCLE) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("高度", style = MaterialTheme.typography.titleSmall)
                        Text("${control.heightDp.roundToInt()} dp", style = MaterialTheme.typography.labelMedium)
                    }
                    Slider(
                        value = control.heightDp,
                        onValueChange = { onUpdate(control.copy(heightDp = it)) },
                        valueRange = 42f..240f
                    )
                }
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("控件透明度", style = MaterialTheme.typography.titleSmall)
                    Text("${(control.alpha * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                }
                Slider(
                    value = control.alpha,
                    onValueChange = { onUpdate(control.copy(alpha = it)) },
                    valueRange = 0.25f..1.0f
                )
            }

            Text("控件颜色", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PadColorTag.entries.forEach { tag ->
                    val color = padAccentColor(tag)
                    val selected = control.colorTag == tag
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.5f),
                                shape = CircleShape
                            )
                            .clickable { onUpdate(control.copy(colorTag = tag)) }
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
        }
    }

    pickingKeyFor?.let { slot ->
        PadKeyPickerDialog(
            initialCode = when (slot) {
                DirectionSlot.PRIMARY -> control.hidKeyCode
                DirectionSlot.UP -> control.upKeyCode
                DirectionSlot.DOWN -> control.downKeyCode
                DirectionSlot.LEFT -> control.leftKeyCode
                DirectionSlot.RIGHT -> control.rightKeyCode
            },
            onDismiss = { pickingKeyFor = null },
            onSelect = { code, shortLabel ->
                val updated = when (slot) {
                    DirectionSlot.PRIMARY -> control.copy(
                        hidKeyCode = code,
                        label = if (control.label.isBlank() || control.label == HidKeyCodes.findKeyLabel(control.hidKeyCode)) shortLabel else control.label
                    )
                    DirectionSlot.UP -> control.copy(upKeyCode = code)
                    DirectionSlot.DOWN -> control.copy(downKeyCode = code)
                    DirectionSlot.LEFT -> control.copy(leftKeyCode = code)
                    DirectionSlot.RIGHT -> control.copy(rightKeyCode = code)
                }
                onUpdate(updated)
                pickingKeyFor = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PadKeyPickerDialog(
    initialCode: Int,
    onDismiss: () -> Unit,
    onSelect: (Int, String) -> Unit
) {
    var selectedCategory by remember { mutableStateOf(KeyCategory.LETTER) }
    var chosenCode by remember { mutableIntStateOf(initialCode) }
    var chosenLabel by remember { mutableStateOf(HidKeyCodes.findKeyLabel(initialCode)) }

    val categories = remember {
        KeyCategory.entries.filter { it != KeyCategory.MEDIA }
    }
    val keys = remember(selectedCategory) {
        HidKeyCodes.ALL_KEYS.filter { it.category == selectedCategory && !it.isConsumer }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择按键 (${chosenLabel})") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.displayName, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        keys.forEach { spec ->
                            val isSelected = chosenCode == spec.usageId
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .border(
                                        1.dp,
                                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                        RoundedCornerShape(6.dp)
                                    )
                                    .clickable {
                                        chosenCode = spec.usageId
                                        chosenLabel = spec.shortLabel
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = spec.shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSelect(chosenCode, chosenLabel) }) {
                Text("确定")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
