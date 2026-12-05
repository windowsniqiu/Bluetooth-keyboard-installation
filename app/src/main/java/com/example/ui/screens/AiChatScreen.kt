package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import com.example.ai.ModelProbeResult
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
    modelProbes: Map<String, ModelProbeResult> = emptyMap(),
    hapticEnabled: Boolean,
    mcpEnabled: Boolean = true,
    hasCustomBackground: Boolean = false,
    onSelectProfile: (Long) -> Unit,
    onSetThinkingLevel: (AiThinkingLevel) -> Unit,
    onSetMcpEnabled: (Boolean) -> Unit = {},
    onSwitchModel: (Long, String) -> Unit = { _, _ -> },
    onImportModels: (Long, List<String>, String?) -> Unit = { _, _, _ -> },
    onProbeModel: (AiApiProfileEntity, String) -> Unit = { _, _ -> },
    onProbeAllModels: (AiApiProfileEntity) -> Unit = {},
    onSaveProfile: (AiApiProfileEntity) -> Unit,
    onDeleteProfile: (Long) -> Unit,
    onTestProfile: (AiApiProfileEntity, (Boolean, String) -> Unit) -> Unit,
    onFetchModels: (String, AiApiFormat, String, (Result<List<String>>) -> Unit) -> Unit,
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
    val activeImportedModels = remember(activeProfile) {
        if (activeProfile != null) AiChatClient.decodeImportedModels(activeProfile) else emptyList()
    }
    var promptDraft by rememberSaveable { mutableStateOf("") }
    var showApiManagerDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<AiApiProfileEntity?>(null) }
    var showProfileDropdown by remember { mutableStateOf(false) }
    var showThinkingDropdown by remember { mutableStateOf(false) }
    var showChatModelSwitcher by remember { mutableStateOf(false) }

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

                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = if (mcpEnabled) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        },
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clip(MaterialTheme.shapes.small)
                            .border(
                                width = 1.dp,
                                color = if (mcpEnabled) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                shape = MaterialTheme.shapes.small
                            )
                            .clickable {
                                haptics.tap()
                                onSetMcpEnabled(!mcpEnabled)
                            }
                            .testTag("ai_mcp_toggle_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Hub,
                                contentDescription = "切换 MCP 工具调用",
                                tint = if (mcpEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (mcpEnabled) "MCP 开" else "MCP 关",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (mcpEnabled) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                softWrap = false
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
                        text = if (mcpEnabled) {
                            "已接入 MCP 工具 · 可让 AI 直接查看状态、编排并运行脚本或发送按键"
                        } else {
                            "可在下方发送按钮左侧切换思考深度，回复支持一键发送到电脑"
                        },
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
                                        text = "处理中",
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
                if (activeProfile != null) {
                    val activeProbe = modelProbes["${activeProfile.id}::${activeProfile.modelName.trim()}"]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 10.dp, top = 7.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                                .clickable {
                                    haptics.tap()
                                    showChatModelSwitcher = true
                                }
                                .testTag("ai_chat_model_switcher")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = activeProfile.modelName,
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (activeImportedModels.size > 1) {
                                        Text(
                                            text = "(${activeImportedModels.size})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Filled.ArrowDropDown,
                                    contentDescription = "在聊天框切换模型",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = when {
                                activeProbe?.available == true -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                activeProbe?.available == false -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            },
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(
                                    width = 1.dp,
                                    color = when {
                                        activeProbe?.available == true -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                        activeProbe?.available == false -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    },
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable(enabled = activeProbe?.isTesting != true) {
                                    haptics.tap()
                                    onProbeModel(activeProfile, activeProfile.modelName)
                                }
                                .testTag("ai_chat_probe_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                when {
                                    activeProbe?.isTesting == true -> {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(13.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Text(
                                            text = "测速中",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    activeProbe?.available == true -> {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary)
                                        )
                                        Text(
                                            text = "可用 ${activeProbe.latencyMs ?: 0}ms",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    activeProbe?.available == false -> {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.error)
                                        )
                                        Text(
                                            text = "不可用${activeProbe.latencyMs?.let { " ${it}ms" } ?: ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    else -> {
                                        Icon(
                                            imageVector = Icons.Filled.Speed,
                                            contentDescription = "测试可用性与延迟",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "测速",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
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
            onFetchModels = onFetchModels,
            onSave = { saved ->
                onSaveProfile(saved)
                editingProfile = null
            }
        )
    }

    if (showChatModelSwitcher && activeProfile != null) {
        AiChatModelSwitcherDialog(
            activeProfile = activeProfile,
            allProfiles = profiles,
            modelProbes = modelProbes,
            onDismiss = { showChatModelSwitcher = false },
            onSwitchModel = { profileId, model ->
                haptics.tap()
                onSwitchModel(profileId, model)
                showChatModelSwitcher = false
            },
            onProbeModel = { profile, model ->
                haptics.tap()
                onProbeModel(profile, model)
            },
            onProbeAll = {
                haptics.tap()
                onProbeAllModels(activeProfile)
            },
            onFetchModels = onFetchModels,
            onImportModels = { imported ->
                onImportModels(activeProfile.id, imported, imported.firstOrNull())
            },
            onManageApis = {
                showChatModelSwitcher = false
                showApiManagerDialog = true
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
    var showThinking by remember(message.id) { mutableStateOf(true) }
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
                                        text = "思考与执行过程 (${message.thinkingContent.length} 字)",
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiApiEditDialog(
    initialProfile: AiApiProfileEntity,
    onDismiss: () -> Unit,
    onTest: (AiApiProfileEntity, (Boolean, String) -> Unit) -> Unit,
    onFetchModels: (String, AiApiFormat, String, (Result<List<String>>) -> Unit) -> Unit,
    onSave: (AiApiProfileEntity) -> Unit
) {
    var name by remember(initialProfile) { mutableStateOf(initialProfile.name) }
    var format by remember(initialProfile) { mutableStateOf(AiApiFormat.fromRaw(initialProfile.format)) }
    var baseUrl by remember(initialProfile) { mutableStateOf(initialProfile.baseUrl) }
    var apiKey by remember(initialProfile) { mutableStateOf(initialProfile.apiKey) }
    var modelName by remember(initialProfile) { mutableStateOf(initialProfile.modelName) }
    var importedModels by remember(initialProfile) {
        mutableStateOf(AiChatClient.decodeImportedModels(initialProfile))
    }
    var systemPrompt by remember(initialProfile) { mutableStateOf(initialProfile.systemPrompt) }
    var showKey by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }
    var testMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var fetchedModels by remember(initialProfile) { mutableStateOf<List<String>>(emptyList()) }
    var isFetchingModels by remember { mutableStateOf(false) }
    var fetchStatus by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var showModelPickerDialog by remember { mutableStateOf(false) }

    val resolvedPreview = remember(baseUrl, format, modelName) {
        AiChatClient.resolveEndpointUrl(baseUrl, format, modelName)
    }

    fun buildDraft(): AiApiProfileEntity {
        val active = modelName.trim()
        val encoded = AiChatClient.encodeImportedModels(importedModels, active)
        return initialProfile.copy(
            name = name.trim().ifEmpty { active.ifEmpty { "自定义 AI" } },
            format = format.raw,
            baseUrl = baseUrl.trim(),
            apiKey = apiKey.trim(),
            modelName = active,
            importedModelsJson = encoded,
            systemPrompt = systemPrompt.trim()
        )
    }

    fun triggerFetchModels() {
        if (isFetchingModels || baseUrl.isBlank()) return
        isFetchingModels = true
        fetchStatus = null
        onFetchModels(baseUrl, format, apiKey) { result ->
            isFetchingModels = false
            result.fold(
                onSuccess = { models ->
                    fetchedModels = models
                    fetchStatus = true to "已拉取 ${models.size} 个模型，可勾选多个导入"
                    if (modelName.isBlank() && models.isNotEmpty()) {
                        modelName = models.first()
                    }
                    if (models.size > 1) {
                        showModelPickerDialog = true
                    } else if (models.size == 1) {
                        val single = models.first()
                        modelName = single
                        importedModels = (importedModels + single).distinct()
                    }
                },
                onFailure = { err ->
                    fetchStatus = false to (err.message ?: "拉取模型失败")
                }
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initialProfile.id == 0L) "添加自定义 AI API" else "编辑 AI API")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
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
                            fetchedModels = emptyList()
                            fetchStatus = null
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
                            fetchedModels = emptyList()
                            fetchStatus = null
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
                            fetchedModels = emptyList()
                            fetchStatus = null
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
                            onClick = {
                                format = item
                                fetchedModels = emptyList()
                                fetchStatus = null
                            },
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
                    onValueChange = {
                        baseUrl = it
                        fetchedModels = emptyList()
                        fetchStatus = null
                    },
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = modelName,
                        onValueChange = { modelName = it },
                        label = { Text("默认模型 (Model ID)") },
                        placeholder = { Text("点右侧拉取可导入多个") },
                        singleLine = true,
                        trailingIcon = if (fetchedModels.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = { showModelPickerDialog = true },
                                    modifier = Modifier.testTag("ai_open_model_picker_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ArrowDropDown,
                                        contentDescription = "多选导入模型"
                                    )
                                }
                            }
                        } else null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_api_model_input")
                    )

                    FilledTonalButton(
                        onClick = { triggerFetchModels() },
                        enabled = baseUrl.isNotBlank() && !isFetchingModels,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("ai_fetch_models_button")
                    ) {
                        if (isFetchingModels) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "拉取并导入模型",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("拉取", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                fetchStatus?.let { (ok, msg) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (ok && fetchedModels.isNotEmpty()) {
                                    Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { showModelPickerDialog = true }
                                } else {
                                    Modifier
                                }
                            )
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (ok && fetchedModels.isNotEmpty()) "$msg · 点击勾选导入" else msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (importedModels.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "已导入模型 (${importedModels.size}) · 点击设为默认",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            importedModels.forEach { item ->
                                val isActive = item == modelName.trim()
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isActive) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                    },
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(
                                            width = if (isActive) 1.5.dp else 1.dp,
                                            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable { modelName = item }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = item,
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                            color = if (isActive) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (importedModels.size > 1) {
                                            IconButton(
                                                onClick = {
                                                    val remaining = importedModels.filter { it != item }
                                                    importedModels = remaining
                                                    if (modelName.trim() == item && remaining.isNotEmpty()) {
                                                        modelName = remaining.first()
                                                    }
                                                },
                                                modifier = Modifier.size(18.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = "移除模型 $item",
                                                    modifier = Modifier.size(12.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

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
                            Text("测速中...")
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Speed,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("测可用与延迟")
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
                enabled = baseUrl.isNotBlank() && (modelName.isNotBlank() || importedModels.isNotEmpty()),
                modifier = Modifier.testTag("ai_api_save_button")
            ) {
                Text("保存")
            }
        }
    )

    if (showModelPickerDialog && fetchedModels.isNotEmpty()) {
        AiModelMultiPickerDialog(
            models = fetchedModels,
            initialSelected = (importedModels + modelName.trim()).filter { it.isNotBlank() }.toSet(),
            onConfirm = { chosenList ->
                val untouched = importedModels.filter { it !in fetchedModels }
                val merged = (untouched + chosenList).distinct()
                importedModels = merged
                if (modelName.isBlank() || modelName.trim() !in merged) {
                    modelName = merged.firstOrNull().orEmpty()
                }
                showModelPickerDialog = false
            },
            onDismiss = { showModelPickerDialog = false }
        )
    }
}

@Composable
private fun AiChatModelSwitcherDialog(
    activeProfile: AiApiProfileEntity,
    allProfiles: List<AiApiProfileEntity>,
    modelProbes: Map<String, ModelProbeResult>,
    onDismiss: () -> Unit,
    onSwitchModel: (Long, String) -> Unit,
    onProbeModel: (AiApiProfileEntity, String) -> Unit,
    onProbeAll: () -> Unit,
    onFetchModels: (String, AiApiFormat, String, (Result<List<String>>) -> Unit) -> Unit,
    onImportModels: (List<String>) -> Unit,
    onManageApis: () -> Unit
) {
    val activeModels = remember(activeProfile) { AiChatClient.decodeImportedModels(activeProfile) }
    var searchQuery by remember { mutableStateOf("") }
    var isFetching by remember { mutableStateOf(false) }
    var fetchError by remember { mutableStateOf<String?>(null) }
    var fetchedForImport by remember { mutableStateOf<List<String>?>(null) }

    val filteredModels = remember(activeModels, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) activeModels else activeModels.filter { it.contains(q, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("切换模型与测速", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${activeProfile.name} · 共 ${activeModels.size} 个已导入模型",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onProbeAll,
                        enabled = activeModels.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                            .testTag("ai_probe_all_models_button")
                    ) {
                        Icon(Icons.Filled.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("全部测速", style = MaterialTheme.typography.labelMedium)
                    }

                    OutlinedButton(
                        onClick = {
                            if (isFetching) return@OutlinedButton
                            isFetching = true
                            fetchError = null
                            onFetchModels(
                                activeProfile.baseUrl,
                                AiApiFormat.fromRaw(activeProfile.format),
                                activeProfile.apiKey
                            ) { result ->
                                isFetching = false
                                result.fold(
                                    onSuccess = { list -> fetchedForImport = list },
                                    onFailure = { err -> fetchError = err.message ?: "拉取模型失败" }
                                )
                            }
                        },
                        enabled = !isFetching,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                            .testTag("ai_switcher_fetch_import_button")
                    ) {
                        if (isFetching) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(4.dp))
                            Text("拉取中", style = MaterialTheme.typography.labelMedium)
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("拉取导入更多", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                fetchError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (activeModels.size > 4) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("搜索已导入模型...") },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 310.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredModels, key = { "active_$it" }) { model ->
                        val isSelected = model == activeProfile.modelName
                        val probe = modelProbes["${activeProfile.id}::$model"]
                        Surface(
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onSwitchModel(activeProfile.id, model) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = model,
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isSelected) {
                                            Text(
                                                text = "当前",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Text(
                                        text = when {
                                            probe?.isTesting == true -> "正在测试可用性与延迟..."
                                            probe?.available == true -> "可用 · ${probe.latencyMs ?: 0}ms"
                                            probe?.available == false -> "不可用 (${probe.latencyMs ?: 0}ms) · ${probe.message}"
                                            else -> "未测速"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when {
                                            probe?.available == true -> MaterialTheme.colorScheme.primary
                                            probe?.available == false -> MaterialTheme.colorScheme.error
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                IconButton(
                                    onClick = { onProbeModel(activeProfile, model) },
                                    enabled = probe?.isTesting != true,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    if (probe?.isTesting == true) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.Speed,
                                            contentDescription = "测速 $model",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val otherProfiles = allProfiles.filter { it.id != activeProfile.id }
                    if (otherProfiles.isNotEmpty() && searchQuery.isBlank()) {
                        item(key = "other_profiles_header") {
                            Text(
                                text = "其他已保存接口的模型",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        otherProfiles.forEach { other ->
                            val otherModels = AiChatClient.decodeImportedModels(other)
                            items(otherModels, key = { "other_${other.id}_$it" }) { model ->
                                val probe = modelProbes["${other.id}::$model"]
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                        .clickable { onSwitchModel(other.id, model) }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = model,
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = buildString {
                                                    append(other.name)
                                                    when {
                                                        probe?.isTesting == true -> append(" · 测速中...")
                                                        probe?.available == true -> append(" · 可用 ${probe.latencyMs ?: 0}ms")
                                                        probe?.available == false -> append(" · 不可用")
                                                    }
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = when {
                                                    probe?.available == true -> MaterialTheme.colorScheme.primary
                                                    probe?.available == false -> MaterialTheme.colorScheme.error
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = { onProbeModel(other, model) },
                                            enabled = probe?.isTesting != true,
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            if (probe?.isTesting == true) {
                                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Filled.Speed,
                                                    contentDescription = "测速 $model",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onManageApis) {
                Text("管理 API")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        }
    )

    val fetched = fetchedForImport
    if (fetched != null) {
        AiModelMultiPickerDialog(
            models = fetched,
            initialSelected = activeModels.toSet(),
            onConfirm = { selected ->
                onImportModels(selected)
                fetchedForImport = null
            },
            onDismiss = { fetchedForImport = null }
        )
    }
}

@Composable
private fun AiModelMultiPickerDialog(
    models: List<String>,
    initialSelected: Set<String>,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedModels by remember(models, initialSelected) {
        mutableStateOf(initialSelected.intersect(models.toSet()))
    }
    val filteredModels = remember(models, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) models else models.filter { it.contains(q, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("勾选导入模型 (${selectedModels.size}/${models.size})") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("搜索模型名称...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_model_search_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { selectedModels = selectedModels + filteredModels },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("全选当前 (${filteredModels.size})", style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(
                        onClick = { selectedModels = selectedModels - filteredModels.toSet() },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("取消当前", style = MaterialTheme.typography.labelSmall)
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 290.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (filteredModels.isEmpty()) {
                        item {
                            Text(
                                text = "没有匹配的模型",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        items(filteredModels, key = { it }) { model ->
                            val isSelected = model in selectedModels
                            Surface(
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        selectedModels = if (isSelected) {
                                            selectedModels - model
                                        } else {
                                            selectedModels + model
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { checked ->
                                            selectedModels = if (checked) {
                                                selectedModels + model
                                            } else {
                                                selectedModels - model
                                            }
                                        }
                                    )
                                    Text(
                                        text = model,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f)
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
                Text("取消")
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(models.filter { it in selectedModels }) },
                enabled = selectedModels.isNotEmpty(),
                modifier = Modifier.testTag("ai_confirm_import_models_button")
            ) {
                Text("导入已选 (${selectedModels.size})")
            }
        }
    )
}
