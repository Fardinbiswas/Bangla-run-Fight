package com.example.friendsfight.game

import kotlin.math.abs

/**
 * Pure JVM Adrenaline Flow Streak system for Run Mode.
 *
 * Chaining clean actions (coins, obstacle jumps, near-misses, stunt jumps, train-gap jumps,
 * police escapes) fills a decaying momentum gauge and climbs multiplier tiers:
 *   1x (base) -> 2x (STRIDE) -> 3x (BLAZING) -> 5x (OVERDRIVE)
 *
 * Collisions shatter Flow back to 1x, creating genuine risk-reward mastery without changing
 * core swipe controls or hurting casual players.
 */
class RunFlowController {
    companion object {
        const val MAX_CHARGE = 100f
        const val TIER_2_THRESHOLD = 28f
        const val TIER_3_THRESHOLD = 60f
        const val TIER_5_THRESHOLD = 88f
    }

    var flowCharge: Float = 0f
        private set
    var multiplier: Int = 1
        private set
    var maxMultiplierReached: Int = 1
        private set
    var totalFlowChains: Int = 0
        private set
    var tierLabel: String = ""
        private set
    var lastTierChangeBanner: String = ""
        private set

    fun reset() {
        flowCharge = 0f
        multiplier = 1
        maxMultiplierReached = 1
        totalFlowChains = 0
        tierLabel = ""
        lastTierChangeBanner = ""
    }

    /**
     * Adds adrenaline momentum from a skillful action.
     * @return true if this action promoted the runner into a higher multiplier tier.
     */
    fun addMomentum(amount: Float): Boolean {
        if (amount <= 0f) return false
        val prevMult = multiplier
        flowCharge = (flowCharge + amount).coerceIn(0f, MAX_CHARGE)
        totalFlowChains++
        recomputeTier()
        val promoted = multiplier > prevMult
        lastTierChangeBanner = if (promoted) {
            "FLOW ×$multiplier • $tierLabel!"
        } else {
            ""
        }
        return promoted
    }

    /**
     * Breaks Flow immediately on a collision (risk-reward consequence).
     */
    fun breakFlow(): Boolean {
        val hadFlow = multiplier > 1 || flowCharge > 12f
        flowCharge = 0f
        multiplier = 1
        tierLabel = ""
        lastTierChangeBanner = ""
        return hadFlow
    }

    /**
     * Decays momentum gently during quiet stretches so players are motivated to keep chaining.
     */
    fun update(dt: Float) {
        if (flowCharge <= 0f) return
        val safeDt = dt.coerceIn(0f, 0.2f)
        // Faster decay at peak tiers keeps Overdrive exhilarating
        val drainPerSec = when (multiplier) {
            5 -> 9.0f
            3 -> 6.8f
            2 -> 4.6f
            else -> 3.4f
        }
        flowCharge = (flowCharge - drainPerSec * safeDt).coerceAtLeast(0f)
        recomputeTier()
    }

    private fun recomputeTier() {
        multiplier = when {
            flowCharge >= TIER_5_THRESHOLD -> 5
            flowCharge >= TIER_3_THRESHOLD -> 3
            flowCharge >= TIER_2_THRESHOLD -> 2
            else -> 1
        }
        if (multiplier > maxMultiplierReached) {
            maxMultiplierReached = multiplier
        }
        tierLabel = when (multiplier) {
            5 -> "OVERDRIVE"
            3 -> "BLAZING"
            2 -> "STRIDE"
            else -> ""
        }
    }

    /** Normalized 0..1 bar fill for the compact Flow HUD meter. */
    val momentumFraction: Float
        get() = (flowCharge / MAX_CHARGE).coerceIn(0f, 1f)

    /**
     * Shared camera FOV boost (degrees) synchronized across game state and 3D renderer.
     */
    fun computeCameraFovBoost(
        runSpeedZ: Float,
        activePowerUp: PowerUpType?,
        speedBoostActive: Boolean
    ): Float {
        val speedNorm = ((runSpeedZ - 0.38f) / 0.36f).coerceIn(0f, 1f)
        val flowBoost = when (multiplier) {
            5 -> 6.0f
            3 -> 3.8f
            2 -> 1.6f
            else -> 0f
        }
        val powerBoost = when {
            speedBoostActive -> 5.5f
            activePowerUp == PowerUpType.JETPACK -> 4.5f
            activePowerUp == PowerUpType.MOTORBIKE -> 3.5f
            activePowerUp == PowerUpType.BICYCLE -> 1.2f
            else -> 0f
        }
        return (speedNorm * 3.0f + flowBoost + powerBoost).coerceIn(0f, 11.5f)
    }

    /**
     * Normalized 0..1 intensity for 3D wind/speed lines streaking past the runner.
     */
    fun computeSpeedLineIntensity(
        runSpeedZ: Float,
        activePowerUp: PowerUpType?,
        speedBoostActive: Boolean
    ): Float {
        var intensity = ((runSpeedZ - 0.50f) / 0.24f).coerceIn(0f, 0.55f)
        if (multiplier >= 3) intensity += if (multiplier >= 5) 0.55f else 0.32f
        if (speedBoostActive) intensity += 0.55f
        if (activePowerUp == PowerUpType.JETPACK || activePowerUp == PowerUpType.MOTORBIKE) intensity += 0.30f
        return intensity.coerceIn(0f, 1.0f)
    }
}

/**
 * Pure JVM helper computing smooth dynamic weather lightning flashes during rainstorms.
 */
class RainLightningController {
    var flashIntensity: Float = 0f
        private set
    private var cooldownSec: Float = 11f

    fun reset() {
        flashIntensity = 0f
        cooldownSec = 11f
    }

    /** @return true on the exact frame a distant lightning strike begins. */
    fun update(dt: Float, isRaining: Boolean, randomRoll01: Float): Boolean {
        val safeDt = dt.coerceIn(0f, 0.2f)
        if (flashIntensity > 0f) {
            flashIntensity = (flashIntensity - safeDt * 3.4f).coerceAtLeast(0f)
        }
        if (!isRaining) {
            cooldownSec = cooldownSec.coerceAtLeast(8f)
            return false
        }
        cooldownSec -= safeDt
        if (cooldownSec <= 0f) {
            flashIntensity = 0.85f
            cooldownSec = 9.5f + abs(randomRoll01) * 11f
            return true
        }
        return false
    }
}
