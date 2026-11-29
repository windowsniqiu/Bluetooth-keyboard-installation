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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ShortcutEntity
import com.example.hid.HidKeyCodes
import com.example.hid.HidKeySpec
import com.example.hid.KeyCategory
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.VioletAccent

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
                        hidKeyCode = HidKeyCodes.KEY_C,
                        colorTag = "cyan"
                    )
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_shortcut_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "新建自定义快捷键")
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
            // Category Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "该分类下暂无快捷键映射",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "点击右下角 + 添加常用组合键（如 Ctrl+Shift+P）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 158.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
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

private fun resolveColorTag(tag: String): Color = when (tag) {
    "amber" -> AmberPulse
    "emerald" -> EmeraldSignal
    "violet" -> VioletAccent
    "rose" -> CoralAlert
    else -> CyanElectric
}

@Composable
private fun ShortcutTileCard(
    shortcut: ShortcutEntity,
    onTrigger: () -> Unit,
    onEdit: () -> Unit
) {
    val accent = resolveColorTag(shortcut.colorTag)
    val comboLabel = HidKeyCodes.formatShortcutLabel(
        shortcut.modifierMask,
        shortcut.hidKeyCode,
        shortcut.consumerCode
    )

    Surface(
        onClick = onTrigger,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
            .testTag("shortcut_card_${shortcut.id}")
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Text(
                        text = shortcut.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("edit_shortcut_${shortcut.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "编辑快捷键 ${shortcut.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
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
                color = accent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            ) {
                Text(
                    text = comboLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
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
    var colorTag by remember { mutableStateOf(initial.colorTag) }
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isNew) "新建自定义快捷键" else "编辑快捷键映射",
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

            // Preview Banner
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("映射按键组合", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = previewCombo,
                        style = MaterialTheme.typography.titleSmall,
                        color = resolveColorTag(colorTag),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("快捷键名称") },
                placeholder = { Text("例如：格式化代码 / 截图 / 关闭窗口") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("shortcut_name_input")
            )

            // Category selection
            Text("所属分组", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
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

            // Color Accent selection
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("标签色", style = MaterialTheme.typography.titleSmall)
                listOf("cyan", "amber", "emerald", "violet", "rose").forEach { tag ->
                    val c = resolveColorTag(tag)
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(c)
                            .border(
                                width = if (colorTag == tag) 3.dp else 0.dp,
                                color = if (colorTag == tag) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable { colorTag = tag }
                    )
                }
            }

            // Modifier toggles (only applicable when not consumer key)
            Text("修饰键组合 (可多选)", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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

            // Key Picker Category
            Text("选择主按键或媒体键", style = MaterialTheme.typography.titleSmall)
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
                        label = { Text(cat.displayName, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                }
            }

            val keysInCategory = remember(selectedKeyCat) {
                HidKeyCodes.ALL_KEYS.filter { it.category == selectedKeyCat }
            }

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
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .border(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(8.dp)
                            )
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = spec.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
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
                                colorTag = colorTag,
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
                    Text("保存映射")
                }
            }
        }
    }
}
