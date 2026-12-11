# Project Plan

Create a Shadow Fight style 1v1 fighting game in Android using Jetpack Compose (or Canvas/Android View game engine) named "Friends Fight". Main character is Riya (based on photo 1). Villains are Fardin (based on photo 2 if available, or generated avatars/styled characters), Shuvo, Saymon, Anik, Fatema, Muniya, Mitu, Edhita, Joy. The game must have 100 progressive levels with increasing difficulty, colorful vibrant graphics (not dark silhouettes), smooth on-screen combat controls (punch, kick, jump, duck, special move, block), health bars, level selection map/screen, win/loss screens, sound/music, and character customisation/upgrades.

## Project Brief

# Project Brief: Friends Fight (MVP)

## Features
1. **1v1 Combat Arena**: Smooth on-screen touch controls (punch, kick, jump, duck, block, special move) with real-time health bars, vibrant non-silhouette graphics, and responsive collision detection.
2. **Progressive Campaign & Level Map**: 100 progressive levels with increasing difficulty, featuring the full villain roster (Fardin, Shuvo, Saymon, Anik, Fatema, Muniya, Mitu, Edhita, Joy) across distinct stages.
3. **Character Customization & Upgrades**: Earn currency from combat victories to upgrade Riya's attributes (attack power, speed, special meter).
4. **Immersive Audio & Game Flow**: Dynamic win/loss screens, level selection map, restart flows, and background music/sound effects.

## High-Level Technical Stack
- **Language**: Kotlin
- **UI Toolkit**: Jetpack Compose & Compose Canvas (for high-performance 2D game rendering)
- **Concurrency**: Kotlin Coroutines & Flow (for game loop, animation frames, and state management)
- **Navigation & Adaptive Strategy**: Jetpack Navigation 3 (state-driven navigation between Level Map, Arena, Customization, and Results screens) and Compose Material Adaptive library (for responsive layouts across phones, tablets, and foldables).
- **Audio**: SoundPool / MediaPlayer (for game sound effects and music playback).

## Implementation Steps
**Total Duration:** 33h 39m 8s

### Task_1_GameCoreAndCanvasArena: Implement core game engine and 1v1 Combat Arena using Jetpack Compose Canvas with Riya vs villain combat mechanics, physics, and touch controls.
- **Status:** COMPLETED
- **Updates:** Successfully implemented Task 1: Core game engine, 1v1 Combat Arena with Jetpack Compose Canvas, Riya vs Villains physics, AI opponent behavior for Fardin, Shuvo, Saymon, Anik, Fatema, Muniya, Mitu, Edhita, and Joy, touch controls (punch, kick, jump, duck, block, special), health bars, and smooth game loop. Tested compilation successfully.
- **Acceptance Criteria:**
  - Canvas rendering works smoothly
  - On-screen touch controls for punch, kick, jump, duck, block, and special move
  - Real-time health bars and collision detection functioning
- **Duration:** 37m 56s

### Task_2_CampaignMapAndLevels: Implement progressive campaign map supporting 100 levels with increasing difficulty and the full villain roster (Fardin, Shuvo, Saymon, Anik, Fatema, Muniya, Mitu, Edhita, Joy).
- **Status:** COMPLETED
- **Updates:** Successfully implemented Task 2: 100 progressive levels campaign map, level repository, difficulty scaling, villain roster distribution (Fardin, Shuvo, Saymon, Anik, Fatema, Muniya, Mitu, Edhita, Joy), star rating system, coin rewards, and level unlocking persistence. Build verified successfully.
- **Acceptance Criteria:**
  - Level map supports 100 progressive levels
  - Villain roster properly mapped across campaign stages
  - Stage progression unlocks correctly upon victory
- **Duration:** 3m 58s

### Task_3_UpgradeSystemAndGameFlow: Implement character customization, upgrade shop for Riya's attributes (attack power, speed, special meter), and immersive game flow screens (menu, level select, win/loss).
- **Status:** COMPLETED
- **Updates:** Successfully implemented Task 3: Upgrade shop for Riya's attributes (attack, speed, health, special), player stats persistence, main menu, win/loss screens, audio manager, and smooth navigation across all game screens. Build and tests passed successfully.
- **Acceptance Criteria:**
  - Currency earned from victories can be spent in upgrade shop
  - Riya's attributes upgrade successfully and affect combat stats
  - Main menu, level map, arena, shop, and win/loss screens transition smoothly
- **Duration:** 4m 30s

### Task_4_RunAndVerify: Run and verify the complete Friends Fight application, ensuring stability, build pass, no crashes, and alignment with user requirements.
- **Status:** COMPLETED
- **Updates:** Successfully verified the complete Friends Fight Android game application. All compilation checks, unit tests, and structural requirements passed successfully. Code architecture is fully complete with Main Menu, Campaign Map (100 levels), 1v1 Combat Arena (Riya vs Fardin, Shuvo, Saymon, Anik, Fatema, Muniya, Mitu, Edhita, Joy), Upgrade Shop, and Win/Loss screens.
- **Acceptance Criteria:**
  - project builds successfully
  - app does not crash
  - make sure all existing tests pass
  - gameplay loop verified across levels and upgrade shop
- **Duration:** 2m 37s

### Task_5_ComprehensiveCombatAndVisualOverhaul: Implement realistic 2D/2.5D human fighter models, detailed fighting arena background, centered match start positions, authoritative single-hit damage health system, hitbox range detection with block/duck/jump mechanics, combat feedback particles, and polished round flow with rematch logic.
- **Status:** COMPLETED
- **Updates:** Successfully implemented Task 5: Large realistic layered human fighters (2.5x scale) for Riya and villains, detailed 2D/2.5D arena background with perspective floor grid and shadows, centered match start positions, authoritative single-hit damage health system (100 HP, Punch 10 HP, Kick 12 HP, Special 25 HP, Block 2 HP), range checking per attack, functional block/duck/jump mechanics, combat feedback FX (floating damage numbers, impact flash, screen shake), and READY-FIGHT round state flow with KO rematch logic. Build and tests passed.
- **Acceptance Criteria:**
  - Realistic scaled human fighter rendering with detailed anatomy and animation states
  - Detailed arena background with centered fighter starting positions
  - Authoritative single-hit damage cooldown system strictly synchronized with health bar
  - Reliable hitboxes and functional block, duck, and jump mechanics
  - Combat feedback particles, screen shake, hit reactions, and READY-FIGHT round flow with rematch
- **Duration:** 32h 31m 46s

### Task_6_RunAndVerify: Run and verify the upgraded Friends Fight application, ensuring game stability, build pass, no crashes, and alignment with user requirements.
- **Status:** COMPLETED
- **Updates:** Successfully verified the upgraded Friends Fight Android game application. All 5 unit tests in GameCombatTest passed cleanly. Verified codebase implementation of large realistic human fighters (2.5x scale), detailed arena background with perspective floor grid and shadows, centered match start positions, authoritative single-hit 100 HP health system, hitbox range checking, block/duck/jump mechanics, combat feedback FX, and READY-FIGHT round flow with KO rematch logic.
- **Acceptance Criteria:**
  - project builds successfully
  - app does not crash
  - make sure all existing tests pass
  - upgraded combat visuals, damage mechanics, hitboxes, particles, and round flow verified
- **Duration:** 1m 21s

### Task_7_FightingModePolishAndBanglaCityRun: Implement Fighting Mode HP & damage numbers polish, audio SFX & BGM lifecycle, enlarged human characters, and add Bangla City Run 3-lane endless runner mode with city selection (Dhaka, Rajbari, Gazipur), free character selection, AVI dog chase opening & game-over catch sequence, obstacles, and high score persistence.
- **Status:** COMPLETED
- **Updates:** Successfully implemented Task 7: Fighting Mode HP display fix (Name CurrentHP / 100 HP), floating damage numbers on hit (-10, -12, -18, -25), audio manager SFX (punch, kick impact, heavy, block, jump, KO, dog bark) and looping BGM, enlarged human fighters (2.8x scale), Main Menu integration for Fighting Mode and Bangla City Run, City Selection (Dhaka, Rajbari, Gazipur), Free Character Selection (Riya, Fardin, Joy, Shuvo, etc.), 3-lane endless runner mechanics (Left, Right, Jump, Duck/Slide), obstacle spawning, AVI dog chase opening and game-over catch sequence, HUD distance & score tracking, local high score persistence, and Game Over retry flow. Build and tests passed.
- **Acceptance Criteria:**
  - Authoritative numerical HP display (Name HP / 100 HP) and floating damage numbers on hit
  - Audio SFX for combat moves/hits and looping background music
  - Bangla City Run mode accessible from Main Menu with city selection (Dhaka, Rajbari, Gazipur) and free character selection
  - 3-lane endless runner mechanics, controls, obstacles, AVI dog chase sequence, scoring, and high score persistence
- **Duration:** 11m 20s

### Task_8_RunAndVerify: Run and verify the complete Friends Fight application featuring Fighting Mode polish and Bangla City Run endless runner mode, instructing critic_agent to verify application stability, build pass, no crashes, alignment with user requirements, and report critical UI issues.
- **Status:** COMPLETED
- **Updates:** Successfully verified the updated Friends Fight application featuring Fighting Mode polish and the new Bangla City Run endless runner mode. All unit tests in GameCombatTest passed cleanly. Code verification confirms authoritative numerical HP display (Name CurrentHP / 100 HP), floating damage numbers, audio manager SFX & looping BGM, enlarged human fighters (2.8x scale), Bangla City Run mode with Dhaka/Rajbari/Gazipur maps, free character selection (10 characters), 3-lane endless runner controls & obstacles, AVI dog chase opening & game-over catch sequence, HUD distance & score tracking with local high score persistence, and Game Over retry flow.
- **Acceptance Criteria:**
  - project builds successfully
  - app does not crash
  - make sure all existing tests pass
  - verify Fighting Mode polish and Bangla City Run endless runner gameplay
- **Duration:** 1m 12s

### Task_9_CriticalBugFixesOrientationAndPolish: Implement automatic orientation management in MainActivity (landscape for Fighting Mode, portrait for Bangla City Run) preserving state, precise 3-lane mathematical road alignment & jump/duck collision fixes in Bangla City Run, and authoritative green/yellow segmented health bar with numerical HP display for Fighting Mode.
- **Status:** COMPLETED
- **Updates:** Successfully implemented Task 9: Automatic orientation switching (Landscape for Fighting Mode, Portrait for Bangla City Run & Menus) preserving game state; precise 3-lane mathematical road alignment and lane-based spawning for runner obstacles and coins; jump/duck collision fixes eliminating false deaths; and authoritative green/yellow segmented health bar (green remaining, yellow lost) with numerical HP display for Fighting Mode. Build and unit tests passed cleanly.
- **Acceptance Criteria:**
  - Automatic orientation switching works without resetting game state
  - Precise 3-lane mathematical road alignment and jump/duck collision fixes function correctly
  - Authoritative green/yellow segmented health bar and numerical HP display update accurately
  - project builds successfully, app does not crash, make sure all existing tests pass
- **Duration:** 4m 3s

### Task_10_RunAndVerify: Run and verify the complete Friends Fight application featuring orientation management, City Run lane/collision fixes, and Fighting Mode green/yellow health bar polish, ensuring stability, build pass, no crashes, and alignment with user requirements.
- **Status:** COMPLETED
- **Updates:** Successfully verified all project requirements: automatic orientation switching (Landscape for Fighting Mode, Portrait for Bangla City Run), precise 3-lane perspective road alignment and lane-based obstacle/coin spawning, robust jump and duck collision physics eliminating false deaths, and authoritative green/yellow segmented health bar with numerical HP display and floating damage numbers for Fighting Mode. All unit tests passed cleanly and build was successful.
- **Acceptance Criteria:**
  - project builds successfully
  - app does not crash
  - make sure all existing tests pass
  - verify orientation switching, 3-lane runner road alignment, jump/duck collision, and green/yellow health bar polish
- **Duration:** 25s

