package com.example.friendsfight

import androidx.compose.ui.graphics.Color
import com.example.friendsfight.engine3d.CharacterAnimState
import com.example.friendsfight.engine3d.SkeletalAnimator3D
import com.example.friendsfight.game.*
import org.junit.Assert.*
import org.junit.Test

class GameCombatTest {

    @Test
    fun testCenteredStartingPositions() {
        val riya = createRiya(360f)
        val villain = defaultVillains[0].copy(x = 640f)

        assertEquals(360f, riya.x, 0.001f)
        assertEquals(640f, villain.x, 0.001f)
        assertTrue("Fighters should be centered, not at extreme edges", riya.x >= 100f && villain.x <= 900f)
    }

    @Test
    fun testIncreasedHpPoolsAndAuthoritativeHealthBounds() {
        assertEquals(300f, CombatBalanceConfig.heroBaseMaxHp, 0.001f)
        assertEquals(300f, CombatBalanceConfig.normalEnemyMaxHp, 0.001f)
        assertEquals(450f, CombatBalanceConfig.strongEnemyMaxHp, 0.001f)
        assertEquals(700f, CombatBalanceConfig.bossMaxHp, 0.001f)

        val riya = createRiya()
        assertEquals(300f, riya.health, 0.001f)
        assertEquals(300f, riya.maxHealth, 0.001f)
        assertEquals(300f, riya.currentHealth, 0.001f)
        assertFalse("Single hit flag should default to false", riya.hasAppliedHitThisAttack)

        // Take 5 damage (normal punch) -> 295 / 300
        riya.health = (riya.health - CombatBalanceConfig.normalPunchDamage).coerceIn(0f, riya.maxHealth)
        assertEquals(295f, riya.currentHealth, 0.001f)

        // Overkill clamp -> 0 / 300
        riya.health = (riya.health - 500f).coerceIn(0f, riya.maxHealth)
        assertEquals(0f, riya.health, 0.001f)
        assertEquals(0f, riya.currentHealth, 0.001f)

        // Upper clamp -> 300 / 300
        riya.health = (riya.health + 800f).coerceIn(0f, riya.maxHealth)
        assertEquals(300f, riya.health, 0.001f)
        assertEquals(300f, riya.currentHealth, 0.001f)
    }

    @Test
    fun testBalancedDamageValuesRequireMultipleAttacks() {
        assertEquals(5f, CombatBalanceConfig.normalPunchDamage, 0.001f)
        assertEquals(9f, CombatBalanceConfig.heavyPunchDamage, 0.001f)
        assertEquals(8f, CombatBalanceConfig.normalKickDamage, 0.001f)
        assertEquals(12f, CombatBalanceConfig.heavyKickDamage, 0.001f)
        assertEquals(20f, CombatBalanceConfig.specialAttackDamage, 0.001f)

        // Even 10 normal punches (50 dmg) leave a 300 HP enemy with 250 HP
        val remainingAfter10Punches = 300f - (10 * CombatBalanceConfig.normalPunchDamage)
        assertEquals(250f, remainingAfter10Punches, 0.001f)
    }

    @Test
    fun testFardinIsStrongestVillainAndBossIs700Hp() {
        val fardin = defaultVillains.first { it.id == "fardin" }
        val others = defaultVillains.filter { it.id != "fardin" }

        assertEquals(700f, fardin.maxHealth, 0.001f)
        assertTrue("Other fighters must exist", others.isNotEmpty())
        others.forEach { other ->
            assertTrue("Fardin HP (${fardin.maxHealth}) must exceed ${other.name} (${other.maxHealth})", fardin.maxHealth > other.maxHealth)
            assertTrue("Fardin ATK (${fardin.attackPower}) must exceed ${other.name} (${other.attackPower})", fardin.attackPower > other.attackPower)
            assertTrue("Fardin DEF (${fardin.defense}) must exceed ${other.name} (${other.defense})", fardin.defense > other.defense)
            assertTrue("Fardin AI (${fardin.aiDifficulty}) must exceed ${other.name} (${other.aiDifficulty})", fardin.aiDifficulty > other.aiDifficulty)
            assertTrue("Fardin Special mult must exceed ${other.name}", fardin.specialDamageMultiplier > other.specialDamageMultiplier)
        }

        val playableFardin = createFardin()
        val playableRiya = createRiya()
        assertTrue(playableFardin.attackPower > playableRiya.attackPower)
        assertTrue(playableFardin.maxHealth >= 300f)
    }

    @Test
    fun testFighterStateTransitions() {
        val riya = createRiya()
        assertEquals(FighterState.IDLE, riya.state)

        for (state in FighterState.entries) {
            riya.state = state
            assertEquals(state, riya.state)
        }
    }

    @Test
    fun testFighterAnatomyProperties() {
        val riya = createRiya()
        assertEquals(2.8f, riya.scaleFactor, 0.001f)
        assertEquals("ponytail_headband", riya.hairStyle)
        assertEquals(Color(0xFFFFD700), riya.shirtColor)
        assertEquals(Color(0xFF4A251B), riya.pantsColor)

        val fardin = createFardin()
        assertEquals("curly_textured", fardin.hairStyle)
        assertEquals("fardin_polo_pullover", fardin.clothingStyle)
        assertEquals(Color(0xFF17171A), fardin.shirtColor)
        assertEquals(Color(0xFFF0EFEA), fardin.pantsColor)
        assertEquals(Color(0xFF5C3B2E), fardin.accentColor)
    }

    @Test
    fun testAllPlayableCharactersCountAndRoster() {
        val characters = getAllPlayableCharacters()
        assertEquals(13, characters.size)
        val ids = characters.map { it.id }.toSet()
        assertTrue(ids.containsAll(listOf("fardin", "riya", "nakib", "afifa", "apurba", "joy")))
    }

    @Test
    fun testSevenTierDifficultyProgression() {
        assertEquals(DifficultyTier.BEGINNER, DifficultyTier.forLevel(1))
        assertEquals(DifficultyTier.EASY, DifficultyTier.forLevel(15))
        assertEquals(DifficultyTier.NORMAL, DifficultyTier.forLevel(30))
        assertEquals(DifficultyTier.HARD, DifficultyTier.forLevel(50))
        assertEquals(DifficultyTier.VERY_HARD, DifficultyTier.forLevel(70))
        assertEquals(DifficultyTier.EXPERT, DifficultyTier.forLevel(85))
        assertEquals(DifficultyTier.EXTREME, DifficultyTier.forLevel(100))

        val tiers = DifficultyTier.entries
        for (i in 0 until tiers.size - 1) {
            assertTrue(tiers[i].aiDifficulty < tiers[i + 1].aiDifficulty)
            assertTrue(tiers[i].comboChance < tiers[i + 1].comboChance)
            assertTrue(tiers[i].blockChance < tiers[i + 1].blockChance)
        }
    }

    @Test
    fun testAll18SkeletalAnimationsEvaluateCleanly() {
        val animator = SkeletalAnimator3D()
        for (anim in CharacterAnimState.entries) {
            val pose = animator.updateAndEvaluate(
                state = anim,
                dt = 1f / 60f,
                animTime = 1.25f,
                actionProgress = 0.5f,
                isCombatStance = true,
                isFardin = true,
                laneTilt = 0.3f
            )
            assertFalse("NaN pelvisY in $anim", pose.pelvisY.isNaN())
            assertFalse("NaN rShoulderRx in $anim", pose.rShoulderRx.isNaN())
            assertFalse("NaN rHipRx in $anim", pose.rHipRx.isNaN())
        }
    }

    @Test
    fun testRunnerLanesObstaclesAndPowerUps() {
        assertEquals(0, CityRunEngine.LANE_LEFT)
        assertEquals(1, CityRunEngine.LANE_CENTER)
        assertEquals(2, CityRunEngine.LANE_RIGHT)
        assertEquals(8, CityType.entries.size)
        assertEquals(25.0f, CityRunEngine.MAX_POWERUP_DURATION, 0.001f)
        assertEquals(9, PowerUpType.entries.size)

        assertTrue(ObstacleType.BARRIER.requiresJump)
        assertTrue(ObstacleType.BARRIER.jumpClearance < 0.5f)
        assertTrue(ObstacleType.CNG.requiresJump)
        assertTrue(ObstacleType.CNG.jumpClearance < 0.5f)
        assertTrue(ObstacleType.RICKSHAW.requiresJump)
        assertTrue(ObstacleType.RICKSHAW.jumpClearance < 0.5f)

        assertTrue(ObstacleType.OVERHEAD_SIGN.requiresDuck)
        assertFalse(ObstacleType.OVERHEAD_SIGN.requiresJump)

        assertFalse(ObstacleType.BUS.requiresJump)
        assertFalse(ObstacleType.CAR.requiresJump)
        assertFalse(ObstacleType.TRUCK.requiresJump)
    }

    @Test
    fun testSevenChaptersCoverAll350Levels() {
        assertEquals(350, LevelRepository.MAX_LEVEL)
        assertEquals(7, ChapterInfo.entries.size)
        assertEquals(ChapterInfo.CHAPTER_1, ChapterInfo.forLevel(1))
        assertEquals(ChapterInfo.CHAPTER_1, ChapterInfo.forLevel(50))
        assertEquals(ChapterInfo.CHAPTER_2, ChapterInfo.forLevel(51))
        assertEquals(ChapterInfo.CHAPTER_2, ChapterInfo.forLevel(100))
        assertEquals(ChapterInfo.CHAPTER_3, ChapterInfo.forLevel(101))
        assertEquals(ChapterInfo.CHAPTER_3, ChapterInfo.forLevel(150))
        assertEquals(ChapterInfo.CHAPTER_4, ChapterInfo.forLevel(151))
        assertEquals(ChapterInfo.CHAPTER_4, ChapterInfo.forLevel(200))
        assertEquals(ChapterInfo.CHAPTER_5, ChapterInfo.forLevel(201))
        assertEquals(ChapterInfo.CHAPTER_5, ChapterInfo.forLevel(250))
        assertEquals(ChapterInfo.CHAPTER_6, ChapterInfo.forLevel(251))
        assertEquals(ChapterInfo.CHAPTER_6, ChapterInfo.forLevel(300))
        assertEquals(ChapterInfo.CHAPTER_7, ChapterInfo.forLevel(301))
        assertEquals(ChapterInfo.CHAPTER_7, ChapterInfo.forLevel(350))
        assertEquals(setOf(50, 100, 150, 200, 250, 300, 350), LevelRepository.CHAPTER_BOSS_LEVELS)
    }

    @Test
    fun testHumanAlienCreatureRostersAndLevel300Boss() {
        assertTrue(EnemyRoster300.chapter1HumanEnemies.size >= 6)
        assertTrue(EnemyRoster300.chapter2EliteHumanEnemies.size >= 5)
        assertEquals(6, EnemyRoster300.alienEnemies.size)
        assertTrue(EnemyRoster300.alienEnemies.all { it.species == EnemySpecies.ALIEN })
        assertTrue(EnemyRoster300.creatureEnemies.size >= 8)
        assertTrue(EnemyRoster300.creatureEnemies.all { it.species == EnemySpecies.CREATURE })

        val finalBoss = EnemyRoster300.createFinalBossLevel300()
        assertTrue(finalBoss.isBoss)
        assertEquals(EnemySpecies.CREATURE, finalBoss.species)
        assertEquals(EnemyArchetype.CREATURE_FINAL_BOSS, finalBoss.archetype)
        assertTrue(finalBoss.maxHealth >= 2000f)
        assertEquals(30, ArenaTheme.entries.size)
    }

    @Test
    fun testAllExpandedCombatAnimationsEvaluateCleanly() {
        val animator = SkeletalAnimator3D()
        assertTrue(CharacterAnimState.entries.size >= 29)
        for (anim in CharacterAnimState.entries) {
            val pose = animator.updateAndEvaluate(
                state = anim,
                dt = 1f / 60f,
                animTime = 1.5f,
                actionProgress = 0.5f,
                isCombatStance = true,
                isFardin = false,
                laneTilt = 0.25f
            )
            assertFalse("NaN pelvisY in $anim", pose.pelvisY.isNaN())
            assertFalse("NaN spineRy in $anim", pose.spineRy.isNaN())
            assertFalse("NaN rShoulderRx in $anim", pose.rShoulderRx.isNaN())
            assertFalse("NaN rHipRx in $anim", pose.rHipRx.isNaN())
        }
    }
}
