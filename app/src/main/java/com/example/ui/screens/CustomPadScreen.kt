package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CustomPadCodec
import com.example.data.CustomPadEntity
import com.example.data.PadColorTag
import com.example.data.PadControlShape
import com.example.data.PadControlSpec
import com.example.data.PadOrientation

@Composable
fun CustomPadScreen(
    pads: List<CustomPadEntity>,
    selectedPadId: Long,
    hapticEnabled: Boolean,
    hasCustomBackground: Boolean = false,
    onSelectPad: (Long) -> Unit,
    onSavePad: (CustomPadEntity) -> Unit,
    onDeletePad: (Long) -> Unit,
    onUpdateGamepadKeyboard: (Int, IntArray, String?) -> Unit,
    onUpdateGamepadMouse: (Int, Int, Int) -> Unit,
    onReleaseAllGamepad: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activePad = remember(pads, selectedPadId) {
        pads.firstOrNull { it.id == selectedPadId } ?: pads.firstOrNull()
    }

    var editingPad by remember { mutableStateOf<CustomPadEntity?>(null) }
    var playingPad by remember { mutableStateOf<CustomPadEntity?>(null) }
    var deleteCandidate by remember { mutableStateOf<CustomPadEntity?>(null) }

    val cardColor = if (hasCustomBackground) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    fun openNewPadEditor() {
        editingPad = CustomPadEntity(
            name = "游戏键位 ${pads.size + 1}",
            orientationMode = PadOrientation.LANDSCAPE.raw,
            controlsJson = "[]"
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
                        cardColor = cardColor,
                        onLaunch = { activePad?.let { playingPad = it } },
                        onCustomize = {
                            editingPad = activePad ?: CustomPadEntity(
                                name = "游戏键位 ${pads.size + 1}",
                                orientationMode = PadOrientation.LANDSCAPE.raw,
                                controlsJson = "[]"
                            )
                        }
                    )
                }

                PadPresetTableCard(
                    pads = pads,
                    selectedId = activePad?.id ?: 0L,
                    cardColor = cardColor,
                    onSelect = onSelectPad,
                    onNewPad = ::openNewPadEditor,
                    onEdit = { editingPad = it },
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
                    cardColor = cardColor,
                    onLaunch = { activePad?.let { playingPad = it } },
                    onCustomize = {
                        editingPad = activePad ?: CustomPadEntity(
                            name = "游戏键位 ${pads.size + 1}",
                            orientationMode = PadOrientation.LANDSCAPE.raw,
                            controlsJson = "[]"
                        )
                    }
                )

                PadPresetTableCard(
                    pads = pads,
                    selectedId = activePad?.id ?: 0L,
                    cardColor = cardColor,
                    onSelect = onSelectPad,
                    onNewPad = ::openNewPadEditor,
                    onEdit = { editingPad = it },
                    onRequestDelete = { deleteCandidate = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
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

    editingPad?.let { target ->
        CustomPadEditorOverlay(
            initialPad = target,
            hapticEnabled = hapticEnabled,
            onDismiss = { editingPad = null },
            onSave = { saved ->
                onSavePad(saved)
                editingPad = null
            }
        )
    }

    playingPad?.let { target ->
        CustomPadPlayOverlay(
            pad = target,
            hapticEnabled = hapticEnabled,
            onUpdateKeyboard = onUpdateGamepadKeyboard,
            onUpdateMouse = onUpdateGamepadMouse,
            onReleaseAll = onReleaseAllGamepad,
            onExit = { playingPad = null }
        )
    }
}

@Composable
private fun PadActionPanel(
    selectedPad: CustomPadEntity?,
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
                    text = "当前预设",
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
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedButton(
                    onClick = onNewPad,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .testTag("custom_pad_new_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("新建", style = MaterialTheme.typography.labelMedium)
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
                    modifier = Modifier.weight(1.3f)
                )
                Text(
                    text = "布局",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.9f)
                )
                Text(
                    text = "操作",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(84.dp)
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
                                modifier = Modifier.weight(1.3f),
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
                                modifier = Modifier.weight(0.9f)
                            )

                            Row(
                                modifier = Modifier.width(84.dp),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { onEdit(pad) },
                                    modifier = Modifier
                                        .size(40.dp)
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
                                        .size(40.dp)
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
