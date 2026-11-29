package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppThemeColor
import com.example.data.AppThemeMode
import com.example.data.TouchpadSettings
import com.example.hid.HidConnectionState
import com.example.hid.HostConnectionStatus
import com.example.ui.theme.hslToColor
import com.example.ui.theme.paletteFor
import com.example.ui.theme.rgbToHsl
import com.example.ui.util.rememberHapticController
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: TouchpadSettings,
    hidState: HidConnectionState,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetThemeColor: (AppThemeColor) -> Unit,
    onSetCustomThemeColor: (Int) -> Unit,
    onUpdatePointerSensitivity: (Float) -> Unit,
    onUpdateScrollSensitivity: (Float) -> Unit,
    onSetNaturalScroll: (Boolean) -> Unit,
    onSetTapToClick: (Boolean) -> Unit,
    onSetHapticFeedback: (Boolean) -> Unit,
    onOpenBluetoothSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showUsageGuideDialog by remember { mutableStateOf(false) }
    var showRgbPickerDialog by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AppearanceSection(
                        settings = settings,
                        onSetThemeMode = onSetThemeMode,
                        onSetThemeColor = onSetThemeColor,
                        onOpenRgbPicker = { showRgbPickerDialog = true }
                    )
                    BluetoothSummarySection(
                        hidState = hidState,
                        onOpenBluetoothSheet = onOpenBluetoothSheet
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    InputPreferencesSection(
                        settings = settings,
                        onUpdatePointerSensitivity = onUpdatePointerSensitivity,
                        onUpdateScrollSensitivity = onUpdateScrollSensitivity,
                        onSetNaturalScroll = onSetNaturalScroll,
                        onSetTapToClick = onSetTapToClick,
                        onSetHapticFeedback = onSetHapticFeedback
                    )
                    UsageGuideButton(
                        onClick = { showUsageGuideDialog = true }
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppearanceSection(
                    settings = settings,
                    onSetThemeMode = onSetThemeMode,
                    onSetThemeColor = onSetThemeColor,
                    onOpenRgbPicker = { showRgbPickerDialog = true }
                )
                InputPreferencesSection(
                    settings = settings,
                    onUpdatePointerSensitivity = onUpdatePointerSensitivity,
                    onUpdateScrollSensitivity = onUpdateScrollSensitivity,
                    onSetNaturalScroll = onSetNaturalScroll,
                    onSetTapToClick = onSetTapToClick,
                    onSetHapticFeedback = onSetHapticFeedback
                )
                BluetoothSummarySection(
                    hidState = hidState,
                    onOpenBluetoothSheet = onOpenBluetoothSheet
                )
                UsageGuideButton(
                    onClick = { showUsageGuideDialog = true }
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showUsageGuideDialog) {
        UsageGuideDialog(onDismiss = { showUsageGuideDialog = false })
    }

    if (showRgbPickerDialog) {
        RgbColorPickerDialog(
            initialColorArgb = settings.customThemeColorArgb,
            onDismiss = { showRgbPickerDialog = false },
            onConfirm = { newArgb ->
                onSetCustomThemeColor(newArgb)
                showRgbPickerDialog = false
            }
        )
    }
}

@Composable
private fun UsageGuideButton(onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .testTag("settings_usage_guide_button")
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text("使用说明与操作提示")
    }
}

@Composable
private fun UsageGuideDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("使用说明与操作提示") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GuideBlock(
                    title = "1. 蓝牙连接电脑",
                    body = "开启手机蓝牙后，点击顶部蓝牙状态按钮（或下方“管理蓝牙配对与日志”），点击“允许电脑发现”，在电脑蓝牙设置中添加并配对本机即可使用。采用标准蓝牙 HID 键鼠协议，电脑端无需安装额外软件。"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                GuideBlock(
                    title = "2. 键盘与修饰键",
                    body = "轻按 Ctrl / Shift / Alt / Win 仅对下一次按键生效（单次锁定），长按可持续锁定组合状态；顶部右侧重置按钮可一键释放所有按键。"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                GuideBlock(
                    title = "3. 触控板手势",
                    body = "单指滑动移动指针；单指轻触为左键；单指长按或双指轻触为右键；双指上下滑动滚轮；双击第二下按住可拖拽选中；三指上滑触发 Win+Tab，三指下滑触发 Win+D；右侧滑条支持垂直精准滚动。"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                GuideBlock(
                    title = "4. 快捷键与自动脚本",
                    body = "“快捷键”支持自定义组合键一键触发；“脚本”支持按顺序录入按键、组合键、文本与延时，并可设置执行次数或无限循环。"
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        }
    )
}

@Composable
private fun GuideBlock(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceSection(
    settings: TouchpadSettings,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetThemeColor: (AppThemeColor) -> Unit,
    onOpenRgbPicker: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "外观与主题",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "显示模式",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        val selected = settings.themeMode == mode
                        val icon = when (mode) {
                            AppThemeMode.SYSTEM -> Icons.Filled.PhoneAndroid
                            AppThemeMode.LIGHT -> Icons.Filled.LightMode
                            AppThemeMode.DARK -> Icons.Filled.DarkMode
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { onSetThemeMode(mode) },
                            leadingIcon = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_mode_${mode.name.lowercase()}")
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "主题颜色",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val activeLabel = if (settings.themeColor == AppThemeColor.CUSTOM) {
                        val c = Color(settings.customThemeColorArgb)
                        val r = (c.red * 255).roundToInt()
                        val g = (c.green * 255).roundToInt()
                        val b = (c.blue * 255).roundToInt()
                        String.format("自定义 #%02X%02X%02X", r, g, b)
                    } else {
                        settings.themeColor.label
                    }
                    Text(
                        text = activeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppThemeColor.entries.forEach { colorOption ->
                        val selected = settings.themeColor == colorOption
                        val previewColor = paletteFor(colorOption, settings.customThemeColorArgb).swatchPreview
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                )
                                .clickable {
                                    if (colorOption == AppThemeColor.CUSTOM) {
                                        onOpenRgbPicker()
                                    } else {
                                        onSetThemeColor(colorOption)
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("theme_color_${colorOption.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (colorOption == AppThemeColor.CUSTOM) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) previewColor else Color.Transparent
                                        )
                                        .border(
                                            1.dp,
                                            if (selected) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary,
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Palette,
                                        contentDescription = "RGB调色板",
                                        tint = if (selected) Color.White else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(previewColor),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = "已选中",
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = colorOption.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RgbColorPickerDialog(
    initialColorArgb: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val initColor = remember(initialColorArgb) { Color(initialColorArgb) }
    var red by remember(initialColorArgb) { mutableIntStateOf((initColor.red * 255f).roundToInt().coerceIn(0, 255)) }
    var green by remember(initialColorArgb) { mutableIntStateOf((initColor.green * 255f).roundToInt().coerceIn(0, 255)) }
    var blue by remember(initialColorArgb) { mutableIntStateOf((initColor.blue * 255f).roundToInt().coerceIn(0, 255)) }

    val initialHsl = remember(initialColorArgb) { rgbToHsl(red / 255f, green / 255f, blue / 255f) }
    var pointerXFrac by remember { mutableFloatStateOf((initialHsl.first / 360f).coerceIn(0f, 1f)) }
    var pointerYFrac by remember { mutableFloatStateOf((1f - initialHsl.third).coerceIn(0f, 1f)) }

    val selectedColor = Color(red = red / 255f, green = green / 255f, blue = blue / 255f, alpha = 1f)
    val hexCode = String.format("#%02X%02X%02X", red, green, blue)

    fun updateFromPalette(xFrac: Float, yFrac: Float) {
        val fx = xFrac.coerceIn(0f, 1f)
        val fy = yFrac.coerceIn(0f, 1f)
        pointerXFrac = fx
        pointerYFrac = fy
        val hue = fx * 360f
        // Top = bright pastel (L=0.82), middle = vivid (L=0.50), bottom = deep (L=0.18)
        val lightness = (0.82f - fy * 0.64f).coerceIn(0.18f, 0.82f)
        val c = hslToColor(hue, 0.88f, lightness)
        red = (c.red * 255f).roundToInt().coerceIn(0, 255)
        green = (c.green * 255f).roundToInt().coerceIn(0, 255)
        blue = (c.blue * 255f).roundToInt().coerceIn(0, 255)
    }

    fun syncPointerFromRgb(r: Int, g: Int, b: Int) {
        val (h, _, l) = rgbToHsl(r / 255f, g / 255f, b / 255f)
        pointerXFrac = (h / 360f).coerceIn(0f, 1f)
        pointerYFrac = ((0.82f - l) / 0.64f).coerceIn(0f, 1f)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义 RGB 调色板") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live Color Preview + Hex / RGB readout
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(selectedColor)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                    )
                    Column {
                        Text(
                            text = hexCode,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "RGB($red, $green, $blue)",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 2D Interactive Color Palette Canvas
                val hueColors = remember {
                    listOf(
                        Color(0xFFFF0000),
                        Color(0xFFFFFF00),
                        Color(0xFF00FF00),
                        Color(0xFF00FFFF),
                        Color(0xFF0000FF),
                        Color(0xFFFF00FF),
                        Color(0xFFFF0000)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                updateFromPalette(offset.x / size.width, offset.y / size.height)
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                updateFromPalette(
                                    change.position.x / size.width,
                                    change.position.y / size.height
                                )
                            }
                        }
                        .testTag("rgb_palette_canvas")
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(brush = Brush.horizontalGradient(hueColors))
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.55f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.65f)
                                )
                            )
                        )
                        val cx = (pointerXFrac * size.width).coerceIn(0f, size.width)
                        val cy = (pointerYFrac * size.height).coerceIn(0f, size.height)
                        drawCircle(
                            color = Color.White,
                            radius = 9.dp.toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = 2.5.dp.toPx())
                        )
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.5f),
                            radius = 10.5.dp.toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                }

                // Exact R / G / B Sliders
                RgbChannelSlider(
                    channel = "R",
                    value = red,
                    trackColor = Color(0xFFDC2626),
                    onValueChange = {
                        red = it
                        syncPointerFromRgb(red, green, blue)
                    },
                    testTag = "rgb_slider_r"
                )
                RgbChannelSlider(
                    channel = "G",
                    value = green,
                    trackColor = Color(0xFF16A34A),
                    onValueChange = {
                        green = it
                        syncPointerFromRgb(red, green, blue)
                    },
                    testTag = "rgb_slider_g"
                )
                RgbChannelSlider(
                    channel = "B",
                    value = blue,
                    trackColor = Color(0xFF2563EB),
                    onValueChange = {
                        blue = it
                        syncPointerFromRgb(red, green, blue)
                    },
                    testTag = "rgb_slider_b"
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedColor.toArgb()) },
                modifier = Modifier.testTag("rgb_apply_button")
            ) {
                Text("应用")
            }
        }
    )
}

@Composable
private fun RgbChannelSlider(
    channel: String,
    value: Int,
    trackColor: Color,
    onValueChange: (Int) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = channel,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
            color = trackColor,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(16.dp)
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            colors = SliderDefaults.colors(
                thumbColor = trackColor,
                activeTrackColor = trackColor
            ),
            modifier = Modifier
                .weight(1f)
                .testTag(testTag)
        )
        Text(
            text = value.toString().padStart(3, ' '),
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.width(30.dp)
        )
    }
}

@Composable
private fun InputPreferencesSection(
    settings: TouchpadSettings,
    onUpdatePointerSensitivity: (Float) -> Unit,
    onUpdateScrollSensitivity: (Float) -> Unit,
    onSetNaturalScroll: (Boolean) -> Unit,
    onSetTapToClick: (Boolean) -> Unit,
    onSetHapticFeedback: (Boolean) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "触控板与输入手感",
                style = MaterialTheme.typography.titleMedium,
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
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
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
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = settings.scrollSensitivity,
                    onValueChange = onUpdateScrollSensitivity,
                    valueRange = 0.5f..3.0f
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            PlainSwitchRow(
                title = "轻触点击",
                checked = settings.tapToClick,
                onCheckedChange = onSetTapToClick
            )

            PlainSwitchRow(
                title = "自然滚动方向",
                checked = settings.naturalScroll,
                onCheckedChange = onSetNaturalScroll
            )

            val testHaptics = rememberHapticController(true)
            PlainSwitchRow(
                title = "按键震动反馈",
                checked = settings.hapticFeedback,
                onCheckedChange = { enabled ->
                    if (enabled) testHaptics.tap()
                    onSetHapticFeedback(enabled)
                }
            )
        }
    }
}

@Composable
private fun BluetoothSummarySection(
    hidState: HidConnectionState,
    onOpenBluetoothSheet: () -> Unit
) {
    val summary = when {
        !hidState.hardwareAvailable -> "无蓝牙适配器（本地模式）"
        !hidState.hasPermissions -> "未授予蓝牙权限"
        !hidState.bluetoothEnabled -> "蓝牙未开启"
        hidState.connectionStatus == HostConnectionStatus.CONNECTED ->
            "已连接：${hidState.connectedHostName ?: "电脑"}"
        else -> "已配对主机 ${hidState.bondedDevices.size} 台"
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "蓝牙 HID 连接",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onOpenBluetoothSheet,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("settings_open_bt_button")
            ) {
                Icon(Icons.Filled.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("管理蓝牙配对与日志")
            }
        }
    }
}

@Composable
private fun PlainSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f).padding(end = 12.dp)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
