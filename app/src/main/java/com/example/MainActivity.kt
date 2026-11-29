package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.BluetoothConnectionSheet
import com.example.ui.components.HidStatusTopBar
import com.example.ui.screens.KeyboardScreen
import com.example.ui.screens.ScriptsScreen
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
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BlueDeckTheme {
                BlueDeckApp()
            }
        }
    }
}

@Composable
fun BlueDeckApp() {
    val context = LocalContext.current
    val viewModel: MainViewModel = viewModel(factory = MainViewModel.provideFactory(context))
    val hidState by viewModel.hidState.collectAsStateWithLifecycle()
    val touchpadSettings by viewModel.touchpadSettings.collectAsStateWithLifecycle()
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    val macroScripts by viewModel.macroScripts.collectAsStateWithLifecycle()
    val keyboardState by viewModel.keyboardState.collectAsStateWithLifecycle()
    val macroExecution by viewModel.macroExecution.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 680.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.navigationBars,
            topBar = {
                HidStatusTopBar(
                    hidState = hidState,
                    onOpenBluetoothSheet = {
                        viewModel.refreshBluetooth()
                        showBluetoothSheet = true
                    },
                    onPanicRelease = { viewModel.releaseAllKeys() }
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    Column {
                        androidx.compose.material3.HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            DeckDestination.entries.forEach { dest ->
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
                                            style = MaterialTheme.typography.labelMedium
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
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        DeckDestination.entries.forEach { dest ->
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
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = DeckDestination.KEYBOARD.route,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 900.dp)
                    ) {
                        composable(DeckDestination.KEYBOARD.route) {
                            KeyboardScreen(
                                state = keyboardState,
                                hapticEnabled = touchpadSettings.hapticFeedback,
                                onQuickTextChange = viewModel::updateQuickText,
                                onSendQuickText = viewModel::sendQuickText,
                                onToggleModifier = viewModel::toggleModifier,
                                onTapKey = viewModel::tapKey,
                                onTapConsumerKey = viewModel::tapConsumerKey,
                                onLayoutModeChange = viewModel::setKeyboardLayoutMode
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
                                onUpdatePointerSensitivity = viewModel::updatePointerSensitivity,
                                onUpdateScrollSensitivity = viewModel::updateScrollSensitivity,
                                onSetNaturalScroll = viewModel::setNaturalScroll,
                                onSetTapToClick = viewModel::setTapToClick,
                                onSetHapticFeedback = viewModel::setHapticFeedback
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
                                onRunScript = viewModel::runScript,
                                onStopScript = viewModel::stopScript,
                                onSaveScript = viewModel::saveScript,
                                onDuplicateScript = viewModel::duplicateScript,
                                onDeleteScript = viewModel::deleteScript
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBluetoothSheet) {
        BluetoothConnectionSheet(
            hidState = hidState,
            requiredPermissions = viewModel.requiredPermissions(),
            onDismiss = { showBluetoothSheet = false },
            onPermissionsGranted = viewModel::onPermissionsResult,
            onRefresh = viewModel::refreshBluetooth,
            onConnectHost = viewModel::connectHost,
            onDisconnectHost = viewModel::disconnectHost
        )
    }
}
