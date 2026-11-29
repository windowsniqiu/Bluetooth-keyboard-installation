package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.hid.HidKeyCodes
import com.example.viewmodel.KeyboardLayoutMode
import com.example.viewmodel.KeyboardUiState

private data class KeyButtonSpec(
    val label: String,
    val usageId: Int,
    val weight: Float = 1f,
    val isAccent: Boolean = false
)

@Composable
fun KeyboardScreen(
    state: KeyboardUiState,
    hapticEnabled: Boolean,
    onQuickTextChange: (String) -> Unit,
    onSendQuickText: () -> Unit,
    onToggleModifier: (Int, Boolean) -> Unit,
    onTapKey: (Int, String) -> Unit,
    onTapConsumerKey: (Int) -> Unit,
    onLayoutModeChange: (KeyboardLayoutMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current

    fun performHaptic() {
        if (hapticEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Live HUD & Quick ASCII Text Transmitter
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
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
                        text = "当前触发: ${state.lastKeyLabel}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (state.effectiveModifiers != 0) {
                        val modBadge = HidKeyCodes.formatModifierList(state.effectiveModifiers).joinToString("+")
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "修饰键: $modBadge",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = state.quickText,
                        onValueChange = onQuickTextChange,
                        placeholder = {
                            Text(
                                "输入英文/符号/命令并逐字发送到电脑…",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_text_input")
                    )
                    Button(
                        onClick = {
                            performHaptic()
                            onSendQuickText()
                        },
                        enabled = state.quickText.isNotEmpty() && !state.isSendingText,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("send_quick_text_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "逐字发送文本",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (state.isSendingText) "发送中" else "发送")
                    }
                }
            }
        }

        // 2. Sticky Modifier Keys + Quick Media Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ModifierKeyPill(
                label = "Ctrl",
                isLatched = (state.latchedModifiers and HidKeyCodes.MOD_CTRL) != 0,
                isLocked = (state.lockedModifiers and HidKeyCodes.MOD_CTRL) != 0,
                onTap = { performHaptic(); onToggleModifier(HidKeyCodes.MOD_CTRL, false) },
                onLongPress = { performHaptic(); onToggleModifier(HidKeyCodes.MOD_CTRL, true) },
                modifier = Modifier.weight(1f).testTag("mod_ctrl")
            )
            ModifierKeyPill(
                label = "Shift",
                isLatched = (state.latchedModifiers and HidKeyCodes.MOD_SHIFT) != 0,
                isLocked = (state.lockedModifiers and HidKeyCodes.MOD_SHIFT) != 0,
                onTap = { performHaptic(); onToggleModifier(HidKeyCodes.MOD_SHIFT, false) },
                onLongPress = { performHaptic(); onToggleModifier(HidKeyCodes.MOD_SHIFT, true) },
                modifier = Modifier.weight(1f).testTag("mod_shift")
            )
            ModifierKeyPill(
                label = "Alt",
                isLatched = (state.latchedModifiers and HidKeyCodes.MOD_ALT) != 0,
                isLocked = (state.lockedModifiers and HidKeyCodes.MOD_ALT) != 0,
                onTap = { performHaptic(); onToggleModifier(HidKeyCodes.MOD_ALT, false) },
                onLongPress = { performHaptic(); onToggleModifier(HidKeyCodes.MOD_ALT, true) },
                modifier = Modifier.weight(1f).testTag("mod_alt")
            )
            ModifierKeyPill(
                label = "Win/⌘",
                isLatched = (state.latchedModifiers and HidKeyCodes.MOD_GUI) != 0,
                isLocked = (state.lockedModifiers and HidKeyCodes.MOD_GUI) != 0,
                onTap = { performHaptic(); onToggleModifier(HidKeyCodes.MOD_GUI, false) },
                onLongPress = { performHaptic(); onToggleModifier(HidKeyCodes.MOD_GUI, true) },
                modifier = Modifier.weight(1f).testTag("mod_win")
            )
        }

        Text(
            text = "提示：轻按修饰键生效一次，长按修饰键可持续锁定",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        // 3. Layout Mode Switch + Media Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            KeyboardLayoutMode.entries.forEach { mode ->
                val selected = state.layoutMode == mode
                FilterChip(
                    selected = selected,
                    onClick = { onLayoutModeChange(mode) },
                    label = {
                        Text(
                            text = mode.title,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.testTag("layout_tab_${mode.name.lowercase()}")
                )
            }
        }

        // Quick Media Strip
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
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

        // 4. Mechanical Keycap Matrix
        when (state.layoutMode) {
            KeyboardLayoutMode.QWERTY -> QwertyKeyboardDeck(
                onTapKey = { usage, lbl ->
                    performHaptic()
                    onTapKey(usage, lbl)
                }
            )
            KeyboardLayoutMode.NAV_FUNC -> FunctionNavigationDeck(
                onTapKey = { usage, lbl ->
                    performHaptic()
                    onTapKey(usage, lbl)
                }
            )
            KeyboardLayoutMode.NUMPAD -> NumpadDeck(
                onTapKey = { usage, lbl ->
                    performHaptic()
                    onTapKey(usage, lbl)
                }
            )
        }
    }
}

@Composable
private fun MediaIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ModifierKeyPill(
    label: String,
    isLatched: Boolean,
    isLocked: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = when {
            isLocked -> MaterialTheme.colorScheme.secondaryContainer
            isLatched -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "modBg"
    )
    val contentColor = when {
        isLocked -> MaterialTheme.colorScheme.secondary
        isLatched -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = when {
        isLocked -> MaterialTheme.colorScheme.secondary
        isLatched -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }

    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(1.2.dp, borderColor, RoundedCornerShape(10.dp))
            .combinedClickable(
                onClick = onTap,
                onLongClick = onLongPress
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isLocked) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "已锁定",
                    tint = contentColor,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun KeycapButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isAccent: Boolean = false,
    icon: ImageVector? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(stiffness = 700f),
        label = "keyScale"
    )
    val bgColor = when {
        isPressed -> MaterialTheme.colorScheme.primaryContainer
        isAccent -> MaterialTheme.colorScheme.surfaceContainerHighest
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val textColor = when {
        isPressed -> MaterialTheme.colorScheme.primary
        isAccent -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(9.dp),
        color = bgColor,
        tonalElevation = if (isPressed) 0.dp else 3.dp,
        modifier = modifier
            .height(48.dp)
            .scale(scale)
            .border(
                width = 1.dp,
                color = if (isPressed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(9.dp)
            )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 2.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = textColor,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

@Composable
private fun QwertyKeyboardDeck(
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

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            quickTopRow.forEach { spec ->
                KeycapButton(
                    label = spec.label,
                    isAccent = spec.isAccent,
                    onClick = { onTapKey(spec.usageId, spec.label) },
                    modifier = Modifier.weight(spec.weight)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            numRow.forEach { (lbl, code) ->
                KeycapButton(
                    label = lbl,
                    onClick = { onTapKey(code, lbl) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            row1.forEach { (lbl, code) ->
                KeycapButton(
                    label = lbl,
                    onClick = { onTapKey(code, lbl) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            row2.forEach { (lbl, code) ->
                KeycapButton(
                    label = lbl,
                    onClick = { onTapKey(code, lbl) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            row3.forEach { (lbl, code) ->
                KeycapButton(
                    label = lbl,
                    onClick = { onTapKey(code, lbl) },
                    modifier = Modifier.weight(1f)
                )
            }
            KeycapButton(
                label = "Backspace",
                isAccent = true,
                icon = Icons.AutoMirrored.Filled.Backspace,
                onClick = { onTapKey(HidKeyCodes.KEY_BACKSPACE, "Backspace") },
                modifier = Modifier.weight(1.4f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            KeycapButton(
                label = "Caps",
                isAccent = true,
                onClick = { onTapKey(HidKeyCodes.KEY_CAPS_LOCK, "CapsLock") },
                modifier = Modifier.weight(1.3f)
            )
            KeycapButton(
                label = "'",
                onClick = { onTapKey(HidKeyCodes.KEY_APOSTROPHE, "'") },
                modifier = Modifier.weight(0.9f)
            )
            KeycapButton(
                label = "/",
                onClick = { onTapKey(HidKeyCodes.KEY_SLASH, "/") },
                modifier = Modifier.weight(0.9f)
            )
            KeycapButton(
                label = "Space",
                onClick = { onTapKey(HidKeyCodes.KEY_SPACE, "Space") },
                modifier = Modifier.weight(3.6f)
            )
            KeycapButton(
                label = "Del",
                isAccent = true,
                onClick = { onTapKey(HidKeyCodes.KEY_DELETE, "Delete") },
                modifier = Modifier.weight(1.2f)
            )
            KeycapButton(
                label = "Enter",
                isAccent = true,
                icon = Icons.AutoMirrored.Filled.KeyboardReturn,
                onClick = { onTapKey(HidKeyCodes.KEY_ENTER, "Enter") },
                modifier = Modifier.weight(1.7f)
            )
        }
    }
}

@Composable
private fun FunctionNavigationDeck(
    onTapKey: (Int, String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // F1 - F6
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (i in 1..6) {
                val code = HidKeyCodes.KEY_F1 + i - 1
                KeycapButton("F$i", onClick = { onTapKey(code, "F$i") }, modifier = Modifier.weight(1f))
            }
        }
        // F7 - F12
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (i in 7..12) {
                val code = HidKeyCodes.KEY_F1 + i - 1
                KeycapButton("F$i", onClick = { onTapKey(code, "F$i") }, modifier = Modifier.weight(1f))
            }
        }
        // System & Nav Row 1
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            KeycapButton("PrtSc", onClick = { onTapKey(HidKeyCodes.KEY_PRINT_SCREEN, "PrtSc") }, modifier = Modifier.weight(1f), isAccent = true)
            KeycapButton("Ins", onClick = { onTapKey(HidKeyCodes.KEY_INSERT, "Insert") }, modifier = Modifier.weight(1f))
            KeycapButton("Home", onClick = { onTapKey(HidKeyCodes.KEY_HOME, "Home") }, modifier = Modifier.weight(1f))
            KeycapButton("PgUp", onClick = { onTapKey(HidKeyCodes.KEY_PAGE_UP, "PageUp") }, modifier = Modifier.weight(1f))
        }
        // System & Nav Row 2
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            KeycapButton("Menu", onClick = { onTapKey(HidKeyCodes.KEY_MENU, "Menu") }, modifier = Modifier.weight(1f), isAccent = true)
            KeycapButton("Del", onClick = { onTapKey(HidKeyCodes.KEY_DELETE, "Delete") }, modifier = Modifier.weight(1f), isAccent = true)
            KeycapButton("End", onClick = { onTapKey(HidKeyCodes.KEY_END, "End") }, modifier = Modifier.weight(1f))
            KeycapButton("PgDn", onClick = { onTapKey(HidKeyCodes.KEY_PAGE_DOWN, "PageDown") }, modifier = Modifier.weight(1f))
        }

        Spacer(Modifier.height(4.dp))

        // Arrow Keys Cluster
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(0.75f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Spacer(Modifier.weight(1f))
                KeycapButton("↑", onClick = { onTapKey(HidKeyCodes.KEY_UP, "Up ↑") }, modifier = Modifier.weight(1f), isAccent = true)
                Spacer(Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(0.75f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                KeycapButton("←", onClick = { onTapKey(HidKeyCodes.KEY_LEFT, "Left ←") }, modifier = Modifier.weight(1f), isAccent = true)
                KeycapButton("↓", onClick = { onTapKey(HidKeyCodes.KEY_DOWN, "Down ↓") }, modifier = Modifier.weight(1f), isAccent = true)
                KeycapButton("→", onClick = { onTapKey(HidKeyCodes.KEY_RIGHT, "Right →") }, modifier = Modifier.weight(1f), isAccent = true)
            }
        }
    }
}

@Composable
private fun NumpadDeck(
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

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                row.forEach { spec ->
                    KeycapButton(
                        label = spec.label,
                        isAccent = spec.isAccent,
                        onClick = { onTapKey(spec.usageId, spec.label) },
                        modifier = Modifier.weight(spec.weight)
                    )
                }
            }
        }
    }
}
