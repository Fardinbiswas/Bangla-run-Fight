package com.example.friendsfight

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import com.example.friendsfight.game.CityType
import com.example.friendsfight.game.Fighter
import com.example.friendsfight.game.LevelConfig
import com.example.friendsfight.game.LevelRepository
import com.example.friendsfight.game.PlayerStatsRepository
import com.example.friendsfight.ui.*
import com.example.friendsfight.ui.theme.FriendsFightTheme

sealed class AppScreen {
    object NameSetup : AppScreen()
    object MainMenu : AppScreen()
    object CampaignMap : AppScreen()
    object CharacterSelect : AppScreen()
    object CitySelect : AppScreen()
    data class CityRunCharacterSelect(val city: CityType) : AppScreen()
    data class CityRun(val city: CityType, val character: Fighter) : AppScreen()
    object Shop : AppScreen()
    object Settings : AppScreen()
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
                val initialScreen = remember {
                    if (repository.getPlayerName().isNullOrBlank()) AppScreen.NameSetup else AppScreen.MainMenu
                }
                var currentScreen by remember { mutableStateOf<AppScreen>(initialScreen) }

                LaunchedEffect(currentScreen) {
                    val targetOrientation = when (currentScreen) {
                        is AppScreen.CitySelect,
                        is AppScreen.CityRunCharacterSelect,
                        is AppScreen.CityRun,
                        is AppScreen.NameSetup,
                        is AppScreen.MainMenu,
                        is AppScreen.Shop,
                        is AppScreen.Settings -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        is AppScreen.CampaignMap,
                        is AppScreen.CharacterSelect,
                        is AppScreen.Combat,
                        is AppScreen.Win,
                        is AppScreen.Loss -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                    }
                    if (requestedOrientation != targetOrientation) {
                        requestedOrientation = targetOrientation
                    }
                }

                BackHandler(enabled = currentScreen !is AppScreen.MainMenu && currentScreen !is AppScreen.NameSetup) {
                    currentScreen = when (val screen = currentScreen) {
                        is AppScreen.NameSetup -> AppScreen.NameSetup
                        is AppScreen.MainMenu -> AppScreen.MainMenu
                        is AppScreen.CampaignMap -> AppScreen.MainMenu
                        is AppScreen.CharacterSelect -> AppScreen.MainMenu
                        is AppScreen.CitySelect -> AppScreen.MainMenu
                        is AppScreen.CityRunCharacterSelect -> AppScreen.CitySelect
                        is AppScreen.CityRun -> AppScreen.MainMenu
                        is AppScreen.Shop -> AppScreen.MainMenu
                        is AppScreen.Settings -> AppScreen.MainMenu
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
                            onStartCityRun = { currentScreen = AppScreen.CitySelect },
                            onPlayCampaign = { currentScreen = AppScreen.CampaignMap },
                            onQuickFight = { currentScreen = AppScreen.CharacterSelect },
                            onOpenCharacterSelect = { currentScreen = AppScreen.CharacterSelect },
                            onOpenShop = { currentScreen = AppScreen.Shop },
                            onOpenSettings = { currentScreen = AppScreen.Settings }
                        )
                    }
                    is AppScreen.CitySelect -> {
                        CitySelectScreen(
                            onSelectCity = { city ->
                                currentScreen = AppScreen.CityRunCharacterSelect(city)
                            },
                            onBack = { currentScreen = AppScreen.MainMenu }
                        )
                    }
                    is AppScreen.CityRunCharacterSelect -> {
                        CityRunCharacterSelectScreen(
                            city = screen.city,
                            onSelectCharacter = { character ->
                                currentScreen = AppScreen.CityRun(screen.city, character)
                            },
                            onBack = { currentScreen = AppScreen.CitySelect }
                        )
                    }
                    is AppScreen.CityRun -> {
                        CityRunScreen(
                            city = screen.city,
                            character = screen.character,
                            onBackToMenu = { currentScreen = AppScreen.MainMenu },
                            onChangeCity = { currentScreen = AppScreen.CitySelect }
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
                            onBack = { currentScreen = AppScreen.MainMenu }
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
                                currentScreen = AppScreen.Shop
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
