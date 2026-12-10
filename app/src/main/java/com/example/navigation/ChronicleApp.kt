package com.example.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.core.common.AppContainer
import com.example.core.i18n.ChronicleStrings
import com.example.design.ChronicleColors
import com.example.design.ChronicleDivider
import com.example.design.ChronicleLiquidBackdrop
import com.example.design.ChronicleShapes
import com.example.feature.archive.ArchiveScreen
import com.example.feature.archive.ArchiveViewModel
import com.example.feature.control.ControlScreen
import com.example.feature.control.ControlViewModel
import com.example.feature.creation.CreationScreen
import com.example.feature.creation.CreationViewModel
import com.example.feature.session.SessionScreen
import com.example.feature.session.SessionViewModel
import com.example.feature.world.WorldPanelViewModel
import com.example.feature.world.WorldsHubScreen
import kotlinx.coroutines.launch

object ChronicleRoutes {
    const val ARCHIVE = "archive"
    const val CREATION = "creation"
    const val EDIT_SESSION = "edit/{sessionId}"
    const val WORLDS = "worlds"
    const val CONTROL = "control"
    const val SESSION = "session/{sessionId}"

    fun editRoute(sessionId: String) = "edit/$sessionId"
    fun sessionRoute(sessionId: String) = "session/$sessionId"
}

private data class BottomTabItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun ChronicleApp(container: AppContainer) {
    val prefs by container.preferences.state.collectAsStateWithLifecycle(
        initialValue = com.example.core.prefs.AppPreferencesState()
    )
    val strings = remember(prefs.language) { ChronicleStrings.forLanguage(prefs.language) }
    val scope = rememberCoroutineScope()
    var splashDismissed by remember { mutableStateOf(false) }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ChronicleRoutes.ARCHIVE

    val showMainChrome = currentRoute in setOf(
        ChronicleRoutes.ARCHIVE,
        ChronicleRoutes.CREATION,
        ChronicleRoutes.WORLDS,
        ChronicleRoutes.CONTROL
    )

    val tabs = remember(strings) {
        listOf(
            BottomTabItem(ChronicleRoutes.ARCHIVE, strings.navArchive, Icons.Filled.Inventory2, Icons.Outlined.Inventory2, "nav_archive"),
            BottomTabItem(ChronicleRoutes.CREATION, strings.navCreation, Icons.Filled.AddCircle, Icons.Outlined.AddCircleOutline, "nav_creation"),
            BottomTabItem(ChronicleRoutes.WORLDS, strings.navWorlds, Icons.Filled.Public, Icons.Outlined.Public, "nav_worlds"),
            BottomTabItem(ChronicleRoutes.CONTROL, strings.navControl, Icons.Filled.Tune, Icons.Outlined.Tune, "nav_control")
        )
    }

    ChronicleLiquidBackdrop(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (showMainChrome && isWideScreen) {
                    NavigationRail(
                        containerColor = ChronicleColors.Obsidian.copy(alpha = 0.80f),
                        contentColor = ChronicleColors.SoftWhite,
                        modifier = Modifier.statusBarsPadding().navigationBarsPadding()
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(ChronicleRoutes.ARCHIVE) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ChronicleColors.SoftWhite,
                                    selectedTextColor = ChronicleColors.DustyRose,
                                    indicatorColor = ChronicleColors.MutedViolet.copy(alpha = 0.85f),
                                    unselectedIconColor = ChronicleColors.TextMuted,
                                    unselectedTextColor = ChronicleColors.TextMuted
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                    bottomBar = {
                        if (showMainChrome && !isWideScreen) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                ChronicleColors.ObsidianElevated.copy(alpha = 0.82f),
                                                ChronicleColors.Midnight.copy(alpha = 0.94f)
                                            )
                                        )
                                    )
                                    .navigationBarsPadding()
                            ) {
                                ChronicleDivider()
                                NavigationBar(
                                    containerColor = Color.Transparent,
                                    tonalElevation = 0.dp,
                                    windowInsets = WindowInsets(0.dp)
                                ) {
                                    tabs.forEach { tab ->
                                        val selected = currentRoute == tab.route
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = {
                                                navController.navigate(tab.route) {
                                                    popUpTo(ChronicleRoutes.ARCHIVE) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = {
                                                Text(tab.label, style = MaterialTheme.typography.labelSmall)
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = ChronicleColors.SoftWhite,
                                                selectedTextColor = ChronicleColors.DustyRose,
                                                indicatorColor = ChronicleColors.MutedViolet,
                                                unselectedIconColor = ChronicleColors.TextMuted,
                                                unselectedTextColor = ChronicleColors.TextMuted
                                            ),
                                            modifier = Modifier.testTag(tab.testTag)
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = ChronicleRoutes.ARCHIVE,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        composable(ChronicleRoutes.ARCHIVE) {
                            val vm: ArchiveViewModel = viewModel(factory = ArchiveViewModel.Factory(container))
                            ArchiveScreen(
                                viewModel = vm,
                                strings = strings,
                                compactCards = prefs.compactArchiveCards,
                                onCreateSession = {
                                    navController.navigate(ChronicleRoutes.CREATION) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenSession = { sid ->
                                    navController.navigate(ChronicleRoutes.sessionRoute(sid))
                                },
                                onEditSession = { sid ->
                                    navController.navigate(ChronicleRoutes.editRoute(sid))
                                }
                            )
                        }

                        composable(ChronicleRoutes.CREATION) {
                            val vm: CreationViewModel = viewModel(
                                factory = CreationViewModel.Factory(container, editSessionId = null)
                            )
                            CreationScreen(
                                viewModel = vm,
                                strings = strings,
                                showBackButton = false,
                                onBack = { navController.popBackStack() },
                                onSessionSaved = { newSid ->
                                    navController.navigate(ChronicleRoutes.sessionRoute(newSid)) {
                                        popUpTo(ChronicleRoutes.ARCHIVE)
                                    }
                                }
                            )
                        }

                        composable(
                            route = ChronicleRoutes.EDIT_SESSION,
                            arguments = listOf(navArgument("sessionId") { type = NavType.StringType })
                        ) { entry ->
                            val sid = entry.arguments?.getString("sessionId") ?: return@composable
                            val vm: CreationViewModel = viewModel(
                                key = "edit_$sid",
                                factory = CreationViewModel.Factory(container, editSessionId = sid)
                            )
                            CreationScreen(
                                viewModel = vm,
                                strings = strings,
                                showBackButton = true,
                                onBack = { navController.popBackStack() },
                                onSessionSaved = { navController.popBackStack() }
                            )
                        }

                        composable(ChronicleRoutes.WORLDS) {
                            val archiveVm: ArchiveViewModel = viewModel(factory = ArchiveViewModel.Factory(container))
                            val archiveState by archiveVm.uiState.collectAsStateWithLifecycle()
                            val worldVm: WorldPanelViewModel = viewModel(
                                key = "worlds_hub",
                                factory = WorldPanelViewModel.Factory(
                                    container,
                                    prefs.selectedWorldSessionId ?: archiveState.items.firstOrNull()?.session?.id.orEmpty()
                                )
                            )
                            WorldsHubScreen(
                                sessions = archiveState.items,
                                selectedSessionId = prefs.selectedWorldSessionId,
                                onSelectSession = { sid ->
                                    scope.launch { container.preferences.setSelectedWorldSessionId(sid) }
                                    worldVm.setSessionId(sid)
                                },
                                onOpenSession = { sid ->
                                    navController.navigate(ChronicleRoutes.sessionRoute(sid))
                                },
                                onCreateSession = {
                                    navController.navigate(ChronicleRoutes.CREATION)
                                },
                                worldPanelViewModel = worldVm,
                                strings = strings
                            )
                        }

                        composable(ChronicleRoutes.CONTROL) {
                            val vm: ControlViewModel = viewModel(factory = ControlViewModel.Factory(container))
                            ControlScreen(
                                viewModel = vm,
                                strings = strings,
                                onOpenWorldMemory = { sid ->
                                    scope.launch { container.preferences.setSelectedWorldSessionId(sid) }
                                    navController.navigate(ChronicleRoutes.WORLDS) {
                                        popUpTo(ChronicleRoutes.ARCHIVE) { saveState = true }
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }

                        composable(
                            route = ChronicleRoutes.SESSION,
                            arguments = listOf(navArgument("sessionId") { type = NavType.StringType })
                        ) { entry ->
                            val sid = entry.arguments?.getString("sessionId") ?: return@composable
                            val sessionVm: SessionViewModel = viewModel(
                                key = "session_$sid",
                                factory = SessionViewModel.Factory(container, sid)
                            )
                            val worldVm: WorldPanelViewModel = viewModel(
                                key = "world_drawer_$sid",
                                factory = WorldPanelViewModel.Factory(container, sid)
                            )
                            SessionScreen(
                                sessionViewModel = sessionVm,
                                worldPanelViewModel = worldVm,
                                strings = strings,
                                onBackToArchive = { navController.popBackStack() },
                                onEditSession = { editSid ->
                                    navController.navigate(ChronicleRoutes.editRoute(editSid))
                                }
                            )
                        }
                    }
                }
            }
        }

        // Atmospheric CHRONICLE Splash Overlay
        AnimatedVisibility(
            visible = prefs.showSplashScreen && !splashDismissed,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            ChronicleSplashOverlay(
                onDismiss = { splashDismissed = true }
            )
        }
    }
}

@Composable
private fun ChronicleSplashOverlay(onDismiss: () -> Unit) {
    ChronicleLiquidBackdrop(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onDismiss)
            .testTag("chronicle_splash_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_izenox_splash),
                    contentDescription = "IZENOX splash",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(ChronicleShapes.CardLarge)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .clip(ChronicleShapes.Pill)
                    .background(ChronicleColors.GlassGlowCardBrush)
                    .border(1.dp, ChronicleColors.GlassActiveRimBrush, ChronicleShapes.Pill)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "✦",
                    style = MaterialTheme.typography.titleMedium,
                    color = ChronicleColors.DustyRose
                )
                Text(
                    text = "Нажмите, чтобы продолжить",
                    style = MaterialTheme.typography.labelLarge,
                    color = ChronicleColors.SoftWhite
                )
            }
        }
    }
}
