package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.boot.BootLoadingManager
import com.example.boot.ResolvedBootPlan
import com.example.data.BackgroundMediaType
import com.example.ui.components.BluetoothConnectionSheet
import com.example.ui.components.BootLoadingOverlay
import com.example.ui.components.CustomBackgroundLayer
import com.example.ui.components.HidStatusTopBar
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.CustomPadEditorOverlay
import com.example.ui.screens.CustomPadPlayOverlay
import com.example.ui.screens.CustomPadScreen
import com.example.ui.screens.KeyboardScreen
import com.example.ui.screens.ScriptsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShortcutsScreen
import com.example.ui.screens.TouchpadScreen
import com.example.ui.theme.BlueDeckTheme
import com.example.viewmodel.MainViewModel

enum class DeckDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    KEYBOARD(
        route = "keyboard",
        labelRes = R.string.nav_keyboard,
        selectedIcon = Icons.Filled.Keyboard,
        unselectedIcon = Icons.Outlined.Keyboard,
        testTag = "nav_tab_keyboard"
    ),
    TOUCHPAD(
        route = "touchpad",
        labelRes = R.string.nav_touchpad,
        selectedIcon = Icons.Filled.TouchApp,
        unselectedIcon = Icons.Outlined.TouchApp,
        testTag = "nav_tab_touchpad"
    ),
    SHORTCUTS(
        route = "shortcuts",
        labelRes = R.string.nav_shortcuts,
        selectedIcon = Icons.Filled.Bolt,
        unselectedIcon = Icons.Outlined.Bolt,
        testTag = "nav_tab_shortcuts"
    ),
    SCRIPTS(
        route = "scripts",
        labelRes = R.string.nav_scripts,
        selectedIcon = Icons.Filled.Terminal,
        unselectedIcon = Icons.Outlined.Terminal,
        testTag = "nav_tab_scripts"
    ),
    CUSTOM_PAD(
        route = "custom_pad",
        labelRes = R.string.nav_custom_pad,
        selectedIcon = Icons.Filled.SportsEsports,
        unselectedIcon = Icons.Outlined.SportsEsports,
        testTag = "nav_tab_custom_pad"
    ),
    AI(
        route = "ai",
        labelRes = R.string.nav_ai,
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_tab_ai"
    ),
    SETTINGS(
        route = "settings",
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_tab_settings"
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val viewModel: MainViewModel = viewModel(factory = MainViewModel.provideFactory(context))
            val touchpadSettings by viewModel.touchpadSettings.collectAsStateWithLifecycle()
            val isAppReady by viewModel.isAppReady.collectAsStateWithLifecycle()

            val bootMayBeEnabled = remember { BootLoadingManager.peekEnabled(context) }
            var showBootOverlay by remember { mutableStateOf(bootMayBeEnabled) }
            val bootPlan by produceState<ResolvedBootPlan?>(initialValue = null, key1 = bootMayBeEnabled) {
                value = if (bootMayBeEnabled) {
                    BootLoadingManager.loadPlan(context)
                } else {
                    ResolvedBootPlan()
                }
            }

            BlueDeckTheme(
                themeMode = touchpadSettings.themeMode,
                themeColor = touchpadSettings.themeColor,
                customThemeColorArgb = touchpadSettings.customThemeColorArgb
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    BlueDeckApp(viewModel = viewModel)

                    if (showBootOverlay) {
                        val resolvedPlan = bootPlan
                        if (resolvedPlan == null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(100f)
                                    .background(Color(0xFF141619))
                            )
                        } else if (resolvedPlan.isActive) {
                            BootLoadingOverlay(
                                plan = resolvedPlan,
                                isAppReady = isAppReady,
                                onDismissed = { showBootOverlay = false }
                            )
                        } else {
                            LaunchedEffect(resolvedPlan) {
                                showBootOverlay = false
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BlueDeckApp(viewModel: MainViewModel) {
    val hidState by viewModel.hidState.collectAsStateWithLifecycle()
    val touchpadSettings by viewModel.touchpadSettings.collectAsStateWithLifecycle()
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    val macroScripts by viewModel.macroScripts.collectAsStateWithLifecycle()
    val keyboardState by viewModel.keyboardState.collectAsStateWithLifecycle()
    val macroExecution by viewModel.macroExecution.collectAsStateWithLifecycle()
    val customPads by viewModel.customPads.collectAsStateWithLifecycle()
    val selectedCustomPadId by viewModel.selectedCustomPadId.collectAsStateWithLifecycle()
    val editingCustomPad by viewModel.editingCustomPad.collectAsStateWithLifecycle()
    val playingCustomPad by viewModel.playingCustomPad.collectAsStateWithLifecycle()
    val mcpStatus by viewModel.mcpStatus.collectAsStateWithLifecycle()
    val isKeepAliveRunning by viewModel.isKeepAliveRunning.collectAsStateWithLifecycle()
    val aiApiProfiles by viewModel.aiApiProfiles.collectAsStateWithLifecycle()
    val aiChatMessages by viewModel.aiChatMessages.collectAsStateWithLifecycle()
    val aiChatState by viewModel.aiChatState.collectAsStateWithLifecycle()
    val aiModelProbes by viewModel.aiModelProbes.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAppForegrounded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val visibleDestinations = remember(touchpadSettings.aiAssistantEnabled) {
        if (touchpadSettings.aiAssistantEnabled) {
            DeckDestination.entries
        } else {
            DeckDestination.entries.filter { it != DeckDestination.AI }
        }
    }

    var showBluetoothSheet by remember { mutableStateOf(false) }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(touchpadSettings.aiAssistantEnabled, currentDestination?.route) {
        if (!touchpadSettings.aiAssistantEnabled && currentDestination?.route == DeckDestination.AI.route) {
            navigateToTab(DeckDestination.KEYBOARD.route)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isLandscape = maxWidth > maxHeight
        val useNavigationRail = isLandscape || maxWidth >= 600.dp
        val isCompactLandscape = isLandscape && maxHeight < 520.dp
        val activeBackground = remember(touchpadSettings, isLandscape) {
            touchpadSettings.resolveBackground(isLandscape)
        }
        val hasBackground = activeBackground.type != BackgroundMediaType.NONE

        CustomBackgroundLayer(
            media = activeBackground,
            opacity = touchpadSettings.backgroundOpacity,
            blurDp = touchpadSettings.backgroundBlur
        )

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = if (hasBackground) Color.Transparent else MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.navigationBars,
            topBar = {
                HidStatusTopBar(
                    hidState = hidState,
                    mcpStatus = mcpStatus,
                    isCompactLandscape = isCompactLandscape,
                    hasCustomBackground = hasBackground,
                    onOpenBluetoothSheet = {
                        viewModel.refreshBluetooth()
                        showBluetoothSheet = true
                    },
                    onOpenMcpSettings = {
                        navigateToTab(DeckDestination.SETTINGS.route)
                    },
                    onPanicRelease = { viewModel.releaseAllKeys() }
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        NavigationBar(
                            containerColor = if (hasBackground) {
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            visibleDestinations.forEach { dest ->
                                val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = if (visibleDestinations.size > 6) 9.5.sp else 10.sp
                                            ),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = if (hasBackground) {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Left))
                    ) {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState())
                        ) {
                            visibleDestinations.forEach { dest ->
                                val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Right)),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = DeckDestination.KEYBOARD.route,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 960.dp)
                    ) {
                        composable(DeckDestination.KEYBOARD.route) {
                            KeyboardScreen(
                                state = keyboardState,
                                hapticEnabled = touchpadSettings.hapticFeedback,
                                onQuickTextChange = viewModel::updateQuickText,
                                onSendQuickText = viewModel::sendQuickText,
                                onTapModifier = viewModel::tapModifier,
                                onSetModifierLock = viewModel::setModifierLockMode,
                                onTapKey = viewModel::tapKey,
                                onTapConsumerKey = viewModel::tapConsumerKey,
                                onLayoutModeChange = viewModel::setKeyboardLayoutMode,
                                hasCustomBackground = hasBackground
                            )
                        }
                        composable(DeckDestination.TOUCHPAD.route) {
                            TouchpadScreen(
                                settings = touchpadSettings,
                                onMovePointer = viewModel::sendMouseMove,
                                onButtonsStateChange = viewModel::sendMouseButtonsState,
                                onScrollWheel = viewModel::sendScrollWheel,
                                onClickButton = viewModel::clickMouseButton,
                                onThreeFingerSwipe = viewModel::triggerThreeFingerSwipe,
                                hasCustomBackground = hasBackground
                            )
                        }
                        composable(DeckDestination.SHORTCUTS.route) {
                            ShortcutsScreen(
                                shortcuts = shortcuts,
                                hapticEnabled = touchpadSettings.hapticFeedback,
                                onTriggerShortcut = viewModel::triggerShortcut,
                                onSaveShortcut = viewModel::saveShortcut,
                                onDeleteShortcut = viewModel::deleteShortcut
                            )
                        }
                        composable(DeckDestination.SCRIPTS.route) {
                            ScriptsScreen(
                                scripts = macroScripts,
                                executionState = macroExecution,
                                hapticEnabled = touchpadSettings.hapticFeedback,
                                onRunScript = { script, startStepIndex ->
                                    viewModel.runScript(script, startStepIndex)
                                },
                                onPauseScript = viewModel::pauseScript,
                                onResumeScript = viewModel::resumeScript,
                                onJumpToStep = viewModel::jumpToScriptStep,
                                onToggleStepPauseBefore = viewModel::toggleStepPauseBefore,
                                onStopScript = viewModel::stopScript,
                                onSaveScript = viewModel::saveScript,
                                onUpdateScriptSpeed = viewModel::updateScriptSpeed,
                                onDuplicateScript = viewModel::duplicateScript,
                                onDeleteScript = viewModel::deleteScript
                            )
                        }
                        composable(DeckDestination.CUSTOM_PAD.route) {
                            CustomPadScreen(
                                pads = customPads,
                                selectedPadId = selectedCustomPadId,
                                hasCustomBackground = hasBackground,
                                launchMode = touchpadSettings.customPadLaunchMode,
                                touchpadSettings = touchpadSettings,
                                onSetLaunchMode = viewModel::setCustomPadLaunchMode,
                                onSelectPad = viewModel::selectCustomPad,
                                onOpenEditor = viewModel::openCustomPadEditor,
                                onLaunchPad = viewModel::launchCustomPad,
                                onImportPads = viewModel::importCustomPads,
                                onDeletePad = viewModel::deleteCustomPad
                            )
                        }
                        composable(DeckDestination.AI.route) {
                            AiChatScreen(
                                profiles = aiApiProfiles,
                                activeProfileId = touchpadSettings.activeAiApiId,
                                thinkingLevel = touchpadSettings.aiThinkingLevel,
                                messages = aiChatMessages,
                                chatState = aiChatState,
                                modelProbes = aiModelProbes,
                                hapticEnabled = touchpadSettings.hapticFeedback,
                                mcpEnabled = touchpadSettings.aiMcpEnabled,
                                hasCustomBackground = hasBackground,
                                onSelectProfile = viewModel::selectAiApiProfile,
                                onSetThinkingLevel = viewModel::setAiThinkingLevel,
                                onSetMcpEnabled = viewModel::setAiMcpEnabled,
                                onSwitchModel = viewModel::switchAiModel,
                                onImportModels = viewModel::importAiModels,
                                onProbeModel = viewModel::probeAiModel,
                                onProbeAllModels = viewModel::probeAllAiModels,
                                onSaveProfile = viewModel::saveAiApiProfile,
                                onDeleteProfile = viewModel::deleteAiApiProfile,
                                onTestProfile = viewModel::testAiApiProfile,
                                onFetchModels = viewModel::fetchAiModels,
                                onSendMessage = viewModel::sendAiMessage,
                                onStopGeneration = viewModel::stopAiGeneration,
                                onClearChat = viewModel::clearAiChat,
                                onSendTextToHost = viewModel::sendAiTextToHost
                            )
                        }
                        composable(DeckDestination.SETTINGS.route) {
                            SettingsScreen(
                                settings = touchpadSettings,
                                hidState = hidState,
                                mcpStatus = mcpStatus,
                                isKeepAliveRunning = isKeepAliveRunning,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetThemeColor = viewModel::setThemeColor,
                                onSetCustomThemeColor = viewModel::setCustomThemeColor,
                                onSetBackgroundOrientationMode = viewModel::setBackgroundOrientationMode,
                                onPickBackgroundMedia = viewModel::setBackgroundMediaFromUri,
                                onClearBackgroundMedia = viewModel::clearBackgroundMedia,
                                onUpdateBackgroundOpacity = viewModel::updateBackgroundOpacity,
                                onUpdateBackgroundBlur = viewModel::updateBackgroundBlur,
                                onUpdatePointerSensitivity = viewModel::updatePointerSensitivity,
                                onUpdateScrollSensitivity = viewModel::updateScrollSensitivity,
                                onSetNaturalScroll = viewModel::setNaturalScroll,
                                onSetTapToClick = viewModel::setTapToClick,
                                onSetHapticFeedback = viewModel::setHapticFeedback,
                                onSetCustomPadLaunchMode = viewModel::setCustomPadLaunchMode,
                                onSetBackgroundKeepAlive = viewModel::setBackgroundKeepAlive,
                                onSetAutoReconnect = viewModel::setAutoReconnect,
                                onSetHidHeartbeatKeepAlive = viewModel::setHidHeartbeatKeepAlive,
                                onSetAiAssistantEnabled = viewModel::setAiAssistantEnabled,
                                onSetMcpServerEnabled = viewModel::setMcpServerEnabled,
                                onSetMcpServerPort = viewModel::setMcpServerPort,
                                onOpenBluetoothSheet = {
                                    viewModel.refreshBluetooth()
                                    showBluetoothSheet = true
                                },
                                onExportFullBackup = viewModel::exportFullBackup,
                                onImportFullBackup = viewModel::importFullBackup,
                                hasCustomBackground = hasBackground
                            )
                        }
                    }
                }
            }
        }

        val activeEditorPad = editingCustomPad
        val activePlayPad = playingCustomPad
        if (activePlayPad != null) {
            CustomPadPlayOverlay(
                pad = activePlayPad,
                hapticEnabled = touchpadSettings.hapticFeedback,
                onUpdateKeyboard = viewModel::updateGamepadKeyboardState,
                onUpdateMouse = viewModel::updateGamepadMouseState,
                onReleaseAll = viewModel::releaseAllGamepadInput,
                onExit = viewModel::exitCustomPadPlay
            )
        } else if (activeEditorPad != null) {
            CustomPadEditorOverlay(
                initialPad = activeEditorPad,
                hapticEnabled = touchpadSettings.hapticFeedback,
                onDismiss = viewModel::closeCustomPadEditor,
                onSave = { saved ->
                    viewModel.saveCustomPad(saved)
                    viewModel.closeCustomPadEditor()
                }
            )
        }
    }

    if (showBluetoothSheet) {
        BluetoothConnectionSheet(
            hidState = hidState,
            requiredPermissions = viewModel.requiredPermissions(),
            isKeepAliveRunning = isKeepAliveRunning,
            backgroundKeepAliveEnabled = touchpadSettings.backgroundKeepAlive,
            onDismiss = { showBluetoothSheet = false },
            onPermissionsGranted = viewModel::onPermissionsResult,
            onRefresh = viewModel::refreshBluetooth,
            onConnectHost = viewModel::connectHost,
            onDisconnectHost = viewModel::disconnectHost
        )
    }
}
