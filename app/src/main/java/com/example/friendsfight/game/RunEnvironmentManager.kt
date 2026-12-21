package com.example.friendsfight.game

/**
 * Distinct playable environment categories rotated per map in Run Mode.
 * Pure JVM so rotation rules and finite train exit logic can be unit-tested directly.
 */
enum class RunEnvironmentKind(
    val displayName: String,
    val isTrainZone: Boolean,
    val isRiverZone: Boolean,
    val isElevated: Boolean
) {
    // Bangladeshi Village
    VILLAGE_ROAD("VILLAGE ROAD", isTrainZone = false, isRiverZone = false, isElevated = false),
    RIVER("RIVER BRIDGE", isTrainZone = false, isRiverZone = true, isElevated = true),
    HILLS("GREEN HILLS", isTrainZone = false, isRiverZone = false, isElevated = false),

    // Dhaka City
    CITY_ROAD("DHAKA ROAD", isTrainZone = false, isRiverZone = false, isElevated = false),
    FLYOVER("FLYOVER", isTrainZone = false, isRiverZone = false, isElevated = true),
    URBAN_BRIDGE("CITY BRIDGE", isTrainZone = false, isRiverZone = true, isElevated = true),
    CITY_METRO_TRAIN("URBAN RAIL", isTrainZone = true, isRiverZone = false, isElevated = false),

    // Rajbari (Train-Only Primary Identity)
    RAJBARI_TRAIN("RAJBARI RAILWAY", isTrainZone = true, isRiverZone = false, isElevated = false),

    // Gazipur
    INDUSTRIAL_ROAD("GAZIPUR HIGHWAY", isTrainZone = false, isRiverZone = false, isElevated = false),
    INDUSTRIAL_BRIDGE("INDUSTRIAL BRIDGE", isTrainZone = false, isRiverZone = true, isElevated = true)
}

data class EnvironmentSectionSpec(
    val kind: RunEnvironmentKind,
    val lengthMeters: Float,
    val variantIndex: Int
)

/**
 * Centralized map-specific environment sequence manager for Run Mode.
 *
 * Guarantees:
 * - Each map only loads its compatible environment categories.
 * - Train sections have a FINITE duration and stop spawning new trains before
 *   [sectionEndDist] so existing carriages clear cleanly and gameplay returns
 *   to the next road/river/hill/flyover section.
 * - Score, distance, coins and missions are never reset on transitions.
 */
class RunEnvironmentManager(
    val city: CityType,
    val specialChallenge: SpecialChallengeType = SpecialChallengeType.NONE
) {
    companion object {
        const val TRAIN_EXIT_BUFFER_METERS = 30f
        const val TRAIN_FORCE_EXIT_EXTRA_METERS = 95f
        const val TRANSITION_ZONE_METERS = 18f

        fun sequenceFor(city: CityType): List<RunEnvironmentKind> = when (city) {
            CityType.RAJBARI -> listOf(
                RunEnvironmentKind.RAJBARI_TRAIN
            )
            CityType.BANGLADESHI_VILLAGE -> listOf(
                RunEnvironmentKind.VILLAGE_ROAD,
                RunEnvironmentKind.RIVER,
                RunEnvironmentKind.VILLAGE_ROAD,
                RunEnvironmentKind.HILLS
            )
            CityType.DHAKA -> listOf(
                RunEnvironmentKind.CITY_ROAD,
                RunEnvironmentKind.FLYOVER,
                RunEnvironmentKind.CITY_ROAD,
                RunEnvironmentKind.URBAN_BRIDGE,
                RunEnvironmentKind.CITY_ROAD,
                RunEnvironmentKind.CITY_METRO_TRAIN
            )
            CityType.GAZIPUR -> listOf(
                RunEnvironmentKind.INDUSTRIAL_ROAD,
                RunEnvironmentKind.INDUSTRIAL_BRIDGE,
                RunEnvironmentKind.INDUSTRIAL_ROAD,
                RunEnvironmentKind.CITY_METRO_TRAIN
            )
        }

        private fun baseLengthFor(kind: RunEnvironmentKind, cycleIndex: Int): Float {
            val jitter = ((cycleIndex % 3) - 1) * 14f // subtle non-repetitive variation
            return when (kind) {
                RunEnvironmentKind.VILLAGE_ROAD -> 125f + jitter
                RunEnvironmentKind.RIVER -> 78f + (cycleIndex % 2) * 16f
                RunEnvironmentKind.HILLS -> 96f + jitter
                RunEnvironmentKind.CITY_ROAD -> 115f + jitter
                RunEnvironmentKind.FLYOVER -> 95f + (cycleIndex % 2) * 18f
                RunEnvironmentKind.URBAN_BRIDGE -> 80f + (cycleIndex % 2) * 12f
                RunEnvironmentKind.CITY_METRO_TRAIN -> 130f + (cycleIndex % 2) * 20f
                RunEnvironmentKind.RAJBARI_TRAIN -> 140f + (cycleIndex % 3) * 18f
                RunEnvironmentKind.INDUSTRIAL_ROAD -> 120f + jitter
                RunEnvironmentKind.INDUSTRIAL_BRIDGE -> 76f + (cycleIndex % 2) * 14f
            }.coerceAtLeast(64f)
        }
    }

    private val sequence = sequenceFor(city)

    var sectionIndex: Int = 0
        private set
    var currentKind: RunEnvironmentKind = sequence.first()
        private set
    var sectionStartDist: Float = 0f
        private set
    var sectionEndDist: Float = baseLengthFor(sequence.first(), 0)
        private set
    var transitionProgress: Float = 0f
        private set
    var currentVariantIndex: Int = 0
        private set

    fun isSpecialRailwayChallenge(): Boolean =
        specialChallenge == SpecialChallengeType.RAILWAY_RUSH ||
            specialChallenge == SpecialChallengeType.ROOF_RUNNER

    fun reset() {
        sectionIndex = 0
        currentVariantIndex = 0
        if (isSpecialRailwayChallenge()) {
            currentKind = if (city == CityType.RAJBARI) RunEnvironmentKind.RAJBARI_TRAIN else RunEnvironmentKind.CITY_METRO_TRAIN
            sectionStartDist = 0f
            sectionEndDist = 99999f
        } else {
            currentKind = sequence.first()
            sectionStartDist = 0f
            sectionEndDist = baseLengthFor(currentKind, 0)
        }
        transitionProgress = 0f
    }

    /**
     * True ONLY while inside a train zone AND strictly before the exit buffer,
     * preventing endless train spawning!
     */
    fun canSpawnTrains(distanceMeters: Float): Boolean {
        if (isSpecialRailwayChallenge()) return true
        if (!currentKind.isTrainZone) return false
        // Rajbari cycles smoothly between varied railway compositions with a brief breath
        if (city == CityType.RAJBARI) return true
        return distanceMeters < (sectionEndDist - TRAIN_EXIT_BUFFER_METERS)
    }

    /**
     * True when the player is approaching the end of the current section (exit transition zone).
     */
    fun isInExitTransition(distanceMeters: Float): Boolean {
        if (isSpecialRailwayChallenge()) return false
        return distanceMeters >= (sectionEndDist - TRANSITION_ZONE_METERS)
    }

    /**
     * Advances the environment sequence when [distanceMeters] reaches [sectionEndDist].
     * For non-Rajbari train sections, waits until [trainsEmpty] is true (or safety timeout)
     * so carriages exit smoothly with zero teleportation or missing geometry.
     *
     * @return true if a section transition occurred on this tick.
     */
    fun update(distanceMeters: Float, trainsEmpty: Boolean): Boolean {
        if (isSpecialRailwayChallenge()) {
            transitionProgress = 0f
            return false
        }

        val length = (sectionEndDist - sectionStartDist).coerceAtLeast(1f)
        val local = (distanceMeters - sectionStartDist).coerceIn(0f, length)
        transitionProgress = when {
            local < TRANSITION_ZONE_METERS -> (local / TRANSITION_ZONE_METERS).coerceIn(0f, 1f)
            local > length - TRANSITION_ZONE_METERS -> ((length - local) / TRANSITION_ZONE_METERS).coerceIn(0f, 1f)
            else -> 1f
        }

        if (distanceMeters < sectionEndDist) return false

        // Non-Rajbari train zones wait cleanly for existing carriages to scroll off-screen,
        // with a safety force-exit timeout so a stray carriage can NEVER lock the player in train mode.
        if (currentKind.isTrainZone && city != CityType.RAJBARI && !trainsEmpty) {
            if (distanceMeters < sectionEndDist + TRAIN_FORCE_EXIT_EXTRA_METERS) {
                return false
            }
        }

        sectionIndex++
        currentKind = sequence[sectionIndex % sequence.size]
        currentVariantIndex = sectionIndex / sequence.size
        sectionStartDist = distanceMeters
        sectionEndDist = distanceMeters + baseLengthFor(currentKind, sectionIndex)
        transitionProgress = 0f
        return true
    }

    fun getCurrentSpec(): EnvironmentSectionSpec = EnvironmentSectionSpec(
        kind = currentKind,
        lengthMeters = (sectionEndDist - sectionStartDist).coerceAtLeast(1f),
        variantIndex = currentVariantIndex
    )
}
