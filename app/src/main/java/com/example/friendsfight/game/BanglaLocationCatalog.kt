package com.example.friendsfight.game

/**
 * Rich Bangladeshi location definitions with authentic Bengali names,
 * geographically sensible route spacing, distinct visual themes, optional
 * railway station rescue missions, and river swimming crossings.
 */
enum class LocationStyle {
    MARKET_BAZAR,      // Busy rural marketplace with shops, awnings, people & signboards
    RESIDENTIAL_BARI,  // Large traditional Bangladeshi bari / villa compound
    DUAL_VILLA,        // Chobdar Villa & Abdul Villa side-by-side with individual name boards
    RIVER_TOWN,        // Riverbank town approach (Goalanda)
    RIVER_SWIM_WIDE,   // Wide Padma River (পদ্মা নদী) swimming crossing
    RIVER_SWIM_SMALL,  // Smaller Jula River (জুলা নদী) swimming crossing
    RURAL_VILLAGE,     // Distinct rural village road, fields & cottages
    RAILWAY_STATION,   // Rajbari district railway station platform & shelter
    URBAN_COMMERCIAL,  // Dhaka commercial hub (Motijheel, Paltan, Gulistan)
    URBAN_CAMPUS,      // Leafy cultural/university zone (Shahbagh, DU, Nilkhet, Dhanmondi)
    URBAN_MARKET,      // Busy city bazaar (New Market, City Bazar)
    URBAN_METRO,       // Elevated Metro corridor (Mirpur, Uttara)
    INDUSTRIAL_HUB,    // Gazipur factory/highway hubs
    COASTAL_BEACH,     // Chattogram Patenga
    SCENIC_LAKE        // Chattogram Foy's Lake
}

data class BanglaLocationDef(
    val id: String,
    val banglaName: String,
    val bannerPrefix: String,
    val subtitle: String,
    val style: LocationStyle,
    val startDistMeters: Float,
    val lengthMeters: Float,
    val visualVariant: Int = 0,
    val hasStationMission: Boolean = false,
    val missionTitleBn: String = "",
    val missionRewardCoins: Int = 120,
    val isTwinHouseSecondBoard: String? = null
) {
    val fullBannerBn: String get() = if (style == LocationStyle.RAILWAY_STATION) banglaName else "$bannerPrefix $banglaName"
    val boardTitleBn: String get() = banglaName
    val boardSubtitleBn: String get() = if (style == LocationStyle.RAILWAY_STATION) "" else subtitle
    val endDistMeters: Float get() = startDistMeters + lengthMeters
    val isSwimmingZone: Boolean get() = style == LocationStyle.RIVER_SWIM_WIDE || style == LocationStyle.RIVER_SWIM_SMALL
}

object BanglaLocationCatalog {

    // 1. Rajbari District Railway Stations — short Bengali station names ONLY (no extra subtitles or English)
    val rajbariStations: List<BanglaLocationDef> = listOf(
        BanglaLocationDef("rb_rajbari", "রাজবাড়ী", "", "", LocationStyle.RAILWAY_STATION, 60f, 320f, 0),
        BanglaLocationDef("rb_khankhanapur", "খানখানাপুর", "", "", LocationStyle.RAILWAY_STATION, 420f, 320f, 1, hasStationMission = true, missionTitleBn = "বিপদে পড়া যাত্রীকে উদ্ধার করো!", missionRewardCoins = 160),
        BanglaLocationDef("rb_basantapur", "বসন্তপুর", "", "", LocationStyle.RAILWAY_STATION, 780f, 320f, 2),
        BanglaLocationDef("rb_amirabad", "আমিরাবাদ", "", "", LocationStyle.RAILWAY_STATION, 1140f, 320f, 3, hasStationMission = true, missionTitleBn = "আহত যাত্রীকে সাহায্য করো!", missionRewardCoins = 180),
        BanglaLocationDef("rb_goalondaghat", "গোয়ালন্দঘাট", "", "", LocationStyle.RAILWAY_STATION, 1500f, 340f, 4),
        BanglaLocationDef("rb_pachuria", "পাচুরিয়া", "", "", LocationStyle.RAILWAY_STATION, 1880f, 320f, 0, hasStationMission = true, missionTitleBn = "আটকে পড়া শিশুকে নিরাপদে আনো!", missionRewardCoins = 210),
        BanglaLocationDef("rb_kalukhali", "কালুখালী", "", "", LocationStyle.RAILWAY_STATION, 2240f, 340f, 1),
        BanglaLocationDef("rb_ratandia", "রতনদিয়া", "", "", LocationStyle.RAILWAY_STATION, 2620f, 320f, 2, hasStationMission = true, missionTitleBn = "স্টেশনে শত্রুদের হাত থেকে যাত্রী বাঁচাও!", missionRewardCoins = 240),
        BanglaLocationDef("rb_mrigibazar", "মৃগী বাজার", "", "", LocationStyle.RAILWAY_STATION, 2980f, 320f, 3),
        BanglaLocationDef("rb_pangsa", "পাংশা", "", "", LocationStyle.RAILWAY_STATION, 3340f, 360f, 4, hasStationMission = true, missionTitleBn = "শেষ অভিযানে সকল যাত্রীকে রক্ষা করো!", missionRewardCoins = 300)
    )

    // 2. Rajbari Village Run — EXACT required opening: কাটাখালি বাজার -> বিশ্বাস বাড়ি -> ছব্দার/আব্দুল ভিলা
    val villageLocations: List<BanglaLocationDef> = listOf(
        BanglaLocationDef("vg_katakhali", "কাটাখালি বাজার", "আপনি এখন", "ব্যস্ত গ্রামীণ বাজার", LocationStyle.MARKET_BAZAR, 75f, 260f, 0),
        BanglaLocationDef("vg_biswasbari", "বিশ্বাস বাড়ি", "পরবর্তী গন্তব্য:", "ঐতিহ্যবাহী গ্রামীণ বাড়ি", LocationStyle.RESIDENTIAL_BARI, 360f, 260f, 1),
        BanglaLocationDef("vg_chobdar_abdul", "ছব্দার ভিলা", "আপনি এখন", "পাশাপাশি ছব্দার ভিলা ও আব্দুল ভিলা", LocationStyle.DUAL_VILLA, 660f, 280f, 2, isTwinHouseSecondBoard = "আব্দুল ভিলা"),
        BanglaLocationDef("vg_goalanda", "গোয়ালন্দ", "স্বাগতম —", "নদী তীরের জনপদ", LocationStyle.RIVER_TOWN, 980f, 260f, 3),
        BanglaLocationDef("vg_padma", "পদ্মা নদী", "সাবধান! সাঁতরে পার হোন —", "বিশাল পদ্মা নদী পারাপার", LocationStyle.RIVER_SWIM_WIDE, 1280f, 190f, 0),
        BanglaLocationDef("vg_antormor", "অন্তরমোড়", "স্বাগতম —", "গ্রাম্য মোড় ও চায়ের দোকান", LocationStyle.MARKET_BAZAR, 1520f, 280f, 1),
        BanglaLocationDef("vg_chotovakla", "ছোটভাকলা", "আপনি এখন", "সবুজ ধানের মাঠ", LocationStyle.RURAL_VILLAGE, 1840f, 300f, 2),
        BanglaLocationDef("vg_borat", "বরাট", "আপনি এখন", "খেজুর গাছের রাস্তা", LocationStyle.RURAL_VILLAGE, 2180f, 300f, 3),
        BanglaLocationDef("vg_jula", "জুলা নদী", "সাঁতরে পার হোন —", "ছোট শান্ত জুলা নদী", LocationStyle.RIVER_SWIM_SMALL, 2520f, 140f, 1),
        BanglaLocationDef("vg_madhurdia", "মধুরদিয়া", "স্বাগতম —", "বাঁশঝাড় ও পুকুরপাড়", LocationStyle.RURAL_VILLAGE, 2700f, 300f, 0),
        BanglaLocationDef("vg_tenapacha", "তেনাপাঁচা", "স্বাগতম —", "শান্ত গ্রামীণ পথ", LocationStyle.RURAL_VILLAGE, 3040f, 300f, 1),
        BanglaLocationDef("vg_tengrapara", "টেংরাপাড়া", "আপনি এখন", "মাটির রাস্তা ও বাগান", LocationStyle.RURAL_VILLAGE, 3380f, 300f, 2),
        BanglaLocationDef("vg_malipara", "মালিপাড়া", "স্বাগতম —", "ফুলের বাগান ও বাড়িঘর", LocationStyle.RESIDENTIAL_BARI, 3720f, 300f, 3),
        BanglaLocationDef("vg_urakanda", "উড়াকান্দা", "আপনি এখন", "নতুন গ্রামীণ জনপদ", LocationStyle.RURAL_VILLAGE, 4060f, 300f, 0),
        BanglaLocationDef("vg_shantinagar", "শান্তিনগর", "স্বাগতম —", "শান্ত আবাসিক গ্রাম", LocationStyle.RESIDENTIAL_BARI, 4400f, 340f, 1)
    )

    // 3. Dhaka Run Mode Locations
    val dhakaLocations: List<BanglaLocationDef> = listOf(
        BanglaLocationDef("dh_city", "ঢাকা শহর", "স্বাগতম —", "রাজধানী ঢাকা প্রধান সড়ক", LocationStyle.URBAN_COMMERCIAL, 55f, 310f, 0),
        BanglaLocationDef("dh_motijheel", "মতিঝিল", "স্বাগতম —", "বাণিজ্যিক এলাকা ও উঁচু ভবন", LocationStyle.URBAN_COMMERCIAL, 410f, 320f, 1),
        BanglaLocationDef("dh_paltan", "পল্টন", "আপনি এখন", "পল্টন মোড় ও বাজার", LocationStyle.URBAN_COMMERCIAL, 770f, 310f, 2),
        BanglaLocationDef("dh_gulistan", "গুলিস্তান", "আপনি এখন", "ব্যস্ত সড়ক ও ফ্লাইওভার", LocationStyle.URBAN_MARKET, 1120f, 320f, 3),
        BanglaLocationDef("dh_shahbagh", "শাহবাগ", "আপনি এখন", "সবুজ চত্বর ও জাদুঘর এলাকা", LocationStyle.URBAN_CAMPUS, 1480f, 320f, 0),
        BanglaLocationDef("dh_du", "ঢাকা বিশ্ববিদ্যালয়", "স্বাগতম —", "সবুজ ক্যাম্পাস ও ঐতিহ্যবাহী ভবন", LocationStyle.URBAN_CAMPUS, 1840f, 340f, 1),
        BanglaLocationDef("dh_nilkhet", "নীলক্ষেত", "আপনি এখন", "বইয়ের দোকান ও বাজার", LocationStyle.URBAN_MARKET, 2220f, 300f, 2),
        BanglaLocationDef("dh_newmarket", "নিউমার্কেট", "স্বাগতম —", "ঐতিহাসিক শপিং এলাকা", LocationStyle.URBAN_MARKET, 2560f, 310f, 3),
        BanglaLocationDef("dh_dhanmondi", "ধানমন্ডি", "পরবর্তী এলাকা —", "লেক ও আবাসিক এলাকা", LocationStyle.URBAN_CAMPUS, 2910f, 320f, 0),
        BanglaLocationDef("dh_mohammadpur", "মোহাম্মদপুর", "আপনি এখন", "ব্যস্ত আবাসিক সড়ক", LocationStyle.URBAN_COMMERCIAL, 3270f, 320f, 1),
        BanglaLocationDef("dh_mirpur", "মিরপুর", "স্বাগতম —", "ঢাকা মেট্রো রেল করিডোর", LocationStyle.URBAN_METRO, 3630f, 340f, 2),
        BanglaLocationDef("dh_uttara", "উত্তরা", "স্বাগতম —", "আধুনিক মেট্রো শহর", LocationStyle.URBAN_METRO, 4010f, 360f, 3)
    )

    // 4. Gazipur Locations
    val gazipurLocations: List<BanglaLocationDef> = listOf(
        BanglaLocationDef("gz_chowrasta", "গাজীপুর চৌরাস্তা", "স্বাগতম —", "মহাসড়ক ও ট্রাফিক জংশন", LocationStyle.INDUSTRIAL_HUB, 70f, 340f, 0),
        BanglaLocationDef("gz_tongi", "টঙ্গী", "আপনি এখন", "শিল্পাঞ্চল ও সেতু", LocationStyle.INDUSTRIAL_HUB, 450f, 340f, 1),
        BanglaLocationDef("gz_boardbazar", "বোর্ডবাজার", "আপনি এখন", "ব্যস্ত বাজার ও সড়ক", LocationStyle.URBAN_MARKET, 830f, 340f, 2),
        BanglaLocationDef("gz_joydebpur", "জয়দেবপুর", "", "", LocationStyle.RAILWAY_STATION, 1210f, 360f, 3),
        BanglaLocationDef("gz_konabari", "কোনাবাড়ী", "আপনি এখন", "কারখানা ও মহাসড়ক", LocationStyle.INDUSTRIAL_HUB, 1610f, 360f, 0)
    )

    // 5. Chattogram Locations
    val chattogramLocations: List<BanglaLocationDef> = listOf(
        BanglaLocationDef("ct_agrabad", "আগ্রাবাদ", "স্বাগতম —", "বন্দরনগরী বাণিজ্যিক এলাকা", LocationStyle.URBAN_COMMERCIAL, 70f, 340f, 0),
        BanglaLocationDef("ct_gec", "জিইসি মোড়", "আপনি এখন", "শহরের প্রধান কেন্দ্র", LocationStyle.URBAN_COMMERCIAL, 450f, 340f, 1),
        BanglaLocationDef("ct_chawkbazar", "চকবাজার", "আপনি এখন", "ঐতিহাসিক বাজার এলাকা", LocationStyle.URBAN_MARKET, 830f, 340f, 2),
        BanglaLocationDef("ct_patenga", "পতেঙ্গা", "স্বাগতম —", "সমুদ্রসৈকত ও খোলা বাতাস", LocationStyle.COASTAL_BEACH, 1210f, 360f, 3),
        BanglaLocationDef("ct_foyslake", "ফয়েজ লেক", "আপনি এখন", "পাহাড় ও সবুজ লেক", LocationStyle.SCENIC_LAKE, 1610f, 360f, 0)
    )

    // 6. Rangpur Locations
    val rangpurLocations: List<BanglaLocationDef> = listOf(
        BanglaLocationDef("rp_jahaj", "জাহাজ কোম্পানি মোড়", "স্বাগতম —", "রংপুর প্রধান সড়ক", LocationStyle.URBAN_COMMERCIAL, 70f, 340f, 0),
        BanglaLocationDef("rp_citybazar", "সিটি বাজার", "আপনি এখন", "ব্যস্ত বাজার ও দোকানপাট", LocationStyle.URBAN_MARKET, 450f, 340f, 1),
        BanglaLocationDef("rp_dhap", "ধাপ", "আপনি এখন", "সবুজ ও শান্ত আবাসিক এলাকা", LocationStyle.URBAN_CAMPUS, 830f, 340f, 2),
        BanglaLocationDef("rp_medical", "মেডিকেল মোড়", "স্বাগতম —", "বড় সড়ক ও প্রতিষ্ঠান", LocationStyle.URBAN_COMMERCIAL, 1210f, 360f, 3)
    )

    // 7. Rangamati Locations (Kaptai Lake boat rescue & scenic green hills)
    val rangamatiLocations: List<BanglaLocationDef> = listOf(
        BanglaLocationDef("rm_town", "রাঙ্গামাটি শহর", "আপনি এখন", "পাহাড়ি জনপদ ও বাজার", LocationStyle.URBAN_MARKET, 55f, 100f, 0),
        BanglaLocationDef("rm_kaptai", "কাপ্তাই লেক", "মিশন এলাকা —", "নৌকা উদ্ধার অভিযান", LocationStyle.SCENIC_LAKE, 160f, 260f, 1),
        BanglaLocationDef("rm_jhulonto", "ঝুলন্ত সেতু", "স্বাগতম —", "ঐতিহাসিক ঝুলন্ত ব্রিজ", LocationStyle.RIVER_TOWN, 460f, 280f, 2),
        BanglaLocationDef("rm_sajek", "সাজেক ভ্যালি পথ", "আপনি এখন", "সবুজ পাহাড়ি রাস্তা", LocationStyle.RURAL_VILLAGE, 780f, 340f, 3)
    )

    // 8. Padma Bridge Locations (Mawa -> Main Span -> Mid-River Pylons -> Jazira)
    val padmaBridgeLocations: List<BanglaLocationDef> = listOf(
        BanglaLocationDef("pb_mawa", "মাওয়া প্রান্ত", "স্বাগতম —", "পদ্মা সেতু সংযোগ সড়ক", LocationStyle.URBAN_COMMERCIAL, 55f, 180f, 0),
        BanglaLocationDef("pb_main_span", "পদ্মা সেতু", "আপনি এখন", "দেশের গর্ব — বিশাল পদ্মা সেতু", LocationStyle.RIVER_TOWN, 260f, 340f, 1),
        BanglaLocationDef("pb_pylon", "মাঝনদী পাইলন", "আপনি এখন", "পদ্মা নদীর উপর স্টিল ট্রাস স্প্যান", LocationStyle.SCENIC_LAKE, 630f, 320f, 2),
        BanglaLocationDef("pb_jazira", "জাজিরা প্রান্ত", "স্বাগতম —", "দক্ষিণবঙ্গ প্রবেশদ্বার", LocationStyle.RURAL_VILLAGE, 980f, 320f, 3)
    )

    fun locationsFor(city: CityType): List<BanglaLocationDef> = when (city) {
        CityType.RAJBARI -> rajbariStations
        CityType.BANGLADESHI_VILLAGE -> villageLocations
        CityType.DHAKA -> dhakaLocations
        CityType.GAZIPUR -> gazipurLocations
        CityType.CHATTOGRAM -> chattogramLocations
        CityType.RANGPUR -> rangpurLocations
        CityType.RANGAMATI -> rangamatiLocations
        CityType.PADMA_BRIDGE -> padmaBridgeLocations
    }

    /**
     * Fight Mode level -> authentic Bengali location name progression.
     * Level 1 = কাটাখালি বাজার, Level 2 = বিশ্বাস বাড়ি, Level 3 = গোয়ালন্দ,
     * Level 4 = রাজবাড়ী স্টেশন, Level 5 = খানখানাপুর, continuing across all maps.
     */
    private val fightLocationNamesBn = listOf(
        "কাটাখালি বাজার",
        "বিশ্বাস বাড়ি",
        "গোয়ালন্দ",
        "রাজবাড়ী স্টেশন",
        "খানখানাপুর",
        "ছব্দার ভিলা ও আব্দুল ভিলা",
        "বসন্তপুর স্টেশন",
        "পাচুরিয়া জংশন",
        "অন্তরমোড়",
        "ছোটভাকলা",
        "বরাট",
        "কালুখালী স্টেশন",
        "রতনদিয়া",
        "পাংশা স্টেশন",
        "শান্তিনগর",
        "মতিঝিল",
        "শাহবাগ",
        "ঢাকা বিশ্ববিদ্যালয়",
        "নিউমার্কেট",
        "ধানমন্ডি",
        "মিরপুর",
        "উত্তরা",
        "গাজীপুর চৌরাস্তা",
        "টঙ্গী",
        "আগ্রাবাদ",
        "পতেঙ্গা",
        "ফয়েজ লেক",
        "জাহাজ কোম্পানি মোড়"
    )

    fun fightLocationForLevel(levelNumber: Int): String {
        val idx = (levelNumber - 1).coerceAtLeast(0) % fightLocationNamesBn.size
        return fightLocationNamesBn[idx]
    }
}

/**
 * Tracks distance-based Bengali location progression without rapid flickering.
 * Loops seamlessly over the full route length after reaching the final destination.
 */
class LocationProgressionTracker(val city: CityType) {
    private val route = BanglaLocationCatalog.locationsFor(city)
    private val cycleLength: Float = (route.last().endDistMeters + 160f).coerceAtLeast(600f)

    var activeLocation: BanglaLocationDef? = null
        private set
    var nextLocation: BanglaLocationDef = route.first()
        private set
    var lastEnteredKey: String = ""
        private set

    fun reset() {
        activeLocation = null
        nextLocation = route.first()
        lastEnteredKey = ""
    }

    /**
     * Advances location progression strictly by [distanceMeters].
     * @return newly entered [BanglaLocationDef] when crossing a location start threshold, else null.
     */
    fun update(distanceMeters: Float): BanglaLocationDef? {
        val cycleIdx = (distanceMeters / cycleLength).toInt()
        val localDist = distanceMeters - cycleIdx * cycleLength

        var foundActive: BanglaLocationDef? = null
        var foundNext: BanglaLocationDef = route.first()
        for (i in route.indices) {
            val loc = route[i]
            if (localDist in loc.startDistMeters..loc.endDistMeters) {
                foundActive = loc
                foundNext = route[(i + 1) % route.size]
                break
            }
            if (localDist < loc.startDistMeters) {
                foundNext = loc
                break
            }
        }
        activeLocation = foundActive
        nextLocation = foundNext

        if (foundActive != null) {
            val key = "${cycleIdx}_${foundActive.id}"
            if (key != lastEnteredKey) {
                lastEnteredKey = key
                return foundActive
            }
        }
        return null
    }
}
