package com.parlourcards

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.parlourcards.ui.screens.*
import com.parlourcards.ui.theme.AllTableFinishes
import com.parlourcards.ui.theme.EmeraldBaizeTable
import com.parlourcards.ui.theme.ParlorClassicsTheme
import com.parlourcards.viewmodel.ParlorTab
import com.parlourcards.viewmodel.ParlorViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ParlorClassicsApp()
        }
    }
}

private data class ParlorNavItem(
    val tab: ParlorTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val parlorNavItems = listOf(
    ParlorNavItem(ParlorTab.PARLOR, R.string.tab_parlor, Icons.Rounded.Style, Icons.Outlined.Style),
    ParlorNavItem(ParlorTab.RIVALS, R.string.tab_rivals, Icons.Rounded.Face, Icons.Outlined.Face),
    ParlorNavItem(ParlorTab.RULEBOOK, R.string.tab_rules, Icons.AutoMirrored.Rounded.MenuBook, Icons.AutoMirrored.Outlined.MenuBook),
    ParlorNavItem(ParlorTab.TABLE, R.string.tab_settings, Icons.Rounded.Tune, Icons.Outlined.Tune)
)

@Composable
fun ParlorClassicsApp(
    viewModel: ParlorViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val finish = AllTableFinishes.find { it.id == uiState.settings.tableFinishId } ?: EmeraldBaizeTable
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.onAppForegroundChanged(true)
                Lifecycle.Event.ON_PAUSE -> viewModel.onAppForegroundChanged(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    ParlorClassicsTheme(
        darkTheme = uiState.settings.darkParlorMode,
        tableFinish = finish
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            AnimatedContent(
                targetState = uiState.activeTable != null,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "parlor_root_transition"
            ) { inGame ->
                val table = uiState.activeTable
                if (inGame && table != null) {
                    ActiveGameTableScreen(
                        uiState = uiState,
                        activeTable = table,
                        viewModel = viewModel
                    )
                } else {
                    ParlorHallScaffold(
                        viewModel = viewModel
                    )
                }
            }
        }
    }
}

@Composable
private fun ParlorHallScaffold(
    viewModel: ParlorViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 700.dp

        if (useNavRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Spacer(Modifier.height(12.dp))
                    parlorNavItems.forEach { item ->
                        val selected = uiState.selectedTab == item.tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(item.tab) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = stringResource(item.labelRes)
                                )
                            },
                            label = { Text(stringResource(item.labelRes)) },
                            modifier = Modifier.testTag("nav_${item.tab.name.lowercase()}")
                        )
                    }
                }
                ParlorTabBody(
                    viewModel = viewModel,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        parlorNavItems.forEach { item ->
                            val selected = uiState.selectedTab == item.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                modifier = Modifier.testTag("nav_${item.tab.name.lowercase()}")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                ParlorTabBody(
                    viewModel = viewModel,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
        }
    }
}

@Composable
private fun ParlorTabBody(
    viewModel: ParlorViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    AnimatedContent(
        targetState = uiState.selectedTab,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        modifier = modifier,
        label = "parlor_tab_transition"
    ) { tab ->
        when (tab) {
            ParlorTab.PARLOR -> ParlorCabinetScreen(
                uiState = uiState,
                onPlayGame = { viewModel.startGame(it) },
                onOpenRivals = { viewModel.selectTab(ParlorTab.RIVALS) },
                onSelectPlayMode = { viewModel.setPlayMode(it) },
                onSelectDifficulty = { viewModel.setDifficulty(it) }
            )
            ParlorTab.RIVALS -> RivalsGalleryScreen(
                uiState = uiState,
                onSelectRival = { viewModel.setSelectedRival(it) },
                onChallengeRival = { rival, game ->
                    viewModel.setSelectedRival(rival)
                    viewModel.startGame(game)
                }
            )
            ParlorTab.RULEBOOK -> RulebookLibraryScreen(
                selectedGame = uiState.selectedRulebookGame,
                onSelectGame = { viewModel.selectRulebookGame(it) },
                onPlayGame = { viewModel.startGame(it) }
            )
            ParlorTab.TABLE -> TableSettingsScreen(
                uiState = uiState,
                onToggleDarkMode = { viewModel.setDarkParlorMode(it) },
                onSelectFinish = { viewModel.setTableFinish(it) },
                onToggleHaptics = { viewModel.setHapticsEnabled(it) },
                onToggleSfx = { viewModel.setSfxEnabled(it) },
                onToggleMusic = { viewModel.setMusicEnabled(it) },
                onSelectMusicTrack = { viewModel.setMusicTrack(it) },
                onChangeMusicVolume = { viewModel.setMusicVolume(it) },
                onToggleFourColorDeck = { viewModel.setFourColorDeck(it) },
                onToggleBanter = { viewModel.setShowBanter(it) }
            )
        }
    }
}
