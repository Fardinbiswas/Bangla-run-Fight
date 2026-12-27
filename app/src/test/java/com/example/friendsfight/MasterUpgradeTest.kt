package com.example.friendsfight

import androidx.compose.ui.graphics.Color
import com.example.friendsfight.extra.ExtraGameStore
import com.example.friendsfight.extra.bounce.BounceGameEngine
import com.example.friendsfight.extra.bounce.BounceLevels
import com.example.friendsfight.extra.bounce.BounceSoundEvent
import com.example.friendsfight.extra.bounce.BounceState
import com.example.friendsfight.extra.bounce.BounceWorld
import com.example.friendsfight.game.*
import org.junit.Assert.*
import org.junit.Test

class MasterUpgradeTest {

    @Test
    fun testNewMasterWeaponsAndSpikedChainSpan() {
        val expectedIds = listOf(
            "dual_swords",
            "storm_spear",
            "dragon_combat_staff",
            "heavy_war_hammer",
            "solar_energy_sword",
            "electric_gauntlets",
            "double_blade_glaive",
            "spiked_chain_whip"
        )
        for (id in expectedIds) {
            val def = WeaponCatalog.findById(id)
            assertNotNull("Missing new weapon: $id", def)
            val atk = WeaponCatalog.attackStateFor(id, isHeavy = true)
            assertTrue("Attack state for $id must be recognized as weapon attack: $atk", WeaponCatalog.isWeaponAttackState(atk))
            assertTrue("Swing SFX non-empty for $id", WeaponCatalog.swingSfxFor(id).isNotBlank())
            assertTrue("Impact SFX non-empty for $id", WeaponCatalog.impactSfxFor(id).isNotBlank())
        }

        // Verify spiked chain whip produces a wide spinning active span
        val chainSpan = WeaponCatalog.computeActiveBladeSpan("spiked_chain_whip", 3, 0.55f, FighterState.CHAIN_SPIN)
        assertNotNull("Chain spin should have an active blade span mid-swing", chainSpan)
        assertTrue("Chain spin max reach should exceed standard punch", chainSpan!!.second >= 200f)

        // Verify all new weapon states are covered by FighterState
        val newStates = listOf(
            FighterState.DUAL_SLASH,
            FighterState.SPEAR_THRUST,
            FighterState.STAFF_SPIN,
            FighterState.HAMMER_SLAM,
            FighterState.CHAIN_SPIN
        )
        assertTrue(FighterState.entries.containsAll(newStates))
    }

    @Test
    fun testNewEnemiesVillainsAndLevel350Boss() {
        assertEquals(3, EnemyRoster300.zombieEnemies.size)
        assertEquals(3, EnemyRoster300.robotEnemies.size)
        assertEquals(6, EnemyRoster300.originalVillainEnemies.size)

        val boss350 = EnemyRoster300.createFinalBossLevel350()
        assertTrue(boss350.isBoss)
        assertTrue("Level 350 boss HP should be substantial", boss350.maxHealth >= 2500f)

        assertEquals(350, LevelRepository.MAX_LEVEL)
        assertTrue(350 in LevelRepository.CHAPTER_BOSS_LEVELS)
        assertEquals(ChapterInfo.CHAPTER_7, ChapterInfo.forLevel(325))
        assertEquals(ChapterInfo.CHAPTER_7, ChapterInfo.forLevel(350))
    }

    @Test
    fun testAll31HeroAndVillainSuitsSharedAcrossRunAndFightModes() {
        val suits = CustomizationCatalog.itemsFor(CustomCategory.SUIT)
        assertEquals(31, suits.size)
        assertEquals(10, CustomizationCatalog.suitsFor(SuitFaction.COSMIC_HERO).size)
        assertEquals(7, CustomizationCatalog.suitsFor(SuitFaction.GUARDIAN_HERO).size)
        assertEquals(7, CustomizationCatalog.suitsFor(SuitFaction.GALACTIC_VILLAIN).size)
        assertEquals(7, CustomizationCatalog.suitsFor(SuitFaction.CHAOS_VILLAIN).size)
        val baseFardin = createFardin(0f)
        for (s in suits) {
            assertNotNull("Suit ${s.id} must define 3D SuitStyle3D geometry", s.suitStyle)
            val tinted = CustomizationRepository.applyOutfitToFighter(baseFardin, CharacterOutfit(suitId = s.id))
            assertEquals("Suit ${s.id} must preserve original identity", baseFardin.id, tinted.id)
            assertEquals("Suit ${s.id} must preserve original hair", baseFardin.hairStyle, tinted.hairStyle)
            assertEquals("Suit ${s.id} must preserve original skin tone", baseFardin.skinTone, tinted.skinTone)
            assertEquals("Suit ${s.id} shirtColor must match suit primary color", Color(s.colorArgb), tinted.shirtColor)
        }
    }

    @Test
    fun testStopZoneAndNaturalGearMultipliers() {
        assertTrue(VehicleScaleConfig.STOP_ZONE_BEFORE_METERS >= 20f)
        assertTrue(VehicleScaleConfig.STOP_MAX_SPEED_KMH >= 15f)
        assertTrue(VehicleScaleConfig.STOP_APPROACH_ASSIST_METERS > VehicleScaleConfig.STOP_ZONE_BEFORE_METERS)
    }

    @Test
    fun testBounceInvulnSingleLifeLossSoundEventsAndMarathonWorld() {
        assertEquals(36, ExtraGameStore.TOTAL_BOUNCE_LEVELS)
        val marathon = BounceLevels.levelsInWorld(BounceWorld.GRAND_MARATHON)
        assertEquals(6, marathon.size)
        for (lvl in marathon) {
            assertTrue("Marathon level ${lvl.number} must have 3 checkpoints", lvl.checkpoints.size >= 3)
            assertTrue("Marathon level ${lvl.number} must be extra-long (${lvl.worldWidth})", lvl.worldWidth >= 145f)
            assertTrue("Marathon level ${lvl.number} par time generous", lvl.parTimeSec >= 130f)
        }

        val eng = BounceGameEngine(BounceLevels.getLevel(1))
        val events = mutableListOf<BounceSoundEvent>()
        eng.onSoundEvent = { events.add(it) }
        assertEquals(BounceState.PLAYING, eng.state)

        // Settle onto ground & trigger jump -> land sound sequence
        repeat(40) { eng.step(1f / 60f) }
        assertTrue(eng.grounded)
        eng.triggerJumpPressed()
        assertTrue("Jump sound must fire", BounceSoundEvent.JUMP in events)

        // Single hit deducts strictly 1 life even if damaged repeatedly inside invuln window
        val livesBefore = eng.lives
        eng.damageBall()
        assertEquals(livesBefore - 1, eng.lives)
        assertTrue(eng.invulnTimer > 1.0f)
        eng.damageBall()
        assertEquals("Must not double-deduct life during invulnerability frames", livesBefore - 1, eng.lives)

        // Collect all rings & enter exit -> LEVEL_COMPLETE event
        eng.level.rings.filter { !it.isSecret }.forEach { eng.collectedRingIds.add(it.id) }
        eng.ballX = eng.level.exitX
        eng.ballY = eng.level.exitY
        eng.step(1f / 60f)
        assertNotNull(eng.levelComplete)
        assertTrue("Level complete SFX must fire", BounceSoundEvent.LEVEL_COMPLETE in events)
    }

    @Test
    fun testThreeCarKnockAwayPhraseFilterAndWeaponVoiceAllowed() {
        assertTrue(AudioManager.isAllowedVoiceDialogue("সব জয় বাংলা করে দিলি!"))
        assertFalse(AudioManager.isAllowedVoiceDialogue("কয়েন ধর"))
        assertFalse(AudioManager.isAllowedVoiceDialogue("Special Attack"))
    }
}
