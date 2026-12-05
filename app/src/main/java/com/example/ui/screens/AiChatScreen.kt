package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AiChatClient
import com.example.data.AiApiFormat
import com.example.data.AiApiProfileEntity
import com.example.data.AiChatMessageEntity
import com.example.data.AiThinkingLevel
import com.example.ui.util.rememberHapticController
import com.example.viewmodel.AiChatUiState

@Composable
fun AiChatScreen(
    profiles: List<AiApiProfileEntity>,
    activeProfileId: Long,
    thinkingLevel: AiThinkingLevel,
    messages: List<AiChatMessageEntity>,
    chatState: AiChatUiState,
    hapticEnabled: Boolean,
    hasCustomBackground: Boolean = false,
    onSelectProfile: (Long) -> Unit,
    onSetThinkingLevel: (AiThinkingLevel) -> Unit,
    onSaveProfile: (AiApiProfileEntity) -> Unit,
    onDeleteProfile: (Long) -> Unit,
    onTestProfile: (AiApiProfileEntity, (Boolean, String) -> Unit) -> Unit,
    onSendMessage: (String) -> Unit,
    onStopGeneration: () -> Unit,
    onClearChat: () -> Unit,
    onSendTextToHost: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHapticController(hapticEnabled)
    val activeProfile = remember(profiles, activeProfileId) {
        profiles.firstOrNull { it.id == activeProfileId } ?: profiles.firstOrNull()
    }
    var promptDraft by rememberSaveable { mutableStateOf("") }
    var showApiManagerDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<AiApiProfileEntity?>(null) }
    var showProfileDropdown by remember { mutableStateOf(false) }
    var showThinkingDropdown by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, chatState.isSending) {
        val targetIndex = messages.size + (if (chatState.isSending) 1 else 0) - 1
        if (targetIndex >= 0) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    val panelBg = if (hasCustomBackground) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    fun openNewProfileWithPreset(preset: String) {
        val template = when (preset) {
            "GEMINI" -> AiApiProfileEntity(
                name = "Gemini API",
                format = AiApiFormat.GEMINI.raw,
                baseUrl = "https://generativelanguage.googleapis.com",
                apiKey = "",
                modelName = "gemini-2.5-flash"
            )
            "CLAUDE" -> AiApiProfileEntity(
                name = "Claude API",
                format = AiApiFormat.ANTHROPIC.raw,
                baseUrl = "https://api.anthropic.com",
                apiKey = "",
                modelName = "claude-sonnet-4-20250514"
            )
            "OLLAMA" -> AiApiProfileEntity(
                name = "本地模型",
                format = AiApiFormat.OPENAI_COMPAT.raw,
                baseUrl = "http://127.0.0.1:11434/v1",
                apiKey = "",
                modelName = "qwen2.5:7b"
            )
            else -> AiApiProfileEntity(
                name = "DeepSeek / OpenAI 兼容",
                format = AiApiFormat.OPENAI_COMPAT.raw,
                baseUrl = "https://api.deepseek.com",
                apiKey = "",
                modelName = "deepseek-reasoner"
            )
        }
        editingProfile = template
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars))
    ) {
        Surface(
            color = panelBg,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                                .clip(MaterialTheme.shapes.small)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
                                .clickable {
                                    if (profiles.isEmpty()) {
                                        openNewProfileWithPreset("OPENAI")
                                    } else {
                                        showProfileDropdown = true
                                    }
                                }
                                .testTag("ai_profile_selector")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Column {
                                        Text(
                                            text = activeProfile?.name ?: "点击添加自定义 AI API",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (activeProfile != null) {
                                            Text(
                                                text = "${AiApiFormat.fromRaw(activeProfile.format).label} · ${activeProfile.modelName}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Filled.ArrowDropDown,
                                    contentDescription = "切换 API",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showProfileDropdown,
                            onDismissRequest = { showProfileDropdown = false }
                        ) {
                            profiles.forEach { profile ->
                                val isSelected = profile.id == activeProfile?.id
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = profile.name,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                            Text(
                                                text = "${AiApiFormat.fromRaw(profile.format).label} · ${profile.modelName}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    trailingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = "当前选中",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        haptics.tap()
                                        onSelectProfile(profile.id)
                                        showProfileDropdown = false
                                    }
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("新增 / 管理自定义 API") },
                                leadingIcon = {
                                    Icon(Icons.Filled.Add, contentDescription = null)
                                },
                                onClick = {
                                    showProfileDropdown = false
                                    showApiManagerDialog = true
                                }
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = {
                            haptics.tap()
                            showApiManagerDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("ai_manage_apis_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "管理 API",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("API (${profiles.size})", style = MaterialTheme.typography.labelMedium)
                    }

                    if (messages.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                haptics.tap()
                                onClearChat()
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("ai_clear_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "清空对话",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (profiles.isEmpty() && messages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        color = panelBg,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .widthIn(max = 520.dp)
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Text(
                                text = "内置 AI 助手",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "支持添加任意 OpenAI 兼容接口（DeepSeek、OneAPI、SiliconFlow、Ollama）、Gemini 原生或 Claude 接口，并可在发送前自由选择思考程度。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { openNewProfileWithPreset("OPENAI") },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("OpenAI / DeepSeek", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { openNewProfileWithPreset("GEMINI") },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Gemini", maxLines = 1)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { openNewProfileWithPreset("CLAUDE") },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Claude", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { openNewProfileWithPreset("OLLAMA") },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("本地 Ollama", maxLines = 1)
                                }
                            }
                            Button(
                                onClick = {
                                    haptics.tap()
                                    openNewProfileWithPreset("OPENAI")
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("ai_empty_add_api_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("添加自定义 AI API")
                            }
                        }
                    }
                }
            } else if (messages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.Psychology,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "已就绪 · ${activeProfile?.name ?: ""}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "当前模型：${activeProfile?.modelName ?: ""} · 思考程度：${thinkingLevel.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "可在下方发送按钮左侧切换思考深度，回复支持一键发送到电脑",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(messages, key = { it.id }) { msg ->
                        AiChatMessageItem(
                            message = msg,
                            cardBg = panelBg,
                            onSendToHost = {
                                haptics.tap()
                                onSendTextToHost(msg.content)
                            }
                        )
                    }
                    if (chatState.isSending) {
                        item(key = "ai_generating_indicator") {
                            Surface(
                                color = panelBg,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Text(
                                        text = if (thinkingLevel == AiThinkingLevel.OFF) {
                                            "AI 正在回复..."
                                        } else {
                                            "AI 正在${thinkingLevel.label}并生成回复..."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = onStopGeneration) {
                                        Text("停止")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = panelBg,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp, max = 128.dp)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (promptDraft.isEmpty()) {
                                Text(
                                    text = if (activeProfile == null) "请先添加 AI API..." else "向 ${activeProfile.modelName} 提问...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = promptDraft,
                                onValueChange = { promptDraft = it },
                                maxLines = 5,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_prompt_input")
                            )
                        }
                    }

                    Box {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (thinkingLevel == AiThinkingLevel.OFF) {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = 1.dp,
                                    color = if (thinkingLevel == AiThinkingLevel.OFF) {
                                        MaterialTheme.colorScheme.outlineVariant
                                    } else {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    haptics.tap()
                                    showThinkingDropdown = true
                                }
                                .testTag("ai_thinking_level_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Psychology,
                                    contentDescription = "选择思考程度",
                                    tint = if (thinkingLevel == AiThinkingLevel.OFF) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = thinkingLevel.shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (thinkingLevel == AiThinkingLevel.OFF) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    },
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showThinkingDropdown,
                            onDismissRequest = { showThinkingDropdown = false }
                        ) {
                            AiThinkingLevel.entries.forEach { level ->
                                val selected = level == thinkingLevel
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = level.label,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                            Text(
                                                text = level.description,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    trailingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = "当前思考程度",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        haptics.tap()
                                        onSetThinkingLevel(level)
                                        showThinkingDropdown = false
                                    },
                                    modifier = Modifier.testTag("ai_thinking_option_${level.name.lowercase()}")
                                )
                            }
                        }
                    }

                    if (chatState.isSending) {
                        FilledIconButton(
                            onClick = {
                                haptics.tap()
                                onStopGeneration()
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("ai_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = "停止生成"
                            )
                        }
                    } else {
                        FilledIconButton(
                            onClick = {
                                if (activeProfile == null) {
                                    openNewProfileWithPreset("OPENAI")
                                    return@FilledIconButton
                                }
                                val msg = promptDraft.trim()
                                if (msg.isNotEmpty()) {
                                    haptics.tap()
                                    promptDraft = ""
                                    onSendMessage(msg)
                                }
                            },
                            enabled = promptDraft.isNotBlank() || activeProfile == null,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("ai_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "发送消息"
                            )
                        }
                    }
                }
            }
        }
    }

    if (showApiManagerDialog) {
        AiApiManagerDialog(
            profiles = profiles,
            activeProfileId = activeProfile?.id ?: 0L,
            onDismiss = { showApiManagerDialog = false },
            onSelectProfile = { id ->
                onSelectProfile(id)
                showApiManagerDialog = false
            },
            onAddProfile = {
                showApiManagerDialog = false
                openNewProfileWithPreset("OPENAI")
            },
            onEditProfile = { profile ->
                showApiManagerDialog = false
                editingProfile = profile
            },
            onDeleteProfile = onDeleteProfile
        )
    }

    val draftProfile = editingProfile
    if (draftProfile != null) {
        AiApiEditDialog(
            initialProfile = draftProfile,
            onDismiss = { editingProfile = null },
            onTest = onTestProfile,
            onSave = { saved ->
                onSaveProfile(saved)
                editingProfile = null
            }
        )
    }
}

@Composable
private fun AiChatMessageItem(
    message: AiChatMessageEntity,
    cardBg: Color,
    onSendToHost: () -> Unit
) {
    val isUser = message.role == "user"
    val clipboard = LocalClipboardManager.current
    var showThinking by remember(message.id) { mutableStateOf(false) }
    var copied by remember(message.id) { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = when {
                isUser -> MaterialTheme.colorScheme.primaryContainer
                message.isError -> MaterialTheme.colorScheme.errorContainer
                else -> cardBg
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .widthIn(max = 560.dp)
                .then(
                    if (isUser) Modifier else Modifier.fillMaxWidth(0.92f)
                )
                .border(
                    width = 1.dp,
                    color = when {
                        isUser -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        message.isError -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                        else -> MaterialTheme.colorScheme.outlineVariant
                    },
                    shape = RoundedCornerShape(12.dp)
                )
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isUser && (message.modelLabel.isNotBlank() || message.thinkingLevelLabel.isNotBlank())) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = if (message.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = listOf(message.modelLabel, message.thinkingLevelLabel)
                                .filter { it.isNotBlank() }
                                .joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (message.isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (!isUser && message.thinkingContent.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                            .clickable { showThinking = !showThinking }
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Psychology,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "思考过程 (${message.thinkingContent.length} 字)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Icon(
                                    imageVector = if (showThinking) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = if (showThinking) "收起思考过程" else "展开思考过程",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            AnimatedVisibility(visible = showThinking) {
                                Text(
                                    text = message.thinkingContent,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = when {
                        isUser -> MaterialTheme.colorScheme.onPrimaryContainer
                        message.isError -> MaterialTheme.colorScheme.onErrorContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )

                if (!isUser && !message.isError && message.content.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(message.content))
                                copied = true
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                contentDescription = "复制回复",
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (copied) "已复制" else "复制", style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(
                            onClick = onSendToHost,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Keyboard,
                                contentDescription = "发送到电脑",
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("发送到电脑", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiApiManagerDialog(
    profiles: List<AiApiProfileEntity>,
    activeProfileId: Long,
    onDismiss: () -> Unit,
    onSelectProfile: (Long) -> Unit,
    onAddProfile: () -> Unit,
    onEditProfile: (AiApiProfileEntity) -> Unit,
    onDeleteProfile: (Long) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义 AI API 管理") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (profiles.isEmpty()) {
                    Text(
                        text = "尚未添加任何 AI API，点击下方“新增 API”即可配置。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    profiles.forEach { profile ->
                        val active = profile.id == activeProfileId
                        Surface(
                            color = if (active) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (active) 1.5.dp else 1.dp,
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onSelectProfile(profile.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = profile.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (active) {
                                            Text(
                                                text = "使用中",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${AiApiFormat.fromRaw(profile.format).label} · ${profile.modelName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = profile.baseUrl,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onEditProfile(profile) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = "编辑 API",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteProfile(profile.id) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "删除 API",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        },
        confirmButton = {
            Button(
                onClick = onAddProfile,
                modifier = Modifier.testTag("ai_add_api_dialog_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("新增 API")
            }
        }
    )
}

@Composable
private fun AiApiEditDialog(
    initialProfile: AiApiProfileEntity,
    onDismiss: () -> Unit,
    onTest: (AiApiProfileEntity, (Boolean, String) -> Unit) -> Unit,
    onSave: (AiApiProfileEntity) -> Unit
) {
    var name by remember(initialProfile) { mutableStateOf(initialProfile.name) }
    var format by remember(initialProfile) { mutableStateOf(AiApiFormat.fromRaw(initialProfile.format)) }
    var baseUrl by remember(initialProfile) { mutableStateOf(initialProfile.baseUrl) }
    var apiKey by remember(initialProfile) { mutableStateOf(initialProfile.apiKey) }
    var modelName by remember(initialProfile) { mutableStateOf(initialProfile.modelName) }
    var systemPrompt by remember(initialProfile) { mutableStateOf(initialProfile.systemPrompt) }
    var showKey by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }
    var testMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val resolvedPreview = remember(baseUrl, format, modelName) {
        AiChatClient.resolveEndpointUrl(baseUrl, format, modelName)
    }

    fun buildDraft(): AiApiProfileEntity = initialProfile.copy(
        name = name.trim().ifEmpty { modelName.trim().ifEmpty { "自定义 AI" } },
        format = format.raw,
        baseUrl = baseUrl.trim(),
        apiKey = apiKey.trim(),
        modelName = modelName.trim(),
        systemPrompt = systemPrompt.trim()
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initialProfile.id == 0L) "添加自定义 AI API" else "编辑 AI API")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "快速填充模板",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = format == AiApiFormat.OPENAI_COMPAT && baseUrl.contains("deepseek"),
                        onClick = {
                            name = "DeepSeek"
                            format = AiApiFormat.OPENAI_COMPAT
                            baseUrl = "https://api.deepseek.com"
                            modelName = "deepseek-reasoner"
                        },
                        label = { Text("DeepSeek", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = format == AiApiFormat.OPENAI_COMPAT && baseUrl.contains("openai"),
                        onClick = {
                            name = "OpenAI"
                            format = AiApiFormat.OPENAI_COMPAT
                            baseUrl = "https://api.openai.com/v1"
                            modelName = "gpt-4o"
                        },
                        label = { Text("OpenAI", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = format == AiApiFormat.GEMINI,
                        onClick = {
                            name = "Gemini"
                            format = AiApiFormat.GEMINI
                            baseUrl = "https://generativelanguage.googleapis.com"
                            modelName = "gemini-2.5-flash"
                        },
                        label = { Text("Gemini", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "接口协议格式",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AiApiFormat.entries.forEach { item ->
                        FilterChip(
                            selected = format == item,
                            onClick = { format = item },
                            label = {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("配置名称") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_api_name_input")
                )

                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("API 地址 (Base URL)") },
                    placeholder = { Text("https://api.openai.com/v1") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_api_url_input")
                )

                if (resolvedPreview.isNotBlank()) {
                    Text(
                        text = "请求端点：$resolvedPreview",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API Key（本地无鉴权可留空）") },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showKey) "隐藏密钥" else "显示密钥"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_api_key_input")
                )

                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    label = { Text("模型名称 (Model ID)") },
                    placeholder = { Text("例如 gpt-4o / deepseek-reasoner / gemini-2.5-flash") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_api_model_input")
                )

                OutlinedTextField(
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it },
                    label = { Text("系统提示词（可选）") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_api_system_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            if (isTesting) return@OutlinedButton
                            isTesting = true
                            testMessage = null
                            onTest(buildDraft()) { ok, msg ->
                                isTesting = false
                                testMessage = ok to msg
                            }
                        },
                        enabled = baseUrl.isNotBlank() && modelName.isNotBlank() && !isTesting,
                        modifier = Modifier.testTag("ai_api_test_button")
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("测试中...")
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text("测试连接")
                        }
                    }
                    testMessage?.let { (ok, msg) ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(buildDraft()) },
                enabled = baseUrl.isNotBlank() && modelName.isNotBlank(),
                modifier = Modifier.testTag("ai_api_save_button")
            ) {
                Text("保存")
            }
        }
    )
}
