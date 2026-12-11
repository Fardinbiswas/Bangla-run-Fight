package com.example.friendsfight

import androidx.compose.ui.graphics.Color
import com.example.friendsfight.game.CityRunEngine
import com.example.friendsfight.game.CityType
import com.example.friendsfight.game.FighterState
import com.example.friendsfight.game.ObstacleType
import com.example.friendsfight.game.createRiya
import com.example.friendsfight.game.defaultVillains
import com.example.friendsfight.game.getAllPlayableCharacters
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
    fun testHealthBoundsAndAuthoritativeCurrentHealth() {
        val riya = createRiya()
        assertEquals(100f, riya.health, 0.001f)
        assertEquals(100f, riya.maxHealth, 0.001f)
        assertEquals(100f, riya.currentHealth, 0.001f)
        assertFalse("Single hit flag should default to false", riya.hasAppliedHitThisAttack)

        // Take 20 damage -> 80 / 100
        riya.health = (riya.health - 20f).coerceIn(0f, riya.maxHealth)
        assertEquals(80f, riya.currentHealth, 0.001f)

        // Overkill clamp -> 0 / 100
        riya.health = (riya.health - 120f).coerceIn(0f, riya.maxHealth)
        assertEquals(0f, riya.health, 0.001f)
        assertEquals(0f, riya.currentHealth, 0.001f)

        // Upper clamp -> 100 / 100
        riya.health = (riya.health + 200f).coerceIn(0f, riya.maxHealth)
        assertEquals(100f, riya.health, 0.001f)
        assertEquals(100f, riya.currentHealth, 0.001f)
    }

    @Test
    fun testFardinIsStrongestFighter() {
        val fardin = defaultVillains.first { it.id == "fardin" }
        val others = defaultVillains.filter { it.id != "fardin" }

        assertTrue("Other fighters must exist", others.isNotEmpty())
        others.forEach { other ->
            assertTrue("Fardin HP (${fardin.maxHealth}) must exceed ${other.name} (${other.maxHealth})", fardin.maxHealth > other.maxHealth)
            assertTrue("Fardin ATK (${fardin.attackPower}) must exceed ${other.name} (${other.attackPower})", fardin.attackPower > other.attackPower)
            assertTrue("Fardin DEF (${fardin.defense}) must exceed ${other.name} (${other.defense})", fardin.defense > other.defense)
            assertTrue("Fardin AI (${fardin.aiDifficulty}) must exceed ${other.name} (${other.aiDifficulty})", fardin.aiDifficulty > other.aiDifficulty)
            assertTrue("Fardin Special mult must exceed ${other.name}", fardin.specialDamageMultiplier > other.specialDamageMultiplier)
        }
    }

    @Test
    fun testFighterStateTransitions() {
        val riya = createRiya()
        assertEquals(FighterState.IDLE, riya.state)

        riya.state = FighterState.PUNCHING
        assertEquals(FighterState.PUNCHING, riya.state)

        riya.state = FighterState.STRONG_PUNCH
        assertEquals(FighterState.STRONG_PUNCH, riya.state)

        riya.state = FighterState.BLOCKING
        assertEquals(FighterState.BLOCKING, riya.state)

        riya.state = FighterState.DUCKING
        assertEquals(FighterState.DUCKING, riya.state)

        riya.state = FighterState.JUMPING
        assertEquals(FighterState.JUMPING, riya.state)

        riya.state = FighterState.KO
        assertEquals(FighterState.KO, riya.state)

        riya.state = FighterState.VICTORY
        assertEquals(FighterState.VICTORY, riya.state)
    }

    @Test
    fun testFighterAnatomyProperties() {
        val riya = createRiya()
        assertEquals(2.8f, riya.scaleFactor, 0.001f)
        assertEquals(Color(0xFFFFCC80), riya.skinTone)
        assertEquals("ponytail_headband", riya.hairStyle)
        assertEquals(Color(0xFFFFD700), riya.shirtColor)
        assertEquals(Color(0xFF5D4037), riya.pantsColor)
    }

    @Test
    fun testAllPlayableCharactersCount() {
        val characters = getAllPlayableCharacters()
        assertEquals(10, characters.size)
        assertEquals("Riya", characters[0].name)
        assertEquals("Fardin", characters[1].name)
    }

    @Test
    fun testRunnerLanesAndObstacleClearanceRules() {
        assertEquals(0, CityRunEngine.LANE_LEFT)
        assertEquals(1, CityRunEngine.LANE_CENTER)
        assertEquals(2, CityRunEngine.LANE_RIGHT)
        assertEquals(3, CityType.entries.size)

        // Jumpable obstacles have positive reachable clearance < 0.5
        assertTrue(ObstacleType.BARRIER.requiresJump)
        assertTrue(ObstacleType.BARRIER.jumpClearance < 0.5f)
        assertTrue(ObstacleType.CNG.requiresJump)
        assertTrue(ObstacleType.CNG.jumpClearance < 0.5f)
        assertTrue(ObstacleType.RICKSHAW.requiresJump)
        assertTrue(ObstacleType.RICKSHAW.jumpClearance < 0.5f)

        // Overhead sign requires ducking
        assertTrue(ObstacleType.OVERHEAD_SIGN.requiresDuck)
        assertFalse(ObstacleType.OVERHEAD_SIGN.requiresJump)

        // Bus requires lane change
        assertFalse(ObstacleType.BUS.requiresJump)
        assertFalse(ObstacleType.BUS.requiresDuck)
    }
}
