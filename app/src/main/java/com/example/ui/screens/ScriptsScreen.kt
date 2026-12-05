package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MacroScriptEntity
import com.example.data.MacroScriptWithSteps
import com.example.data.MacroStepEntity
import com.example.data.MacroStepType
import com.example.data.ScriptCodec
import com.example.hid.HidKeyCodes
import com.example.hid.KeyCategory
import com.example.ui.util.rememberHapticController
import com.example.viewmodel.MacroExecutionState
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun ScriptsScreen(
    scripts: List<MacroScriptWithSteps>,
    executionState: MacroExecutionState,
    hapticEnabled: Boolean = true,
    onRunScript: (MacroScriptWithSteps, Int) -> Unit,
    onPauseScript: () -> Unit = {},
    onResumeScript: () -> Unit = {},
    onJumpToStep: (Int, Boolean) -> Unit = { _, _ -> },
    onToggleStepPauseBefore: (Long, Boolean) -> Unit = { _, _ -> },
    onStopScript: () -> Unit,
    onSaveScript: (MacroScriptEntity, List<MacroStepEntity>) -> Unit,
    onUpdateScriptSpeed: (scriptId: Long, speed: Float, persist: Boolean) -> Unit = { _, _, _ -> },
    onDuplicateScript: (MacroScriptWithSteps) -> Unit,
    onDeleteScript: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptics = rememberHapticController(hapticEnabled)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val gridState = rememberLazyGridState()

    var editingTarget by remember { mutableStateOf<MacroScriptWithSteps?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }
    var exportPreviewTitle by remember { mutableStateOf<String?>(null) }
    var exportPreviewJson by remember { mutableStateOf("") }
    var exportDefaultFileName by remember { mutableStateOf("bluedeck_scripts.json") }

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
                snackbarHostState.showSnackbar(if (ok) "脚本导出成功" else "导出文件失败")
            }
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val imported = try {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                ScriptCodec.decodeScripts(raw)
            } catch (_: Exception) {
                emptyList()
            }
            imported.forEach { (script, steps) ->
                onSaveScript(script, steps)
            }
            scope.launch {
                snackbarHostState.showSnackbar(
                    if (imported.isNotEmpty()) "成功导入 ${imported.size} 个脚本"
                    else "未能识别脚本文件格式"
                )
            }
        }
    }

    LaunchedEffect(executionState.isRunning, executionState.scriptId) {
        if (executionState.isRunning) {
            val idx = scripts.indexOfFirst { it.script.id == executionState.scriptId }
            if (idx >= 0) {
                gridState.animateScrollToItem(idx)
            }
        }
    }

    fun openExportDialog(title: String, fileName: String, json: String) {
        exportPreviewTitle = title
        exportDefaultFileName = fileName
        exportPreviewJson = json
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    isCreatingNew = true
                    editingTarget = MacroScriptWithSteps(
                        script = MacroScriptEntity(
                            name = "",
                            description = "",
                            repeatCount = 1,
                            defaultStepDelayMs = 120
                        ),
                        steps = emptyList()
                    )
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_script_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "新建脚本")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { openDocumentLauncher.launch(arrayOf("application/json", "text/*")) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .testTag("import_scripts_button")
                ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("导入脚本", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = {
                        openExportDialog(
                            title = "导出全部脚本 (${scripts.size})",
                            fileName = "bluedeck_scripts_${scripts.size}.json",
                            json = ScriptCodec.encodeList(scripts)
                        )
                    },
                    enabled = scripts.isNotEmpty(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .testTag("export_all_scripts_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("导出全部", style = MaterialTheme.typography.labelMedium)
                }
            }
            AnimatedVisibility(visible = executionState.isRunning) {
                val accentColor = if (executionState.isPaused) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.primary
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, accentColor, MaterialTheme.shapes.medium)
                        .testTag("macro_running_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                val loopText = if (executionState.totalLoops == 0) {
                                    "第 ${executionState.currentLoop} 轮"
                                } else {
                                    "${executionState.currentLoop}/${executionState.totalLoops} 轮"
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${executionState.scriptName} · $loopText",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Surface(
                                        color = if (executionState.isPaused) {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.primaryContainer
                                        },
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = if (executionState.isPaused) "已暂停" else "运行中",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (executionState.isPaused) {
                                                MaterialTheme.colorScheme.onTertiaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            },
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "步骤 ${executionState.currentStepIndex + 1}/${executionState.totalSteps}: ${executionState.currentStepLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (executionState.isPaused) {
                                    Button(
                                        onClick = onResumeScript,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 42.dp)
                                            .testTag("resume_macro_banner_button")
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text("继续")
                                    }
                                } else {
                                    FilledTonalButton(
                                        onClick = onPauseScript,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 42.dp)
                                            .testTag("pause_macro_banner_button")
                                    ) {
                                        Icon(Icons.Filled.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text("暂停")
                                    }
                                }
                                Button(
                                    onClick = onStopScript,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 42.dp)
                                        .testTag("stop_macro_banner_button")
                                ) {
                                    Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("停止")
                                }
                            }
                        }

                        val progress = if (executionState.totalSteps > 0) {
                            (executionState.currentStepIndex + 1).toFloat() / executionState.totalSteps.toFloat()
                        } else 0f
                        LinearProgressIndicator(
                            progress = { progress },
                            color = accentColor,
                            modifier = Modifier.fillMaxWidth().height(4.dp)
                        )
                        if (executionState.isPaused) {
                            Text(
                                text = "已暂停于当前位置 · 可点击“继续”接着执行，或点击下方任意步骤切换执行位置",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }

            if (scripts.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Terminal,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(40.dp)
                        )
                        Text("暂无自动按键脚本", style = MaterialTheme.typography.titleMedium)
                    }
                }
            } else {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = 310.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp)
                ) {
                    items(scripts, key = { it.script.id }) { item ->
                        val isThisRunning = executionState.isRunning && executionState.scriptId == item.script.id
                        val isThisPaused = isThisRunning && executionState.isPaused
                        MacroScriptCard(
                            item = item,
                            isRunning = isThisRunning,
                            isPaused = isThisPaused,
                            activeStepIndex = if (isThisRunning) executionState.currentStepIndex else -1,
                            onRun = { onRunScript(item, 0) },
                            onRunFromStep = { stepIdx -> onRunScript(item, stepIdx) },
                            onPause = onPauseScript,
                            onResume = onResumeScript,
                            onJumpToStep = onJumpToStep,
                            onToggleStepPauseBefore = onToggleStepPauseBefore,
                            onStop = onStopScript,
                            onEdit = {
                                isCreatingNew = false
                                editingTarget = item
                            },
                            onSpeedChange = { newSpeed, persist ->
                                onUpdateScriptSpeed(item.script.id, newSpeed, persist)
                            },
                            onStepHaptic = { haptics.tap() },
                            onResetHaptic = { haptics.longPress() },
                            onDuplicate = { onDuplicateScript(item) },
                            onExport = {
                                val safeName = item.script.name.replace(Regex("[^a-zA-Z0-9\\u4e00-\\u9fa5_-]"), "_")
                                openExportDialog(
                                    title = "导出脚本：${item.script.name}",
                                    fileName = "${safeName.ifBlank { "script" }}.json",
                                    json = ScriptCodec.encodeSingle(item)
                                )
                            },
                            onDelete = { onDeleteScript(item.script.id) }
                        )
                    }
                }
            }
        }
    }

    editingTarget?.let { target ->
        ScriptEditorSheet(
            initial = target,
            isNew = isCreatingNew,
            onDismiss = { editingTarget = null },
            onSave = { script, steps ->
                onSaveScript(script, steps)
                editingTarget = null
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
                                    snackbarHostState.showSnackbar("已复制脚本 JSON")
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
                    modifier = Modifier.testTag("export_save_file_button")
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MacroScriptCard(
    item: MacroScriptWithSteps,
    isRunning: Boolean,
    isPaused: Boolean,
    activeStepIndex: Int,
    onRun: () -> Unit,
    onRunFromStep: (Int) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onJumpToStep: (Int, Boolean) -> Unit,
    onToggleStepPauseBefore: (Long, Boolean) -> Unit,
    onStop: () -> Unit,
    onEdit: () -> Unit,
    onSpeedChange: (Float, Boolean) -> Unit,
    onStepHaptic: () -> Unit,
    onResetHaptic: () -> Unit,
    onDuplicate: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    val steps = item.orderedSteps
    val stepRowState = rememberLazyListState()
    var menuStepIndex by remember(item.script.id) { mutableIntStateOf(-1) }
    val loopLabel = when (item.script.repeatCount) {
        0 -> "无限循环"
        1 -> "单次"
        else -> "${item.script.repeatCount}次"
    }

    LaunchedEffect(isRunning, activeStepIndex) {
        if (isRunning && activeStepIndex in steps.indices) {
            stepRowState.animateScrollToItem(index = activeStepIndex, scrollOffset = -80)
        }
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isRunning) 1.5.dp else 1.dp,
                color = when {
                    isRunning && isPaused -> MaterialTheme.colorScheme.tertiary
                    isRunning -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.outlineVariant
                },
                shape = MaterialTheme.shapes.medium
            )
            .testTag("script_card_${item.script.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.script.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 6.dp)
                            )
                            Text(
                                text = "$loopLabel · ${steps.size} 步",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (item.script.description.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.script.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (steps.isNotEmpty()) {
                        LazyRow(
                            state = stepRowState,
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            itemsIndexed(steps) { idx, step ->
                                val isStepActive = isRunning && idx == activeStepIndex
                                val isStepPaused = isStepActive && isPaused
                                Box {
                                    Surface(
                                        onClick = { menuStepIndex = idx },
                                        color = when {
                                            isStepPaused -> MaterialTheme.colorScheme.tertiaryContainer
                                            isStepActive -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        shape = RoundedCornerShape(4.dp),
                                        modifier = Modifier
                                            .border(
                                                width = if (isStepActive || step.pauseBefore) 1.5.dp else 1.dp,
                                                color = when {
                                                    isStepPaused -> MaterialTheme.colorScheme.tertiary
                                                    isStepActive -> MaterialTheme.colorScheme.primary
                                                    step.pauseBefore -> MaterialTheme.colorScheme.tertiary
                                                    else -> MaterialTheme.colorScheme.outlineVariant
                                                },
                                                shape = RoundedCornerShape(4.dp)
                                            )
                                            .testTag("script_${item.script.id}_step_$idx")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                        ) {
                                            if (isStepPaused || step.pauseBefore) {
                                                Icon(
                                                    imageVector = if (isStepPaused) Icons.Filled.Pause else Icons.Filled.PauseCircle,
                                                    contentDescription = "暂停点",
                                                    tint = when {
                                                        isStepPaused -> MaterialTheme.colorScheme.onTertiaryContainer
                                                        isStepActive -> MaterialTheme.colorScheme.onPrimary
                                                        else -> MaterialTheme.colorScheme.tertiary
                                                    },
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                            Text(
                                                text = "${idx + 1}. ${step.label}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (isStepActive || step.pauseBefore) FontWeight.Bold else FontWeight.Normal,
                                                color = when {
                                                    isStepPaused -> MaterialTheme.colorScheme.onTertiaryContainer
                                                    isStepActive -> MaterialTheme.colorScheme.onPrimary
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = menuStepIndex == idx,
                                        onDismissRequest = { menuStepIndex = -1 }
                                    ) {
                                        if (isRunning) {
                                            DropdownMenuItem(
                                                text = { Text("跳至第 ${idx + 1} 步并开始") },
                                                leadingIcon = { Icon(Icons.Filled.PlayArrow, contentDescription = null) },
                                                onClick = {
                                                    menuStepIndex = -1
                                                    onJumpToStep(idx, true)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("停在第 ${idx + 1} 步（暂停）") },
                                                leadingIcon = { Icon(Icons.Filled.Pause, contentDescription = null) },
                                                onClick = {
                                                    menuStepIndex = -1
                                                    onJumpToStep(idx, false)
                                                }
                                            )
                                        } else {
                                            DropdownMenuItem(
                                                text = { Text("从第 ${idx + 1} 步开始运行") },
                                                leadingIcon = { Icon(Icons.Filled.PlayArrow, contentDescription = null) },
                                                onClick = {
                                                    menuStepIndex = -1
                                                    onRunFromStep(idx)
                                                }
                                            )
                                        }
                                        if (step.id > 0L) {
                                            DropdownMenuItem(
                                                text = {
                                                    Text(if (step.pauseBefore) "取消在此步自动暂停" else "运行到此步时自动暂停")
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        if (step.pauseBefore) Icons.Filled.PauseCircle else Icons.Filled.PauseCircleOutline,
                                                        contentDescription = null
                                                    )
                                                },
                                                onClick = {
                                                    menuStepIndex = -1
                                                    onToggleStepPauseBefore(step.id, !step.pauseBefore)
                                                }
                                            )
                                        }
                                    }
                                }
                                if (idx < steps.lastIndex) {
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "→",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                ScriptSpeedRotaryKnob(
                    speed = item.script.speedMultiplier,
                    onSpeedChange = onSpeedChange,
                    onStepTick = onStepHaptic,
                    onResetTick = onResetHaptic,
                    modifier = Modifier.testTag("script_speed_knob_${item.script.id}")
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("edit_script_${item.script.id}")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "编辑脚本", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(
                        onClick = onDuplicate,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("duplicate_script_${item.script.id}")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "复制脚本", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(
                        onClick = onExport,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("export_script_${item.script.id}")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = "导出脚本", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("delete_script_${item.script.id}")
                    ) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "删除脚本",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (isRunning) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isPaused) {
                            Button(
                                onClick = onResume,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 42.dp)
                                    .testTag("resume_script_${item.script.id}")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("继续")
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onPause,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 42.dp)
                                    .testTag("pause_script_${item.script.id}")
                            ) {
                                Icon(Icons.Filled.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("暂停")
                            }
                        }
                        Button(
                            onClick = onStop,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 42.dp)
                                .testTag("stop_script_${item.script.id}")
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("停止")
                        }
                    }
                } else {
                    Button(
                        onClick = onRun,
                        enabled = steps.isNotEmpty(),
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .testTag("run_script_${item.script.id}")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("运行")
                    }
                }
            }
        }
    }
}

@Composable
private fun ScriptSpeedRotaryKnob(
    speed: Float,
    onSpeedChange: (Float, Boolean) -> Unit,
    onStepTick: () -> Unit,
    onResetTick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var displaySpeed by remember { mutableFloatStateOf(speed.coerceIn(0.2f, 5.0f)) }
    var isDragging by remember { mutableStateOf(false) }
    var dialPhaseDeg by remember { mutableFloatStateOf(((speed - 0.2f) / 4.8f).coerceIn(0f, 1f) * 270f) }
    var lastTapMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(speed, isDragging) {
        if (!isDragging) {
            val normalized = ((speed.coerceIn(0.2f, 5.0f) * 10f).roundToInt()) / 10f
            displaySpeed = normalized
            dialPhaseDeg = ((normalized - 0.2f) / 4.8f).coerceIn(0f, 1f) * 270f
        }
    }

    val latestOnSpeedChange by rememberUpdatedState(onSpeedChange)
    val latestOnStepTick by rememberUpdatedState(onStepTick)
    val latestOnResetTick by rememberUpdatedState(onResetTick)

    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    val knobSurfaceColor = MaterialTheme.colorScheme.surfaceVariant
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant

    val formattedSpeed = remember(displaySpeed) {
        String.format(Locale.US, "%.1fX", displaySpeed)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(68.dp)
            .clip(CircleShape)
            .semantics { contentDescription = "脚本倍速旋钮 $formattedSpeed" }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isDragging = true
                    val center = Offset(size.width / 2f, size.height / 2f)
                    var prevAngle = atan2(
                        (down.position.y - center.y).toDouble(),
                        (down.position.x - center.x).toDouble()
                    )
                    var rawSpeed = displaySpeed
                    var lastEmitted = ((rawSpeed * 10f).roundToInt()) / 10f
                    var totalDragPx = 0f
                    var prevPos = down.position

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                        if (change == null || !change.pressed) {
                            change?.consume()
                            break
                        }
                        val pos = change.position
                        totalDragPx += hypot(pos.x - prevPos.x, pos.y - prevPos.y)
                        prevPos = pos

                        val distFromCenter = hypot(pos.x - center.x, pos.y - center.y)
                        val currAngle = atan2(
                            (pos.y - center.y).toDouble(),
                            (pos.x - center.x).toDouble()
                        )
                        if (distFromCenter >= 8f) {
                            var delta = currAngle - prevAngle
                            while (delta > PI) delta -= 2.0 * PI
                            while (delta < -PI) delta += 2.0 * PI

                            val speedDelta = (delta / (2.0 * PI) * 2.4).toFloat()
                            rawSpeed = (rawSpeed + speedDelta).coerceIn(0.2f, 5.0f)
                            dialPhaseDeg += Math.toDegrees(delta).toFloat()

                            val quantized = ((rawSpeed * 10f).roundToInt()).coerceIn(2, 50) / 10f
                            if (quantized != lastEmitted) {
                                lastEmitted = quantized
                                displaySpeed = quantized
                                latestOnStepTick()
                                latestOnSpeedChange(quantized, false)
                            }
                        }
                        prevAngle = currAngle
                        change.consume()
                    }

                    isDragging = false
                    if (totalDragPx < 10f) {
                        val now = System.currentTimeMillis()
                        if (now - lastTapMs <= 340L) {
                            lastTapMs = 0L
                            displaySpeed = 1.0f
                            dialPhaseDeg = ((1.0f - 0.2f) / 4.8f) * 270f
                            latestOnResetTick()
                            latestOnSpeedChange(1.0f, true)
                        } else {
                            lastTapMs = now
                            latestOnSpeedChange(displaySpeed, true)
                        }
                    } else {
                        latestOnSpeedChange(displaySpeed, true)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 4.dp.toPx()
            val inset = strokePx / 2f + 2.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            drawCircle(
                color = knobSurfaceColor,
                radius = size.minDimension / 2f - 5.dp.toPx()
            )

            drawArc(
                color = trackColor,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            val progress = ((displaySpeed - 0.2f) / 4.8f).coerceIn(0f, 1f)
            drawArc(
                color = primaryColor,
                startAngle = 135f,
                sweepAngle = 270f * progress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            val rad = Math.toRadians((135f + dialPhaseDeg).toDouble())
            val markerRadius = size.minDimension / 2f - 10.dp.toPx()
            val markerCenter = Offset(
                x = size.width / 2f + (cos(rad) * markerRadius).toFloat(),
                y = size.height / 2f + (sin(rad) * markerRadius).toFloat()
            )
            drawCircle(
                color = if (displaySpeed != 1.0f || isDragging) primaryColor else onSurfaceVariantColor,
                radius = 3.dp.toPx(),
                center = markerCenter
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = formattedSpeed,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                ),
                color = if (displaySpeed != 1.0f) primaryColor else onSurfaceColor
            )
            Text(
                text = "倍速",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = onSurfaceVariantColor
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScriptEditorSheet(
    initial: MacroScriptWithSteps,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (MacroScriptEntity, List<MacroStepEntity>) -> Unit
) {
    var name by remember { mutableStateOf(initial.script.name) }
    var description by remember { mutableStateOf(initial.script.description) }
    var repeatCount by remember { mutableIntStateOf(initial.script.repeatCount) }
    var defaultDelayMs by remember { mutableIntStateOf(initial.script.defaultStepDelayMs) }

    val steps = remember {
        mutableStateListOf<MacroStepEntity>().apply {
            addAll(initial.orderedSteps)
        }
    }

    var isRecording by remember { mutableStateOf(isNew) }
    var recordMods by remember { mutableIntStateOf(0) }
    var recordKeyCategory by remember { mutableStateOf(KeyCategory.LETTER) }
    var quickRecordText by remember { mutableStateOf("") }
    var editingStepDelayIndex by remember { mutableIntStateOf(-1) }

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
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isNew) "新建脚本" else "编辑脚本",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("脚本名称") },
                placeholder = { Text("例如：自动输入命令") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("script_name_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("说明 (可选)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("执行次数", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(1 to "1次", 2 to "2次", 3 to "3次", 5 to "5次", 10 to "10次", 0 to "循环").forEach { (cnt, lbl) ->
                    FilterChip(
                        selected = repeatCount == cnt,
                        onClick = { repeatCount = cnt },
                        label = { Text(lbl, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("默认间隔", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(50, 120, 250, 500).forEach { ms ->
                        FilterChip(
                            selected = defaultDelayMs == ms,
                            onClick = { defaultDelayMs = ms },
                            label = { Text("${ms}ms", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("按键录制", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                OutlinedButton(
                    onClick = { isRecording = !isRecording },
                    modifier = Modifier.testTag("toggle_record_deck_button")
                ) {
                    Text(if (isRecording) "收起录制" else "展开录制")
                }
            }

            AnimatedVisibility(visible = isRecording) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = quickRecordText,
                                onValueChange = { quickRecordText = it },
                                placeholder = { Text("输入文本或命令", style = MaterialTheme.typography.bodySmall) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                onClick = {
                                    if (quickRecordText.isNotEmpty()) {
                                        steps.add(
                                            MacroStepEntity(
                                                scriptId = initial.script.id,
                                                stepOrder = steps.size,
                                                stepType = MacroStepType.TEXT.raw,
                                                label = "输入 \"$quickRecordText\"",
                                                textContent = quickRecordText,
                                                delayAfterMs = defaultDelayMs,
                                                holdMs = 25
                                            )
                                        )
                                        quickRecordText = ""
                                    }
                                },
                                enabled = quickRecordText.isNotEmpty(),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("整段")
                            }
                            OutlinedButton(
                                onClick = {
                                    if (quickRecordText.isNotEmpty()) {
                                        quickRecordText.forEach { ch ->
                                            val mapping = HidKeyCodes.charToHidKey(ch)
                                            if (mapping != null) {
                                                val lbl = HidKeyCodes.formatShortcutLabel(mapping.first, mapping.second)
                                                steps.add(
                                                    MacroStepEntity(
                                                        scriptId = initial.script.id,
                                                        stepOrder = steps.size,
                                                        stepType = MacroStepType.KEY_COMBO.raw,
                                                        label = lbl,
                                                        modifierMask = mapping.first,
                                                        hidKeyCode = mapping.second,
                                                        delayAfterMs = defaultDelayMs,
                                                        holdMs = 28
                                                    )
                                                )
                                            }
                                        }
                                        quickRecordText = ""
                                    }
                                },
                                enabled = quickRecordText.isNotEmpty(),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("拆单键")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("插入延时:", style = MaterialTheme.typography.labelSmall)
                            listOf(200, 500, 1000, 2000).forEach { ms ->
                                Surface(
                                    onClick = {
                                        steps.add(
                                            MacroStepEntity(
                                                scriptId = initial.script.id,
                                                stepOrder = steps.size,
                                                stepType = MacroStepType.DELAY.raw,
                                                label = "延时 ${ms}ms",
                                                delayAfterMs = ms,
                                                holdMs = 0
                                            )
                                        )
                                    },
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
                                ) {
                                    Text(
                                        text = "+${ms}ms",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "Ctrl" to HidKeyCodes.MOD_CTRL,
                                "Shift" to HidKeyCodes.MOD_SHIFT,
                                "Alt" to HidKeyCodes.MOD_ALT,
                                "Win" to HidKeyCodes.MOD_GUI
                            ).forEach { (lbl, bit) ->
                                FilterChip(
                                    selected = (recordMods and bit) != 0,
                                    onClick = { recordMods = recordMods xor bit },
                                    label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            KeyCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = recordKeyCategory == cat,
                                    onClick = { recordKeyCategory = cat },
                                    label = { Text(cat.displayName, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        val keys = remember(recordKeyCategory) {
                            HidKeyCodes.ALL_KEYS.filter { it.category == recordKeyCategory }
                        }
                        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                keys.forEach { spec ->
                                    Surface(
                                        onClick = {
                                            if (spec.isConsumer) {
                                                steps.add(
                                                    MacroStepEntity(
                                                        scriptId = initial.script.id,
                                                        stepOrder = steps.size,
                                                        stepType = MacroStepType.MEDIA.raw,
                                                        label = spec.label,
                                                        consumerCode = spec.usageId,
                                                        delayAfterMs = defaultDelayMs,
                                                        holdMs = 35
                                                    )
                                                )
                                            } else {
                                                val lbl = HidKeyCodes.formatShortcutLabel(recordMods, spec.usageId)
                                                steps.add(
                                                    MacroStepEntity(
                                                        scriptId = initial.script.id,
                                                        stepOrder = steps.size,
                                                        stepType = MacroStepType.KEY_COMBO.raw,
                                                        label = lbl,
                                                        modifierMask = recordMods,
                                                        hidKeyCode = spec.usageId,
                                                        delayAfterMs = defaultDelayMs,
                                                        holdMs = 32
                                                    )
                                                )
                                                recordMods = 0
                                            }
                                        },
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 38.dp)
                                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = spec.shortLabel,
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
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("执行队列 (${steps.size} 步)", style = MaterialTheme.typography.titleSmall)
                if (steps.isNotEmpty()) {
                    TextButton(onClick = { steps.clear() }) {
                        Text("清空", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            if (steps.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "暂无步骤",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    steps.forEachIndexed { index, step ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "${index + 1}.",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = step.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${MacroStepType.fromRaw(step.stepType).label} · 间隔 ${step.delayAfterMs}ms${if (step.pauseBefore) " · 运行前暂停" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (step.pauseBefore) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            steps[index] = step.copy(pauseBefore = !step.pauseBefore)
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (step.pauseBefore) Icons.Filled.PauseCircle else Icons.Filled.PauseCircleOutline,
                                            contentDescription = if (step.pauseBefore) "取消运行前暂停" else "运行到此步前暂停",
                                            tint = if (step.pauseBefore) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { editingStepDelayIndex = index },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Filled.Timer, contentDescription = "修改延时", modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            if (index > 0) {
                                                val moved = steps.removeAt(index)
                                                steps.add(index - 1, moved)
                                            }
                                        },
                                        enabled = index > 0,
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Filled.ArrowUpward, contentDescription = "上移", modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            if (index < steps.lastIndex) {
                                                val moved = steps.removeAt(index)
                                                steps.add(index + 1, moved)
                                            }
                                        },
                                        enabled = index < steps.lastIndex,
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Filled.ArrowDownward, contentDescription = "下移", modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = { steps.removeAt(index) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "删除",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text("取消")
                }
                Button(
                    onClick = {
                        val finalName = name.trim().ifEmpty { "自定义脚本 (${steps.size} 步)" }
                        onSave(
                            initial.script.copy(
                                name = finalName,
                                description = description.trim(),
                                repeatCount = repeatCount,
                                defaultStepDelayMs = defaultDelayMs
                            ),
                            steps.toList()
                        )
                    },
                    enabled = steps.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("save_script_button")
                ) {
                    Text("保存")
                }
            }
        }
    }

    if (editingStepDelayIndex in steps.indices) {
        val currentStep = steps[editingStepDelayIndex]
        var delayText by remember(editingStepDelayIndex) {
            mutableStateOf(currentStep.delayAfterMs.toString())
        }
        AlertDialog(
            onDismissRequest = { editingStepDelayIndex = -1 },
            title = { Text("设置步骤延时 (${currentStep.label})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = delayText,
                        onValueChange = { txt -> delayText = txt.filter { it.isDigit() } },
                        label = { Text("执行后延时 (ms)") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(50, 150, 500, 1000).forEach { preset ->
                            FilterChip(
                                selected = delayText == preset.toString(),
                                onClick = { delayText = preset.toString() },
                                label = { Text("${preset}ms", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val ms = delayText.toIntOrNull()?.coerceIn(0, 60000) ?: currentStep.delayAfterMs
                        val updatedLabel = if (MacroStepType.fromRaw(currentStep.stepType) == MacroStepType.DELAY) {
                            "延时 ${ms}ms"
                        } else currentStep.label
                        steps[editingStepDelayIndex] = currentStep.copy(
                            delayAfterMs = ms,
                            label = updatedLabel
                        )
                        editingStepDelayIndex = -1
                    }
                ) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingStepDelayIndex = -1 }) {
                    Text("取消")
                }
            }
        )
    }
}
