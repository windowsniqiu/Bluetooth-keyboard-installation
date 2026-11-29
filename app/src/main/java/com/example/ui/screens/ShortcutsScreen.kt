package com.example.ui.screens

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.ShortcutEntity
import com.example.hid.HidKeyCodes
import com.example.hid.HidKeySpec
import com.example.hid.KeyCategory

@Composable
fun ShortcutsScreen(
    shortcuts: List<ShortcutEntity>,
    hapticEnabled: Boolean,
    onTriggerShortcut: (ShortcutEntity) -> Unit,
    onSaveShortcut: (ShortcutEntity) -> Unit,
    onDeleteShortcut: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val categories = remember(shortcuts) {
        listOf("全部") + (listOf("常用编辑", "窗口标签", "编程效率", "媒体控制", "自定义") + shortcuts.map { it.category }).distinct()
    }
    var selectedCategory by remember { mutableStateOf("全部") }
    var editingShortcut by remember { mutableStateOf<ShortcutEntity?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }

    val filtered = remember(shortcuts, selectedCategory) {
        if (selectedCategory == "全部") shortcuts else shortcuts.filter { it.category == selectedCategory }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    isCreatingNew = true
                    editingShortcut = ShortcutEntity(
                        name = "",
                        category = "自定义",
                        modifierMask = HidKeyCodes.MOD_CTRL,
                        hidKeyCode = HidKeyCodes.KEY_C
                    )
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_shortcut_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "新建快捷键")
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
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(40.dp)
                        )
                        Text("暂无快捷键", style = MaterialTheme.typography.titleMedium)
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 158.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 84.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        ShortcutTileCard(
                            shortcut = item,
                            onTrigger = {
                                if (hapticEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onTriggerShortcut(item)
                            },
                            onEdit = {
                                isCreatingNew = false
                                editingShortcut = item
                            }
                        )
                    }
                }
            }
        }
    }

    editingShortcut?.let { draft ->
        ShortcutEditorSheet(
            initial = draft,
            isNew = isCreatingNew,
            onDismiss = { editingShortcut = null },
            onSave = { saved ->
                onSaveShortcut(saved)
                editingShortcut = null
            },
            onDelete = { id ->
                onDeleteShortcut(id)
                editingShortcut = null
            }
        )
    }
}

@Composable
private fun ShortcutTileCard(
    shortcut: ShortcutEntity,
    onTrigger: () -> Unit,
    onEdit: () -> Unit
) {
    val comboLabel = HidKeyCodes.formatShortcutLabel(
        shortcut.modifierMask,
        shortcut.hidKeyCode,
        shortcut.consumerCode
    )

    Surface(
        onClick = onTrigger,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            .testTag("shortcut_card_${shortcut.id}")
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
                Text(
                    text = shortcut.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .size(30.dp)
                        .testTag("edit_shortcut_${shortcut.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "编辑快捷键 ${shortcut.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Text(
                text = shortcut.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(4.dp))
            ) {
                Text(
                    text = comboLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShortcutEditorSheet(
    initial: ShortcutEntity,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (ShortcutEntity) -> Unit,
    onDelete: (Long) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var category by remember { mutableStateOf(initial.category) }
    var modifierMask by remember { mutableIntStateOf(initial.modifierMask) }
    var hidKeyCode by remember { mutableIntStateOf(initial.hidKeyCode) }
    var consumerCode by remember { mutableIntStateOf(initial.consumerCode) }
    var selectedKeyCat by remember {
        mutableStateOf(
            if (initial.consumerCode > 0) KeyCategory.MEDIA else KeyCategory.LETTER
        )
    }

    val previewCombo = HidKeyCodes.formatShortcutLabel(modifierMask, hidKeyCode, consumerCode)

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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isNew) "新建快捷键" else "编辑快捷键",
                    style = MaterialTheme.typography.titleLarge
                )
                if (!isNew) {
                    IconButton(onClick = { onDelete(initial.id) }) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "删除快捷键",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("按键组合", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = previewCombo,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("快捷键名称") },
                placeholder = { Text("例如：格式化代码 / 截图") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("shortcut_name_input")
            )

            Text("分组", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("自定义", "常用编辑", "窗口标签", "编程效率", "媒体控制").forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }

            Text("修饰键 (可多选)", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "Ctrl" to HidKeyCodes.MOD_CTRL,
                    "Shift" to HidKeyCodes.MOD_SHIFT,
                    "Alt" to HidKeyCodes.MOD_ALT,
                    "Win/⌘" to HidKeyCodes.MOD_GUI
                ).forEach { (lbl, bit) ->
                    val active = (modifierMask and bit) != 0 && consumerCode == 0
                    FilterChip(
                        selected = active,
                        onClick = {
                            consumerCode = 0
                            modifierMask = modifierMask xor bit
                        },
                        label = { Text(lbl, style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Text("主按键 / 媒体键", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                KeyCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedKeyCat == cat,
                        onClick = { selectedKeyCat = cat },
                        label = { Text(cat.displayName, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }

            val keysInCategory = remember(selectedKeyCat) {
                HidKeyCodes.ALL_KEYS.filter { it.category == selectedKeyCat }
            }

            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    keysInCategory.forEach { spec: HidKeySpec ->
                        val selected = if (spec.isConsumer) {
                            consumerCode == spec.usageId
                        } else {
                            consumerCode == 0 && hidKeyCode == spec.usageId
                        }
                        Surface(
                            onClick = {
                                if (spec.isConsumer) {
                                    consumerCode = spec.usageId
                                    hidKeyCode = 0
                                    modifierMask = 0
                                } else {
                                    consumerCode = 0
                                    hidKeyCode = spec.usageId
                                }
                            },
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .border(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    RoundedCornerShape(6.dp)
                                )
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = spec.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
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
                        val finalName = name.trim().ifEmpty { previewCombo }
                        onSave(
                            initial.copy(
                                name = finalName,
                                category = category,
                                modifierMask = if (consumerCode > 0) 0 else modifierMask,
                                hidKeyCode = if (consumerCode > 0) 0 else hidKeyCode,
                                consumerCode = consumerCode
                            )
                        )
                    },
                    enabled = (hidKeyCode > 0 || consumerCode > 0),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("save_shortcut_button")
                ) {
                    Text("保存")
                }
            }
        }
    }
}
