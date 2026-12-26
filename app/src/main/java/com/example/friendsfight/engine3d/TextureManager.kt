package com.example.friendsfight.engine3d

import android.content.Context
import android.graphics.*
import android.opengl.GLES30
import android.opengl.GLUtils
import com.example.friendsfight.game.ArenaTheme
import com.example.friendsfight.game.EnemyArchetype
import com.example.friendsfight.game.Fighter

/**
 * Generates high-resolution (512px–1024px) procedural PBR albedo textures on the GPU
 * with mipmapping and sharp filtering. Uses zero real photographs.
 */
class TextureManager(@Suppress("UNUSED_PARAMETER") private val context: Context) {
    private val cache = HashMap<String, Int>()
    private val createdIds = ArrayList<Int>()
    private var anisoChecked = false
    private var maxAnisoValue = 0f

    /**
     * Prewarms all Run Mode environment textures during GL surface initialization so biome
     * transitions (Dhaka Metro, Flyover, Rajbari Railway, River, Village) NEVER stall a frame.
     */
    fun prewarmRunTextures(city: com.example.friendsfight.game.CityType? = null) {
        getRoadTexture()
        getVillageDirtRoadTexture()
        getCurbStripeTexture()
        getConcreteTexture()
        getPaddyFieldTexture()
        getWaterTexture()
        getCoinTexture()
        getTrainRoofTexture()
        getRailBallastTexture()
        getTinRoofTexture()
        getMetroBillboardTexture()
        getDhakaHighwaySignTexture()
        getRajbariStationSignTexture()
        for (v in 0..3) getBuildingFacadeVariantTexture(v)
        if (city != null) prewarmLocationBoards(city)
    }

    fun getLocationBoardTexture(loc: com.example.friendsfight.game.BanglaLocationDef): Int {
        val (bg, border, fg) = when (loc.style) {
            com.example.friendsfight.game.LocationStyle.RAILWAY_STATION ->
                Triple(Color.rgb(252, 252, 248), Color.rgb(20, 26, 32), Color.rgb(16, 20, 26))
            com.example.friendsfight.game.LocationStyle.MARKET_BAZAR ->
                Triple(Color.rgb(254, 222, 84), Color.rgb(120, 44, 14), Color.rgb(48, 18, 4))
            com.example.friendsfight.game.LocationStyle.DUAL_VILLA,
            com.example.friendsfight.game.LocationStyle.RESIDENTIAL_BARI ->
                Triple(Color.rgb(246, 250, 244), Color.rgb(12, 108, 56), Color.rgb(10, 68, 36))
            com.example.friendsfight.game.LocationStyle.RIVER_SWIM_WIDE,
            com.example.friendsfight.game.LocationStyle.RIVER_SWIM_SMALL,
            com.example.friendsfight.game.LocationStyle.RIVER_TOWN ->
                Triple(Color.rgb(18, 104, 168), Color.rgb(240, 248, 255), Color.WHITE)
            else ->
                Triple(Color.rgb(6, 128, 64), Color.WHITE, Color.WHITE)
        }
        return getBengaliBoardTexture(
            key = "loc_${loc.id}",
            line1 = loc.boardTitleBn,
            line2 = loc.boardSubtitleBn,
            bgColor = bg,
            borderColor = border,
            textColor = fg
        )
    }

    fun getLocationSecondBoardTexture(loc: com.example.friendsfight.game.BanglaLocationDef): Int {
        val secondName = loc.isTwinHouseSecondBoard ?: return 0
        return getBengaliBoardTexture(
            key = "loc_${loc.id}_b2",
            line1 = secondName,
            line2 = "",
            bgColor = Color.rgb(252, 246, 234),
            borderColor = Color.rgb(142, 68, 20),
            textColor = Color.rgb(84, 34, 10)
        )
    }

    /**
     * Prewarms all Bengali location signboard textures for the active map during surface load
     * so entering any location NEVER triggers a bitmap allocation or upload mid-frame.
     */
    fun prewarmLocationBoards(city: com.example.friendsfight.game.CityType) {
        val locs = com.example.friendsfight.game.BanglaLocationCatalog.locationsFor(city)
        for (loc in locs) {
            getLocationBoardTexture(loc)
            if (loc.isTwinHouseSecondBoard != null) {
                getLocationSecondBoardTexture(loc)
            }
        }
    }

    fun getBengaliBoardTexture(
        key: String,
        line1: String,
        line2: String,
        bgColor: Int = Color.rgb(248, 248, 244),
        borderColor: Int = Color.rgb(28, 32, 36),
        textColor: Int = Color.rgb(18, 22, 28)
    ): Int {
        cache[key]?.let { return it }
        val w = 512; val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(bgColor)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Outer dark border + crisp inner hairline for consistent Bangladeshi signboard style
        p.style = Paint.Style.STROKE; p.strokeWidth = 18f; p.color = borderColor
        c.drawRoundRect(RectF(10f, 10f, w - 10f, h - 10f), 14f, 14f, p)
        p.strokeWidth = 3f
        p.color = Color.argb(95, Color.red(borderColor), Color.green(borderColor), Color.blue(borderColor))
        c.drawRoundRect(RectF(26f, 26f, w - 26f, h - 26f), 8f, 8f, p)

        p.style = Paint.Style.FILL; p.color = textColor
        p.textAlign = Paint.Align.CENTER; p.typeface = Typeface.DEFAULT_BOLD
        val maxTextW = w - 76f
        val hasSubtitle = line2.isNotBlank()
        // Auto-fit Bengali text width so zero letters are ever cropped or touch the border!
        var size1 = if (hasSubtitle) 64f else 92f
        p.textSize = size1
        while (size1 > 34f && p.measureText(line1) > maxTextW) {
            size1 -= 2f
            p.textSize = size1
        }
        val fm1 = p.fontMetrics
        if (hasSubtitle) {
            val cy1 = h * 0.40f - (fm1.ascent + fm1.descent) * 0.5f
            c.drawText(line1, w * 0.5f, cy1, p)
            var size2 = 34f
            p.textSize = size2
            while (size2 > 22f && p.measureText(line2) > maxTextW) {
                size2 -= 2f
                p.textSize = size2
            }
            val fm2 = p.fontMetrics
            val cy2 = h * 0.72f - (fm2.ascent + fm2.descent) * 0.5f
            p.color = Color.argb(220, Color.red(textColor), Color.green(textColor), Color.blue(textColor))
            c.drawText(line2, w * 0.5f, cy2, p)
        } else {
            // Single clean centered Bengali name (used for all railway stations & individual villas!)
            val cy1 = h * 0.50f - (fm1.ascent + fm1.descent) * 0.5f
            c.drawText(line1, w * 0.5f, cy1, p)
        }
        val tex = uploadBitmap(bmp, repeat = false)
        cache[key] = tex
        return tex
    }

    fun getFaceTexture(fighter: Fighter): Int {
        val key = "face_${fighter.id}"
        cache[key]?.let { return it }
        val tex = createProceduralFaceTexture(fighter)
        cache[key] = tex
        return tex
    }

    fun getTorsoTexture(fighter: Fighter): Int {
        val key = "torso_${fighter.id}_${fighter.clothingStyle}_${fighter.shirtColor.hashCode()}"
        cache[key]?.let { return it }
        val tex = createTorsoTexture(fighter)
        cache[key] = tex
        return tex
    }

    fun getRoadTexture(): Int {
        cache["road_hd"]?.let { return it }
        val tex = createAsphaltRoadTexture()
        cache["road_hd"] = tex
        return tex
    }

    fun getArenaMatTexture(): Int {
        cache["arena_mat_hd"]?.let { return it }
        val tex = createArenaMatTexture()
        cache["arena_mat_hd"] = tex
        return tex
    }

    fun getArenaFloorTexture(theme: ArenaTheme): Int {
        val key = "arena_floor_${theme.name}"
        cache[key]?.let { return it }
        val tex = createThemedArenaTexture(theme)
        cache[key] = tex
        return tex
    }

    fun getAlienExoTexture(fighter: Fighter): Int {
        val key = "alien_exo_${fighter.archetype.name}_${fighter.primaryColor.hashCode()}"
        cache[key]?.let { return it }
        val tex = createAlienExoTexture(fighter)
        cache[key] = tex
        return tex
    }

    fun getCreatureHideTexture(fighter: Fighter): Int {
        val key = "creature_hide_${fighter.archetype.name}_${fighter.primaryColor.hashCode()}"
        cache[key]?.let { return it }
        val tex = createCreatureHideTexture(fighter)
        cache[key] = tex
        return tex
    }

    fun getWaterTexture(): Int {
        cache["water_hd"]?.let { return it }
        val tex = createWaterTexture()
        cache["water_hd"] = tex
        return tex
    }

    fun getCoinTexture(): Int {
        cache["coin_hd"]?.let { return it }
        val tex = createCoinTexture()
        cache["coin_hd"] = tex
        return tex
    }

    fun getBuildingFacadeTexture(): Int = getBuildingFacadeVariantTexture(0)

    fun getBuildingFacadeVariantTexture(variant: Int): Int {
        val v = kotlin.math.abs(variant) % 4
        val key = "building_hd_v$v"
        cache[key]?.let { return it }
        val tex = createBuildingFacadeVariantTexture(v)
        cache[key] = tex
        return tex
    }

    fun getCurbStripeTexture(): Int {
        cache["curb_stripe_hd"]?.let { return it }
        val tex = createCurbStripeTexture()
        cache["curb_stripe_hd"] = tex
        return tex
    }

    fun getConcreteTexture(): Int {
        cache["concrete_hd"]?.let { return it }
        val tex = createConcreteTexture()
        cache["concrete_hd"] = tex
        return tex
    }

    fun getTrainRoofTexture(): Int {
        cache["train_roof_hd"]?.let { return it }
        val tex = createTrainRoofTexture()
        cache["train_roof_hd"] = tex
        return tex
    }

    fun getRailBallastTexture(): Int {
        cache["rail_ballast_hd"]?.let { return it }
        val tex = createRailBallastTexture()
        cache["rail_ballast_hd"] = tex
        return tex
    }

    fun getTinRoofTexture(): Int {
        cache["tin_roof_hd"]?.let { return it }
        val tex = createTinRoofTexture()
        cache["tin_roof_hd"] = tex
        return tex
    }

    fun getMetroBillboardTexture(): Int {
        cache["metro_billboard_hd"]?.let { return it }
        val tex = createMetroBillboardTexture()
        cache["metro_billboard_hd"] = tex
        return tex
    }

    fun getDhakaHighwaySignTexture(): Int {
        cache["dhaka_sign_hd"]?.let { return it }
        val tex = createDhakaHighwaySignTexture()
        cache["dhaka_sign_hd"] = tex
        return tex
    }

    fun getRajbariStationSignTexture(): Int {
        cache["rajbari_sign_hd"]?.let { return it }
        val tex = createRajbariStationSignTexture()
        cache["rajbari_sign_hd"] = tex
        return tex
    }

    fun getVillageDirtRoadTexture(): Int {
        cache["village_dirt_hd"]?.let { return it }
        val tex = createVillageDirtRoadTexture()
        cache["village_dirt_hd"] = tex
        return tex
    }

    fun getPaddyFieldTexture(): Int {
        cache["paddy_field_hd"]?.let { return it }
        val tex = createPaddyFieldTexture()
        cache["paddy_field_hd"] = tex
        return tex
    }

    fun getBanglaRunWallTexture(): Int {
        cache["bangla_run_wall_hd"]?.let { return it }
        val tex = createBanglaRunWallTexture()
        cache["bangla_run_wall_hd"] = tex
        return tex
    }

    /**
     * Generates a 512x512 natural skin-tone texture with subsurface warmth, cheek contour,
     * eye-socket shading, and subtle facial hair where appropriate.
     * Actual 3D eyes, brows, nose, and lips geometry sit cleanly on top of this skin map.
     */
    private fun createProceduralFaceTexture(fighter: Fighter): Int {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val skinInt = toAndroidColor(fighter.skinTone)
        c.drawColor(skinInt)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val isFemale = fighter.id in FEMALE_IDS
        val hasStubble = fighter.id in setOf("fardin", "anik", "joy", "nakib")

        // Natural facial subsurface radial warmth & jaw/temple shading
        val shadeColor = darkenColor(skinInt, 0.84f)
        val highlightColor = lightenColor(skinInt, 1.06f)
        paint.shader = RadialGradient(
            size * 0.5f, size * 0.48f, size * 0.46f,
            intArrayOf(highlightColor, skinInt, shadeColor),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(size * 0.5f, size * 0.50f, size * 0.48f, paint)
        paint.shader = null

        // Subtle forehead & nose bridge T-zone highlight
        paint.color = Color.argb(26, 255, 240, 224)
        c.drawOval(RectF(212f, 128f, 300f, 200f), paint)
        c.drawRoundRect(RectF(244f, 210f, 268f, 305f), 12f, 12f, paint)

        // Subtle rosy cheek warmth
        paint.color = Color.argb(if (isFemale) 48 else 24, 215, 92, 82)
        c.drawOval(RectF(112f, 252f, 198f, 308f), paint)
        c.drawOval(RectF(314f, 252f, 400f, 308f), paint)

        // Soft eye-socket contour shadows
        paint.color = Color.argb(38, 70, 35, 25)
        c.drawOval(RectF(152f, 212f, 224f, 252f), paint)
        c.drawOval(RectF(288f, 212f, 360f, 252f), paint)

        // Nostril shading under sculpted 3D nose
        paint.color = darkenColor(skinInt, 0.65f)
        c.drawCircle(238f, 310f, 5.5f, paint)
        c.drawCircle(274f, 310f, 5.5f, paint)

        // Light trimmed beard & moustache (especially tailored to Fardin Image 1!)
        if (hasStubble) {
            if (fighter.id == "fardin") {
                val rng = java.util.Random(7L)
                // Clean trimmed moustache
                paint.color = Color.argb(122, 20, 16, 15)
                c.drawRoundRect(RectF(204f, 326f, 308f, 346f), 10f, 10f, paint)
                // Full-contour light trimmed beard along jawline & chin
                paint.color = Color.argb(104, 22, 18, 16)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 26f
                paint.strokeCap = Paint.Cap.ROUND
                c.drawArc(RectF(132f, 240f, 380f, 444f), 18f, 144f, false, paint)
                // Subtle soul-patch & chin hair density
                paint.style = Paint.Style.FILL
                paint.color = Color.argb(115, 22, 18, 16)
                c.drawOval(RectF(236f, 366f, 276f, 412f), paint)
                // Natural fine beard stubble texture dots
                paint.color = Color.argb(95, 16, 14, 14)
                for (i in 0..190) {
                    val ang = Math.toRadians(16.0 + rng.nextDouble() * 148.0)
                    val rad = 112.0 + rng.nextDouble() * 24.0
                    val bx = (256.0 + Math.cos(ang) * rad).toFloat()
                    val by = (318.0 + Math.sin(ang) * (rad * 0.92)).toFloat()
                    c.drawCircle(bx, by, 1.8f + rng.nextFloat() * 1.4f, paint)
                }
            } else {
                paint.color = Color.argb(55, 24, 20, 18)
                c.drawRoundRect(RectF(208f, 326f, 304f, 344f), 8f, 8f, paint)
                paint.color = Color.argb(38, 22, 18, 16)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 18f
                c.drawArc(RectF(158f, 286f, 354f, 444f), 25f, 130f, false, paint)
                paint.style = Paint.Style.FILL
            }
        }

        // Subtle chin crease
        paint.color = Color.argb(30, 80, 42, 32)
        c.drawOval(RectF(228f, 382f, 284f, 396f), paint)

        return uploadBitmap(bmp, repeat = false)
    }

    /**
     * Generates crisp 1024x1024 clothing textures.
     * Note: UV u=0.5 (x=512) maps to front chest (+Z); v=0 (y=0) maps to neckline.
     */
    private fun createTorsoTexture(fighter: Fighter): Int {
        val size = 1024
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val primary = toAndroidColor(fighter.shirtColor)
        val accent = toAndroidColor(fighter.accentColor)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        c.drawColor(primary)

        // Fine athletic fabric weave
        paint.color = Color.argb(14, 255, 255, 255)
        paint.strokeWidth = 2f
        for (i in 0 until size step 12) {
            c.drawLine(i.toFloat(), 0f, i.toFloat(), size.toFloat(), paint)
        }

        when {
            fighter.id == "fardin" || fighter.clothingStyle == "fardin_polo_pullover" || fighter.clothingStyle == "fardin_tracksuit" -> {
                // Respect customized shirt color so torso and sleeves ALWAYS match (fixes blue sleeves + black torso!)
                val isCustomShirt = fighter.shirtColor.red > 0.22f || fighter.shirtColor.green > 0.22f || fighter.shirtColor.blue > 0.26f
                paint.color = if (isCustomShirt) primary else Color.rgb(21, 22, 26)
                c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)

                // Fine vertical ribbed knit texture across pullover
                for (x in 0 until size step 8) {
                    paint.color = if (x % 16 == 0) Color.argb(26, 255, 255, 255) else Color.argb(30, 0, 0, 0)
                    paint.strokeWidth = 2.5f
                    c.drawLine(x.toFloat(), 0f, x.toFloat(), size.toFloat(), paint)
                }

                // Natural dark brown folded polo collar trim around neckline
                paint.color = Color.rgb(92, 59, 46)
                val collarBand = Path().apply {
                    moveTo(356f, 0f)
                    lineTo(668f, 0f)
                    lineTo(622f, 128f)
                    lineTo(548f, 152f)
                    lineTo(512f, 118f)
                    lineTo(476f, 152f)
                    lineTo(402f, 128f)
                    close()
                }
                c.drawPath(collarBand, paint)
                // Inner neck shadow V
                paint.color = Color.rgb(48, 30, 22)
                val innerV = Path().apply {
                    moveTo(458f, 0f)
                    lineTo(566f, 0f)
                    lineTo(512f, 148f)
                    close()
                }
                c.drawPath(innerV, paint)

                // Dark brown quarter-zip vertical placket & metallic silver zipper pull
                paint.color = Color.rgb(92, 59, 46)
                c.drawRect(496f, 118f, 528f, 344f, paint)
                paint.color = Color.rgb(184, 190, 200)
                paint.strokeWidth = 5f
                c.drawLine(512f, 126f, 512f, 336f, paint)
                // Metallic zipper slider tab
                paint.color = Color.rgb(218, 222, 230)
                c.drawRoundRect(RectF(503f, 200f, 521f, 236f), 4f, 4f, paint)

                // Subtle small dark burgundy-brown polo emblem on left chest (viewer right of u=0.5)
                paint.color = Color.rgb(112, 46, 42)
                c.drawOval(RectF(624f, 290f, 646f, 326f), paint)
                c.drawCircle(635f, 282f, 6f, paint)

                // Soft knit rib hem cuff at waist
                paint.color = Color.rgb(14, 15, 18)
                c.drawRect(0f, 945f, size.toFloat(), size.toFloat(), paint)
                paint.color = Color.argb(30, 255, 255, 255)
                for (x in 0 until size step 10) {
                    c.drawLine(x.toFloat(), 948f, x.toFloat(), 1024f, paint)
                }
            }
            fighter.id == "riya" || fighter.clothingStyle == "riya_brazil" -> {
                // Riya's vibrant golden-yellow Brazil jersey
                paint.color = Color.rgb(250, 206, 18)
                c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)

                // Subtle athletic jersey jacquard pattern
                paint.color = Color.argb(18, 220, 165, 0)
                for (y in 0 until size step 32) {
                    c.drawLine(0f, y.toFloat(), size.toFloat(), y.toFloat(), paint)
                }

                // Deep green V-neck collar with yellow inner border
                paint.color = Color.rgb(0, 128, 56)
                val collar = Path().apply {
                    moveTo(385f, 0f)
                    lineTo(512f, 168f)
                    lineTo(639f, 0f)
                    close()
                }
                c.drawPath(collar, paint)
                paint.color = Color.rgb(252, 216, 40)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 9f
                c.drawLine(406f, 4f, 512f, 142f, paint)
                c.drawLine(618f, 4f, 512f, 142f, paint)
                paint.style = Paint.Style.FILL

                // Brazil-style crest on left chest (viewer's right side of u=0.5)
                paint.color = Color.rgb(0, 140, 62)
                c.drawRoundRect(RectF(582f, 228f, 676f, 342f), 22f, 22f, paint)
                paint.color = Color.rgb(255, 215, 0)
                val diamond = Path().apply {
                    moveTo(629f, 245f)
                    lineTo(662f, 285f)
                    lineTo(629f, 325f)
                    lineTo(596f, 285f)
                    close()
                }
                c.drawPath(diamond, paint)
                paint.color = Color.rgb(0, 39, 118)
                c.drawCircle(629f, 285f, 20f, paint)
                // Gold stars above crest
                paint.color = Color.rgb(0, 140, 62)
                for (sx in floatArrayOf(602f, 616f, 629f, 642f, 656f)) {
                    c.drawCircle(sx, 214f, 4.5f, paint)
                }

                // Right-chest dark green athletic swoosh & script emblem
                paint.color = Color.rgb(0, 110, 48)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 12f
                paint.strokeCap = Paint.Cap.ROUND
                c.drawLine(368f, 272f, 442f, 244f, paint)
                paint.strokeWidth = 6f
                c.drawLine(360f, 328f, 456f, 314f, paint)
                paint.style = Paint.Style.FILL

                // Green side accent panels
                paint.color = Color.rgb(0, 138, 60)
                c.drawRect(140f, 520f, 196f, 1024f, paint)
                c.drawRect(828f, 520f, 884f, 1024f, paint)
            }
            fighter.id == "joy" -> {
                // Red/orange street hoodie with front kangaroo pocket & dark zip accent
                paint.color = darkenColor(primary, 0.70f)
                c.drawRect(496f, 120f, 528f, 1024f, paint)
                c.drawRoundRect(RectF(318f, 650f, 706f, 940f), 36f, 36f, paint)
                paint.color = accent
                c.drawRect(466f, 140f, 476f, 380f, paint)
                c.drawRect(548f, 140f, 558f, 380f, paint)
                paint.color = Color.argb(180, 255, 255, 255)
                paint.textSize = 96f; paint.textAlign = Paint.Align.CENTER; paint.typeface = Typeface.DEFAULT_BOLD
                c.drawText("07", 512f, 470f, paint)
            }
            fighter.id == "nakib" -> {
                // Armored navy tactical bomber jacket with cyan shoulder chevrons
                paint.color = darkenColor(primary, 0.65f)
                c.drawRect(0f, 0f, size.toFloat(), 180f, paint)
                c.drawRect(486f, 180f, 538f, 1024f, paint)
                paint.color = accent
                c.drawRect(240f, 260f, 450f, 305f, paint)
                c.drawRect(574f, 260f, 784f, 305f, paint)
                c.drawRect(270f, 540f, 440f, 566f, paint)
                c.drawRect(584f, 540f, 754f, 566f, paint)
            }
            fighter.id == "afifa" -> {
                // Magenta & purple diagonal athletic racer top with gold trim
                paint.color = Color.rgb(76, 29, 149)
                val diag = Path().apply { moveTo(0f, 520f); lineTo(size.toFloat(), 260f); lineTo(size.toFloat(), size.toFloat()); lineTo(0f, size.toFloat()); close() }
                c.drawPath(diag, paint)
                paint.color = accent; paint.strokeWidth = 18f; paint.style = Paint.Style.STROKE
                c.drawLine(0f, 520f, size.toFloat(), 260f, paint); paint.style = Paint.Style.FILL
                c.drawCircle(620f, 310f, 34f, paint)
            }
            fighter.id == "apurba" -> {
                // Orange varsity bomber with dark center band & lime athletic stripes
                paint.color = Color.rgb(24, 24, 28)
                c.drawRect(360f, 0f, 664f, size.toFloat(), paint)
                paint.color = accent
                c.drawRect(350f, 0f, 370f, size.toFloat(), paint)
                c.drawRect(654f, 0f, 674f, size.toFloat(), paint)
                paint.color = primary
                c.drawCircle(512f, 340f, 78f, paint)
            }
            fighter.id == "human_street_rafi" -> {
                // Red/black checked street flannel shirt (inspired by Image 2 rival)
                paint.color = Color.rgb(172, 22, 26)
                c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
                paint.color = Color.rgb(26, 14, 16)
                for (i in 0 until size step 64) {
                    c.drawRect(i.toFloat(), 0f, i + 24f, size.toFloat(), paint)
                    c.drawRect(0f, i.toFloat(), size.toFloat(), i + 24f, paint)
                }
            }
            fighter.clothingStyle == "martial_gi" -> {
                // Crisp karate gi lapel wrap with crimson belt sash
                paint.color = Color.rgb(236, 239, 241)
                c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
                paint.color = Color.rgb(38, 50, 56); paint.strokeWidth = 22f; paint.style = Paint.Style.STROKE
                c.drawLine(360f, 0f, 590f, 620f, paint); c.drawLine(664f, 0f, 440f, 560f, paint)
                paint.style = Paint.Style.FILL; paint.color = accent
                c.drawRect(0f, 780f, size.toFloat(), 880f, paint)
            }
            else -> {
                // Distinct per-character athletic pattern driven by id hash so none look cloned
                val variant = kotlin.math.abs(fighter.id.hashCode()) % 4
                paint.color = darkenColor(primary, 0.72f)
                c.drawArc(RectF(392f, -56f, 632f, 136f), 0f, 180f, true, paint)
                paint.color = accent
                when (variant) {
                    0 -> { // Dual chest chevrons
                        val v = Path().apply { moveTo(280f, 260f); lineTo(512f, 430f); lineTo(744f, 260f); lineTo(744f, 330f); lineTo(512f, 500f); lineTo(280f, 330f); close() }
                        c.drawPath(v, paint)
                    }
                    1 -> { // Vertical racing stripes
                        c.drawRect(442f, 0f, 474f, size.toFloat(), paint)
                        c.drawRect(550f, 0f, 582f, size.toFloat(), paint)
                    }
                    2 -> { // Yoke panel + waist band
                        c.drawRect(0f, 0f, size.toFloat(), 260f, paint)
                        c.drawRect(0f, 740f, size.toFloat(), 800f, paint)
                    }
                    else -> { // Diagonal sash & crest
                        val s = Path().apply { moveTo(240f, 0f); lineTo(380f, 0f); lineTo(780f, 1024f); lineTo(640f, 1024f); close() }
                        c.drawPath(s, paint)
                    }
                }
            }
        }
        return uploadBitmap(bmp, repeat = false)
    }

    private fun createAsphaltRoadTexture(): Int {
        val size = 1024
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(42, 46, 54))

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // High-frequency crisp asphalt aggregate grain
        var seed = 4242
        for (i in 0 until 9500) {
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val px = (seed % size).toFloat()
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val py = (seed % size).toFloat()
            val v = 32 + (seed % 42)
            paint.color = Color.rgb(v, v + 3, v + 7)
            c.drawRect(px, py, px + 3f, py + 3f, paint)
        }

        // Subtle darker lane wear tracks
        paint.color = Color.argb(42, 16, 18, 22)
        for (laneIdx in 0..2) {
            val cx = size * ((laneIdx + 0.5f) / 3f)
            c.drawRect(cx - 56f, 0f, cx - 22f, size.toFloat(), paint)
            c.drawRect(cx + 22f, 0f, cx + 56f, size.toFloat(), paint)
        }

        // Sharp yellow highway edge lines with dark border contrast
        paint.color = Color.rgb(20, 22, 26)
        c.drawRect(12f, 0f, 42f, size.toFloat(), paint)
        c.drawRect(size - 42f, 0f, size - 12f, size.toFloat(), paint)
        paint.color = Color.rgb(255, 206, 28)
        c.drawRect(16f, 0f, 38f, size.toFloat(), paint)
        c.drawRect(size - 38f, 0f, size - 16f, size.toFloat(), paint)

        // Crisp bright white dashed lane dividers at 1/3 and 2/3
        paint.color = Color.rgb(245, 248, 252)
        for (divX in floatArrayOf(size / 3f, size * 2f / 3f)) {
            c.drawRoundRect(RectF(divX - 11f, 56f, divX + 11f, 420f), 4f, 4f, paint)
            c.drawRoundRect(RectF(divX - 11f, 568f, divX + 11f, 932f), 4f, 4f, paint)
        }

        return uploadBitmap(bmp, repeat = true)
    }

    private fun createBuildingFacadeVariantTexture(variant: Int): Int {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = java.util.Random(400L + variant * 73L)

        // 4 distinct Dhaka architectural palettes (cream apartments, glass office, brick block, pastel sky)
        val (wallColor, slabColor, frameColor, shopTint) = when (variant) {
            0 -> listOf(Color.rgb(228, 218, 200), Color.rgb(180, 168, 152), Color.rgb(48, 44, 42), Color.rgb(14, 98, 178))
            1 -> listOf(Color.rgb(156, 186, 208), Color.rgb(112, 140, 164), Color.rgb(34, 52, 68), Color.rgb(22, 132, 86))
            2 -> listOf(Color.rgb(206, 138, 114), Color.rgb(154, 96, 76), Color.rgb(52, 34, 28), Color.rgb(198, 42, 48))
            else -> listOf(Color.rgb(212, 224, 216), Color.rgb(162, 178, 170), Color.rgb(44, 54, 50), Color.rgb(224, 152, 22))
        }
        c.drawColor(wallColor)

        // Subtle vertical concrete weathering & plaster depth
        for (i in 0..140) {
            val shade = if (i % 2 == 0) Color.argb(18, 255, 255, 255) else Color.argb(18, 40, 32, 24)
            paint.color = shade
            val x = rng.nextFloat() * size
            c.drawRect(x, 0f, x + 8f + rng.nextFloat() * 18f, size.toFloat(), paint)
        }

        // Floor slabs with shadow drip underneath
        for (y in 0 until size step 64) {
            paint.color = slabColor
            c.drawRect(0f, y.toFloat(), size.toFloat(), (y + 9).toFloat(), paint)
            paint.color = Color.argb(55, 24, 24, 28)
            c.drawRect(0f, (y + 9).toFloat(), size.toFloat(), (y + 13).toFloat(), paint)
        }

        // Windows, recessed Dhaka balconies & occasional colorful hanging laundry (matching Ref 3!)
        val laundryColors = intArrayOf(
            Color.rgb(232, 68, 92), Color.rgb(38, 176, 128), Color.rgb(248, 198, 42),
            Color.rgb(66, 154, 232), Color.rgb(244, 244, 248)
        )
        for (row in 0 until 7) {
            for (col in 0 until 4) {
                val wx = 20f + col * 124f
                val wy = 16f + row * 64f
                if (variant == 1) {
                    // Sleek glass curtain wall office window
                    paint.color = frameColor
                    c.drawRect(wx - 6f, wy - 4f, wx + 92f, wy + 46f, paint)
                    paint.color = Color.rgb(74, 144, 192)
                    c.drawRect(wx, wy, wx + 86f, wy + 40f, paint)
                    paint.color = Color.argb(95, 215, 242, 255)
                    c.drawLine(wx + 8f, wy + 36f, wx + 46f, wy + 4f, paint)
                } else {
                    // Recessed shaded apartment balcony opening
                    paint.color = Color.argb(120, 26, 30, 38)
                    c.drawRect(wx, wy + 4f, wx + 84f, wy + 44f, paint)
                    // Inner window glass
                    val lit = (row + col * 3 + variant) % 5 == 0
                    paint.color = if (lit) Color.rgb(255, 228, 146) else Color.rgb(68, 114, 148)
                    c.drawRect(wx + 12f, wy + 6f, wx + 72f, wy + 34f, paint)
                    // Balcony railing bars
                    paint.color = frameColor
                    c.drawRect(wx, wy + 28f, wx + 84f, wy + 32f, paint)
                    for (bx in 0..5) {
                        c.drawRect(wx + 6f + bx * 14f, wy + 28f, wx + 9f + bx * 14f, wy + 44f, paint)
                    }
                    // Authentic subtle colorful hanging cloth on select Dhaka apartment balconies
                    if ((row * 3 + col + variant) % 4 == 1) {
                        paint.color = laundryColors[(row + col) % laundryColors.size]
                        c.drawRect(wx + 18f, wy + 20f, wx + 32f, wy + 36f, paint)
                        paint.color = laundryColors[(row + col + 2) % laundryColors.size]
                        c.drawRect(wx + 44f, wy + 22f, wx + 58f, wy + 38f, paint)
                    }
                }
            }
        }

        // Ground-floor Bangladeshi shopfront row with roll-up shutter & signage strip
        paint.color = Color.rgb(218, 220, 224)
        c.drawRect(0f, 448f, size.toFloat(), 512f, paint)
        paint.color = shopTint
        c.drawRect(0f, 448f, size.toFloat(), 468f, paint)
        for (col in 0 until 4) {
            val sx = 16f + col * 124f
            paint.color = Color.rgb(72, 82, 92)
            c.drawRect(sx, 470f, sx + 92f, 512f, paint)
            paint.color = Color.argb(65, 255, 255, 255)
            for (sy in 474 until 512 step 6) {
                c.drawLine(sx, sy.toFloat(), sx + 92f, sy.toFloat(), paint)
            }
        }
        return uploadBitmap(bmp, repeat = true)
    }

    private fun createCurbStripeTexture(): Int {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val stripes = 4
        val step = size / stripes
        for (i in 0 until stripes) {
            p.color = if (i % 2 == 0) Color.rgb(242, 244, 248) else Color.rgb(26, 28, 32)
            c.drawRect((i * step).toFloat(), 0f, ((i + 1) * step).toFloat(), size.toFloat(), p)
        }
        // Subtle weathered concrete edge grime at bottom
        p.shader = LinearGradient(0f, size * 0.65f, 0f, size.toFloat(), Color.TRANSPARENT, Color.argb(95, 18, 18, 20), Shader.TileMode.CLAMP)
        c.drawRect(0f, size * 0.65f, size.toFloat(), size.toFloat(), p)
        return uploadBitmap(bmp, repeat = true)
    }

    private fun createConcreteTexture(): Int {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(186, 190, 194))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = java.util.Random(512L)
        for (i in 0..380) {
            val v = 160 + rng.nextInt(48)
            p.color = Color.argb(38, v, v, v - 2)
            c.drawCircle(rng.nextFloat() * size, rng.nextFloat() * size, 8f + rng.nextFloat() * 34f, p)
        }
        // Precast concrete segmental seams (authentic Dhaka MRT viaduct piers & girders)
        p.color = Color.argb(65, 86, 90, 96)
        p.strokeWidth = 4f
        for (y in 0 until size step 128) c.drawLine(0f, y.toFloat(), size.toFloat(), y.toFloat(), p)
        for (x in 0 until size step 256) c.drawLine(x.toFloat(), 0f, x.toFloat(), size.toFloat(), p)
        // Subtle vertical rain streaks
        for (i in 0..36) {
            p.color = Color.argb(24, 62, 66, 70)
            val rx = rng.nextFloat() * size
            c.drawRect(rx, 0f, rx + 3f + rng.nextFloat() * 6f, 120f + rng.nextFloat() * 260f, p)
        }
        return uploadBitmap(bmp, repeat = true)
    }

    private fun createTrainRoofTexture(): Int {
        // Metallic silver-grey smooth ribbed Bangladesh passenger coach roof
        // with iconic green & red outer edge livery stripes (matching Ref Images 1 & 2!)
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Smooth cylindrical curvature lighting across X (bright sunlit crown center, subtle side falloff)
        p.shader = LinearGradient(
            0f, 0f, size.toFloat(), 0f,
            intArrayOf(
                Color.rgb(154, 164, 174),
                Color.rgb(208, 216, 224),
                Color.rgb(232, 238, 244),
                Color.rgb(208, 216, 224),
                Color.rgb(154, 164, 174)
            ),
            floatArrayOf(0f, 0.22f, 0.5f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        p.shader = null

        // Subtle horizontal corrugated panel ribs (flush cosmetic texture lines — flat running deck!)
        for (y in 0 until size step 32) {
            p.color = Color.argb(46, 98, 108, 118)
            c.drawRect(44f, y.toFloat(), size - 44f, (y + 3).toFloat(), p)
            p.color = Color.argb(40, 255, 255, 255)
            c.drawRect(44f, (y + 3).toFloat(), size - 44f, (y + 6).toFloat(), p)
        }

        // Flush low-profile painted inspection hatch outlines (matching Ref Image 1 & 2!)
        p.color = Color.rgb(168, 176, 184)
        c.drawRoundRect(RectF(88f, 96f, 152f, 146f), 6f, 6f, p)
        c.drawRoundRect(RectF(size - 152f, 96f, size - 88f, 146f), 6f, 6f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 3f; p.color = Color.rgb(104, 112, 120)
        c.drawRoundRect(RectF(88f, 96f, 152f, 146f), 6f, 6f, p)
        c.drawRoundRect(RectF(size - 152f, 96f, size - 88f, 146f), 6f, 6f, p)
        p.style = Paint.Style.FILL

        // Authentic Bangladesh Railway green & crimson red roof edge stripes
        p.color = Color.rgb(8, 134, 62)
        c.drawRect(0f, 0f, 22f, size.toFloat(), p)
        c.drawRect(size - 22f, 0f, size.toFloat(), size.toFloat(), p)
        p.color = Color.rgb(214, 34, 42)
        c.drawRect(22f, 0f, 38f, size.toFloat(), p)
        c.drawRect(size - 38f, 0f, size - 22f, size.toFloat(), p)
        return uploadBitmap(bmp, repeat = true)
    }

    private fun createRailBallastTexture(): Int {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(118, 108, 96))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = java.util.Random(606L)
        // Crushed grey-brown granite ballast stones
        for (i in 0..2400) {
            val v = 78 + rng.nextInt(94)
            p.color = Color.rgb(v, v - 6, v - 14)
            val rx = rng.nextFloat() * size
            val ry = rng.nextFloat() * size
            c.drawRect(rx, ry, rx + 5f + rng.nextFloat() * 5f, ry + 4f + rng.nextFloat() * 4f, p)
        }
        // Subtle lush grass edge tufts along outer embankment shoulders
        p.color = Color.rgb(62, 138, 42)
        c.drawRect(0f, 0f, 28f, size.toFloat(), p)
        c.drawRect(size - 28f, 0f, size.toFloat(), size.toFloat(), p)
        return uploadBitmap(bmp, repeat = true)
    }

    private fun createTinRoofTexture(): Int {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(154, 158, 162))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = java.util.Random(717L)
        for (x in 0 until size step 12) {
            p.color = Color.rgb(198, 202, 208)
            c.drawRect(x.toFloat(), 0f, (x + 5).toFloat(), size.toFloat(), p)
            p.color = Color.rgb(108, 112, 116)
            c.drawRect((x + 6).toFloat(), 0f, (x + 11).toFloat(), size.toFloat(), p)
        }
        // Authentic rustic brown patches of weathered village tin
        for (i in 0..42) {
            p.color = Color.argb(95, 146, 72, 34)
            c.drawOval(
                RectF(
                    rng.nextFloat() * size,
                    rng.nextFloat() * size,
                    rng.nextFloat() * size + 18f,
                    rng.nextFloat() * size + 14f
                ),
                p
            )
        }
        return uploadBitmap(bmp, repeat = true)
    }

    private fun createMetroBillboardTexture(): Int {
        // Crisp Bengali billboard matching Reference Image 1 ("ঢাকা মেট্রো রেল")
        val w = 512; val h = 640
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(246, 250, 248))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Green MRT Line-6 frame border
        p.style = Paint.Style.STROKE; p.strokeWidth = 24f; p.color = Color.rgb(0, 128, 66)
        c.drawRect(12f, 12f, w - 12f, h - 12f, p)
        p.style = Paint.Style.FILL
        // Bengali headline
        p.color = Color.rgb(10, 62, 46)
        p.textSize = 72f; p.textAlign = Paint.Align.CENTER; p.typeface = Typeface.DEFAULT_BOLD
        c.drawText("ঢাকা", w * 0.5f, 130f, p)
        p.textSize = 66f
        c.drawText("মেট্রো রেল", w * 0.5f, 214f, p)
        // Stylized modern MRT train illustration below headline
        p.color = Color.rgb(186, 224, 248)
        c.drawRect(36f, 260f, w - 36f, 560f, p)
        // Concrete viaduct beam
        p.color = Color.rgb(156, 164, 170)
        c.drawRect(36f, 476f, w - 36f, 560f, p)
        // Sleek white metro body + green/red stripes + dark windshield
        p.color = Color.WHITE
        c.drawRoundRect(RectF(86f, 326f, 426f, 480f), 32f, 32f, p)
        p.color = Color.rgb(0, 148, 74)
        c.drawRect(90f, 354f, 422f, 376f, p)
        p.color = Color.rgb(218, 36, 44)
        c.drawRect(90f, 438f, 422f, 456f, p)
        p.color = Color.rgb(28, 38, 52)
        c.drawRoundRect(RectF(124f, 382f, 388f, 432f), 14f, 14f, p)
        // Twin headlights
        p.color = Color.rgb(255, 238, 132)
        c.drawCircle(142f, 464f, 10f, p)
        c.drawCircle(370f, 464f, 10f, p)
        // Subtle "MRT-6" badge
        p.color = Color.rgb(0, 128, 66); p.textSize = 30f
        c.drawText("DHAKA MRT LINE-6", w * 0.5f, 604f, p)
        return uploadBitmap(bmp, repeat = false)
    }

    private fun createDhakaHighwaySignTexture(): Int {
        // Iconic green Bangladeshi highway sign matching Reference Image 2 top ("ঢাকা / Dhaka ↑")
        val w = 512; val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(6, 128, 64))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE; p.strokeWidth = 14f; p.color = Color.WHITE
        c.drawRoundRect(RectF(12f, 12f, w - 12f, h - 12f), 18f, 18f, p)
        p.style = Paint.Style.FILL; p.color = Color.WHITE
        p.textAlign = Paint.Align.CENTER; p.typeface = Typeface.DEFAULT_BOLD
        p.textSize = 84f
        c.drawText("ঢাকা", 210f, 114f, p)
        p.textSize = 58f
        c.drawText("Dhaka", 210f, 188f, p)
        // Upward highway arrow
        val arrow = Path().apply {
            moveTo(412f, 48f)
            lineTo(466f, 116f)
            lineTo(432f, 116f)
            lineTo(432f, 206f)
            lineTo(392f, 206f)
            lineTo(392f, 116f)
            lineTo(358f, 116f)
            close()
        }
        c.drawPath(arrow, p)
        return uploadBitmap(bmp, repeat = false)
    }

    private fun createRajbariStationSignTexture(): Int {
        // Clean Bangladesh Railway station board — ONLY the short Bengali name "রাজবাড়ী"
        return getBengaliBoardTexture(
            key = "rajbari_sign_short",
            line1 = "রাজবাড়ী",
            line2 = "",
            bgColor = Color.rgb(252, 252, 248),
            borderColor = Color.rgb(20, 26, 32),
            textColor = Color.rgb(16, 20, 26)
        )
    }

    private fun createArenaMatTexture(): Int {
        // Warm sunlit outdoor Dhaka concrete courtyard floor (matching Image 2)
        val size = 1024
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(176, 162, 140))

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = RadialGradient(
            size * 0.5f, size * 0.5f, size * 0.55f,
            intArrayOf(Color.rgb(206, 192, 168), Color.rgb(174, 158, 134), Color.rgb(138, 124, 102)),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        paint.shader = null

        val rng = java.util.Random(101L)
        for (i in 0..420) {
            val shade = 128 + rng.nextInt(72)
            paint.color = Color.argb(38, shade, shade - 8, shade - 22)
            c.drawCircle(rng.nextFloat() * size, rng.nextFloat() * size, 6f + rng.nextFloat() * 24f, paint)
        }
        // Subtle concrete expansion slab seams
        paint.color = Color.argb(58, 92, 82, 68)
        paint.strokeWidth = 4f
        for (i in 0 until size step 256) {
            c.drawLine(i.toFloat(), 0f, i.toFloat(), size.toFloat(), paint)
            c.drawLine(0f, i.toFloat(), size.toFloat(), i.toFloat(), paint)
        }
        // Faint combat center line chalk mark
        paint.style = Paint.Style.STROKE
        paint.color = Color.argb(85, 255, 238, 190)
        paint.strokeWidth = 8f
        c.drawCircle(size * 0.5f, size * 0.5f, 190f, paint)
        return uploadBitmap(bmp, repeat = false)
    }

    private fun createAlienExoTexture(fighter: Fighter): Int {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val base = toAndroidColor(fighter.primaryColor)
        val dark = toAndroidColor(fighter.secondaryColor)
        val glow = toAndroidColor(fighter.glowColor)
        c.drawColor(base)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = dark
        paint.strokeWidth = 8f
        paint.style = Paint.Style.STROKE
        for (y in 32 until size step 64) {
            c.drawArc(RectF(64f, y - 24f, size - 64f, y + 48f), 15f, 150f, false, paint)
        }
        paint.color = Color.argb(180, Color.red(glow), Color.green(glow), Color.blue(glow))
        paint.strokeWidth = 4f
        c.drawLine(size * 0.5f, 40f, size * 0.5f, size - 40f, paint)
        c.drawCircle(size * 0.5f, size * 0.34f, 48f, paint)
        return uploadBitmap(bmp, repeat = false)
    }

    private fun createCreatureHideTexture(fighter: Fighter): Int {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val base = toAndroidColor(fighter.primaryColor)
        val dark = toAndroidColor(fighter.secondaryColor)
        val glow = toAndroidColor(fighter.glowColor)
        c.drawColor(base)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val isFire = fighter.archetype == EnemyArchetype.CREATURE_FIRE || fighter.archetype == EnemyArchetype.CREATURE_FINAL_BOSS
        val isIce = fighter.archetype == EnemyArchetype.CREATURE_ICE

        if (isFire) {
            paint.color = glow
            paint.strokeWidth = 7f
            paint.style = Paint.Style.STROKE
            for (i in 0..14) {
                val x = (i * 83 % 440 + 36).toFloat()
                val y = (i * 137 % 440 + 36).toFloat()
                c.drawLine(x, y, x + 54f, y + 38f, paint)
            }
        } else if (isIce) {
            paint.color = Color.argb(110, 225, 245, 254)
            paint.style = Paint.Style.FILL
            for (i in 0..18) {
                val x = (i * 97 % 460 + 24).toFloat()
                val y = (i * 151 % 460 + 24).toFloat()
                val p = Path().apply {
                    moveTo(x, y - 26f)
                    lineTo(x + 22f, y + 18f)
                    lineTo(x - 22f, y + 18f)
                    close()
                }
                c.drawPath(p, paint)
            }
        } else {
            paint.color = dark
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 5f
            for (row in 0..9) {
                for (col in 0..7) {
                    val cx = col * 64f + (if (row % 2 == 0) 0f else 32f)
                    val cy = row * 52f
                    c.drawCircle(cx, cy, 26f, paint)
                }
            }
        }
        return uploadBitmap(bmp, repeat = true)
    }

    private fun createThemedArenaTexture(theme: ArenaTheme): Int {
        if (theme == ArenaTheme.CITY_ARENA) return createArenaMatTexture()
        val size = 1024
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val (bgOuter, bgCenter, ringAccent, gridAlpha) = when (theme) {
            // World 1: Human Fighters — Bangladeshi Urban Street Fighting
            ArenaTheme.CITY_ARENA -> listOf(Color.rgb(24, 34, 62), Color.rgb(62, 86, 142), Color.rgb(255, 215, 0), 24)
            ArenaTheme.DHAKA_STREET -> listOf(Color.rgb(104, 88, 78), Color.rgb(168, 134, 108), Color.rgb(255, 180, 64), 22)
            ArenaTheme.ROOFTOP -> listOf(Color.rgb(38, 42, 52), Color.rgb(68, 74, 90), Color.rgb(255, 204, 0), 34)
            ArenaTheme.WAREHOUSE -> listOf(Color.rgb(52, 46, 42), Color.rgb(88, 78, 68), Color.rgb(255, 160, 0), 42)
            ArenaTheme.UNDERGROUND -> listOf(Color.rgb(22, 18, 26), Color.rgb(46, 34, 48), Color.rgb(229, 57, 53), 38)

            // World 2: Elite Warriors — Disciplined Combat Compounds
            ArenaTheme.DOJO_FACILITY -> listOf(Color.rgb(108, 72, 38), Color.rgb(164, 118, 68), Color.rgb(216, 48, 48), 32)
            ArenaTheme.WARRIOR_HQ -> listOf(Color.rgb(28, 38, 54), Color.rgb(58, 76, 104), Color.rgb(0, 198, 255), 48)
            ArenaTheme.MODERN_STADIUM -> listOf(Color.rgb(22, 68, 42), Color.rgb(44, 116, 72), Color.rgb(255, 235, 59), 30)
            ArenaTheme.MILITARY_COMPOUND -> listOf(Color.rgb(58, 62, 52), Color.rgb(98, 102, 86), Color.rgb(255, 193, 7), 44)
            ArenaTheme.FACTORY -> listOf(Color.rgb(34, 34, 36), Color.rgb(58, 56, 52), Color.rgb(255, 152, 0), 48)

            // World 3: Alien Invaders — Extraterrestrial Warzones
            ArenaTheme.INVADED_CITY -> listOf(Color.rgb(26, 22, 36), Color.rgb(64, 48, 78), Color.rgb(0, 229, 255), 36)
            ArenaTheme.DESERT -> listOf(Color.rgb(154, 112, 62), Color.rgb(198, 152, 92), Color.rgb(255, 213, 79), 20)
            ArenaTheme.ALIEN_BASE -> listOf(Color.rgb(16, 24, 48), Color.rgb(38, 56, 102), Color.rgb(64, 240, 255), 52)
            ArenaTheme.ALIEN_LAB -> listOf(Color.rgb(14, 36, 42), Color.rgb(32, 82, 92), Color.rgb(100, 255, 218), 54)
            ArenaTheme.ALIEN_SPACESHIP -> listOf(Color.rgb(12, 20, 38), Color.rgb(24, 46, 78), Color.rgb(0, 229, 255), 55)

            // World 4: Dangerous Creatures — Dark Primal Habitats
            ArenaTheme.DARK_FOREST -> listOf(Color.rgb(14, 28, 18), Color.rgb(28, 52, 32), Color.rgb(118, 255, 3), 24)
            ArenaTheme.ANCIENT_TEMPLE -> listOf(Color.rgb(58, 52, 44), Color.rgb(92, 82, 68), Color.rgb(255, 193, 7), 44)
            ArenaTheme.UNDERGROUND_CAVE -> listOf(Color.rgb(18, 22, 38), Color.rgb(42, 48, 86), Color.rgb(130, 177, 255), 28)
            ArenaTheme.TOXIC_SWAMP -> listOf(Color.rgb(22, 36, 18), Color.rgb(48, 74, 34), Color.rgb(178, 255, 89), 22)
            ArenaTheme.DARK_MONSTER_ARENA -> listOf(Color.rgb(24, 10, 34), Color.rgb(58, 16, 72), Color.rgb(213, 0, 249), 34)

            // World 5: Alien & Monster Legion — War-Torn Territories
            ArenaTheme.ALIEN_FORTRESS -> listOf(Color.rgb(28, 14, 42), Color.rgb(66, 26, 86), Color.rgb(255, 64, 129), 48)
            ArenaTheme.LAVA_BATTLEFIELD -> listOf(Color.rgb(24, 14, 14), Color.rgb(54, 22, 16), Color.rgb(255, 87, 34), 45)
            ArenaTheme.BIOMECH_CITY -> listOf(Color.rgb(24, 20, 32), Color.rgb(58, 42, 68), Color.rgb(124, 255, 180), 46)
            ArenaTheme.CORRUPTED_ZONE -> listOf(Color.rgb(34, 10, 28), Color.rgb(78, 22, 58), Color.rgb(255, 23, 68), 36)
            ArenaTheme.ALIEN_PLANET -> listOf(Color.rgb(32, 14, 58), Color.rgb(66, 26, 108), Color.rgb(224, 64, 251), 38)

            // World 6: Ultimate Bosses — Endgame Cosmic Dimensions
            ArenaTheme.COSMIC_ARENA -> listOf(Color.rgb(10, 12, 36), Color.rgb(34, 26, 88), Color.rgb(255, 215, 0), 44)
            ArenaTheme.FLOATING_FORTRESS -> listOf(Color.rgb(38, 44, 72), Color.rgb(88, 96, 138), Color.rgb(255, 196, 0), 46)
            ArenaTheme.DIMENSIONAL_RIFT -> listOf(Color.rgb(26, 8, 44), Color.rgb(78, 16, 108), Color.rgb(0, 229, 255), 50)
            ArenaTheme.FROZEN_BATTLEFIELD -> listOf(Color.rgb(74, 134, 178), Color.rgb(156, 212, 244), Color.rgb(225, 245, 254), 35)
            ArenaTheme.FINAL_BOSS_ARENA -> listOf(Color.rgb(18, 6, 30), Color.rgb(56, 12, 64), Color.rgb(255, 215, 0), 50)
        }

        paint.shader = RadialGradient(
            size * 0.5f, size * 0.5f, size * 0.5f,
            intArrayOf(bgCenter, bgOuter),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        paint.shader = null

        paint.color = Color.argb(gridAlpha, 255, 255, 255)
        paint.strokeWidth = 3f
        for (i in 0 until size step 64) {
            c.drawLine(i.toFloat(), 0f, i.toFloat(), size.toFloat(), paint)
            c.drawLine(0f, i.toFloat(), size.toFloat(), i.toFloat(), paint)
        }

        paint.style = Paint.Style.STROKE
        paint.color = ringAccent
        paint.strokeWidth = 14f
        c.drawRect(44f, 44f, size - 44f, size - 44f, paint)
        c.drawCircle(size * 0.5f, size * 0.5f, 220f, paint)

        if (theme == ArenaTheme.ROOFTOP || theme == ArenaTheme.MILITARY_COMPOUND) {
            paint.strokeWidth = 24f
            c.drawLine(430f, 410f, 430f, 614f, paint)
            c.drawLine(594f, 410f, 594f, 614f, paint)
            c.drawLine(430f, 512f, 594f, 512f, paint)
        } else if (theme == ArenaTheme.DHAKA_STREET) {
            // Subtle sunlit harbor concrete weathering puddles & dust patches
            val rng = java.util.Random(303L)
            paint.style = Paint.Style.FILL
            for (i in 0..180) {
                paint.color = if (i % 5 == 0) Color.argb(45, 195, 152, 118) else Color.argb(32, 72, 60, 52)
                c.drawCircle(rng.nextFloat() * size, rng.nextFloat() * size, 12f + rng.nextFloat() * 44f, paint)
            }
            // Faint puddle specular patch reflecting golden sunset
            paint.color = Color.argb(46, 255, 196, 112)
            c.drawOval(RectF(260f, 420f, 660f, 580f), paint)
        } else if (theme == ArenaTheme.DOJO_FACILITY) {
            // Polished horizontal tatami / hardwood planks
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(36, 70, 42, 18)
            for (y in 0 until size step 48) {
                c.drawRect(0f, y.toFloat(), size.toFloat(), (y + 3).toFloat(), paint)
            }
        }

        return uploadBitmap(bmp, repeat = false)
    }

    private fun createWaterTexture(): Int {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Rich Bangladeshi sunny river teal-blue gradient base
        p.shader = LinearGradient(
            0f, 0f, size.toFloat(), 0f,
            intArrayOf(Color.rgb(22, 118, 168), Color.rgb(42, 158, 212), Color.rgb(26, 128, 182)),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        p.shader = null
        p.strokeCap = Paint.Cap.ROUND
        val rng = java.util.Random(808L)
        for (y in 8 until size step 18) {
            for (k in 0..2) {
                val ox = rng.nextFloat() * size
                val len = 36f + rng.nextFloat() * 78f
                p.color = if (k == 0) Color.argb(115, 215, 246, 255) else Color.argb(55, 10, 74, 124)
                p.strokeWidth = if (k == 0) 3.5f else 5f
                c.drawLine(ox, y.toFloat(), ox + len, y.toFloat(), p)
            }
        }
        return uploadBitmap(bmp, repeat = true)
    }

    private fun createCoinTexture(): Int {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(255, 212, 32))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.style = Paint.Style.STROKE
        paint.color = Color.rgb(206, 124, 0)
        paint.strokeWidth = 16f
        c.drawCircle(128f, 128f, 92f, paint)
        paint.color = Color.rgb(255, 248, 178)
        paint.strokeWidth = 8f
        c.drawCircle(128f, 128f, 64f, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(218, 138, 0)
        c.drawRoundRect(RectF(114f, 80f, 142f, 176f), 8f, 8f, paint)
        return uploadBitmap(bmp, repeat = false)
    }

    private fun createVillageDirtRoadTexture(): Int {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        // Warm golden sunlit sandy Bangladeshi village dirt road (matching Ref Image 2 bottom!)
        c.drawColor(Color.rgb(198, 152, 98))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = java.util.Random(42L)
        // Lush emerald grass verges blending softly into dirt
        p.color = Color.rgb(74, 148, 42)
        c.drawRect(0f, 0f, 44f, size.toFloat(), p)
        c.drawRect(size - 44f, 0f, size.toFloat(), size.toFloat(), p)
        // Warm golden sand variation patches
        for (i in 0..220) {
            val rx = 38f + rng.nextFloat() * (size - 76f)
            val ry = rng.nextFloat() * size
            val rad = 10f + rng.nextFloat() * 32f
            p.color = when {
                i % 7 == 0 -> Color.argb(58, 138, 96, 54)
                i % 3 == 0 -> Color.argb(66, 224, 182, 128)
                else -> Color.argb(44, 176, 128, 76)
            }
            c.drawOval(RectF(rx - rad, ry - rad * 0.55f, rx + rad, ry + rad * 0.55f), p)
        }
        // Soft natural tire/footpath ruts defining the 3 village lanes
        p.color = Color.argb(46, 146, 102, 58)
        for (lx in floatArrayOf(128f, 256f, 384f)) {
            c.drawRect(lx - 28f, 0f, lx - 12f, size.toFloat(), p)
            c.drawRect(lx + 12f, 0f, lx + 28f, size.toFloat(), p)
        }
        // Lush grass tufts hugging edges
        for (i in 0..95) {
            val gx = if (i % 2 == 0) 14f + rng.nextFloat() * 44f else size - 58f + rng.nextFloat() * 44f
            val gy = rng.nextFloat() * size
            p.color = if (i % 3 == 0) Color.rgb(98, 174, 48) else Color.rgb(54, 136, 36)
            c.drawOval(RectF(gx - 12f, gy - 7f, gx + 12f, gy + 7f), p)
        }
        // Fine golden pebbles
        p.color = Color.rgb(214, 186, 144)
        for (i in 0..90) {
            c.drawCircle(48f + rng.nextFloat() * (size - 96f), rng.nextFloat() * size, 1.8f + rng.nextFloat() * 2.8f, p)
        }
        return uploadBitmap(bmp, repeat = true)
    }

    private fun createPaddyFieldTexture(): Int {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(68, 146, 46))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = java.util.Random(99L)
        // Patchwork shades of lush green paddy plots (aals / bunds)
        val shades = intArrayOf(
            Color.rgb(74, 162, 46),
            Color.rgb(98, 178, 52),
            Color.rgb(58, 134, 38),
            Color.rgb(122, 186, 56)
        )
        for (row in 0..3) {
            for (col in 0..3) {
                p.color = shades[(row * 3 + col) % shades.size]
                c.drawRect(col * 128f + 4f, row * 128f + 4f, (col + 1) * 128f - 4f, (row + 1) * 128f - 4f, p)
            }
        }
        // Narrow muddy irrigation bund ridges between plots
        p.color = Color.rgb(112, 92, 54)
        for (i in 0..4) {
            c.drawRect(0f, i * 128f - 4f, size.toFloat(), i * 128f + 4f, p)
            c.drawRect(i * 128f - 4f, 0f, i * 128f + 4f, size.toFloat(), p)
        }
        // Fine rice-blade texture lines
        for (i in 0..220) {
            val rx = rng.nextFloat() * size
            val ry = rng.nextFloat() * size
            p.color = if (i % 2 == 0) Color.argb(90, 144, 212, 68) else Color.argb(70, 42, 108, 28)
            p.strokeWidth = 2f
            c.drawLine(rx, ry, rx + (rng.nextFloat() - 0.5f) * 12f, ry - 10f - rng.nextFloat() * 14f, p)
        }
        return uploadBitmap(bmp, repeat = true)
    }

    private fun createBanglaRunWallTexture(): Int {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(174, 168, 158))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = java.util.Random(77L)
        for (i in 0..240) {
            val shade = 140 + rng.nextInt(55)
            p.color = Color.argb(55, shade, shade - 4, shade - 10)
            c.drawCircle(rng.nextFloat() * size, rng.nextFloat() * size, 8f + rng.nextFloat() * 26f, p)
        }
        // Subtle vertical concrete panel seams
        p.color = Color.argb(80, 88, 82, 74); p.strokeWidth = 4f
        c.drawLine(0f, 18f, size.toFloat(), 18f, p)
        c.drawLine(170f, 0f, 170f, size.toFloat(), p)
        c.drawLine(342f, 0f, 342f, size.toFloat(), p)
        // Painted dark charcoal "Bangla Run" stencil mural (matching Image 2 courtyard wall!)
        p.color = Color.rgb(34, 34, 38)
        p.textSize = 96f
        p.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
        p.textAlign = Paint.Align.CENTER
        c.drawText("Bangla", size * 0.5f, 228f, p)
        c.drawText("Run", size * 0.5f, 336f, p)
        return uploadBitmap(bmp, repeat = false)
    }

    private fun uploadBitmap(bmp: Bitmap, repeat: Boolean): Int {
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        val id = ids[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        val wrap = if (repeat) GLES30.GL_REPEAT else GLES30.GL_CLAMP_TO_EDGE
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, wrap)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, wrap)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        // Cache anisotropic filtering support once per GL context (avoids glGetString stalls!)
        if (!anisoChecked) {
            anisoChecked = true
            try {
                val exts = GLES30.glGetString(GLES30.GL_EXTENSIONS) ?: ""
                if (exts.contains("GL_EXT_texture_filter_anisotropic")) {
                    val maxAniso = FloatArray(1)
                    GLES30.glGetFloatv(0x84FF /* GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT */, maxAniso, 0)
                    maxAnisoValue = maxAniso[0].coerceAtMost(8f)
                }
            } catch (_: Exception) {}
        }
        if (maxAnisoValue >= 2f) {
            GLES30.glTexParameterf(GLES30.GL_TEXTURE_2D, 0x84FE /* GL_TEXTURE_MAX_ANISOTROPY_EXT */, maxAnisoValue)
        }
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        bmp.recycle()
        createdIds.add(id)
        return id
    }

    // =====================================================================
    // SUPER GRAPHICS ONLY: High-detail 1024px organic procedural textures
    // Existing textures above remain 100% unchanged for Classic/Existing mode.
    // =====================================================================
    fun prewarmSuperTextures() {
        getSuperDirtRoadTexture()
        getSuperAsphaltRoadTexture()
        getSuperBambooWallTexture()
        getSuperThatchRoofTexture()
        getSuperPaddyFieldTexture()
        getSuperWaterTexture()
    }

    fun getSuperDirtRoadTexture(): Int {
        cache["super_dirt_road"]?.let { return it }
        val w = 512; val h = 1024
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Warm golden-ochre sunlit rural Bangladesh dirt road with rich grassy shoulder fade
        c.drawColor(Color.rgb(206, 172, 114))
        val shoulderGradL = LinearGradient(0f, 0f, w * 0.22f, 0f, Color.rgb(66, 118, 42), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        p.shader = shoulderGradL; c.drawRect(0f, 0f, w * 0.24f, h.toFloat(), p)
        val shoulderGradR = LinearGradient(w.toFloat(), 0f, w * 0.78f, 0f, Color.rgb(66, 118, 42), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        p.shader = shoulderGradR; c.drawRect(w * 0.76f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null
        // Subtle worn tire/cart ruts along the three lanes
        for (rx in floatArrayOf(w * 0.29f, w * 0.44f, w * 0.56f, w * 0.71f)) {
            p.color = Color.argb(46, 118, 86, 48)
            c.drawRect(rx - 14f, 0f, rx + 14f, h.toFloat(), p)
            p.color = Color.argb(26, 232, 206, 154)
            c.drawRect(rx - 22f, 0f, rx - 14f, h.toFloat(), p)
        }
        val rng = java.util.Random(7104L)
        // Fine sandy pebbles, packed soil mottling & scattered dry bamboo leaves
        for (i in 0 until 2400) {
            val x = rng.nextFloat() * w
            val y = rng.nextFloat() * h
            val r = 1.2f + rng.nextFloat() * 5.2f
            p.color = when (rng.nextInt(5)) {
                0 -> Color.argb(38, 134, 96, 52)
                1 -> Color.argb(32, 238, 214, 166)
                2 -> Color.argb(44, 108, 78, 44)
                3 -> Color.argb(34, 174, 140, 88)
                else -> Color.argb(56, 82, 128, 46)
            }
            c.drawCircle(x, y, r, p)
        }
        // Subtle edge grass tufts
        for (i in 0 until 420) {
            val onLeft = rng.nextBoolean()
            val x = if (onLeft) rng.nextFloat() * w * 0.16f else w - rng.nextFloat() * w * 0.16f
            val y = rng.nextFloat() * h
            p.color = if (rng.nextBoolean()) Color.argb(135, 58, 126, 36) else Color.argb(120, 86, 152, 48)
            c.drawOval(RectF(x - 6f, y - 3f, x + 6f, y + 3f), p)
        }
        // Baked diagonal dappled palm-leaf shadows + tiny sunlit puddles (ZERO GPU noise cost!)
        for (sy in floatArrayOf(140f, 460f, 760f)) {
            val fromLeft = (sy.toInt() / 300) % 2 == 0
            val sx = if (fromLeft) w * 0.05f else w * 0.95f
            val ex = if (fromLeft) w * 0.52f else w * 0.48f
            p.color = Color.argb(46, 62, 44, 24)
            p.strokeWidth = 22f
            for (frond in -2..2) {
                c.drawLine(sx, sy + frond * 26f, ex, sy + 64f + frond * 34f, p)
            }
        }
        p.style = Paint.Style.FILL
        val puddleRect = RectF(w * 0.58f, 610f, w * 0.72f, 680f)
        p.color = Color.argb(125, 132, 178, 214)
        c.drawOval(puddleRect, p)
        p.color = Color.argb(95, 224, 242, 255)
        c.drawOval(RectF(puddleRect.left + 14f, puddleRect.top + 12f, puddleRect.right - 22f, puddleRect.bottom - 26f), p)
        val id = uploadBitmap(bmp, repeat = true)
        cache["super_dirt_road"] = id
        return id
    }

    fun getSuperAsphaltRoadTexture(): Int {
        cache["super_asphalt_road"]?.let { return it }
        val w = 512; val h = 1024
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(Color.rgb(54, 58, 64))
        val rng = java.util.Random(9207L)
        // Micro aggregate tarmac grain
        for (i in 0 until 3200) {
            val v = 38 + rng.nextInt(46)
            p.color = Color.argb(65, v, v + 2, v + 5)
            c.drawCircle(rng.nextFloat() * w, rng.nextFloat() * h, 1f + rng.nextFloat() * 3.0f, p)
        }
        // Darkened damp tire wear bands
        for (lx in floatArrayOf(w * 0.18f, w * 0.50f, w * 0.82f)) {
            p.color = Color.argb(58, 28, 30, 34)
            c.drawRect(lx - 28f, 0f, lx + 28f, h.toFloat(), p)
        }
        // Crisp yellow edge lines & weathered white dashed lane dividers
        p.color = Color.rgb(232, 192, 42)
        c.drawRect(14f, 0f, 24f, h.toFloat(), p)
        c.drawRect(w - 24f, 0f, w - 14f, h.toFloat(), p)
        p.color = Color.argb(235, 240, 242, 244)
        for (yy in 0 until h step 128) {
            c.drawRect(w * 0.33f - 5f, yy + 20f, w * 0.33f + 5f, yy + 84f, p)
            c.drawRect(w * 0.67f - 5f, yy + 20f, w * 0.67f + 5f, yy + 84f, p)
        }
        // Subtle baked tree-canopy shade bands & sky-tinted damp rain puddles (fast zero-ALU realism!)
        p.color = Color.argb(38, 18, 22, 28)
        c.drawRect(0f, 180f, w * 0.44f, 340f, p)
        c.drawRect(w * 0.56f, 620f, w.toFloat(), 810f, p)
        p.color = Color.argb(95, 110, 148, 182)
        c.drawOval(RectF(w * 0.22f, 430f, w * 0.41f, 515f), p)
        c.drawOval(RectF(w * 0.60f, 760f, w * 0.78f, 840f), p)
        p.color = Color.argb(72, 200, 228, 250)
        c.drawOval(RectF(w * 0.25f, 444f, w * 0.35f, 482f), p)
        val id = uploadBitmap(bmp, repeat = true)
        cache["super_asphalt_road"] = id
        return id
    }

    fun getSuperBambooWallTexture(): Int {
        cache["super_bamboo_wall"]?.let { return it }
        val w = 512; val h = 512
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(Color.rgb(92, 66, 38))
        val rng = java.util.Random(3112L)
        // Vertical split-bamboo slats with shadow seams & horizontal tie rails
        var x = 0f
        while (x < w) {
            val slatW = 14f + rng.nextFloat() * 10f
            val tone = 0.85f + rng.nextFloat() * 0.30f
            p.color = Color.rgb((152 * tone).toInt().coerceAtMost(255), (114 * tone).toInt().coerceAtMost(255), (68 * tone).toInt().coerceAtMost(255))
            c.drawRect(x + 1.5f, 0f, x + slatW - 1.5f, h.toFloat(), p)
            p.color = Color.argb(72, 245, 214, 152)
            c.drawRect(x + 3f, 0f, x + slatW * 0.42f, h.toFloat(), p)
            p.color = Color.rgb(48, 34, 18)
            c.drawRect(x, 0f, x + 2f, h.toFloat(), p)
            x += slatW
        }
        // Horizontal woven bamboo brace rails
        for (ry in floatArrayOf(96f, 256f, 412f)) {
            p.color = Color.rgb(122, 86, 48)
            c.drawRect(0f, ry - 8f, w.toFloat(), ry + 8f, p)
            p.color = Color.rgb(54, 38, 20)
            c.drawRect(0f, ry + 8f, w.toFloat(), ry + 13f, p)
        }
        val id = uploadBitmap(bmp, repeat = true)
        cache["super_bamboo_wall"] = id
        return id
    }

    fun getSuperThatchRoofTexture(): Int {
        cache["super_thatch_roof"]?.let { return it }
        val w = 512; val h = 512
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(Color.rgb(108, 76, 40))
        val rng = java.util.Random(4409L)
        for (row in 0 until 18) {
            val yBase = row * (h / 18f)
            p.color = Color.argb(90, 48, 32, 16)
            c.drawRect(0f, yBase + 22f, w.toFloat(), yBase + 30f, p)
            for (s in 0 until 140) {
                val sx = rng.nextFloat() * w
                val shade = rng.nextFloat()
                p.color = Color.rgb((138 + shade * 68).toInt(), (98 + shade * 52).toInt(), (48 + shade * 28).toInt())
                p.strokeWidth = 2.5f + rng.nextFloat() * 2.5f
                c.drawLine(sx, yBase, sx + (rng.nextFloat() - 0.5f) * 14f, yBase + 34f, p)
            }
        }
        val id = uploadBitmap(bmp, repeat = true)
        cache["super_thatch_roof"] = id
        return id
    }

    fun getSuperPaddyFieldTexture(): Int {
        cache["super_paddy_field"]?.let { return it }
        val w = 512; val h = 512
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(Color.rgb(58, 128, 36))
        val rng = java.util.Random(5518L)
        // Lush planted emerald rice rows with sunlit tips & dark irrigated soil gaps
        for (i in 0 until 2000) {
            val x = rng.nextFloat() * w
            val y = rng.nextFloat() * h
            val r = rng.nextFloat()
            p.color = when {
                r < 0.35f -> Color.argb(145, 76, 164, 42)
                r < 0.70f -> Color.argb(135, 118, 188, 52)
                r < 0.88f -> Color.argb(115, 38, 96, 26)
                else -> Color.argb(85, 142, 198, 212) // water glint between stalks
            }
            c.drawOval(RectF(x - 3f, y - 9f, x + 3f, y + 9f), p)
        }
        val id = uploadBitmap(bmp, repeat = true)
        cache["super_paddy_field"] = id
        return id
    }

    fun getSuperWaterTexture(): Int {
        cache["super_water"]?.let { return it }
        val w = 512; val h = 512
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(Color.rgb(22, 108, 134))
        val rng = java.util.Random(6281L)
        for (i in 0 until 520) {
            val x = rng.nextFloat() * w
            val y = rng.nextFloat() * h
            val rw = 26f + rng.nextFloat() * 78f
            p.color = when (rng.nextInt(4)) {
                0 -> Color.argb(88, 16, 78, 102)
                1 -> Color.argb(72, 68, 174, 196)
                2 -> Color.argb(56, 210, 244, 255) // sunlit specular caustic
                else -> Color.argb(58, 34, 138, 152)
            }
            c.drawOval(RectF(x - rw * 0.5f, y - 3.5f, x + rw * 0.5f, y + 3.5f), p)
        }
        val id = uploadBitmap(bmp, repeat = true)
        cache["super_water"] = id
        return id
    }

    fun releaseAll() {
        if (createdIds.isNotEmpty()) {
            GLES30.glDeleteTextures(createdIds.size, createdIds.toIntArray(), 0)
            createdIds.clear()
        }
        cache.clear()
    }

    companion object {
        private val FEMALE_IDS = setOf("riya", "afifa", "fatema", "muniya", "mitu", "edhita")

        fun toAndroidColor(c: androidx.compose.ui.graphics.Color): Int {
            return Color.argb(
                (c.alpha * 255).toInt().coerceIn(0, 255),
                (c.red * 255).toInt().coerceIn(0, 255),
                (c.green * 255).toInt().coerceIn(0, 255),
                (c.blue * 255).toInt().coerceIn(0, 255)
            )
        }

        fun darkenColor(color: Int, factor: Float): Int {
            return Color.argb(
                Color.alpha(color),
                (Color.red(color) * factor).toInt().coerceIn(0, 255),
                (Color.green(color) * factor).toInt().coerceIn(0, 255),
                (Color.blue(color) * factor).toInt().coerceIn(0, 255)
            )
        }

        fun lightenColor(color: Int, factor: Float): Int {
            return Color.argb(
                Color.alpha(color),
                (Color.red(color) * factor).toInt().coerceIn(0, 255),
                (Color.green(color) * factor).toInt().coerceIn(0, 255),
                (Color.blue(color) * factor).toInt().coerceIn(0, 255)
            )
        }
    }
}
