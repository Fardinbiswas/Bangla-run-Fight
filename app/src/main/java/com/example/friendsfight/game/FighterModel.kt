package com.example.friendsfight.game

import androidx.compose.ui.graphics.Color

enum class FighterState {
    IDLE, WALKING, JUMPING, DUCKING, PUNCHING, STRONG_PUNCH, KICKING, BLOCKING, SPECIAL, HURT, KO, VICTORY
}

data class Fighter(
    val id: String,
    val name: String,
    val isPlayer: Boolean,
    var x: Float,
    var y: Float,
    var velocityX: Float = 0f,
    var velocityY: Float = 0f,
    var state: FighterState = FighterState.IDLE,
    var health: Float = 100f,
    var maxHealth: Float = 100f,
    var energy: Float = 0f, // 0 to 100
    var maxEnergy: Float = 100f,
    var attackPower: Float = 10f,
    var defense: Float = 0f,
    var facingRight: Boolean = true,
    val primaryColor: Color,
    val secondaryColor: Color,
    val accentColor: Color,
    val skinTone: Color = Color(0xFFFFCC80),
    val hairColor: Color = Color(0xFF212121),
    val hairStyle: String = "short",
    val shirtColor: Color = primaryColor,
    val pantsColor: Color = secondaryColor,
    val scaleFactor: Float = 2.8f,
    val clothingStyle: String = "default",
    val specialDamageMultiplier: Float = 1.0f,
    var actionTimer: Int = 0, // frames remaining in current action
    var hasAppliedHitThisAttack: Boolean = false, // Ensures single-hit damage per attack animation cycle
    var aiDifficulty: Float = 0.5f, // 0.1 (easy) to 1.0 (hard)
) {
    val currentHealth: Float get() = health.coerceIn(0f, maxHealth)
}

val defaultVillains = listOf(
    Fighter(
        id = "fardin",
        name = "Fardin",
        isPlayer = false,
        x = 640f,
        y = 0f,
        health = 150f,
        maxHealth = 150f,
        attackPower = 15f,
        defense = 4f,
        primaryColor = Color(0xFFD32F2F),
        secondaryColor = Color(0xFF1976D2),
        accentColor = Color(0xFFFFD700),
        skinTone = Color(0xFFFFD180),
        hairColor = Color(0xFF3E2723),
        hairStyle = "spiky",
        shirtColor = Color(0xFFD32F2F),
        pantsColor = Color(0xFF1976D2),
        scaleFactor = 3.05f,
        clothingStyle = "fardin",
        specialDamageMultiplier = 1.25f,
        aiDifficulty = 0.92f
    ),
    Fighter(
        id = "shuvo",
        name = "Shuvo",
        isPlayer = false,
        x = 640f,
        y = 0f,
        health = 100f,
        maxHealth = 100f,
        attackPower = 10f,
        defense = 0f,
        primaryColor = Color(0xFF1976D2),
        secondaryColor = Color(0xFF2E7D32),
        accentColor = Color(0xFFFF5252),
        skinTone = Color(0xFFFFCC80),
        hairColor = Color(0xFF1A1A1A),
        hairStyle = "fade",
        shirtColor = Color(0xFF1976D2),
        pantsColor = Color(0xFF2E7D32),
        scaleFactor = 2.8f,
        clothingStyle = "shuvo",
        aiDifficulty = 0.45f
    ),
    Fighter(
        id = "saymon",
        name = "Saymon",
        isPlayer = false,
        x = 640f,
        y = 0f,
        health = 105f,
        maxHealth = 105f,
        attackPower = 10.5f,
        defense = 1f,
        primaryColor = Color(0xFF388E3C),
        secondaryColor = Color(0xFF424242),
        accentColor = Color(0xFF69F0AE),
        skinTone = Color(0xFFF5D0A9),
        hairColor = Color(0xFF4E342E),
        hairStyle = "buzz",
        shirtColor = Color(0xFF388E3C),
        pantsColor = Color(0xFF424242),
        scaleFactor = 2.8f,
        clothingStyle = "saymon",
        aiDifficulty = 0.52f
    ),
    Fighter(
        id = "anik",
        name = "Anik",
        isPlayer = false,
        x = 640f,
        y = 0f,
        health = 105f,
        maxHealth = 105f,
        attackPower = 11f,
        defense = 1f,
        primaryColor = Color(0xFF7B1FA2),
        secondaryColor = Color(0xFF111111),
        accentColor = Color(0xFFE040FB),
        skinTone = Color(0xFFE0AC69),
        hairColor = Color(0xFF212121),
        hairStyle = "long",
        shirtColor = Color(0xFF7B1FA2),
        pantsColor = Color(0xFF111111),
        scaleFactor = 2.8f,
        clothingStyle = "anik",
        aiDifficulty = 0.58f
    ),
    Fighter(
        id = "fatema",
        name = "Fatema",
        isPlayer = false,
        x = 640f,
        y = 0f,
        health = 100f,
        maxHealth = 100f,
        attackPower = 11f,
        defense = 1f,
        primaryColor = Color(0xFFC2185B),
        secondaryColor = Color(0xFF880E4F),
        accentColor = Color(0xFFFF4081),
        skinTone = Color(0xFFFFCC80),
        hairColor = Color(0xFF3E2723),
        hairStyle = "ponytail",
        shirtColor = Color(0xFFC2185B),
        pantsColor = Color(0xFF880E4F),
        scaleFactor = 2.8f,
        clothingStyle = "fatema",
        aiDifficulty = 0.62f
    ),
    Fighter(
        id = "muniya",
        name = "Muniya",
        isPlayer = false,
        x = 640f,
        y = 0f,
        health = 105f,
        maxHealth = 105f,
        attackPower = 11.5f,
        defense = 1f,
        primaryColor = Color(0xFF00796B),
        secondaryColor = Color(0xFF004D40),
        accentColor = Color(0xFF64FFDA),
        skinTone = Color(0xFFF5D0A9),
        hairColor = Color(0xFF212121),
        hairStyle = "bob",
        shirtColor = Color(0xFF00796B),
        pantsColor = Color(0xFF004D40),
        scaleFactor = 2.8f,
        clothingStyle = "muniya",
        aiDifficulty = 0.66f
    ),
    Fighter(
        id = "mitu",
        name = "Mitu",
        isPlayer = false,
        x = 640f,
        y = 0f,
        health = 110f,
        maxHealth = 110f,
        attackPower = 11.5f,
        defense = 1.5f,
        primaryColor = Color(0xFFF57C00),
        secondaryColor = Color(0xFFE65100),
        accentColor = Color(0xFFFFD740),
        skinTone = Color(0xFFFFCC80),
        hairColor = Color(0xFF5D4037),
        hairStyle = "curly",
        shirtColor = Color(0xFFF57C00),
        pantsColor = Color(0xFFE65100),
        scaleFactor = 2.8f,
        clothingStyle = "mitu",
        aiDifficulty = 0.70f
    ),
    Fighter(
        id = "edhita",
        name = "Edhita",
        isPlayer = false,
        x = 640f,
        y = 0f,
        health = 110f,
        maxHealth = 110f,
        attackPower = 12f,
        defense = 1.5f,
        primaryColor = Color(0xFF303F9F),
        secondaryColor = Color(0xFF1A237E),
        accentColor = Color(0xFF536DFE),
        skinTone = Color(0xFFE0AC69),
        hairColor = Color(0xFF1A1A1A),
        hairStyle = "braids",
        shirtColor = Color(0xFF303F9F),
        pantsColor = Color(0xFF1A237E),
        scaleFactor = 2.8f,
        clothingStyle = "edhita",
        aiDifficulty = 0.74f
    ),
    Fighter(
        id = "joy",
        name = "Joy",
        isPlayer = false,
        x = 640f,
        y = 0f,
        health = 115f,
        maxHealth = 115f,
        attackPower = 12f,
        defense = 2f,
        primaryColor = Color(0xFFE64A19),
        secondaryColor = Color(0xFFBF360C),
        accentColor = Color(0xFFFF6E40),
        skinTone = Color(0xFFF5D0A9),
        hairColor = Color(0xFF212121),
        hairStyle = "undercut",
        shirtColor = Color(0xFFE64A19),
        pantsColor = Color(0xFFBF360C),
        scaleFactor = 2.8f,
        clothingStyle = "joy",
        aiDifficulty = 0.78f
    )
)

fun createFardin(startX: Float = 360f): Fighter {
    return Fighter(
        id = "fardin",
        name = "Fardin",
        isPlayer = true,
        x = startX,
        y = 0f,
        primaryColor = Color(0xFF151515), // Black Track Jacket (IMG_7455)
        secondaryColor = Color(0xFF1C1C1C), // Black Cargo Pants
        accentColor = Color(0xFFFFFFFF), // White stripes trim
        skinTone = Color(0xFFE0AC69), // Natural skin tone
        hairColor = Color(0xFF111111),
        hairStyle = "curly_textured",
        shirtColor = Color(0xFF151515),
        pantsColor = Color(0xFF1C1C1C),
        scaleFactor = 3.0f,
        clothingStyle = "fardin_tracksuit",
        attackPower = 12f,
        defense = 2f,
        health = 110f,
        maxHealth = 110f
    )
}

fun createRiya(startX: Float = 360f): Fighter {
    return Fighter(
        id = "riya",
        name = "Riya",
        isPlayer = true,
        x = startX,
        y = 0f,
        primaryColor = Color(0xFFFFD700), // Yellow Brazil top
        secondaryColor = Color(0xFF5D4037), // Brown pants
        accentColor = Color(0xFF009C3B), // Green Brazil trim
        skinTone = Color(0xFFFFCC80),
        hairColor = Color(0xFF212121),
        hairStyle = "ponytail_headband",
        shirtColor = Color(0xFFFFD700),
        pantsColor = Color(0xFF5D4037),
        scaleFactor = 2.8f,
        clothingStyle = "riya_brazil",
        attackPower = 10f,
        defense = 0f,
        health = 100f,
        maxHealth = 100f
    )
}

fun createNakib(startX: Float = 360f): Fighter {
    return Fighter(
        id = "nakib",
        name = "Nakib",
        isPlayer = true,
        x = startX,
        y = 0f,
        primaryColor = Color(0xFF1E3A8A), // Stylish Navy Blue Hoodie
        secondaryColor = Color(0xFF111827), // Dark Jeans
        accentColor = Color(0xFF06B6D4), // Cyan trim
        skinTone = Color(0xFFFFD180),
        hairColor = Color(0xFF111827),
        hairStyle = "fade",
        shirtColor = Color(0xFF1E3A8A),
        pantsColor = Color(0xFF111827),
        scaleFactor = 2.85f,
        clothingStyle = "nakib",
        attackPower = 11f,
        defense = 1f,
        health = 105f,
        maxHealth = 105f
    )
}

fun createAfifa(startX: Float = 360f): Fighter {
    return Fighter(
        id = "afifa",
        name = "Afifa",
        isPlayer = true,
        x = startX,
        y = 0f,
        primaryColor = Color(0xFFBE185D), // Magenta / Crimson Top
        secondaryColor = Color(0xFF4C1D95), // Deep Purple pants
        accentColor = Color(0xFFFFD700), // Gold trim
        skinTone = Color(0xFFFFCC80),
        hairColor = Color(0xFF1F2937),
        hairStyle = "ponytail",
        shirtColor = Color(0xFFBE185D),
        pantsColor = Color(0xFF4C1D95),
        scaleFactor = 2.8f,
        clothingStyle = "afifa",
        attackPower = 10.5f,
        defense = 0.5f,
        health = 100f,
        maxHealth = 100f
    )
}

fun createApurba(startX: Float = 360f): Fighter {
    return Fighter(
        id = "apurba",
        name = "Apurba",
        isPlayer = true,
        x = startX,
        y = 0f,
        primaryColor = Color(0xFFEA580C), // Vibrant Orange athletic jacket
        secondaryColor = Color(0xFF18181B), // Black joggers
        accentColor = Color(0xFF84CC16), // Lime Green accent
        skinTone = Color(0xFFF5D0A9),
        hairColor = Color(0xFF27272A),
        hairStyle = "undercut",
        shirtColor = Color(0xFFEA580C),
        pantsColor = Color(0xFF18181B),
        scaleFactor = 2.85f,
        clothingStyle = "apurba",
        attackPower = 11.5f,
        defense = 1f,
        health = 105f,
        maxHealth = 105f
    )
}

fun getAllPlayableCharacters(): List<Fighter> {
    val playableList = listOf(
        createFardin(0f),
        createRiya(0f),
        createNakib(0f),
        createAfifa(0f),
        createApurba(0f)
    )
    val remainingVillains = defaultVillains.filter { it.id != "fardin" }
    return playableList + remainingVillains
}
