package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.hid.HidKeyCodes
import com.example.ui.util.HapticController
import com.example.ui.util.rememberHapticController
import com.example.viewmodel.KeyboardLayoutMode
import com.example.viewmodel.KeyboardUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class KeyButtonSpec(
    val label: String,
    val usageId: Int,
    val weight: Float = 1f,
    val isModifierStyle: Boolean = false
)

@Composable
fun KeyboardScreen(
    state: KeyboardUiState,
    hapticEnabled: Boolean,
    onQuickTextChange: (String) -> Unit,
    onSendQuickText: () -> Unit,
    onTapModifier: (Int, String) -> Unit,
    onSetModifierLock: (Int, Boolean) -> Unit,
    onTapKey: (Int, String) -> Unit,
    onTapConsumerKey: (Int) -> Unit,
    onLayoutModeChange: (KeyboardLayoutMode) -> Unit,
    hasCustomBackground: Boolean = false,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHapticController(hapticEnabled)

    fun performHaptic() {
        haptics.tap()
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val availableW = maxWidth
        val availableH = maxHeight
        val isLandscape = availableW > availableH
        val isCompactH = availableH < 540.dp

        val outerPadH = if (availableW < 360.dp) 6.dp else 8.dp
        val outerPadV = if (isLandscape) 4.dp else if (isCompactH) 4.dp else 8.dp
        val sectionGap = if (isLandscape) 4.dp else if (isCompactH) 5.dp else 8.dp
        val hGap = if (availableW < 350.dp) 3.dp else if (isLandscape) 5.dp else 4.dp
        val rowCount = if (state.layoutMode == KeyboardLayoutMode.NUMPAD) 5 else 6
        val vGap = if (isLandscape) 4.dp else if (isCompactH) 4.dp else 6.dp
        val deckPadV = if (isLandscape) 4.dp else if (isCompactH) 5.dp else 7.dp

        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
            if (isLandscape) {
                val topBarH = if (availableH < 320.dp) 34.dp else 38.dp
                val nonDeckH = outerPadV * 2 + sectionGap + topBarH
                val remainingDeckH = (availableH - nonDeckH).coerceAtLeast(0.dp)
                val rawKeyH = (remainingDeckH - deckPadV * 2 - vGap * (rowCount - 1)) / rowCount
                val needsScroll = rawKeyH < 24.dp
                val estimatedKeyH = rawKeyH.coerceIn(26.dp, 50.dp)
                val maxDeckH = (estimatedKeyH * rowCount) + vGap * (rowCount - 1) + deckPadV * 2
                val showInlineMedia = availableW >= 620.dp

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (needsScroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                        .padding(horizontal = outerPadH, vertical = outerPadV),
                    verticalArrangement = Arrangement.spacedBy(sectionGap)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(topBarH),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CompactQuickTextBar(
                            text = state.quickText,
                            isSending = state.isSendingText,
                            barHeight = topBarH,
                            onTextChange = onQuickTextChange,
                            onSend = {
                                performHaptic()
                                onSendQuickText()
                            },
                            modifier = Modifier.weight(1.05f)
                        )
                        CompactLayoutSegmentedBar(
                            selectedMode = state.layoutMode,
                            height = topBarH,
                            compactLabels = availableW < 680.dp,
                            onSelect = { mode ->
                                performHaptic()
                                onLayoutModeChange(mode)
                            },
                            modifier = Modifier.weight(0.95f)
                        )
                        if (showInlineMedia) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxHeight().padding(horizontal = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CompactLandscapeMediaIcon(Icons.Filled.PlayArrow, "播放或暂停") {
                                        performHaptic(); onTapConsumerKey(HidKeyCodes.CONSUMER_PLAY_PAUSE)
                                    }
                                    CompactLandscapeMediaIcon(Icons.AutoMirrored.Filled.VolumeDown, "音量减") {
                                        performHaptic(); onTapConsumerKey(HidKeyCodes.CONSUMER_VOLUME_DOWN)
                                    }
                                    CompactLandscapeMediaIcon(Icons.AutoMirrored.Filled.VolumeUp, "音量加") {
                                        performHaptic(); onTapConsumerKey(HidKeyCodes.CONSUMER_VOLUME_UP)
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (needsScroll) {
                                    Modifier.height(maxDeckH)
                                } else {
                                    Modifier.weight(1f)
                                }
                            ),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val modWidth = if (availableW >= 680.dp) 74.dp else 62.dp
                        Column(
                            modifier = Modifier
                                .width(modWidth)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(vGap)
                        ) {
                            ModifierKeyPill(
                                label = "Ctrl",
                                isLatched = (state.latchedModifiers and HidKeyCodes.MOD_CTRL) != 0,
                                isLocked = (state.lockedModifiers and HidKeyCodes.MOD_CTRL) != 0,
                                haptics = haptics,
                                onStandaloneTap = { onTapModifier(HidKeyCodes.MOD_CTRL, "Ctrl") },
                                onLock = { onSetModifierLock(HidKeyCodes.MOD_CTRL, true) },
                                onLatch = { onSetModifierLock(HidKeyCodes.MOD_CTRL, false) },
                                modifier = Modifier.fillMaxWidth().weight(1f).testTag("mod_ctrl")
                            )
                            ModifierKeyPill(
                                label = "Shift",
                                isLatched = (state.latchedModifiers and HidKeyCodes.MOD_SHIFT) != 0,
                                isLocked = (state.lockedModifiers and HidKeyCodes.MOD_SHIFT) != 0,
                                haptics = haptics,
                                onStandaloneTap = { onTapModifier(HidKeyCodes.MOD_SHIFT, "Shift") },
                                onLock = { onSetModifierLock(HidKeyCodes.MOD_SHIFT, true) },
                                onLatch = { onSetModifierLock(HidKeyCodes.MOD_SHIFT, false) },
                                modifier = Modifier.fillMaxWidth().weight(1f).testTag("mod_shift")
                            )
                            ModifierKeyPill(
                                label = "Alt",
                                isLatched = (state.latchedModifiers and HidKeyCodes.MOD_ALT) != 0,
                                isLocked = (state.lockedModifiers and HidKeyCodes.MOD_ALT) != 0,
                                haptics = haptics,
                                onStandaloneTap = { onTapModifier(HidKeyCodes.MOD_ALT, "Alt") },
                                onLock = { onSetModifierLock(HidKeyCodes.MOD_ALT, true) },
                                onLatch = { onSetModifierLock(HidKeyCodes.MOD_ALT, false) },
                                modifier = Modifier.fillMaxWidth().weight(1f).testTag("mod_alt")
                            )
                            ModifierKeyPill(
                                label = "Win",
                                isLatched = (state.latchedModifiers and HidKeyCodes.MOD_GUI) != 0,
                                isLocked = (state.lockedModifiers and HidKeyCodes.MOD_GUI) != 0,
                                haptics = haptics,
                                horizontalSwipeMode = true,
                                onStandaloneTap = { onTapModifier(HidKeyCodes.MOD_GUI, "Win") },
                                onLock = { onSetModifierLock(HidKeyCodes.MOD_GUI, true) },
                                onLatch = { onSetModifierLock(HidKeyCodes.MOD_GUI, false) },
                                modifier = Modifier.fillMaxWidth().weight(1f).testTag("mod_win")
                            )
                        }

                        KeyboardDeckContainer(
                            layoutMode = state.layoutMode,
                            fillHeightRows = !needsScroll,
                            fixedKeyHeight = estimatedKeyH,
                            estimatedKeyHeight = estimatedKeyH,
                            hGap = hGap,
                            vGap = vGap,
                            deckPadV = deckPadV,
                            hasCustomBackground = hasCustomBackground,
                            onTapKey = { usage, lbl ->
                                performHaptic()
                                onTapKey(usage, lbl)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(max = maxDeckH)
                        )
                    }
                }
            } else {
                // Portrait / Tall Window: Adaptive sizing so all rows fit viewport without scrolling
                val quickTextH = if (isCompactH) 38.dp else 44.dp
                val modH = if (isCompactH) 34.dp else 40.dp
                val layoutBarH = if (isCompactH) 32.dp else 36.dp
                val mediaBarH = if (isCompactH) 34.dp else 40.dp
                val controlsTotal = outerPadV * 2 + sectionGap * 4 + quickTextH + modH + layoutBarH + mediaBarH
                val remainingDeckH = (availableH - controlsTotal).coerceAtLeast(0.dp)
                val rawKeyH = (remainingDeckH - deckPadV * 2 - vGap * (rowCount - 1)) / rowCount
                val needsScroll = rawKeyH < 28.dp
                val keyHeight = rawKeyH.coerceIn(28.dp, 50.dp)
                val maxDeckH = (keyHeight * rowCount) + vGap * (rowCount - 1) + deckPadV * 2

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (needsScroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                        .padding(horizontal = outerPadH, vertical = outerPadV),
                    verticalArrangement = Arrangement.spacedBy(sectionGap)
                ) {
                    CompactQuickTextBar(
                        text = state.quickText,
                        isSending = state.isSendingText,
                        barHeight = quickTextH,
                        onTextChange = onQuickTextChange,
                        onSend = {
                            performHaptic()
                            onSendQuickText()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(modH),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ModifierKeyPill(
                            label = "Ctrl",
                            isLatched = (state.latchedModifiers and HidKeyCodes.MOD_CTRL) != 0,
                            isLocked = (state.lockedModifiers and HidKeyCodes.MOD_CTRL) != 0,
                            haptics = haptics,
                            onStandaloneTap = { onTapModifier(HidKeyCodes.MOD_CTRL, "Ctrl") },
                            onLock = { onSetModifierLock(HidKeyCodes.MOD_CTRL, true) },
                            onLatch = { onSetModifierLock(HidKeyCodes.MOD_CTRL, false) },
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("mod_ctrl")
                        )
                        ModifierKeyPill(
                            label = "Shift",
                            isLatched = (state.latchedModifiers and HidKeyCodes.MOD_SHIFT) != 0,
                            isLocked = (state.lockedModifiers and HidKeyCodes.MOD_SHIFT) != 0,
                            haptics = haptics,
                            onStandaloneTap = { onTapModifier(HidKeyCodes.MOD_SHIFT, "Shift") },
                            onLock = { onSetModifierLock(HidKeyCodes.MOD_SHIFT, true) },
                            onLatch = { onSetModifierLock(HidKeyCodes.MOD_SHIFT, false) },
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("mod_shift")
                        )
                        ModifierKeyPill(
                            label = "Alt",
                            isLatched = (state.latchedModifiers and HidKeyCodes.MOD_ALT) != 0,
                            isLocked = (state.lockedModifiers and HidKeyCodes.MOD_ALT) != 0,
                            haptics = haptics,
                            onStandaloneTap = { onTapModifier(HidKeyCodes.MOD_ALT, "Alt") },
                            onLock = { onSetModifierLock(HidKeyCodes.MOD_ALT, true) },
                            onLatch = { onSetModifierLock(HidKeyCodes.MOD_ALT, false) },
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("mod_alt")
                        )
                        ModifierKeyPill(
                            label = "Win/⌘",
                            isLatched = (state.latchedModifiers and HidKeyCodes.MOD_GUI) != 0,
                            isLocked = (state.lockedModifiers and HidKeyCodes.MOD_GUI) != 0,
                            haptics = haptics,
                            onStandaloneTap = { onTapModifier(HidKeyCodes.MOD_GUI, "Win") },
                            onLock = { onSetModifierLock(HidKeyCodes.MOD_GUI, true) },
                            onLatch = { onSetModifierLock(HidKeyCodes.MOD_GUI, false) },
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("mod_win")
                        )
                    }

                    CompactLayoutSegmentedBar(
                        selectedMode = state.layoutMode,
                        height = layoutBarH,
                        compactLabels = false,
                        onSelect = { mode ->
                            performHaptic()
                            onLayoutModeChange(mode)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(mediaBarH)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MediaIconButton(Icons.Filled.SkipPrevious, "上一曲") {
                                performHaptic(); onTapConsumerKey(HidKeyCodes.CONSUMER_PREV_TRACK)
                            }
                            MediaIconButton(Icons.Filled.PlayArrow, "播放或暂停") {
                                performHaptic(); onTapConsumerKey(HidKeyCodes.CONSUMER_PLAY_PAUSE)
                            }
                            MediaIconButton(Icons.Filled.SkipNext, "下一曲") {
                                performHaptic(); onTapConsumerKey(HidKeyCodes.CONSUMER_NEXT_TRACK)
                            }
                            MediaIconButton(Icons.AutoMirrored.Filled.VolumeOff, "静音") {
                                performHaptic(); onTapConsumerKey(HidKeyCodes.CONSUMER_MUTE)
                            }
                            MediaIconButton(Icons.AutoMirrored.Filled.VolumeDown, "音量减") {
                                performHaptic(); onTapConsumerKey(HidKeyCodes.CONSUMER_VOLUME_DOWN)
                            }
                            MediaIconButton(Icons.AutoMirrored.Filled.VolumeUp, "音量加") {
                                performHaptic(); onTapConsumerKey(HidKeyCodes.CONSUMER_VOLUME_UP)
                            }
                        }
                    }

                    KeyboardDeckContainer(
                        layoutMode = state.layoutMode,
                        fillHeightRows = !needsScroll,
                        fixedKeyHeight = keyHeight,
                        estimatedKeyHeight = keyHeight,
                        hGap = hGap,
                        vGap = vGap,
                        deckPadV = deckPadV,
                        hasCustomBackground = hasCustomBackground,
                        onTapKey = { usage, lbl ->
                            performHaptic()
                            onTapKey(usage, lbl)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (needsScroll) {
                                    Modifier.height(maxDeckH)
                                } else {
                                    Modifier.weight(1f).heightIn(max = maxDeckH)
                                }
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactLandscapeMediaIcon(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
private fun CompactQuickTextBar(
    text: String,
    isSending: Boolean,
    barHeight: Dp,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.height(barHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (text.isEmpty()) {
                    Text(
                        text = "输入英文或命令并发送",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = text,
                    onValueChange = onTextChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_text_input")
                )
            }
        }
        Button(
            onClick = onSend,
            enabled = text.isNotEmpty() && !isSending,
            shape = MaterialTheme.shapes.small,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
            modifier = Modifier
                .fillMaxHeight()
                .testTag("send_quick_text_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = "发送文本",
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (isSending) "发送中" else "发送",
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CompactLayoutSegmentedBar(
    selectedMode: KeyboardLayoutMode,
    height: Dp,
    compactLabels: Boolean,
    onSelect: (KeyboardLayoutMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.height(height),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        KeyboardLayoutMode.entries.forEach { mode ->
            val selected = selectedMode == mode
            val shape = RoundedCornerShape(6.dp)
            val displayText = if (compactLabels) {
                when (mode) {
                    KeyboardLayoutMode.QWERTY -> "主键盘"
                    KeyboardLayoutMode.NAV_FUNC -> "功能"
                    KeyboardLayoutMode.NUMPAD -> "数字"
                }
            } else {
                mode.title
            }
            Surface(
                shape = shape,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(shape)
                    .border(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        shape
                    )
                    .clickable { onSelect(mode) }
                    .testTag("layout_tab_${mode.name.lowercase()}")
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                    Text(
                        text = displayText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyboardDeckContainer(
    layoutMode: KeyboardLayoutMode,
    fillHeightRows: Boolean,
    fixedKeyHeight: Dp,
    estimatedKeyHeight: Dp,
    hGap: Dp,
    vGap: Dp,
    deckPadV: Dp,
    hasCustomBackground: Boolean,
    onTapKey: (Int, String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (hasCustomBackground) {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 5.dp, vertical = deckPadV)
        ) {
            when (layoutMode) {
                KeyboardLayoutMode.QWERTY -> QwertyKeyboardDeck(
                    fillHeightRows = fillHeightRows,
                    fixedKeyHeight = fixedKeyHeight,
                    estimatedKeyHeight = estimatedKeyHeight,
                    hGap = hGap,
                    vGap = vGap,
                    onTapKey = onTapKey
                )
                KeyboardLayoutMode.NAV_FUNC -> FunctionNavigationDeck(
                    fillHeightRows = fillHeightRows,
                    fixedKeyHeight = fixedKeyHeight,
                    estimatedKeyHeight = estimatedKeyHeight,
                    hGap = hGap,
                    vGap = vGap,
                    onTapKey = onTapKey
                )
                KeyboardLayoutMode.NUMPAD -> NumpadDeck(
                    fillHeightRows = fillHeightRows,
                    fixedKeyHeight = fixedKeyHeight,
                    estimatedKeyHeight = estimatedKeyHeight,
                    hGap = hGap,
                    vGap = vGap,
                    onTapKey = onTapKey
                )
            }
        }
    }
}

@Composable
private fun MediaIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

private enum class ModifierDiscZone {
    NONE,
    LOCK_UP,
    LATCH_DOWN
}

private enum class ModifierHorizontalDiscZone {
    NONE,
    LATCH_LEFT,
    LOCK_RIGHT
}

@Composable
private fun ModifierKeyPill(
    label: String,
    isLatched: Boolean,
    isLocked: Boolean,
    haptics: HapticController,
    onStandaloneTap: () -> Unit,
    onLock: () -> Unit,
    onLatch: () -> Unit,
    modifier: Modifier = Modifier,
    horizontalSwipeMode: Boolean = false
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val thresholdPx = with(density) { if (horizontalSwipeMode) 16.dp.toPx() else 20.dp.toPx() }
    val horizontalSlopPx = with(density) { 10.dp.toPx() }
    val cancelSlopPx = with(density) { 18.dp.toPx() }

    val latestHaptics by rememberUpdatedState(haptics)
    val latestOnStandaloneTap by rememberUpdatedState(onStandaloneTap)
    val latestOnLock by rememberUpdatedState(onLock)
    val latestOnLatch by rememberUpdatedState(onLatch)
    val latestHorizontalMode by rememberUpdatedState(horizontalSwipeMode)

    var isPressed by remember { mutableStateOf(false) }
    var showDisc by remember { mutableStateOf(false) }
    var discZone by remember { mutableStateOf(ModifierDiscZone.NONE) }
    var horizontalZone by remember { mutableStateOf(ModifierHorizontalDiscZone.NONE) }

    val bgColor = when {
        isLocked -> MaterialTheme.colorScheme.primary
        isLatched -> MaterialTheme.colorScheme.primaryContainer
        isPressed -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> MaterialTheme.colorScheme.surface
    }
    val textColor = when {
        isLocked -> MaterialTheme.colorScheme.onPrimary
        isLatched -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = when {
        isLocked || isLatched -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .border(
                width = if (isLocked || isLatched) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(6.dp)
            )
            .pointerInput(horizontalSwipeMode) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    var discActive = false
                    var currentX = down.position.x
                    var currentY = down.position.y
                    var anchorX = down.position.x
                    var anchorY = down.position.y
                    var totalMoveBeforeDisc = 0f
                    var cancelledBeforeDisc = false
                    var selectedZone = ModifierDiscZone.NONE
                    var selectedHorizontalZone = ModifierHorizontalDiscZone.NONE

                    val longPressJob = scope.launch {
                        delay(250L)
                        if (!cancelledBeforeDisc && !discActive) {
                            discActive = true
                            anchorX = currentX
                            anchorY = currentY
                            showDisc = true
                            discZone = ModifierDiscZone.NONE
                            horizontalZone = ModifierHorizontalDiscZone.NONE
                            latestHaptics.longPress()
                        }
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val activeChanges = event.changes.filter { it.pressed }
                            if (activeChanges.isEmpty()) {
                                break
                            }
                            val primary = activeChanges.first()
                            val delta = primary.positionChange()
                            currentX = primary.position.x
                            currentY = primary.position.y

                            if (!discActive) {
                                if (latestHorizontalMode) {
                                    val totalDx = currentX - down.position.x
                                    val totalDy = currentY - down.position.y
                                    if (abs(totalDx) >= horizontalSlopPx && abs(totalDx) >= abs(totalDy)) {
                                        discActive = true
                                        longPressJob.cancel()
                                        anchorX = down.position.x
                                        showDisc = true
                                        primary.consume()
                                        val nextH = when {
                                            totalDx > thresholdPx -> ModifierHorizontalDiscZone.LOCK_RIGHT
                                            totalDx < -thresholdPx -> ModifierHorizontalDiscZone.LATCH_LEFT
                                            else -> ModifierHorizontalDiscZone.NONE
                                        }
                                        selectedHorizontalZone = nextH
                                        horizontalZone = nextH
                                        if (nextH != ModifierHorizontalDiscZone.NONE) {
                                            latestHaptics.tap()
                                        }
                                    } else if (abs(totalDy) > cancelSlopPx) {
                                        cancelledBeforeDisc = true
                                        longPressJob.cancel()
                                    }
                                } else {
                                    totalMoveBeforeDisc += delta.getDistance()
                                    if (totalMoveBeforeDisc > cancelSlopPx) {
                                        cancelledBeforeDisc = true
                                        longPressJob.cancel()
                                    }
                                }
                            } else {
                                primary.consume()
                                if (latestHorizontalMode) {
                                    val dx = currentX - anchorX
                                    val nextH = when {
                                        dx > thresholdPx -> ModifierHorizontalDiscZone.LOCK_RIGHT
                                        dx < -thresholdPx -> ModifierHorizontalDiscZone.LATCH_LEFT
                                        else -> ModifierHorizontalDiscZone.NONE
                                    }
                                    if (nextH != selectedHorizontalZone) {
                                        selectedHorizontalZone = nextH
                                        horizontalZone = nextH
                                        if (nextH != ModifierHorizontalDiscZone.NONE) {
                                            latestHaptics.tap()
                                        }
                                    }
                                } else {
                                    val dy = currentY - anchorY
                                    val nextZone = when {
                                        dy < -thresholdPx -> ModifierDiscZone.LOCK_UP
                                        dy > thresholdPx -> ModifierDiscZone.LATCH_DOWN
                                        else -> ModifierDiscZone.NONE
                                    }
                                    if (nextZone != selectedZone) {
                                        selectedZone = nextZone
                                        discZone = nextZone
                                        if (nextZone != ModifierDiscZone.NONE) {
                                            latestHaptics.tap()
                                        }
                                    }
                                }
                            }
                        }
                    } finally {
                        longPressJob.cancel()
                        isPressed = false
                        showDisc = false
                        discZone = ModifierDiscZone.NONE
                        horizontalZone = ModifierHorizontalDiscZone.NONE
                    }

                    if (discActive) {
                        if (latestHorizontalMode) {
                            when (selectedHorizontalZone) {
                                ModifierHorizontalDiscZone.LOCK_RIGHT -> {
                                    latestHaptics.tap()
                                    latestOnLock()
                                }
                                ModifierHorizontalDiscZone.LATCH_LEFT -> {
                                    latestHaptics.tap()
                                    latestOnLatch()
                                }
                                ModifierHorizontalDiscZone.NONE -> Unit
                            }
                        } else {
                            when (selectedZone) {
                                ModifierDiscZone.LOCK_UP -> {
                                    latestHaptics.tap()
                                    latestOnLock()
                                }
                                ModifierDiscZone.LATCH_DOWN -> {
                                    latestHaptics.tap()
                                    latestOnLatch()
                                }
                                ModifierDiscZone.NONE -> Unit
                            }
                        }
                    } else if (!cancelledBeforeDisc) {
                        latestHaptics.tap()
                        latestOnStandaloneTap()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (isLocked) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "已锁定",
                    tint = textColor,
                    modifier = Modifier.size(11.dp)
                )
            } else if (isLatched) {
                Text(
                    text = "1×",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    maxLines = 1
                )
            } else if (horizontalSwipeMode) {
                Icon(
                    imageVector = Icons.Filled.ChevronLeft,
                    contentDescription = null,
                    tint = textColor.copy(alpha = 0.55f),
                    modifier = Modifier.size(11.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = 1,
                softWrap = false
            )
            if (!isLocked && !isLatched && horizontalSwipeMode) {
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = textColor.copy(alpha = 0.55f),
                    modifier = Modifier.size(11.dp)
                )
            }
        }

        if (showDisc) {
            if (horizontalSwipeMode) {
                Popup(
                    alignment = Alignment.CenterStart,
                    offset = IntOffset(
                        with(density) { 42.dp.roundToPx() },
                        with(density) { (-48).dp.roundToPx() }
                    ),
                    properties = PopupProperties(
                        focusable = false,
                        clippingEnabled = true
                    )
                ) {
                    ModifierHorizontalActionDisc(
                        keyLabel = label,
                        isLocked = isLocked,
                        isLatched = isLatched,
                        activeZone = horizontalZone
                    )
                }
            } else {
                Popup(
                    alignment = Alignment.Center,
                    offset = IntOffset(0, 0),
                    properties = PopupProperties(
                        focusable = false,
                        clippingEnabled = true
                    )
                ) {
                    ModifierActionDisc(
                        keyLabel = label,
                        isLocked = isLocked,
                        isLatched = isLatched,
                        activeZone = discZone
                    )
                }
            }
        }
    }
}

@Composable
private fun ModifierHorizontalActionDisc(
    keyLabel: String,
    isLocked: Boolean,
    isLatched: Boolean,
    activeZone: ModifierHorizontalDiscZone
) {
    val leftSelected = activeZone == ModifierHorizontalDiscZone.LATCH_LEFT
    val rightSelected = activeZone == ModifierHorizontalDiscZone.LOCK_RIGHT

    Surface(
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 10.dp,
        tonalElevation = 4.dp,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .width(196.dp)
            .height(54.dp)
            .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(22.dp))
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(
                        if (leftSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ChevronLeft,
                        contentDescription = null,
                        tint = if (leftSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (isLatched) "取消单次" else "一次锁定",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (leftSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }

            Box(
                modifier = Modifier
                    .width(38.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = keyLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(
                        if (rightSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (isLocked) "取消锁定" else "锁定",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (rightSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = if (rightSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ModifierActionDisc(
    keyLabel: String,
    isLocked: Boolean,
    isLatched: Boolean,
    activeZone: ModifierDiscZone
) {
    val upSelected = activeZone == ModifierDiscZone.LOCK_UP
    val downSelected = activeZone == ModifierDiscZone.LATCH_DOWN

    Surface(
        shape = CircleShape,
        shadowElevation = 10.dp,
        tonalElevation = 4.dp,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .size(124.dp)
            .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(
                        if (upSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowUp,
                        contentDescription = null,
                        tint = if (upSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isLocked) "取消锁定" else "锁定",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (upSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = keyLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(
                        if (downSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = if (isLatched) "取消单次" else "一次锁定",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (downSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        tint = if (downSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun KeycapButton(
    label: String,
    estimatedKeyHeight: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isModifierStyle: Boolean = false,
    icon: ImageVector? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val bgColor = when {
        isPressed -> MaterialTheme.colorScheme.primaryContainer
        isModifierStyle -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> MaterialTheme.colorScheme.surface
    }
    val shape = RoundedCornerShape(6.dp)
    val fontSize = when {
        estimatedKeyHeight < 34.dp -> 11.sp
        label.length > 2 -> 11.sp
        else -> 13.sp
    }

    Surface(
        shape = shape,
        color = bgColor,
        modifier = modifier
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick
            )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 2.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(if (estimatedKeyHeight < 34.dp) 14.dp else 16.dp)
                )
            } else {
                Text(
                    text = label,
                    fontSize = fontSize,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

@Composable
private fun QwertyKeyboardDeck(
    fillHeightRows: Boolean,
    fixedKeyHeight: Dp,
    estimatedKeyHeight: Dp,
    hGap: Dp,
    vGap: Dp,
    onTapKey: (Int, String) -> Unit
) {
    val quickTopRow = listOf(
        KeyButtonSpec("Esc", HidKeyCodes.KEY_ESC, 1.1f, true),
        KeyButtonSpec("Tab", HidKeyCodes.KEY_TAB, 1.1f, true),
        KeyButtonSpec("`", HidKeyCodes.KEY_GRAVE, 0.9f),
        KeyButtonSpec("-", HidKeyCodes.KEY_MINUS, 0.9f),
        KeyButtonSpec("=", HidKeyCodes.KEY_EQUAL, 0.9f),
        KeyButtonSpec("[", HidKeyCodes.KEY_LEFT_BRACKET, 0.9f),
        KeyButtonSpec("]", HidKeyCodes.KEY_RIGHT_BRACKET, 0.9f),
        KeyButtonSpec("\\", HidKeyCodes.KEY_BACKSLASH, 0.9f)
    )

    val numRow = listOf(
        "1" to HidKeyCodes.KEY_1, "2" to HidKeyCodes.KEY_2, "3" to HidKeyCodes.KEY_3,
        "4" to HidKeyCodes.KEY_4, "5" to HidKeyCodes.KEY_5, "6" to HidKeyCodes.KEY_6,
        "7" to HidKeyCodes.KEY_7, "8" to HidKeyCodes.KEY_8, "9" to HidKeyCodes.KEY_9,
        "0" to HidKeyCodes.KEY_0
    )

    val row1 = listOf(
        "Q" to HidKeyCodes.KEY_Q, "W" to HidKeyCodes.KEY_W, "E" to HidKeyCodes.KEY_E,
        "R" to HidKeyCodes.KEY_R, "T" to HidKeyCodes.KEY_T, "Y" to HidKeyCodes.KEY_Y,
        "U" to HidKeyCodes.KEY_U, "I" to HidKeyCodes.KEY_I, "O" to HidKeyCodes.KEY_O,
        "P" to HidKeyCodes.KEY_P
    )

    val row2 = listOf(
        "A" to HidKeyCodes.KEY_A, "S" to HidKeyCodes.KEY_S, "D" to HidKeyCodes.KEY_D,
        "F" to HidKeyCodes.KEY_F, "G" to HidKeyCodes.KEY_G, "H" to HidKeyCodes.KEY_H,
        "J" to HidKeyCodes.KEY_J, "K" to HidKeyCodes.KEY_K, "L" to HidKeyCodes.KEY_L,
        ";" to HidKeyCodes.KEY_SEMICOLON
    )

    val row3 = listOf(
        "Z" to HidKeyCodes.KEY_Z, "X" to HidKeyCodes.KEY_X, "C" to HidKeyCodes.KEY_C,
        "V" to HidKeyCodes.KEY_V, "B" to HidKeyCodes.KEY_B, "N" to HidKeyCodes.KEY_N,
        "M" to HidKeyCodes.KEY_M, "," to HidKeyCodes.KEY_COMMA, "." to HidKeyCodes.KEY_DOT
    )

    Column(
        modifier = if (fillHeightRows) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(vGap)
    ) {
        val rowMod = if (fillHeightRows) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth().height(fixedKeyHeight)
        val keyHMod = Modifier.fillMaxHeight()

        Row(modifier = rowMod, horizontalArrangement = Arrangement.spacedBy(hGap)) {
            quickTopRow.forEach { spec ->
                KeycapButton(
                    label = spec.label,
                    estimatedKeyHeight = estimatedKeyHeight,
                    isModifierStyle = spec.isModifierStyle,
                    onClick = { onTapKey(spec.usageId, spec.label) },
                    modifier = keyHMod.weight(spec.weight)
                )
            }
        }
        Row(modifier = rowMod, horizontalArrangement = Arrangement.spacedBy(hGap)) {
            numRow.forEach { (lbl, code) ->
                KeycapButton(label = lbl, estimatedKeyHeight = estimatedKeyHeight, onClick = { onTapKey(code, lbl) }, modifier = keyHMod.weight(1f))
            }
        }
        Row(modifier = rowMod, horizontalArrangement = Arrangement.spacedBy(hGap)) {
            row1.forEach { (lbl, code) ->
                KeycapButton(label = lbl, estimatedKeyHeight = estimatedKeyHeight, onClick = { onTapKey(code, lbl) }, modifier = keyHMod.weight(1f))
            }
        }
        Row(modifier = rowMod, horizontalArrangement = Arrangement.spacedBy(hGap)) {
            row2.forEach { (lbl, code) ->
                KeycapButton(label = lbl, estimatedKeyHeight = estimatedKeyHeight, onClick = { onTapKey(code, lbl) }, modifier = keyHMod.weight(1f))
            }
        }
        Row(modifier = rowMod, horizontalArrangement = Arrangement.spacedBy(hGap)) {
            row3.forEach { (lbl, code) ->
                KeycapButton(label = lbl, estimatedKeyHeight = estimatedKeyHeight, onClick = { onTapKey(code, lbl) }, modifier = keyHMod.weight(1f))
            }
            KeycapButton(
                label = "Backspace",
                estimatedKeyHeight = estimatedKeyHeight,
                isModifierStyle = true,
                icon = Icons.AutoMirrored.Filled.Backspace,
                onClick = { onTapKey(HidKeyCodes.KEY_BACKSPACE, "Backspace") },
                modifier = keyHMod.weight(1.4f)
            )
        }
        Row(modifier = rowMod, horizontalArrangement = Arrangement.spacedBy(hGap)) {
            KeycapButton(
                label = "Caps",
                estimatedKeyHeight = estimatedKeyHeight,
                isModifierStyle = true,
                onClick = { onTapKey(HidKeyCodes.KEY_CAPS_LOCK, "CapsLock") },
                modifier = keyHMod.weight(1.3f)
            )
            KeycapButton("'", estimatedKeyHeight = estimatedKeyHeight, onClick = { onTapKey(HidKeyCodes.KEY_APOSTROPHE, "'") }, modifier = keyHMod.weight(0.9f))
            KeycapButton("/", estimatedKeyHeight = estimatedKeyHeight, onClick = { onTapKey(HidKeyCodes.KEY_SLASH, "/") }, modifier = keyHMod.weight(0.9f))
            KeycapButton("Space", estimatedKeyHeight = estimatedKeyHeight, onClick = { onTapKey(HidKeyCodes.KEY_SPACE, "Space") }, modifier = keyHMod.weight(3.6f))
            KeycapButton(
                label = "Del",
                estimatedKeyHeight = estimatedKeyHeight,
                isModifierStyle = true,
                onClick = { onTapKey(HidKeyCodes.KEY_DELETE, "Delete") },
                modifier = keyHMod.weight(1.2f)
            )
            KeycapButton(
                label = "Enter",
                estimatedKeyHeight = estimatedKeyHeight,
                isModifierStyle = true,
                icon = Icons.AutoMirrored.Filled.KeyboardReturn,
                onClick = { onTapKey(HidKeyCodes.KEY_ENTER, "Enter") },
                modifier = keyHMod.weight(1.7f)
            )
        }
    }
}

@Composable
private fun FunctionNavigationDeck(
    fillHeightRows: Boolean,
    fixedKeyHeight: Dp,
    estimatedKeyHeight: Dp,
    hGap: Dp,
    vGap: Dp,
    onTapKey: (Int, String) -> Unit
) {
    Column(
        modifier = if (fillHeightRows) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(vGap)
    ) {
        val rowMod = if (fillHeightRows) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth().height(fixedKeyHeight)
        val keyHMod = Modifier.fillMaxHeight()

        Row(modifier = rowMod, horizontalArrangement = Arrangement.spacedBy(hGap)) {
            for (i in 1..6) {
                val code = HidKeyCodes.KEY_F1 + i - 1
                KeycapButton("F$i", estimatedKeyHeight = estimatedKeyHeight, onClick = { onTapKey(code, "F$i") }, modifier = keyHMod.weight(1f))
            }
        }
        Row(modifier = rowMod, horizontalArrangement = Arrangement.spacedBy(hGap)) {
            for (i in 7..12) {
                val code = HidKeyCodes.KEY_F1 + i - 1
                KeycapButton("F$i", estimatedKeyHeight = estimatedKeyHeight, onClick = { onTapKey(code, "F$i") }, modifier = keyHMod.weight(1f))
            }
        }
        Row(modifier = rowMod, horizontalArrangement = Arrangement.spacedBy(hGap)) {
            KeycapButton("PrtSc", estimatedKeyHeight = estimatedKeyHeight, onClick = { onTapKey(HidKeyCodes.KEY_PRINT_SCREEN, "PrtSc") }, modifier = keyHMod.weight(1f), isModifierStyle = true)
            KeycapButton("Ins", estimatedKeyHeight = estimatedKeyHeight, onClick = { onTapKey(HidKeyCodes.KEY_INSERT, "Insert") }, modifier = keyHMod.weight(1f))
            KeycapButton("Home", estimatedKeyHeight = estimatedKeyHeight, onClick = { onTapKey(HidKeyCodes.KEY_HOME, "Home") }, modifier = keyHMod.weight(1f))
            KeycapButton("PgUp", estimatedKeyHeight = estimatedKeyHeight, onClick = { onTapKey(HidKeyCodes.KEY_PAGE_UP, "PageUp") }, modifier = keyHMod.weight(1f))
        }
        Row(modifier = rowMod, horizontalArrangement = Arrangement.spacedBy(hGap)) {
            KeycapButton("Menu", estimatedKeyHeight = estimatedKeyHeight, onClick = { onTapKey(HidKeyCodes.KEY_MENU, "Menu") }, modifier = keyHMod.weight(1f), isModifierStyle = true)
            KeycapButton("Del", estimatedKeyHeight = estimatedKeyHeight, onClick = { onTapKey(HidKeyCodes.KEY_DELETE, "Delete") }, modifier = keyHMod.weight(1f), isModifierStyle = true)
            KeycapButton("End", estimatedKeyHeight = estimatedKeyHeight, onClick = { onTapKey(HidKeyCodes.KEY_END, "End") }, modifier = keyHMod.weight(1f))
            KeycapButton("PgDn", estimatedKeyHeight = estimatedKeyHeight, onClick = { onTapKey(HidKeyCodes.KEY_PAGE_DOWN, "PageDown") }, modifier = keyHMod.weight(1f))
        }
        Row(modifier = rowMod, horizontalArrangement = Arrangement.spacedBy(hGap)) {
            Spacer(Modifier.weight(1f))
            KeycapButton("↑", estimatedKeyHeight = estimatedKeyHeight, onClick = { onTapKey(HidKeyCodes.KEY_UP, "Up ↑") }, modifier = keyHMod.weight(1f), isModifierStyle = true)
            Spacer(Modifier.weight(1f))
        }
        Row(modifier = rowMod, horizontalArrangement = Arrangement.spacedBy(hGap)) {
            KeycapButton("←", estimatedKeyHeight = estimatedKeyHeight, onClick = { onTapKey(HidKeyCodes.KEY_LEFT, "Left ←") }, modifier = keyHMod.weight(1f), isModifierStyle = true)
            KeycapButton("↓", estimatedKeyHeight = estimatedKeyHeight, onClick = { onTapKey(HidKeyCodes.KEY_DOWN, "Down ↓") }, modifier = keyHMod.weight(1f), isModifierStyle = true)
            KeycapButton("→", estimatedKeyHeight = estimatedKeyHeight, onClick = { onTapKey(HidKeyCodes.KEY_RIGHT, "Right →") }, modifier = keyHMod.weight(1f), isModifierStyle = true)
        }
    }
}

@Composable
private fun NumpadDeck(
    fillHeightRows: Boolean,
    fixedKeyHeight: Dp,
    estimatedKeyHeight: Dp,
    hGap: Dp,
    vGap: Dp,
    onTapKey: (Int, String) -> Unit
) {
    val rows = listOf(
        listOf(
            KeyButtonSpec("Num", HidKeyCodes.KEY_NUM_LOCK, 1f, true),
            KeyButtonSpec("/", HidKeyCodes.KEY_KP_DIV, 1f, true),
            KeyButtonSpec("*", HidKeyCodes.KEY_KP_MUL, 1f, true),
            KeyButtonSpec("-", HidKeyCodes.KEY_KP_SUB, 1f, true)
        ),
        listOf(
            KeyButtonSpec("7", HidKeyCodes.KEY_KP_7, 1f),
            KeyButtonSpec("8", HidKeyCodes.KEY_KP_8, 1f),
            KeyButtonSpec("9", HidKeyCodes.KEY_KP_9, 1f),
            KeyButtonSpec("+", HidKeyCodes.KEY_KP_ADD, 1f, true)
        ),
        listOf(
            KeyButtonSpec("4", HidKeyCodes.KEY_KP_4, 1f),
            KeyButtonSpec("5", HidKeyCodes.KEY_KP_5, 1f),
            KeyButtonSpec("6", HidKeyCodes.KEY_KP_6, 1f),
            KeyButtonSpec("⌫", HidKeyCodes.KEY_BACKSPACE, 1f, true)
        ),
        listOf(
            KeyButtonSpec("1", HidKeyCodes.KEY_KP_1, 1f),
            KeyButtonSpec("2", HidKeyCodes.KEY_KP_2, 1f),
            KeyButtonSpec("3", HidKeyCodes.KEY_KP_3, 1f),
            KeyButtonSpec("Tab", HidKeyCodes.KEY_TAB, 1f, true)
        ),
        listOf(
            KeyButtonSpec("0", HidKeyCodes.KEY_KP_0, 2f),
            KeyButtonSpec(".", HidKeyCodes.KEY_KP_DOT, 1f),
            KeyButtonSpec("↵", HidKeyCodes.KEY_KP_ENTER, 1f, true)
        )
    )

    Column(
        modifier = if (fillHeightRows) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(vGap)
    ) {
        val rowMod = if (fillHeightRows) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth().height(fixedKeyHeight)
        val keyHMod = Modifier.fillMaxHeight()

        rows.forEach { row ->
            Row(modifier = rowMod, horizontalArrangement = Arrangement.spacedBy(hGap)) {
                row.forEach { spec ->
                    KeycapButton(
                        label = spec.label,
                        estimatedKeyHeight = estimatedKeyHeight,
                        isModifierStyle = spec.isModifierStyle,
                        onClick = { onTapKey(spec.usageId, spec.label) },
                        modifier = keyHMod.weight(spec.weight)
                    )
                }
            }
        }
    }
}
