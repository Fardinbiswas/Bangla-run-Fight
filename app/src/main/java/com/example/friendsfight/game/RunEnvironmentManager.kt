package com.example.friendsfight.game

/**
 * Distinct playable environment categories rotated per map in Run Mode.
 * Pure JVM so rotation rules, seamless transition windows, and finite train exit
 * logic can be unit-tested directly without Android runtime.
 */
enum class RunEnvironmentKind(
    val displayName: String,
    val isTrainZone: Boolean,
    val isRiverZone: Boolean,
    val isElevated: Boolean,
    val isElevatedMetro: Boolean = false
) {
    // Bangladeshi Village
    VILLAGE_ROAD("VILLAGE ROAD", isTrainZone = false, isRiverZone = false, isElevated = false),
    RIVER("RIVER BRIDGE", isTrainZone = false, isRiverZone = true, isElevated = true),
    HILLS("GREEN HILLS", isTrainZone = false, isRiverZone = false, isElevated = false),

    // Dhaka City (Elevated Metro Rail runs ABOVE the road on concrete viaduct pillars)
    CITY_ROAD("DHAKA ROAD", isTrainZone = false, isRiverZone = false, isElevated = false),
    CITY_METRO_TRAIN("DHAKA METRO RAIL", isTrainZone = false, isRiverZone = false, isElevated = false, isElevatedMetro = true),
    FLYOVER("FLYOVER", isTrainZone = false, isRiverZone = false, isElevated = true),
    URBAN_BRIDGE("CITY BRIDGE", isTrainZone = false, isRiverZone = true, isElevated = true),

    // Rajbari (alternating Normal Road <-> Passenger Train <-> River Bridge)
    RAJBARI_ROAD("RAJBARI ROAD", isTrainZone = false, isRiverZone = false, isElevated = false),
    RAJBARI_TRAIN("RAJBARI RAILWAY", isTrainZone = true, isRiverZone = false, isElevated = false),

    // Gazipur
    INDUSTRIAL_ROAD("GAZIPUR HIGHWAY", isTrainZone = false, isRiverZone = false, isElevated = false),
    INDUSTRIAL_BRIDGE("INDUSTRIAL BRIDGE", isTrainZone = false, isRiverZone = true, isElevated = true),

    // Padma Bridge (iconic cable-stayed steel truss bridge over the mighty Padma river)
    PADMA_DECK("PADMA BRIDGE", isTrainZone = false, isRiverZone = true, isElevated = true)
}

data class EnvironmentSectionSpec(
    val kind: RunEnvironmentKind,
    val lengthMeters: Float,
    val variantIndex: Int
)

data class EnvironmentSegmentRecord(
    val startDist: Float,
    val endDist: Float,
    val kind: RunEnvironmentKind,
    val index: Int
)

/**
 * Seamless overlapping environment transition manager for Run Mode.
 *
 * Guarantees:
 * - Each map rotates strictly through its authentic environments:
 *   - Dhaka: City Road -> Elevated Metro Rail -> Flyover -> City Road
 *   - Rajbari: Rajbari Road -> Passenger Train -> Rajbari Road -> River Bridge -> Passenger Train -> Rajbari Road
 *   - Village: Village Road -> River -> Hills (Mountain) -> Village Road -> River
 *   - Gazipur: Industrial Highway -> Industrial Bridge -> Industrial Highway -> Elevated Metro Rail
 * - Segment history lets the 3D renderer query [kindAtDistance] for ANY world-Z position,
 *   keeping the previous environment intact behind the player while progressively spawning
 *   the upcoming environment on the horizon (~100m ahead).
 * - Train sections have finite distance and stop spawning before [sectionEndDist] so
 *   connected coaches clear cleanly back to normal road with zero falling or gaps.
 * - Score, distance, coins and missions are never reset on transitions.
 */
class RunEnvironmentManager(
    val city: CityType,
    val specialChallenge: SpecialChallengeType = SpecialChallengeType.NONE
) {
    companion object {
        const val TRAIN_EXIT_BUFFER_METERS = 34f
        const val TRAIN_FORCE_EXIT_EXTRA_METERS = 95f
        const val TRANSITION_ZONE_METERS = 36f
        const val LOOKAHEAD_PRELOAD_METERS = 110f

        fun sequenceFor(city: CityType): List<RunEnvironmentKind> = when (city) {
            CityType.DHAKA -> listOf(
                RunEnvironmentKind.CITY_ROAD,
                RunEnvironmentKind.CITY_METRO_TRAIN,
                RunEnvironmentKind.FLYOVER,
                RunEnvironmentKind.CITY_ROAD
            )
            CityType.RAJBARI -> listOf(
                RunEnvironmentKind.RAJBARI_ROAD,
                RunEnvironmentKind.RAJBARI_TRAIN,
                RunEnvironmentKind.RAJBARI_ROAD,
                RunEnvironmentKind.RIVER,
                RunEnvironmentKind.RAJBARI_TRAIN,
                RunEnvironmentKind.RAJBARI_ROAD
            )
            CityType.BANGLADESHI_VILLAGE -> listOf(
                RunEnvironmentKind.VILLAGE_ROAD,
                RunEnvironmentKind.RIVER,
                RunEnvironmentKind.HILLS,
                RunEnvironmentKind.VILLAGE_ROAD,
                RunEnvironmentKind.RIVER
            )
            CityType.GAZIPUR -> listOf(
                RunEnvironmentKind.INDUSTRIAL_ROAD,
                RunEnvironmentKind.INDUSTRIAL_BRIDGE,
                RunEnvironmentKind.INDUSTRIAL_ROAD,
                RunEnvironmentKind.CITY_METRO_TRAIN
            )
            CityType.CHATTOGRAM -> listOf(
                RunEnvironmentKind.CITY_ROAD,
                RunEnvironmentKind.URBAN_BRIDGE,
                RunEnvironmentKind.HILLS,
                RunEnvironmentKind.CITY_ROAD
            )
            CityType.RANGPUR -> listOf(
                RunEnvironmentKind.INDUSTRIAL_ROAD,
                RunEnvironmentKind.RIVER,
                RunEnvironmentKind.VILLAGE_ROAD,
                RunEnvironmentKind.INDUSTRIAL_ROAD
            )
            CityType.RANGAMATI -> listOf(
                RunEnvironmentKind.HILLS,
                RunEnvironmentKind.RIVER,
                RunEnvironmentKind.HILLS,
                RunEnvironmentKind.VILLAGE_ROAD
            )
            CityType.PADMA_BRIDGE -> listOf(
                RunEnvironmentKind.PADMA_DECK,
                RunEnvironmentKind.URBAN_BRIDGE,
                RunEnvironmentKind.PADMA_DECK,
                RunEnvironmentKind.RIVER
            )
        }

        private fun baseLengthFor(kind: RunEnvironmentKind, cycleIndex: Int): Float {
            val jitter = ((cycleIndex % 3) - 1) * 12f
            return when (kind) {
                RunEnvironmentKind.VILLAGE_ROAD -> 130f + jitter
                RunEnvironmentKind.RIVER -> 92f + (cycleIndex % 2) * 18f
                RunEnvironmentKind.HILLS -> 110f + jitter
                RunEnvironmentKind.CITY_ROAD -> 120f + jitter
                RunEnvironmentKind.CITY_METRO_TRAIN -> 135f + (cycleIndex % 2) * 20f
                RunEnvironmentKind.FLYOVER -> 108f + (cycleIndex % 2) * 18f
                RunEnvironmentKind.URBAN_BRIDGE -> 88f + (cycleIndex % 2) * 12f
                RunEnvironmentKind.RAJBARI_ROAD -> 115f + jitter
                RunEnvironmentKind.RAJBARI_TRAIN -> 138f + (cycleIndex % 3) * 18f
                RunEnvironmentKind.INDUSTRIAL_ROAD -> 120f + jitter
                RunEnvironmentKind.INDUSTRIAL_BRIDGE -> 84f + (cycleIndex % 2) * 14f
                RunEnvironmentKind.PADMA_DECK -> 165f + (cycleIndex % 2) * 25f
            }.coerceAtLeast(72f)
        }
    }

    private val sequence = sequenceFor(city)

    // Tiny zero-allocation ring buffer storing recent past segments so objects behind the player
    // remain visually intact until safely culled off-camera.
    private val history = ArrayDeque<EnvironmentSegmentRecord>(6)

    var sectionIndex: Int = 0
        private set
    var currentKind: RunEnvironmentKind = sequence.first()
        private set
    var previousKind: RunEnvironmentKind = sequence.first()
        private set
    var nextKind: RunEnvironmentKind = sequence[1 % sequence.size]
        private set
    var sectionStartDist: Float = 0f
        private set
    var sectionEndDist: Float = baseLengthFor(sequence.first(), 0)
        private set
    var transitionProgress: Float = 1f
        private set
    var exitBlendFactor: Float = 0f
        private set
    var currentVariantIndex: Int = 0
        private set

    init {
        history.addLast(EnvironmentSegmentRecord(0f, sectionEndDist, currentKind, 0))
    }

    fun isSpecialRailwayChallenge(): Boolean =
        specialChallenge == SpecialChallengeType.RAILWAY_RUSH ||
            specialChallenge == SpecialChallengeType.ROOF_RUNNER

    fun reset() {
        sectionIndex = 0
        currentVariantIndex = 0
        history.clear()
        if (isSpecialRailwayChallenge()) {
            currentKind = RunEnvironmentKind.RAJBARI_TRAIN
            previousKind = currentKind
            nextKind = currentKind
            sectionStartDist = 0f
            sectionEndDist = 99999f
        } else {
            currentKind = sequence.first()
            previousKind = currentKind
            nextKind = sequence[1 % sequence.size]
            sectionStartDist = 0f
            sectionEndDist = baseLengthFor(currentKind, 0)
        }
        history.addLast(EnvironmentSegmentRecord(sectionStartDist, sectionEndDist, currentKind, 0))
        transitionProgress = 1f
        exitBlendFactor = 0f
    }

    /**
     * Returns the exact environment kind anchored at any track distance [worldDistanceMeters].
     * Used by the 3D renderer so upcoming scenery appears on the horizon while previous
     * scenery stays cleanly behind the camera — eliminating abrupt full-screen pops!
     */
    fun kindAtDistance(worldDistanceMeters: Float): RunEnvironmentKind {
        if (isSpecialRailwayChallenge()) return currentKind
        if (worldDistanceMeters >= sectionEndDist) {
            return nextKind
        }
        if (worldDistanceMeters >= sectionStartDist) {
            return currentKind
        }
        // Look backwards through recent segment history for objects trailing behind the player
        for (i in history.size - 1 downTo 0) {
            val seg = history[i]
            if (worldDistanceMeters >= seg.startDist) {
                return seg.kind
            }
        }
        return previousKind
    }

    /**
     * Computes a smooth 0..1 proximity weight for the upcoming environment boundary so
     * building density, vegetation density, sky colors and lighting cross-fade gracefully.
     */
    fun computeUpcomingBlend(distanceMeters: Float): Float {
        if (isSpecialRailwayChallenge()) return 0f
        val remaining = (sectionEndDist - distanceMeters).coerceAtLeast(0f)
        if (remaining >= TRANSITION_ZONE_METERS) return 0f
        val raw = (1f - remaining / TRANSITION_ZONE_METERS).coerceIn(0f, 1f)
        return raw * raw * (3f - 2f * raw) // smoothstep
    }

    /**
     * Computes a smooth 0..1 entry settle weight after entering a new section (keeps sky/fog seamless).
     */
    fun computeEntrySettleBlend(distanceMeters: Float): Float {
        if (isSpecialRailwayChallenge()) return 1f
        val local = (distanceMeters - sectionStartDist).coerceAtLeast(0f)
        if (local >= TRANSITION_ZONE_METERS) return 1f
        val raw = (local / TRANSITION_ZONE_METERS).coerceIn(0f, 1f)
        return raw * raw * (3f - 2f * raw)
    }

    /**
     * True while inside the preloading horizon window before the next section begins.
     */
    fun shouldPreloadNextSegment(distanceMeters: Float): Boolean {
        if (isSpecialRailwayChallenge()) return false
        return (sectionEndDist - distanceMeters) <= LOOKAHEAD_PRELOAD_METERS
    }

    /**
     * True ONLY while inside a ground-level passenger train zone AND strictly before the
     * exit buffer, preventing endless train spawning and keeping road transitions clean.
     */
    fun canSpawnTrains(distanceMeters: Float): Boolean {
        if (isSpecialRailwayChallenge()) return true
        if (!currentKind.isTrainZone) return false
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
     * Ground train zones wait cleanly until [trainsEmpty] is true (or safety timeout)
     * so connected coaches finish exiting before transitioning to the next road/river section.
     *
     * @return true if a section transition occurred on this tick.
     */
    fun update(distanceMeters: Float, trainsEmpty: Boolean): Boolean {
        if (isSpecialRailwayChallenge()) {
            transitionProgress = 1f
            exitBlendFactor = 0f
            return false
        }

        val length = (sectionEndDist - sectionStartDist).coerceAtLeast(1f)
        val local = (distanceMeters - sectionStartDist).coerceIn(0f, length)
        transitionProgress = when {
            local < TRANSITION_ZONE_METERS -> (local / TRANSITION_ZONE_METERS).coerceIn(0f, 1f)
            local > length - TRANSITION_ZONE_METERS -> ((length - local) / TRANSITION_ZONE_METERS).coerceIn(0f, 1f)
            else -> 1f
        }
        exitBlendFactor = computeUpcomingBlend(distanceMeters)

        if (distanceMeters < sectionEndDist) return false

        // Wait cleanly for existing passenger train coaches to scroll past camera
        // (with safety force-exit timeout so a stray carriage can never lock train mode).
        if (currentKind.isTrainZone && !trainsEmpty) {
            if (distanceMeters < sectionEndDist + TRAIN_FORCE_EXIT_EXTRA_METERS) {
                return false
            }
        }

        // Seal final exact endDist of outgoing segment in history before advancing
        if (history.isNotEmpty()) {
            val last = history.removeLast()
            history.addLast(last.copy(endDist = distanceMeters))
        }
        previousKind = currentKind
        sectionIndex++
        currentKind = sequence[sectionIndex % sequence.size]
        nextKind = sequence[(sectionIndex + 1) % sequence.size]
        currentVariantIndex = sectionIndex / sequence.size
        sectionStartDist = distanceMeters
        sectionEndDist = distanceMeters + baseLengthFor(currentKind, sectionIndex)
        history.addLast(EnvironmentSegmentRecord(sectionStartDist, sectionEndDist, currentKind, sectionIndex))
        while (history.size > 5) {
            history.removeFirst()
        }
        transitionProgress = 0f
        exitBlendFactor = 0f
        return true
    }

    fun getCurrentSpec(): EnvironmentSectionSpec = EnvironmentSectionSpec(
        kind = currentKind,
        lengthMeters = (sectionEndDist - sectionStartDist).coerceAtLeast(1f),
        variantIndex = currentVariantIndex
    )

    fun getHistoryCount(): Int = history.size
}
