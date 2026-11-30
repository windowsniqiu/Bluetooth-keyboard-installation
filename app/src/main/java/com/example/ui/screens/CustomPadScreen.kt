package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CustomPadCodec
import com.example.data.CustomPadEntity
import com.example.data.CustomPadLaunchMode
import com.example.data.PadColorTag
import com.example.data.PadControlShape
import com.example.data.PadControlSpec
import com.example.data.PadOrientation
import com.example.data.TouchpadSettings
import com.example.ui.overlay.CustomPadOverlayService
import kotlinx.coroutines.launch

@Composable
fun CustomPadScreen(
    pads: List<CustomPadEntity>,
    selectedPadId: Long,
    hasCustomBackground: Boolean = false,
    launchMode: CustomPadLaunchMode = CustomPadLaunchMode.ASK,
    touchpadSettings: TouchpadSettings = TouchpadSettings(),
    onSetLaunchMode: (CustomPadLaunchMode) -> Unit = {},
    onSelectPad: (Long) -> Unit,
    onOpenEditor: (CustomPadEntity) -> Unit,
    onLaunchPad: (CustomPadEntity) -> Unit,
    onImportPads: (List<CustomPadEntity>) -> Unit,
    onDeletePad: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val activePad = remember(pads, selectedPadId) {
        pads.firstOrNull { it.id == selectedPadId } ?: pads.firstOrNull()
    }

    var deleteCandidate by remember { mutableStateOf<CustomPadEntity?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importJsonDraft by remember { mutableStateOf("") }
    var exportPreviewTitle by remember { mutableStateOf<String?>(null) }
    var exportPreviewJson by remember { mutableStateOf("") }
    var exportDefaultFileName by remember { mutableStateOf("bluedeck_pads.json") }
    var launchChoicePad by remember { mutableStateOf<CustomPadEntity?>(null) }
    var rememberChoiceChecked by remember { mutableStateOf(false) }
    var pendingFloatingPad by remember { mutableStateOf<CustomPadEntity?>(null) }

    val overlaySettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val target = pendingFloatingPad
        pendingFloatingPad = null
        if (target != null) {
            if (Settings.canDrawOverlays(context)) {
                CustomPadOverlayService.start(context, target, touchpadSettings)
                scope.launch {
                    snackbarHostState.showSnackbar("已启动小窗键位「${target.name}」")
                }
            } else {
                scope.launch {
                    snackbarHostState.showSnackbar("未授予悬浮窗权限，无法以小窗模式启动")
                }
            }
        }
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val ok = try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(exportPreviewJson.toByteArray(Charsets.UTF_8))
                }
                true
            } catch (_: Exception) {
                false
            }
            scope.launch {
                snackbarHostState.showSnackbar(if (ok) "键位预设导出成功" else "导出文件失败")
            }
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val imported = try {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                CustomPadCodec.decodePads(raw)
            } catch (_: Exception) {
                emptyList()
            }
            if (imported.isNotEmpty()) {
                onImportPads(imported)
                showImportDialog = false
            }
            scope.launch {
                snackbarHostState.showSnackbar(
                    if (imported.isNotEmpty()) "成功导入 ${imported.size} 套键位预设"
                    else "未能识别键位文件格式"
                )
            }
        }
    }

    fun openExportDialog(title: String, fileName: String, json: String) {
        exportPreviewTitle = title
        exportDefaultFileName = fileName
        exportPreviewJson = json
    }

    val cardColor = if (hasCustomBackground) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    fun launchNormalMode(pad: CustomPadEntity) {
        CustomPadOverlayService.stop(context)
        onLaunchPad(pad)
    }

    fun launchFloatingMode(pad: CustomPadEntity) {
        if (Settings.canDrawOverlays(context)) {
            CustomPadOverlayService.start(context, pad, touchpadSettings)
            scope.launch {
                snackbarHostState.showSnackbar("已启动小窗键位「${pad.name}」")
            }
        } else {
            pendingFloatingPad = pad
        }
    }

    fun handleLaunchClick() {
        val pad = activePad ?: return
        when (launchMode) {
            CustomPadLaunchMode.NORMAL -> launchNormalMode(pad)
            CustomPadLaunchMode.FLOATING -> launchFloatingMode(pad)
            CustomPadLaunchMode.ASK -> {
                rememberChoiceChecked = false
                launchChoicePad = pad
            }
        }
    }

    fun openNewPadEditor() {
        onOpenEditor(
            CustomPadEntity(
                name = "游戏键位 ${pads.size + 1}",
                orientationMode = PadOrientation.LANDSCAPE.raw,
                controlsJson = "[]"
            )
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        val isWide = maxWidth >= 600.dp

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .width(240.dp)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PadActionPanel(
                        selectedPad = activePad,
                        launchMode = launchMode,
                        cardColor = cardColor,
                        onLaunch = ::handleLaunchClick,
                        onCustomize = {
                            if (activePad != null) {
                                onOpenEditor(activePad)
                            } else {
                                openNewPadEditor()
                            }
                        }
                    )
                }

                PadPresetTableCard(
                    pads = pads,
                    selectedId = activePad?.id ?: 0L,
                    cardColor = cardColor,
                    onSelect = onSelectPad,
                    onNewPad = ::openNewPadEditor,
                    onImportPads = {
                        importJsonDraft = ""
                        showImportDialog = true
                    },
                    onExportAllPads = {
                        openExportDialog(
                            title = "导出全部键位 (${pads.size})",
                            fileName = "bluedeck_pads_${pads.size}.json",
                            json = CustomPadCodec.encodePadList(pads)
                        )
                    },
                    onExportPad = { pad ->
                        val safeName = pad.name.replace(Regex("[^a-zA-Z0-9_\\-\\u4e00-\\u9fa5]"), "_").ifBlank { "pad" }
                        openExportDialog(
                            title = "导出键位「${pad.name}」",
                            fileName = "bluedeck_pad_${safeName}.json",
                            json = CustomPadCodec.encodeSinglePad(pad)
                        )
                    },
                    onEdit = onOpenEditor,
                    onRequestDelete = { deleteCandidate = it },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PadActionPanel(
                    selectedPad = activePad,
                    launchMode = launchMode,
                    cardColor = cardColor,
                    onLaunch = ::handleLaunchClick,
                    onCustomize = {
                        if (activePad != null) {
                            onOpenEditor(activePad)
                        } else {
                            openNewPadEditor()
                        }
                    }
                )

                PadPresetTableCard(
                    pads = pads,
                    selectedId = activePad?.id ?: 0L,
                    cardColor = cardColor,
                    onSelect = onSelectPad,
                    onNewPad = ::openNewPadEditor,
                    onImportPads = {
                        importJsonDraft = ""
                        showImportDialog = true
                    },
                    onExportAllPads = {
                        openExportDialog(
                            title = "导出全部键位 (${pads.size})",
                            fileName = "bluedeck_pads_${pads.size}.json",
                            json = CustomPadCodec.encodePadList(pads)
                        )
                    },
                    onExportPad = { pad ->
                        val safeName = pad.name.replace(Regex("[^a-zA-Z0-9_\\-\\u4e00-\\u9fa5]"), "_").ifBlank { "pad" }
                        openExportDialog(
                            title = "导出键位「${pad.name}」",
                            fileName = "bluedeck_pad_${safeName}.json",
                            json = CustomPadCodec.encodeSinglePad(pad)
                        )
                    },
                    onEdit = onOpenEditor,
                    onRequestDelete = { deleteCandidate = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    deleteCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("删除预设键位") },
            text = { Text("确定删除「${target.name}」吗？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePad(target.id)
                        deleteCandidate = null
                    }
                ) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("取消")
                }
            }
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("导入自定义键位") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { openDocumentLauncher.launch(arrayOf("application/json", "text/*")) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_pad_import_file_button")
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("从文件导入", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                val pasted = clipboard.getText()?.text.orEmpty()
                                if (pasted.isNotBlank()) {
                                    importJsonDraft = pasted
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("粘贴剪贴板", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    OutlinedTextField(
                        value = importJsonDraft,
                        onValueChange = { importJsonDraft = it },
                        label = { Text("或直接粘贴键位 JSON") },
                        minLines = 4,
                        maxLines = 7,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_pad_import_json_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val imported = CustomPadCodec.decodePads(importJsonDraft)
                        if (imported.isNotEmpty()) {
                            onImportPads(imported)
                            showImportDialog = false
                            scope.launch {
                                snackbarHostState.showSnackbar("成功导入 ${imported.size} 套键位预设")
                            }
                        } else {
                            scope.launch {
                                snackbarHostState.showSnackbar("JSON 格式无效，请检查内容")
                            }
                        }
                    },
                    enabled = importJsonDraft.isNotBlank(),
                    modifier = Modifier.testTag("custom_pad_import_confirm_button")
                ) {
                    Text("确认导入")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    exportPreviewTitle?.let { title ->
        AlertDialog(
            onDismissRequest = { exportPreviewTitle = null },
            title = { Text(title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                    ) {
                        Text(
                            text = exportPreviewJson,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(10.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(exportPreviewJson))
                                scope.launch {
                                    snackbarHostState.showSnackbar("已复制键位 JSON")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("复制", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, title)
                                    putExtra(Intent.EXTRA_TEXT, exportPreviewJson)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, title))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("分享", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        createDocumentLauncher.launch(exportDefaultFileName)
                    },
                    modifier = Modifier.testTag("custom_pad_export_save_file_button")
                ) {
                    Text("保存文件")
                }
            },
            dismissButton = {
                TextButton(onClick = { exportPreviewTitle = null }) {
                    Text("关闭")
                }
            }
        )
    }

    launchChoicePad?.let { pad ->
        val hasOverlayPerm = Settings.canDrawOverlays(context)
        AlertDialog(
            onDismissRequest = { launchChoicePad = null },
            title = { Text("选择启动模式") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "请选择「${pad.name}」的启动方式：",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            if (rememberChoiceChecked) {
                                onSetLaunchMode(CustomPadLaunchMode.NORMAL)
                            }
                            launchChoicePad = null
                            launchNormalMode(pad)
                        },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("launch_mode_normal_button")
                    ) {
                        Icon(Icons.Filled.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("正常模式（全屏）")
                    }
                    FilledTonalButton(
                        onClick = {
                            if (rememberChoiceChecked) {
                                onSetLaunchMode(CustomPadLaunchMode.FLOATING)
                            }
                            launchChoicePad = null
                            launchFloatingMode(pad)
                        },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("launch_mode_floating_button")
                    ) {
                        Icon(Icons.Filled.PictureInPictureAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (hasOverlayPerm) "小窗模式（悬浮窗）" else "小窗模式（需授予悬浮窗权限）"
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { rememberChoiceChecked = !rememberChoiceChecked }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = rememberChoiceChecked,
                            onCheckedChange = { rememberChoiceChecked = it }
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "设为默认启动方式（可在设置更改）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { launchChoicePad = null }) {
                    Text("取消")
                }
            }
        )
    }

    pendingFloatingPad?.let { pad ->
        AlertDialog(
            onDismissRequest = { pendingFloatingPad = null },
            title = { Text("需要悬浮窗权限") },
            text = {
                Text(
                    "小窗模式需要将自定义键位悬浮在其他应用上方，请在系统设置中允许本应用“显示在其他应用上层”。"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        overlaySettingsLauncher.launch(intent)
                    },
                    modifier = Modifier.testTag("overlay_permission_grant_button")
                ) {
                    Text("去开启权限")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            pendingFloatingPad = null
                            launchNormalMode(pad)
                        }
                    ) {
                        Text("改用正常模式")
                    }
                    TextButton(onClick = { pendingFloatingPad = null }) {
                        Text("取消")
                    }
                }
            }
        )
    }
}

@Composable
private fun PadActionPanel(
    selectedPad: CustomPadEntity?,
    launchMode: CustomPadLaunchMode,
    cardColor: Color,
    onLaunch: () -> Unit,
    onCustomize: () -> Unit
) {
    Surface(
        color = cardColor,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "当前预设 · ${launchMode.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = selectedPad?.name ?: "未选择",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selectedPad != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onLaunch,
                    enabled = selectedPad != null,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("custom_pad_launch_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("启动")
                }

                FilledTonalButton(
                    onClick = onCustomize,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("custom_pad_customize_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("自定义按键")
                }
            }
        }
    }
}

@Composable
private fun PadPresetTableCard(
    pads: List<CustomPadEntity>,
    selectedId: Long,
    cardColor: Color,
    onSelect: (Long) -> Unit,
    onNewPad: () -> Unit,
    onImportPads: () -> Unit,
    onExportAllPads: () -> Unit,
    onExportPad: (CustomPadEntity) -> Unit,
    onEdit: (CustomPadEntity) -> Unit,
    onRequestDelete: (CustomPadEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = cardColor,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "预设键位表 (${pads.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onImportPads,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .testTag("custom_pad_import_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.UploadFile,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text("导入", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = onExportAllPads,
                        enabled = pads.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .testTag("custom_pad_export_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text("导出", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = onNewPad,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .testTag("custom_pad_new_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text("新建", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "预设名称",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1.2f)
                )
                Text(
                    text = "布局",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.8f)
                )
                Text(
                    text = "操作",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(108.dp)
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (pads.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SportsEsports,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "暂无自定义键位预设",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(pads, key = { it.id }) { pad ->
                        val isSelected = pad.id == selectedId
                        val controlCount = remember(pad.controlsJson) {
                            CustomPadCodec.decodeControls(pad.controlsJson).size
                        }
                        val orientationLabel = PadOrientation.fromRaw(pad.orientationMode).label

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                                    else Color.Transparent
                                )
                                .clickable { onSelect(pad.id) }
                                .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                                .testTag("custom_pad_row_${pad.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1.2f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                    contentDescription = if (isSelected) "已选中" else "选择",
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = pad.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Text(
                                text = "$orientationLabel · ${controlCount}键",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(0.8f)
                            )

                            Row(
                                modifier = Modifier.width(108.dp),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { onExportPad(pad) },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("custom_pad_export_${pad.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Download,
                                        contentDescription = "导出",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onEdit(pad) },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("custom_pad_edit_${pad.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = "编辑",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onRequestDelete(pad) },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("custom_pad_delete_${pad.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "删除",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    }
                }
            }
        }
    }
}

@Composable
internal fun padAccentColor(tag: PadColorTag): Color {
    return when (tag) {
        PadColorTag.PRIMARY -> MaterialTheme.colorScheme.primary
        PadColorTag.CYAN -> Color(0xFF0284C7)
        PadColorTag.EMERALD -> Color(0xFF059669)
        PadColorTag.AMBER -> Color(0xFFD97706)
        PadColorTag.CRIMSON -> Color(0xFFDC2626)
        PadColorTag.VIOLET -> Color(0xFF7C3AED)
        PadColorTag.SLATE -> Color(0xFF475569)
    }
}

internal fun padControlShape(control: PadControlSpec): Shape {
    return when (control.shape) {
        PadControlShape.CIRCLE -> CircleShape
        PadControlShape.ROUNDED_RECT -> RoundedCornerShape(12.dp)
        PadControlShape.PILL -> RoundedCornerShape(50)
    }
}
