package com.example.friendsfight

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.friendsfight.extra.bounce.BounceScreen
import com.example.friendsfight.extra.chess.ChessScreen
import com.example.friendsfight.extra.ludo.LudoScreen
import com.example.friendsfight.game.CityType
import com.example.friendsfight.game.Fighter
import com.example.friendsfight.game.LevelConfig
import com.example.friendsfight.game.LevelRepository
import com.example.friendsfight.game.PlayerStatsRepository
import com.example.friendsfight.game.SpecialChallengeType
import com.example.friendsfight.multiplayer.LanMultiplayerManager
import com.example.friendsfight.multiplayer.MultiplayerMode
import com.example.friendsfight.multiplayer.RoomSnapshot
import com.example.friendsfight.ui.*
import com.example.friendsfight.ui.theme.FriendsFightTheme
import com.example.friendsfight.update.GitHubUpdateChecker
import com.example.friendsfight.update.UpdateCheckResult
import com.example.friendsfight.update.UpdateSessionState

sealed class AppScreen {
    object NameSetup : AppScreen()
    object MainMenu : AppScreen()
    object CampaignMap : AppScreen()
    object CharacterSelect : AppScreen()
    data class CitySelect(val initialTab: Int = 0) : AppScreen()
    data class CityRunCharacterSelect(val city: CityType, val specialChallenge: SpecialChallengeType = SpecialChallengeType.NONE) : AppScreen()
    data class CityRun(val city: CityType, val character: Fighter, val specialChallenge: SpecialChallengeType = SpecialChallengeType.NONE) : AppScreen()
    data class Shop(val initialTab: Int = 0) : AppScreen()
    object Customization : AppScreen()
    object Settings : AppScreen()
    object FriendsPlay : AppScreen()
    object Chess : AppScreen()
    object Ludo : AppScreen()
    object BounceAdventure : AppScreen()
    data class MultiplayerRunRace(val snapshot: RoomSnapshot) : AppScreen()
    data class MultiplayerCombat(val snapshot: RoomSnapshot) : AppScreen()
    data class Combat(val villain: Fighter, val levelConfig: LevelConfig?) : AppScreen()
    data class Win(val levelNumber: Int, val stars: Int, val coinsEarned: Int, val villain: Fighter, val levelConfig: LevelConfig?) : AppScreen()
    data class Loss(val villain: Fighter, val levelConfig: LevelConfig?) : AppScreen()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FriendsFightTheme {
                val repository = remember { PlayerStatsRepository(this@MainActivity) }
                val mpManager = remember { LanMultiplayerManager() }
                DisposableEffect(Unit) {
                    onDispose { mpManager.release() }
                }
                val initialScreen = remember {
                    if (repository.getPlayerName().isNullOrBlank()) AppScreen.NameSetup else AppScreen.MainMenu
                }
                var currentScreen by remember { mutableStateOf<AppScreen>(initialScreen) }
                var availableUpdate by remember { mutableStateOf<UpdateCheckResult.UpdateAvailable?>(UpdateSessionState.pendingUpdate) }
                var showUpdateDialog by remember { mutableStateOf(UpdateSessionState.shouldShowPopup(availableUpdate)) }

                // Check latest stable GitHub Release ONCE per app launch in the background (never freezes UI or interrupts gameplay)
                LaunchedEffect(Unit) {
                    if (!UpdateSessionState.hasCheckedThisSession) {
                        UpdateSessionState.hasCheckedThisSession = true
                        val result = GitHubUpdateChecker.checkForUpdate(this@MainActivity)
                        if (result is UpdateCheckResult.UpdateAvailable) {
                            UpdateSessionState.pendingUpdate = result
                            availableUpdate = result
                            showUpdateDialog = UpdateSessionState.shouldShowPopup(result)
                        } else {
                            UpdateSessionState.pendingUpdate = null
                            availableUpdate = null
                            showUpdateDialog = false
                        }
                    }
                }

                LaunchedEffect(currentScreen) {
                    val targetOrientation = when (currentScreen) {
                        is AppScreen.CitySelect,
                        is AppScreen.CityRunCharacterSelect,
                        is AppScreen.CityRun,
                        is AppScreen.NameSetup,
                        is AppScreen.MainMenu,
                        is AppScreen.Shop,
                        is AppScreen.Customization,
                        is AppScreen.Settings,
                        is AppScreen.FriendsPlay,
                        is AppScreen.Chess,
                        is AppScreen.Ludo,
                        is AppScreen.MultiplayerRunRace -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        is AppScreen.CampaignMap,
                        is AppScreen.CharacterSelect,
                        is AppScreen.Combat,
                        is AppScreen.MultiplayerCombat,
                        is AppScreen.BounceAdventure,
                        is AppScreen.Win,
                        is AppScreen.Loss -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                    }
                    if (requestedOrientation != targetOrientation) {
                        requestedOrientation = targetOrientation
                    }
                    val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                    insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    val isFullscreenGameplay = currentScreen is AppScreen.CityRun ||
                        currentScreen is AppScreen.Combat ||
                        currentScreen is AppScreen.MultiplayerRunRace ||
                        currentScreen is AppScreen.MultiplayerCombat ||
                        currentScreen is AppScreen.BounceAdventure
                    if (isFullscreenGameplay) {
                        insetsController.hide(WindowInsetsCompat.Type.systemBars())
                    } else {
                        insetsController.show(WindowInsetsCompat.Type.systemBars())
                    }
                }

                BackHandler(enabled = currentScreen !is AppScreen.MainMenu && currentScreen !is AppScreen.NameSetup) {
                    currentScreen = when (val screen = currentScreen) {
                        is AppScreen.NameSetup -> AppScreen.NameSetup
                        is AppScreen.MainMenu -> AppScreen.MainMenu
                        is AppScreen.CampaignMap -> AppScreen.MainMenu
                        is AppScreen.CharacterSelect -> AppScreen.MainMenu
                        is AppScreen.CitySelect -> AppScreen.MainMenu
                        is AppScreen.CityRunCharacterSelect -> AppScreen.CitySelect()
                        is AppScreen.CityRun -> AppScreen.MainMenu
                        is AppScreen.Shop -> AppScreen.MainMenu
                        is AppScreen.Customization -> AppScreen.MainMenu
                        is AppScreen.Settings -> AppScreen.MainMenu
                        is AppScreen.FriendsPlay -> { mpManager.stopAll(); AppScreen.MainMenu }
                        is AppScreen.Chess -> AppScreen.MainMenu
                        is AppScreen.Ludo -> AppScreen.MainMenu
                        is AppScreen.BounceAdventure -> AppScreen.MainMenu
                        is AppScreen.MultiplayerRunRace -> { mpManager.leaveRoom(); AppScreen.MainMenu }
                        is AppScreen.MultiplayerCombat -> { mpManager.leaveRoom(); AppScreen.MainMenu }
                        is AppScreen.Combat -> if (screen.levelConfig != null) AppScreen.CampaignMap else AppScreen.CharacterSelect
                        is AppScreen.Win -> AppScreen.CampaignMap
                        is AppScreen.Loss -> AppScreen.CampaignMap
                    }
                }

                when (val screen = currentScreen) {
                    is AppScreen.NameSetup -> {
                        NameSetupScreen(
                            onNameSaved = { currentScreen = AppScreen.MainMenu }
                        )
                    }
                    is AppScreen.MainMenu -> {
                        MainMenuScreen(
                            onStartCityRun = { currentScreen = AppScreen.CitySelect(0) },
                            onStartSpecificCity = { city -> currentScreen = AppScreen.CityRunCharacterSelect(city) },
                            onPlayCampaign = { currentScreen = AppScreen.CampaignMap },
                            onQuickFight = { currentScreen = AppScreen.CharacterSelect },
                            onOpenCharacterSelect = { currentScreen = AppScreen.CharacterSelect },
                            onOpenShop = { currentScreen = AppScreen.Shop(0) },
                            onOpenWeaponShop = { currentScreen = AppScreen.Shop(1) },
                            onOpenCustomization = { currentScreen = AppScreen.Customization },
                            onOpenMissions = { currentScreen = AppScreen.CitySelect(1) },
                            onOpenSettings = { currentScreen = AppScreen.Settings },
                            onOpenFriendsPlay = { mpManager.stopAll(); currentScreen = AppScreen.FriendsPlay },
                            onOpenChess = { mpManager.stopAll(); currentScreen = AppScreen.Chess },
                            onOpenLudo = { mpManager.stopAll(); currentScreen = AppScreen.Ludo },
                            onOpenBounce = { mpManager.stopAll(); currentScreen = AppScreen.BounceAdventure }
                        )
                        val pendingUpd = availableUpdate
                        if (showUpdateDialog && pendingUpd != null) {
                            UpdateDialog(
                                update = pendingUpd,
                                onSkip = {
                                    UpdateSessionState.markSkipped(pendingUpd.release.tagName)
                                    showUpdateDialog = false
                                }
                            )
                        }
                    }
                    is AppScreen.CitySelect -> {
                        CitySelectScreen(
                            initialTab = screen.initialTab,
                            onSelectCity = { city, challenge ->
                                currentScreen = AppScreen.CityRunCharacterSelect(city, challenge)
                            },
                            onBack = { currentScreen = AppScreen.MainMenu }
                        )
                    }
                    is AppScreen.CityRunCharacterSelect -> {
                        CityRunCharacterSelectScreen(
                            city = screen.city,
                            onSelectCharacter = { character ->
                                currentScreen = AppScreen.CityRun(screen.city, character, screen.specialChallenge)
                            },
                            onBack = { currentScreen = AppScreen.CitySelect() }
                        )
                    }
                    is AppScreen.CityRun -> {
                        CityRunScreen(
                            city = screen.city,
                            character = screen.character,
                            specialChallenge = screen.specialChallenge,
                            onBackToMenu = { currentScreen = AppScreen.MainMenu },
                            onChangeCity = { currentScreen = AppScreen.CitySelect() }
                        )
                    }
                    is AppScreen.CampaignMap -> {
                        CampaignMapScreen(
                            onSelectLevel = { levelConfig ->
                                currentScreen = AppScreen.Combat(
                                    villain = levelConfig.villain,
                                    levelConfig = levelConfig
                                )
                            },
                            onFreeBattleClick = {
                                currentScreen = AppScreen.CharacterSelect
                            },
                            onOpenWeaponShop = {
                                currentScreen = AppScreen.Shop(1)
                            },
                            onBack = {
                                currentScreen = AppScreen.MainMenu
                            }
                        )
                    }
                    is AppScreen.CharacterSelect -> {
                        CharacterSelectionScreen(
                            onSelectVillain = { villain ->
                                currentScreen = AppScreen.Combat(
                                    villain = villain,
                                    levelConfig = null
                                )
                            },
                            onBack = {
                                currentScreen = AppScreen.MainMenu
                            }
                        )
                    }
                    is AppScreen.Shop -> {
                        ShopScreen(
                            initialTab = screen.initialTab,
                            onBack = { currentScreen = AppScreen.MainMenu }
                        )
                    }
                    is AppScreen.Customization -> {
                        CustomizationScreen(
                            onBack = { currentScreen = AppScreen.MainMenu }
                        )
                    }
                    is AppScreen.FriendsPlay -> {
                        FriendsPlayLobbyScreen(
                            mpManager = mpManager,
                            onMatchStart = { snap ->
                                currentScreen = if (snap.mode == MultiplayerMode.RUN_RACE) {
                                    AppScreen.MultiplayerRunRace(snap)
                                } else {
                                    AppScreen.MultiplayerCombat(snap)
                                }
                            },
                            onBack = { currentScreen = AppScreen.MainMenu }
                        )
                    }
                    is AppScreen.Chess -> {
                        ChessScreen(onBack = { currentScreen = AppScreen.MainMenu })
                    }
                    is AppScreen.Ludo -> {
                        LudoScreen(onBack = { currentScreen = AppScreen.MainMenu })
                    }
                    is AppScreen.BounceAdventure -> {
                        BounceScreen(onBack = { currentScreen = AppScreen.MainMenu })
                    }
                    is AppScreen.MultiplayerRunRace -> {
                        FriendsRunRaceScreen(
                            mpManager = mpManager,
                            initialSnapshot = screen.snapshot,
                            onExitToMenu = { currentScreen = AppScreen.MainMenu }
                        )
                    }
                    is AppScreen.MultiplayerCombat -> {
                        FriendsMultiCombatScreen(
                            mpManager = mpManager,
                            initialSnapshot = screen.snapshot,
                            onExitToMenu = { currentScreen = AppScreen.MainMenu }
                        )
                    }
                    is AppScreen.Settings -> {
                        SettingsScreen(
                            onBack = { currentScreen = AppScreen.MainMenu }
                        )
                    }
                    is AppScreen.Combat -> {
                        CombatArenaScreen(
                            selectedVillain = screen.villain,
                            levelConfig = screen.levelConfig,
                            onBackToMenu = {
                                currentScreen = if (screen.levelConfig != null) {
                                    AppScreen.CampaignMap
                                } else {
                                    AppScreen.CharacterSelect
                                }
                            },
                            onMatchOver = { isWinner, stars, coins ->
                                currentScreen = if (isWinner) {
                                    AppScreen.Win(
                                        levelNumber = screen.levelConfig?.levelNumber ?: 1,
                                        stars = stars,
                                        coinsEarned = coins,
                                        villain = screen.villain,
                                        levelConfig = screen.levelConfig
                                    )
                                } else {
                                    AppScreen.Loss(
                                        villain = screen.villain,
                                        levelConfig = screen.levelConfig
                                    )
                                }
                            }
                        )
                    }
                    is AppScreen.Win -> {
                        WinScreen(
                            levelNumber = screen.levelNumber,
                            stars = screen.stars,
                            coinsEarned = screen.coinsEarned,
                            onNextLevel = {
                                if (screen.levelConfig != null && screen.levelNumber < LevelRepository.MAX_LEVEL) {
                                    val nextLevelNum = screen.levelNumber + 1
                                    val nextConfig = LevelRepository(this@MainActivity).getLevelConfig(nextLevelNum)
                                    currentScreen = AppScreen.Combat(
                                        villain = nextConfig.villain,
                                        levelConfig = nextConfig
                                    )
                                } else {
                                    currentScreen = AppScreen.CampaignMap
                                }
                            },
                            onReplay = {
                                currentScreen = AppScreen.Combat(
                                    villain = screen.villain,
                                    levelConfig = screen.levelConfig
                                )
                            },
                            onReturnToMap = {
                                currentScreen = AppScreen.CampaignMap
                            }
                        )
                    }
                    is AppScreen.Loss -> {
                        LossScreen(
                            villainName = screen.villain.name,
                            onRetry = {
                                currentScreen = AppScreen.Combat(
                                    villain = screen.villain,
                                    levelConfig = screen.levelConfig
                                )
                            },
                            onOpenShop = {
                                currentScreen = AppScreen.Shop(1)
                            },
                            onReturnToMap = {
                                currentScreen = AppScreen.CampaignMap
                            }
                        )
                    }
                }
            }
        }
    }
}
