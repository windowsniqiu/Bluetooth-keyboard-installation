package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MacroScriptEntity
import com.example.data.MacroScriptWithSteps
import com.example.data.MacroStepEntity
import com.example.data.MacroStepType
import com.example.hid.HidKeyCodes
import com.example.hid.KeyCategory
import com.example.viewmodel.MacroExecutionState

@Composable
fun ScriptsScreen(
    scripts: List<MacroScriptWithSteps>,
    executionState: MacroExecutionState,
    onRunScript: (MacroScriptWithSteps) -> Unit,
    onStopScript: () -> Unit,
    onSaveScript: (MacroScriptEntity, List<MacroStepEntity>) -> Unit,
    onDuplicateScript: (MacroScriptWithSteps) -> Unit,
    onDeleteScript: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingTarget by remember { mutableStateOf<MacroScriptWithSteps?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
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
                Icon(Icons.Filled.Add, contentDescription = "新建按键自动输入脚本")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Live Script Execution Progress Banner
            AnimatedVisibility(visible = executionState.isRunning) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.large)
                        .testTag("macro_running_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val loopText = if (executionState.totalLoops == 0) {
                                    "循环执行中 · 第 ${executionState.currentLoop} 轮"
                                } else {
                                    "执行中 (${executionState.currentLoop}/${executionState.totalLoops} 轮)"
                                }
                                Text(
                                    text = "${executionState.scriptName} · $loopText",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "步骤 ${executionState.currentStepIndex + 1}/${executionState.totalSteps}: ${executionState.currentStepLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Button(
                                onClick = onStopScript,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                modifier = Modifier
                                    .heightIn(min = 42.dp)
                                    .testTag("stop_macro_banner_button")
                            ) {
                                Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("停止")
                            }
                        }

                        val progress = if (executionState.totalSteps > 0) {
                            (executionState.currentStepIndex + 1).toFloat() / executionState.totalSteps.toFloat()
                        } else 0f
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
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
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Text("暂无自动按键脚本", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "点击右下角 + 录制或编排预设按键序列，一键按顺序自动输入到电脑",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 84.dp)
                ) {
                    items(scripts, key = { it.script.id }) { item ->
                        val isThisRunning = executionState.isRunning && executionState.scriptId == item.script.id
                        MacroScriptCard(
                            item = item,
                            isRunning = isThisRunning,
                            activeStepIndex = if (isThisRunning) executionState.currentStepIndex else -1,
                            onRun = { onRunScript(item) },
                            onStop = onStopScript,
                            onEdit = {
                                isCreatingNew = false
                                editingTarget = item
                            },
                            onDuplicate = { onDuplicateScript(item) },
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
}

@Composable
private fun MacroScriptCard(
    item: MacroScriptWithSteps,
    isRunning: Boolean,
    activeStepIndex: Int,
    onRun: () -> Unit,
    onStop: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val steps = item.orderedSteps
    val loopLabel = when (item.script.repeatCount) {
        0 -> "无限循环"
        1 -> "单次执行"
        else -> "循环 ${item.script.repeatCount} 次"
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isRunning) 1.5.dp else 1.dp,
                color = if (isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = MaterialTheme.shapes.large
            )
            .testTag("script_card_${item.script.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.script.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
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

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Repeat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "$loopLabel · ${steps.size} 步",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Ordered Step Pipeline Preview
            if (steps.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    steps.forEachIndexed { idx, step ->
                        val isStepActive = isRunning && idx == activeStepIndex
                        Surface(
                            color = if (isStepActive) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.border(
                                1.dp,
                                if (isStepActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(8.dp)
                            )
                        ) {
                            Text(
                                text = "${idx + 1}. ${step.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isStepActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                        if (idx < steps.lastIndex) {
                            Text(
                                text = "→",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_script_${item.script.id}")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "编辑脚本")
                    }
                    IconButton(
                        onClick = onDuplicate,
                        modifier = Modifier.testTag("duplicate_script_${item.script.id}")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "复制脚本")
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_script_${item.script.id}")
                    ) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "删除脚本",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }

                if (isRunning) {
                    Button(
                        onClick = onStop,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("stop_script_${item.script.id}")
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("停止运行")
                    }
                } else {
                    Button(
                        onClick = onRun,
                        enabled = steps.isNotEmpty(),
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("run_script_${item.script.id}")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("运行脚本")
                    }
                }
            }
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
                text = if (isNew) "新建按键自动输入脚本" else "编辑脚本与录制按键",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("脚本名称") },
                placeholder = { Text("例如：自动输入命令 / 批量表单填写") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("script_name_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("脚本说明 (可选)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Loop Count & Default Step Delay
            Text("循环次数", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(1 to "1次", 2 to "2次", 3 to "3次", 5 to "5次", 10 to "10次", 0 to "无限循环").forEach { (cnt, lbl) ->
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
                Text("默认按键间隔", style = MaterialTheme.typography.titleSmall)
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

            // Interactive Keystroke Recorder Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "按键录制面板 (逐个录入步骤)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "点击下方按键将按顺序自动加入执行队列",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = { isRecording = !isRecording },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (isRecording) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
                    ),
                    modifier = Modifier.testTag("toggle_record_deck_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isRecording) "收起录制盘" else "录制按键")
                }
            }

            AnimatedVisibility(visible = isRecording) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), MaterialTheme.shapes.medium)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Text step / split-to-keys recorder
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = quickRecordText,
                                onValueChange = { quickRecordText = it },
                                placeholder = { Text("输入文本段落或命令…", style = MaterialTheme.typography.bodySmall) },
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

                        // Delay Quick Insert Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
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
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "+${ms}ms",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        // Modifier Selector for Next Recorded Key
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

                        // Key Category Tabs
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

                        // Tap any key to record step!
                        val keys = remember(recordKeyCategory) {
                            HidKeyCodes.ALL_KEYS.filter { it.category == recordKeyCategory }
                        }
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
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(7.dp),
                                    modifier = Modifier
                                        .heightIn(min = 38.dp)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(7.dp))
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.FiberManualRecord,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(8.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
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

            // Recorded Steps List
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "预设执行队列 (${steps.size} 步)",
                    style = MaterialTheme.typography.titleSmall
                )
                if (steps.isNotEmpty()) {
                    TextButton(onClick = { steps.clear() }) {
                        Text("清空步骤", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            if (steps.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "尚未录制任何按键步骤，请在上方录制面板点击按键、插入文本或延时。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    steps.forEachIndexed { index, step ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "${index + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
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
                                            text = "${MacroStepType.fromRaw(step.stepType).label} · 间隔 ${step.delayAfterMs}ms",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { editingStepDelayIndex = index },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Timer,
                                            contentDescription = "调整间隔延时",
                                            modifier = Modifier.size(16.dp)
                                        )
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
                                        Icon(
                                            Icons.Filled.ArrowUpward,
                                            contentDescription = "上移步骤",
                                            modifier = Modifier.size(16.dp)
                                        )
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
                                        Icon(
                                            Icons.Filled.ArrowDownward,
                                            contentDescription = "下移步骤",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { steps.removeAt(index) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "删除步骤",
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
                        val finalName = name.trim().ifEmpty { "自定义按键脚本 (${steps.size} 步)" }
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
                    Text("保存脚本")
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
                        label = { Text("执行后延时 (毫秒 ms)") },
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
