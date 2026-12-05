package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.AppBackupCodec
import com.example.data.AppThemeColor
import com.example.data.AppThemeMode
import com.example.data.BackgroundMediaType
import com.example.data.BackgroundOrientationMode
import com.example.data.BackgroundSlot
import com.example.data.CustomPadLaunchMode
import com.example.data.TouchpadSettings
import com.example.hid.HidConnectionState
import com.example.hid.HostConnectionStatus
import com.example.mcp.McpServerStatus
import com.example.ui.components.BackgroundThumbnailPreview
import com.example.ui.theme.hslToColor
import com.example.ui.theme.paletteFor
import com.example.ui.theme.rgbToHsl
import com.example.ui.util.rememberHapticController
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: TouchpadSettings,
    hidState: HidConnectionState,
    mcpStatus: McpServerStatus,
    isKeepAliveRunning: Boolean = false,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetThemeColor: (AppThemeColor) -> Unit,
    onSetCustomThemeColor: (Int) -> Unit,
    onSetBackgroundOrientationMode: (BackgroundOrientationMode) -> Unit,
    onPickBackgroundMedia: (BackgroundSlot, Uri) -> Unit,
    onClearBackgroundMedia: (BackgroundSlot) -> Unit,
    onUpdateBackgroundOpacity: (Float) -> Unit,
    onUpdateBackgroundBlur: (Float) -> Unit,
    onUpdatePointerSensitivity: (Float) -> Unit,
    onUpdateScrollSensitivity: (Float) -> Unit,
    onSetNaturalScroll: (Boolean) -> Unit,
    onSetTapToClick: (Boolean) -> Unit,
    onSetHapticFeedback: (Boolean) -> Unit,
    onSetCustomPadLaunchMode: (CustomPadLaunchMode) -> Unit,
    onSetBackgroundKeepAlive: (Boolean) -> Unit = {},
    onSetAutoReconnect: (Boolean) -> Unit = {},
    onSetHidHeartbeatKeepAlive: (Boolean) -> Unit = {},
    onSetAiAssistantEnabled: (Boolean) -> Unit = {},
    onSetMcpServerEnabled: (Boolean) -> Unit,
    onSetMcpServerPort: (Int) -> Unit,
    onOpenBluetoothSheet: () -> Unit,
    onExportFullBackup: ((Result<String>) -> Unit) -> Unit = {},
    onImportFullBackup: (String, (Boolean, String) -> Unit) -> Unit = { _, _ -> },
    hasCustomBackground: Boolean = false,
    modifier: Modifier = Modifier
) {
    var showUsageGuideDialog by remember { mutableStateOf(false) }
    var showRgbPickerDialog by remember { mutableStateOf(false) }
    var pendingBackgroundSlot by remember { mutableStateOf(BackgroundSlot.UNIFIED) }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickBackgroundMedia(pendingBackgroundSlot, uri)
        }
    }

    fun launchMediaPicker(slot: BackgroundSlot) {
        pendingBackgroundSlot = slot
        mediaPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
        )
    }

    val cardColor = if (hasCustomBackground) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
    } else {
        MaterialTheme.colorScheme.surface
    }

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
                        cardColor = cardColor,
                        onSetThemeMode = onSetThemeMode,
                        onSetThemeColor = onSetThemeColor,
                        onOpenRgbPicker = { showRgbPickerDialog = true }
                    )
                    BackgroundSection(
                        settings = settings,
                        cardColor = cardColor,
                        onSetOrientationMode = onSetBackgroundOrientationMode,
                        onPickSlot = ::launchMediaPicker,
                        onClearSlot = onClearBackgroundMedia,
                        onUpdateOpacity = onUpdateBackgroundOpacity,
                        onUpdateBlur = onUpdateBackgroundBlur
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    InputPreferencesSection(
                        settings = settings,
                        cardColor = cardColor,
                        onUpdatePointerSensitivity = onUpdatePointerSensitivity,
                        onUpdateScrollSensitivity = onUpdateScrollSensitivity,
                        onSetNaturalScroll = onSetNaturalScroll,
                        onSetTapToClick = onSetTapToClick,
                        onSetHapticFeedback = onSetHapticFeedback
                    )
                    CustomPadLaunchSection(
                        launchMode = settings.customPadLaunchMode,
                        cardColor = cardColor,
                        onSetLaunchMode = onSetCustomPadLaunchMode
                    )
                    BluetoothSummarySection(
                        hidState = hidState,
                        cardColor = cardColor,
                        onOpenBluetoothSheet = onOpenBluetoothSheet
                    )
                    BackgroundKeepAliveSection(
                        settings = settings,
                        isKeepAliveRunning = isKeepAliveRunning,
                        cardColor = cardColor,
                        onSetBackgroundKeepAlive = onSetBackgroundKeepAlive,
                        onSetAutoReconnect = onSetAutoReconnect,
                        onSetHidHeartbeatKeepAlive = onSetHidHeartbeatKeepAlive
                    )
                    AiAssistantSection(
                        enabled = settings.aiAssistantEnabled,
                        cardColor = cardColor,
                        onSetEnabled = onSetAiAssistantEnabled
                    )
                    McpServerSection(
                        enabled = settings.mcpServerEnabled,
                        port = settings.mcpServerPort,
                        mcpStatus = mcpStatus,
                        cardColor = cardColor,
                        onSetEnabled = onSetMcpServerEnabled,
                        onSetPort = onSetMcpServerPort
                    )
                    BackupRestoreSection(
                        cardColor = cardColor,
                        onExportBackup = onExportFullBackup,
                        onImportBackup = onImportFullBackup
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
                    cardColor = cardColor,
                    onSetThemeMode = onSetThemeMode,
                    onSetThemeColor = onSetThemeColor,
                    onOpenRgbPicker = { showRgbPickerDialog = true }
                )
                BackgroundSection(
                    settings = settings,
                    cardColor = cardColor,
                    onSetOrientationMode = onSetBackgroundOrientationMode,
                    onPickSlot = ::launchMediaPicker,
                    onClearSlot = onClearBackgroundMedia,
                    onUpdateOpacity = onUpdateBackgroundOpacity,
                    onUpdateBlur = onUpdateBackgroundBlur
                )
                InputPreferencesSection(
                    settings = settings,
                    cardColor = cardColor,
                    onUpdatePointerSensitivity = onUpdatePointerSensitivity,
                    onUpdateScrollSensitivity = onUpdateScrollSensitivity,
                    onSetNaturalScroll = onSetNaturalScroll,
                    onSetTapToClick = onSetTapToClick,
                    onSetHapticFeedback = onSetHapticFeedback
                )
                CustomPadLaunchSection(
                    launchMode = settings.customPadLaunchMode,
                    cardColor = cardColor,
                    onSetLaunchMode = onSetCustomPadLaunchMode
                )
                BluetoothSummarySection(
                    hidState = hidState,
                    cardColor = cardColor,
                    onOpenBluetoothSheet = onOpenBluetoothSheet
                )
                BackgroundKeepAliveSection(
                    settings = settings,
                    isKeepAliveRunning = isKeepAliveRunning,
                    cardColor = cardColor,
                    onSetBackgroundKeepAlive = onSetBackgroundKeepAlive,
                    onSetAutoReconnect = onSetAutoReconnect,
                    onSetHidHeartbeatKeepAlive = onSetHidHeartbeatKeepAlive
                )
                AiAssistantSection(
                    enabled = settings.aiAssistantEnabled,
                    cardColor = cardColor,
                    onSetEnabled = onSetAiAssistantEnabled
                )
                McpServerSection(
                    enabled = settings.mcpServerEnabled,
                    port = settings.mcpServerPort,
                    mcpStatus = mcpStatus,
                    cardColor = cardColor,
                    onSetEnabled = onSetMcpServerEnabled,
                    onSetPort = onSetMcpServerPort
                )
                BackupRestoreSection(
                    cardColor = cardColor,
                    onExportBackup = onExportFullBackup,
                    onImportBackup = onImportFullBackup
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
                    body = "轻按 Ctrl / Shift / Alt / Win 可单独发送该按键（若已锁定则轻按释放）；长按约 0.25 秒会弹出控制圆盘，上滑“锁定”（持续组合）、下滑“一次锁定”（仅对下一次按键生效）。横屏模式下，Win 键改为直接左右滑动操作（右滑锁定、左滑一次锁定），防止底部边缘误触卡操作；顶部右侧重置按钮可一键释放所有按键。"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                GuideBlock(
                    title = "3. 触控板手势",
                    body = "单指滑动移动指针；单指轻触为左键；单指长按或双指轻触为右键；双指上下滑动滚轮；双击第二下按住可拖拽选中；支持一手按住底部鼠标左/右/中键的同时用另一指滑动触控板移动或拖拽窗口；三指上滑触发 Win+Tab，三指下滑触发 Win+D；右侧滑条支持垂直精准滚动。"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                GuideBlock(
                    title = "4. 快捷键与自动脚本（含倍速与暂停）",
                    body = "“快捷键”支持自定义组合键一键触发；“脚本”支持按顺序录入按键、组合键、文本与延时，运行时高亮步骤会自动跟随滚动，并支持 JSON 导入/导出。\n支持运行中随时点击“暂停”并在原位置点“继续”接续执行；点击脚本卡片里的任意步骤标签（或在编辑页点击步骤右侧暂停图标），可设“运行到此步时自动暂停”（断点）、直接“从第 X 步开始运行”，或在暂停/运行状态下跳至任意步骤继续。\n每张脚本卡片右侧配有圆形倍速旋钮（默认 1.0X，范围 0.2X ~ 5.0X）：在圆形区域顺时针旋转可加快脚本执行速度（缩短步骤延时），逆时针旋转可放慢速度（延长延时），无需逐条修改步骤参数；双击旋钮可快速恢复 1.0X。"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                GuideBlock(
                    title = "5. 自定义游戏键位（含小窗模式）与 MCP 服务",
                    body = "“自定义”支持自由摆放按键、摇杆、方向键、鼠标键与视角滑动区，并支持 JSON 导入导出。点击“启动”默认询问选择“正常模式（全屏）”或“小窗模式（悬浮窗）”，您也可以在“设置 → 自定义键位启动方式”里固定默认模式或恢复每次询问。\n小窗模式需要系统“显示在其他应用上层”权限，开启后可将键位悬浮在其他应用或游戏界面上方，支持拖动顶栏移动位置、切换小/中/大尺寸、折叠为悬浮胶囊、全键释放及关闭小窗。\n设置中可开启本地 MCP 服务器并调整端口，供外部客户端通过 HTTP/SSE 调用工具管理脚本与发送键鼠指令。"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                GuideBlock(
                    title = "6. 自定义启动加载界面 (Boot Loading Screen)",
                    body = "编译后的安装包主目录下包含 Boot Loading Screen/boot.txt（默认禁用，保持灰色快速启动）。如需自定义开屏，可将图片或视频放入安装包内的 Boot Loading Screen 文件夹，并在 boot.txt 中设置 enabled = true。\n支持：自由编排图片与视频播放顺序（先图后视频、先视频后图或多段组合）、单独设定时长（如 2.5s / 3000ms / full）、画面裁剪模式（crop / fit）、静音开关，以及结束规则（fixed_time 特定时间结束 / on_app_loaded 应用加载完立即关闭 / wait_both 等加载与播放均完成 / video_complete 等媒体播完）。"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                GuideBlock(
                    title = "7. 后台保活与防断开",
                    body = "连接电脑后会自动启用蓝牙设备前台保活服务，并通过空闲静默心跳与断线自动重连防止切后台被系统冻结断开。若在部分手机上长时间锁屏后仍被省电策略限制，请在“设置 → 后台保活与防断开”中点击“设为不受限制”，将本应用的电池优化改为“无限制 / 不优化”。"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                GuideBlock(
                    title = "8. 内置 AI 助手与全局配置备份",
                    body = "在“设置 → 内置 AI 功能”开启后，底部栏会显示 AI 图标。进入 AI 页面可添加自定义 API 并点击“拉取”一次性勾选导入多个模型，聊天框上方支持直接切换已导入的模型并一键测试可用性与响应延迟（或批量测速）；发送按钮左侧可切换思考深度，并支持调用本地 MCP 工具查看状态、编写/运行脚本、保存快捷键与控制电脑，思考与工具执行过程默认展示。\n在“设置 → 全部配置备份与恢复”中，可一键将所有应用设置、快捷键、脚本、自定义键位与 AI 接口导出为 JSON 文件或剪贴板文本，并支持随时导入覆盖恢复。"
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
    cardColor: Color,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetThemeColor: (AppThemeColor) -> Unit,
    onOpenRgbPicker: () -> Unit
) {
    Surface(
        color = cardColor,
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
    cardColor: Color,
    onUpdatePointerSensitivity: (Float) -> Unit,
    onUpdateScrollSensitivity: (Float) -> Unit,
    onSetNaturalScroll: (Boolean) -> Unit,
    onSetTapToClick: (Boolean) -> Unit,
    onSetHapticFeedback: (Boolean) -> Unit
) {
    Surface(
        color = cardColor,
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f).padding(end = 12.dp)
                ) {
                    Text(
                        text = "按键震动反馈",
                        style = MaterialTheme.typography.titleSmall
                    )
                    OutlinedButton(
                        onClick = { testHaptics.tap() },
                        modifier = Modifier.height(30.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Text("测试", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Switch(
                    checked = settings.hapticFeedback,
                    onCheckedChange = { enabled ->
                        if (enabled) testHaptics.tap()
                        onSetHapticFeedback(enabled)
                    }
                )
            }
        }
    }
}

@Composable
private fun BackgroundSection(
    settings: TouchpadSettings,
    cardColor: Color,
    onSetOrientationMode: (BackgroundOrientationMode) -> Unit,
    onPickSlot: (BackgroundSlot) -> Unit,
    onClearSlot: (BackgroundSlot) -> Unit,
    onUpdateOpacity: (Float) -> Unit,
    onUpdateBlur: (Float) -> Unit
) {
    Surface(
        color = cardColor,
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
                text = "背景图片与视频",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BackgroundOrientationMode.entries.forEach { mode ->
                    val selected = settings.backgroundOrientationMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { onSetOrientationMode(mode) },
                        label = {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bg_mode_${mode.name.lowercase()}")
                    )
                }
            }

            if (settings.backgroundOrientationMode == BackgroundOrientationMode.UNIFIED) {
                BackgroundSlotRow(
                    title = "横竖屏背景",
                    path = settings.unifiedBackgroundPath,
                    type = settings.unifiedBackgroundType,
                    opacity = settings.backgroundOpacity,
                    blurDp = settings.backgroundBlur,
                    onPick = { onPickSlot(BackgroundSlot.UNIFIED) },
                    onClear = { onClearSlot(BackgroundSlot.UNIFIED) },
                    pickButtonTag = "pick_bg_unified"
                )
            } else {
                BackgroundSlotRow(
                    title = "竖屏背景",
                    path = settings.portraitBackgroundPath,
                    type = settings.portraitBackgroundType,
                    opacity = settings.backgroundOpacity,
                    blurDp = settings.backgroundBlur,
                    onPick = { onPickSlot(BackgroundSlot.PORTRAIT) },
                    onClear = { onClearSlot(BackgroundSlot.PORTRAIT) },
                    pickButtonTag = "pick_bg_portrait"
                )
                BackgroundSlotRow(
                    title = "横屏背景",
                    path = settings.landscapeBackgroundPath,
                    type = settings.landscapeBackgroundType,
                    opacity = settings.backgroundOpacity,
                    blurDp = settings.backgroundBlur,
                    onPick = { onPickSlot(BackgroundSlot.LANDSCAPE) },
                    onClear = { onClearSlot(BackgroundSlot.LANDSCAPE) },
                    pickButtonTag = "pick_bg_landscape"
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("背景不透明度", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "${(settings.backgroundOpacity * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = settings.backgroundOpacity,
                    onValueChange = onUpdateOpacity,
                    valueRange = 0.05f..1.0f,
                    modifier = Modifier.testTag("bg_opacity_slider")
                )
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("背景模糊度", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = if (settings.backgroundBlur < 0.5f) "无模糊" else "${settings.backgroundBlur.roundToInt()} dp",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = settings.backgroundBlur,
                    onValueChange = onUpdateBlur,
                    valueRange = 0f..25f,
                    modifier = Modifier.testTag("bg_blur_slider")
                )
            }
        }
    }
}

@Composable
private fun BackgroundSlotRow(
    title: String,
    path: String,
    type: BackgroundMediaType,
    opacity: Float,
    blurDp: Float,
    onPick: () -> Unit,
    onClear: () -> Unit,
    pickButtonTag: String
) {
    val isSet = type != BackgroundMediaType.NONE && path.isNotBlank()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.background)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (isSet) {
                BackgroundThumbnailPreview(
                    path = path,
                    type = type,
                    opacity = opacity,
                    blurDp = blurDp,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Wallpaper,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isSet) {
                    Icon(
                        imageVector = if (type == BackgroundMediaType.VIDEO) Icons.Filled.Videocam else Icons.Filled.Image,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = when {
                        !isSet -> "未设置（默认背景）"
                        type == BackgroundMediaType.VIDEO -> "视频 · 循环播放"
                        else -> "图片 · 已应用"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSet) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        FilledTonalButton(
            onClick = onPick,
            modifier = Modifier
                .heightIn(min = 40.dp)
                .testTag(pickButtonTag)
        ) {
            Text(if (isSet) "更换" else "选择", style = MaterialTheme.typography.labelMedium)
        }

        if (isSet) {
            IconButton(
                onClick = onClear,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "清除$title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CustomPadLaunchSection(
    launchMode: CustomPadLaunchMode,
    cardColor: Color,
    onSetLaunchMode: (CustomPadLaunchMode) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var canDrawOverlays by remember { mutableStateOf(Settings.canDrawOverlays(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canDrawOverlays = Settings.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        canDrawOverlays = Settings.canDrawOverlays(context)
    }

    Surface(
        color = cardColor,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.SportsEsports,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "自定义键位启动方式",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CustomPadLaunchMode.entries.forEach { mode ->
                    val selected = launchMode == mode
                    val icon = when (mode) {
                        CustomPadLaunchMode.ASK -> Icons.AutoMirrored.Filled.HelpOutline
                        CustomPadLaunchMode.NORMAL -> Icons.Filled.Fullscreen
                        CustomPadLaunchMode.FLOATING -> Icons.Filled.PictureInPictureAlt
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { onSetLaunchMode(mode) },
                        leadingIcon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("launch_mode_pref_${mode.name.lowercase()}")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "悬浮窗权限",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (canDrawOverlays) "已授权 · 支持小窗悬浮操控" else "未授权 · 小窗模式需要开启此权限",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (canDrawOverlays) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        overlayPermissionLauncher.launch(intent)
                    },
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("settings_overlay_permission_button"),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                ) {
                    Text(if (canDrawOverlays) "管理权限" else "去授权", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun BackgroundKeepAliveSection(
    settings: TouchpadSettings,
    isKeepAliveRunning: Boolean,
    cardColor: Color,
    onSetBackgroundKeepAlive: (Boolean) -> Unit,
    onSetAutoReconnect: (Boolean) -> Unit,
    onSetHidHeartbeatKeepAlive: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun checkIgnoringBattery(): Boolean {
        val pm = context.getSystemService(PowerManager::class.java)
        return pm?.isIgnoringBatteryOptimizations(context.packageName) == true
    }

    fun checkNotificationGranted(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    var ignoringBattery by remember { mutableStateOf(checkIgnoringBattery()) }
    var notifGranted by remember { mutableStateOf(checkNotificationGranted()) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                ignoringBattery = checkIgnoringBattery()
                notifGranted = checkNotificationGranted()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val batteryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        ignoringBattery = checkIgnoringBattery()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGranted = granted
    }

    Surface(
        color = cardColor,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (isKeepAliveRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = MaterialTheme.shapes.medium
            )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = if (isKeepAliveRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "后台保活与防断开",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = when {
                        isKeepAliveRunning -> "保活运行中"
                        settings.backgroundKeepAlive -> "待连接自动启动"
                        else -> "已关闭"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isKeepAliveRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            PlainSwitchRow(
                title = "后台前台服务保活",
                checked = settings.backgroundKeepAlive,
                onCheckedChange = onSetBackgroundKeepAlive
            )

            PlainSwitchRow(
                title = "断线自动重连",
                checked = settings.autoReconnect,
                onCheckedChange = onSetAutoReconnect
            )

            PlainSwitchRow(
                title = "空闲心跳保活（防蓝牙休眠）",
                checked = settings.hidHeartbeatKeepAlive,
                onCheckedChange = onSetHidHeartbeatKeepAlive
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "系统电池优化白名单",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (ignoringBattery) "已设为不受限制 · 后台不易被杀" else "建议将本应用设为“无限制 / 不优化”",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (ignoringBattery) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = {
                        val batteryIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        val fallbackIntent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${context.packageName}")
                        )
                        try {
                            batteryLauncher.launch(batteryIntent)
                        } catch (_: Exception) {
                            batteryLauncher.launch(fallbackIntent)
                        }
                    },
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("settings_battery_optimization_button"),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                ) {
                    Text(if (ignoringBattery) "已优化" else "去设置", style = MaterialTheme.typography.labelSmall)
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "保活状态栏通知权限",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (notifGranted) "已允许 · 可显示快捷断开与重置通知" else "开启后可在通知栏查看连接状态与快捷释放",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (notifGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!notifGranted) {
                        OutlinedButton(
                            onClick = {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            },
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("settings_notification_permission_button"),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                        ) {
                            Text("去允许", style = MaterialTheme.typography.labelSmall)
                        }
                    } else {
                        Text(
                            text = "已开启",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BluetoothSummarySection(
    hidState: HidConnectionState,
    cardColor: Color,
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
        color = cardColor,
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
private fun McpServerSection(
    enabled: Boolean,
    port: Int,
    mcpStatus: McpServerStatus,
    cardColor: Color,
    onSetEnabled: (Boolean) -> Unit,
    onSetPort: (Int) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var showPortDialog by remember { mutableStateOf(false) }
    var copiedBanner by remember { mutableStateOf(false) }

    Surface(
        color = cardColor,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (mcpStatus.isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = MaterialTheme.shapes.medium
            )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Hub,
                        contentDescription = null,
                        tint = if (mcpStatus.isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "MCP 服务器",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            mcpStatus.lastError != null -> MaterialTheme.colorScheme.error
                                            mcpStatus.isRunning -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        }
                                    )
                            )
                            Text(
                                text = when {
                                    mcpStatus.lastError != null -> "状态：错误 · ${mcpStatus.lastError}"
                                    mcpStatus.isRunning -> "状态：运行中 · 端口 ${mcpStatus.port} · 会话 ${mcpStatus.activeSessions}"
                                    else -> "状态：已关闭"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = when {
                                    mcpStatus.lastError != null -> MaterialTheme.colorScheme.error
                                    mcpStatus.isRunning -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onSetEnabled,
                    modifier = Modifier.testTag("mcp_server_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "监听端口：$port",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { showPortDialog = true },
                    modifier = Modifier.height(34.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("修改端口", style = MaterialTheme.typography.labelSmall)
                }
            }

            if (mcpStatus.isRunning && mcpStatus.endpointUrls.isNotEmpty()) {
                val primaryUrl = mcpStatus.endpointUrls.first()
                val sseUrl = primaryUrl.removeSuffix("/mcp") + "/sse"
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Streamable HTTP: $primaryUrl",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "SSE 兼容地址: $sseUrl",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(primaryUrl))
                                    copiedBanner = true
                                }
                            ) {
                                Icon(
                                    imageVector = if (copiedBanner) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                    contentDescription = "复制 MCP 地址",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = "可用工具：脚本增删改查与运行 (create_script / update_script / run_script)、发送按键与文本、快捷键与手柄预设管理",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (mcpStatus.recentLogs.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "最近调用日志",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        mcpStatus.recentLogs.take(5).forEach { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPortDialog) {
        var portDraft by remember(port) { mutableStateOf(port.toString()) }
        AlertDialog(
            onDismissRequest = { showPortDialog = false },
            title = { Text("设置 MCP 监听端口") },
            text = {
                OutlinedTextField(
                    value = portDraft,
                    onValueChange = { txt -> portDraft = txt.filter { it.isDigit() } },
                    label = { Text("端口 (1024 - 65535)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = portDraft.toIntOrNull()?.coerceIn(1024, 65535) ?: 8765
                        onSetPort(parsed)
                        showPortDialog = false
                    }
                ) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPortDialog = false }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun AiAssistantSection(
    enabled: Boolean,
    cardColor: Color,
    onSetEnabled: (Boolean) -> Unit
) {
    Surface(
        color = cardColor,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = MaterialTheme.shapes.medium
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "内置 AI 功能",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (enabled) "已启用 · 底部栏已显示 AI 图标" else "已关闭 · 开启后可在底部进入 AI 对话与自定义 API",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Switch(
                checked = enabled,
                onCheckedChange = onSetEnabled,
                modifier = Modifier.testTag("ai_assistant_switch")
            )
        }
    }
}

@Composable
private fun BackupRestoreSection(
    cardColor: Color,
    onExportBackup: ((Result<String>) -> Unit) -> Unit,
    onImportBackup: (String, (Boolean, String) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var pendingExportJson by remember { mutableStateOf<String?>(null) }
    var pendingImportConfirm by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showPasteDialog by remember { mutableStateOf(false) }
    var pasteDraft by remember { mutableStateOf("") }
    var pasteError by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = pendingExportJson
        pendingExportJson = null
        if (uri == null || json == null) return@rememberLauncherForActivityResult
        val ok = try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                true
            } ?: false
        } catch (_: Exception) {
            false
        }
        statusMessage = if (ok) {
            true to "全部配置备份已保存到文件"
        } else {
            false to "保存备份文件失败"
        }
    }

    fun prepareImportPreview(rawJson: String, onInvalid: (String) -> Unit): Boolean {
        val parsed = AppBackupCodec.decode(rawJson)
        return parsed.fold(
            onSuccess = { data ->
                val summary = "包含：快捷键 ${data.shortcuts.size} 个、脚本 ${data.scripts.size} 个、自定义键位 ${data.customPads.size} 个、AI 接口 ${data.aiApiProfiles.size} 个、对话记录 ${data.aiChatMessages.size} 条，以及全部应用偏好设置。"
                pendingImportConfirm = rawJson to summary
                true
            },
            onFailure = { err ->
                onInvalid(err.message ?: "无法识别的备份文件")
                false
            }
        )
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val raw = try {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        } catch (_: Exception) {
            ""
        }
        if (raw.isBlank()) {
            statusMessage = false to "无法读取所选文件内容"
        } else {
            prepareImportPreview(raw) { msg ->
                statusMessage = false to msg
            }
        }
    }

    Surface(
        color = cardColor,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Save,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "全部配置备份与恢复",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "完整导出或导入设置、快捷键、脚本、自定义键位与 AI 接口配置",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        onExportBackup { result ->
                            result.fold(
                                onSuccess = { json ->
                                    pendingExportJson = json
                                    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                                    createBackupLauncher.launch("bluedeck_backup_$stamp.json")
                                },
                                onFailure = { err ->
                                    statusMessage = false to (err.message ?: "导出失败")
                                }
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_export_backup_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("导出全部配置")
                }

                OutlinedButton(
                    onClick = {
                        openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_import_backup_button")
                ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("导入恢复配置")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(
                    onClick = {
                        onExportBackup { result ->
                            result.fold(
                                onSuccess = { json ->
                                    clipboard.setText(AnnotatedString(json))
                                    statusMessage = true to "已复制全部配置 JSON 到剪贴板"
                                },
                                onFailure = { err ->
                                    statusMessage = false to (err.message ?: "导出失败")
                                }
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_copy_backup_button")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("复制备份 JSON", style = MaterialTheme.typography.labelMedium)
                }

                TextButton(
                    onClick = {
                        pasteDraft = ""
                        pasteError = null
                        showPasteDialog = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_paste_backup_button")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("粘贴 JSON 恢复", style = MaterialTheme.typography.labelMedium)
                }
            }

            statusMessage?.let { (ok, msg) ->
                Surface(
                    color = if (ok) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                    },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (ok) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }

    if (showPasteDialog) {
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            title = { Text("粘贴配置备份 JSON") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = {
                                pasteDraft = clipboard.getText()?.text.orEmpty()
                                pasteError = null
                            }
                        ) {
                            Text("读取剪贴板")
                        }
                    }
                    OutlinedTextField(
                        value = pasteDraft,
                        onValueChange = {
                            pasteDraft = it
                            pasteError = null
                        },
                        label = { Text("备份 JSON 内容") },
                        minLines = 5,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_paste_backup_input")
                    )
                    pasteError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasteDialog = false }) {
                    Text("取消")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pasteError = null
                        val valid = prepareImportPreview(pasteDraft) { errMsg ->
                            pasteError = errMsg
                        }
                        if (valid) {
                            showPasteDialog = false
                        }
                    },
                    enabled = pasteDraft.isNotBlank()
                ) {
                    Text("解析备份")
                }
            }
        )
    }

    val confirmTarget = pendingImportConfirm
    if (confirmTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingImportConfirm = null },
            title = { Text("确认覆盖恢复全部配置？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = confirmTarget.second,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "注意：恢复将替换当前保存的设置、快捷键、脚本、自定义键位和 AI 配置。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportConfirm = null }) {
                    Text("取消")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val raw = confirmTarget.first
                        pendingImportConfirm = null
                        onImportBackup(raw) { ok, msg ->
                            statusMessage = ok to msg
                        }
                    },
                    modifier = Modifier.testTag("settings_confirm_restore_button")
                ) {
                    Text("确认恢复")
                }
            }
        )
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
