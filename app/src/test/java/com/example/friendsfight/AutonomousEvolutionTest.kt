package com.example.friendsfight

import com.example.friendsfight.game.*
import org.junit.Assert.*
import org.junit.Test

class AutonomousEvolutionTest {

    @Test
    fun testRunFlowControllerPromotionDecayAndBreak() {
        val flow = RunFlowController()
        assertEquals(1, flow.multiplier)
        assertEquals(0f, flow.momentumFraction, 0.001f)

        // Build into Tier 2 (STRIDE)
        val p2 = flow.addMomentum(32f)
        assertTrue("Expected promotion to 2x", p2)
        assertEquals(2, flow.multiplier)
        assertEquals("STRIDE", flow.tierLabel)
        assertTrue(flow.lastTierChangeBanner.contains("2"))

        // Build into Tier 3 (BLAZING)
        val p3 = flow.addMomentum(34f)
        assertTrue("Expected promotion to 3x", p3)
        assertEquals(3, flow.multiplier)
        assertEquals("BLAZING", flow.tierLabel)

        // Build into Tier 5 (OVERDRIVE)
        val p5 = flow.addMomentum(30f)
        assertTrue("Expected promotion to 5x", p5)
        assertEquals(5, flow.multiplier)
        assertEquals("OVERDRIVE", flow.tierLabel)
        assertEquals(5, flow.maxMultiplierReached)

        // Camera FOV surge & speed lines intensify strongly at Overdrive
        val fovCalm = RunFlowController().computeCameraFovBoost(0.38f, null, false)
        val fovPeak = flow.computeCameraFovBoost(0.66f, PowerUpType.MOTORBIKE, true)
        assertTrue("FOV boost at Overdrive + Boost ($fovPeak) must exceed calm ($fovCalm)", fovPeak > fovCalm + 6f)
        val windPeak = flow.computeSpeedLineIntensity(0.62f, PowerUpType.JETPACK, true)
        assertEquals(1.0f, windPeak, 0.001f)

        // Gentle decay eventually steps down tier
        repeat(20) { flow.update(0.2f) } // 4s decay at 9/sec = -36
        assertTrue("Flow should decay below peak tier after quiet stretch", flow.multiplier < 5)

        // Collision shatters Flow back to 1x while preserving maxMultiplierReached for summary
        assertTrue(flow.breakFlow())
        assertEquals(1, flow.multiplier)
        assertEquals(0f, flow.flowCharge, 0.001f)
        assertEquals(5, flow.maxMultiplierReached)
        assertFalse("Second breakFlow with no active flow returns false", flow.breakFlow())
    }

    @Test
    fun testRainLightningControllerBehavior() {
        val lightning = RainLightningController()
        assertEquals(0f, lightning.flashIntensity, 0.001f)

        // Never strikes when skies are clear
        var struckClear = false
        repeat(100) {
            if (lightning.update(0.2f, isRaining = false, randomRoll01 = 0.2f)) struckClear = true
        }
        assertFalse("Lightning must never fire when clear", struckClear)

        // Strikes during rain and smoothly fades back to zero
        var struckRain = false
        repeat(100) {
            if (lightning.update(0.2f, isRaining = true, randomRoll01 = 0.3f)) struckRain = true
        }
        assertTrue("Lightning should fire during sustained rain", struckRain)
        repeat(30) { lightning.update(0.1f, isRaining = false, randomRoll01 = 0.5f) }
        assertEquals("Flash must fade cleanly to 0", 0f, lightning.flashIntensity, 0.001f)
    }

    @Test
    fun testWeaponActiveBladeSpansCoverAllWeaponAttackStates() {
        val tests = listOf(
            "combat_knife" to FighterState.KNIFE_SLASH,
            "wooden_stick" to FighterState.STICK_SWING,
            "training_sword" to FighterState.SWORD_SLASH,
            "dual_swords" to FighterState.DUAL_SLASH,
            "storm_spear" to FighterState.SPEAR_THRUST,
            "dragon_combat_staff" to FighterState.STAFF_SPIN,
            "heavy_war_hammer" to FighterState.HAMMER_SLAM,
            "spiked_chain_whip" to FighterState.CHAIN_SPIN,
            "royal_bengal_halberd" to FighterState.HEAVY_WEAPON_SWING
        )
        for ((wId, moveState) in tests) {
            assertTrue("Expected weapon state for $wId -> $moveState", WeaponCatalog.isWeaponAttackState(moveState))
            assertNull("No hitbox during early wind-up for $wId", WeaponCatalog.computeActiveBladeSpan(wId, 3, 0.05f, moveState))
            val mid = WeaponCatalog.computeActiveBladeSpan(wId, 3, 0.52f, moveState)
            assertNotNull("Expected active blade span mid-swing for $wId", mid)
            assertTrue("Max reach must exceed min reach for $wId", mid!!.second > mid.first)
            assertNull("No hitbox during recovery for $wId", WeaponCatalog.computeActiveBladeSpan(wId, 3, 0.96f, moveState))
        }
    }

    @Test
    fun testAllAllowedVoiceLinesRemainUnblocked() {
        assertTrue(AudioManager.isAllowedVoiceDialogue("দৌড়া পাগলা, দৌড়া!"))
        assertTrue(AudioManager.isAllowedVoiceDialogue("সব জয় বাংলা করে দিলি!"))
        assertFalse(AudioManager.isAllowedVoiceDialogue("কয়েন ধর!"))
        assertFalse(AudioManager.isAllowedVoiceDialogue("Special Attack!"))
    }
}
