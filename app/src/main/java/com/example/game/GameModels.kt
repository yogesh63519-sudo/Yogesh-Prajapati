package com.example.game

import androidx.compose.ui.graphics.Color

enum class GamePhase {
    START,
    PLAYING,
    PAUSED,
    GAME_OVER
}

enum class ObstacleType {
    LOW_BARRIER,
    HIGH_BARRIER,
    TRAIN_STATIONARY,
    TRAIN_MOVING,
    RAMP
}

enum class PowerUpType(
    val displayName: String,
    val durationSec: Float,
    val color: Color,
    val glowColor: Color
) {
    MAGNET(
        displayName = "MAGNET",
        durationSec = 9f,
        color = Color(0xFFFF4D8D),
        glowColor = Color(0xFFFFB3CE)
    ),
    SHIELD(
        displayName = "SHIELD",
        durationSec = 14f,
        color = Color(0xFF00D4FF),
        glowColor = Color(0xFF9DF0FF)
    ),
    MULTIPLIER(
        displayName = "2X SCORE",
        durationSec = 10f,
        color = Color(0xFFFFC93C),
        glowColor = Color(0xFFFFEBA8)
    )
}

data class RunnerOutfit(
    val id: String,
    val name: String,
    val price: Int,
    val jacket: Color,
    val jacketShade: Color,
    val pants: Color,
    val cap: Color,
    val accent: Color,
    val skin: Color = Color(0xFFF5C7A3),
    val shoe: Color = Color(0xFFFFFBF2)
)

data class HoverboardStyle(
    val id: String,
    val name: String,
    val price: Int,
    val deckTop: Color,
    val deckEdge: Color,
    val railStripe: Color,
    val glow: Color
)

object ShopCatalog {
    val outfits = listOf(
        RunnerOutfit(
            id = "blaze",
            name = "Blaze",
            price = 0,
            jacket = Color(0xFFFF6B2B),
            jacketShade = Color(0xFFCF4512),
            pants = Color(0xFF1E3A6D),
            cap = Color(0xFF00D4FF),
            accent = Color(0xFFFFD13B)
        ),
        RunnerOutfit(
            id = "mint",
            name = "Aero Mint",
            price = 120,
            jacket = Color(0xFF20D69A),
            jacketShade = Color(0xFF109E70),
            pants = Color(0xFF1B2B44),
            cap = Color(0xFFFFFBF2),
            accent = Color(0xFF00D4FF)
        ),
        RunnerOutfit(
            id = "berry",
            name = "Pop Berry",
            price = 200,
            jacket = Color(0xFFFF4D8D),
            jacketShade = Color(0xFFC82863),
            pants = Color(0xFF2C1E5C),
            cap = Color(0xFFFFD13B),
            accent = Color(0xFF7BF1FF)
        ),
        RunnerOutfit(
            id = "cyber",
            name = "Cyber Volt",
            price = 320,
            jacket = Color(0xFF7B4DFF),
            jacketShade = Color(0xFF5328C9),
            pants = Color(0xFF12182B),
            cap = Color(0xFF00F5D4),
            accent = Color(0xFFFFE66D)
        ),
        RunnerOutfit(
            id = "solar",
            name = "Solar Ace",
            price = 450,
            jacket = Color(0xFFFFC93C),
            jacketShade = Color(0xFFD9970B),
            pants = Color(0xFF26324B),
            cap = Color(0xFFFF595E),
            accent = Color(0xFFFFFBF2)
        ),
        RunnerOutfit(
            id = "obsidian",
            name = "Night Ops",
            price = 600,
            jacket = Color(0xFF24344D),
            jacketShade = Color(0xFF111927),
            pants = Color(0xFF0F1624),
            cap = Color(0xFFFF6B2B),
            accent = Color(0xFF00D4FF)
        )
    )

    val boards = listOf(
        HoverboardStyle(
            id = "sunset",
            name = "Sunset",
            price = 0,
            deckTop = Color(0xFFFF6B2B),
            deckEdge = Color(0xFFB8390B),
            railStripe = Color(0xFFFFD13B),
            glow = Color(0xFFFF9A4D)
        ),
        HoverboardStyle(
            id = "aqua",
            name = "Tidewave",
            price = 100,
            deckTop = Color(0xFF00D4FF),
            deckEdge = Color(0xFF007EA7),
            railStripe = Color(0xFFFFFBF2),
            glow = Color(0xFF5CF0FF)
        ),
        HoverboardStyle(
            id = "neon",
            name = "Hyper Lime",
            price = 180,
            deckTop = Color(0xFF4BF07B),
            deckEdge = Color(0xFF129A47),
            railStripe = Color(0xFF162447),
            glow = Color(0xFF9BFFB8)
        ),
        HoverboardStyle(
            id = "gold",
            name = "Crown Gold",
            price = 300,
            deckTop = Color(0xFFFFD13B),
            deckEdge = Color(0xFFC48209),
            railStripe = Color(0xFFFF4D8D),
            glow = Color(0xFFFFEB8A)
        ),
        HoverboardStyle(
            id = "plasma",
            name = "Plasma",
            price = 420,
            deckTop = Color(0xFF9B5DE5),
            deckEdge = Color(0xFF5A25A3),
            railStripe = Color(0xFF00F5D4),
            glow = Color(0xFFD0A3FF)
        ),
        HoverboardStyle(
            id = "stealth",
            name = "Carbon X",
            price = 550,
            deckTop = Color(0xFF1D283A),
            deckEdge = Color(0xFF0C121D),
            railStripe = Color(0xFFFF4040),
            glow = Color(0xFFFF6B6B)
        )
    )

    fun outfitById(id: String): RunnerOutfit =
        outfits.find { it.id == id } ?: outfits.first()

    fun boardById(id: String): HoverboardStyle =
        boards.find { it.id == id } ?: boards.first()
}

data class Obstacle(
    val id: Int,
    val type: ObstacleType,
    val lane: Int, // -1 Left, 0 Center, 1 Right
    var z: Float, // Front face z (closest to camera)
    val length: Float,
    val height: Float,
    val speed: Float = 0f, // Incoming speed toward player (>0 for moving trains)
    val colorIndex: Int = 0,
    var trickAwarded: Boolean = false,
    var nearMissAwarded: Boolean = false,
    var collided: Boolean = false
)

data class Coin(
    val id: Int,
    var x: Float,
    var y: Float,
    var z: Float,
    var collected: Boolean = false,
    var magnetLocked: Boolean = false,
    val spinOffset: Float = 0f
)

data class PowerUp(
    val id: Int,
    val type: PowerUpType,
    val lane: Int,
    var y: Float,
    var z: Float,
    var collected: Boolean = false
)

data class SceneryBuilding(
    val id: Int,
    val side: Int, // -1 left, +1 right
    var z: Float,
    val width: Float,
    val height: Float,
    val depth: Float,
    val color: Color,
    val shadeColor: Color,
    val accentColor: Color,
    val windowRows: Int,
    val windowCols: Int,
    val hasAwning: Boolean,
    val hasWaterTower: Boolean
)

data class SceneryProp(
    val id: Int,
    val side: Int,
    var z: Float,
    val kind: Int // 0 = lamp post, 1 = tree, 2 = gantry arch (side ignored)
)

data class Particle(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var life: Float,
    val maxLife: Float,
    val size: Float,
    val color: Color
)

data class FloatingCallout(
    val id: Int,
    val text: String,
    val subText: String = "",
    var x: Float,
    var y: Float,
    var z: Float,
    var life: Float,
    val maxLife: Float,
    val color: Color,
    val isTrick: Boolean = false
)

data class HudSnapshot(
    val phase: GamePhase = GamePhase.START,
    val score: Int = 0,
    val distanceMeters: Int = 0,
    val coinsRun: Int = 0,
    val speedKmh: Int = 40,
    val magnetRemaining: Float = 0f,
    val magnetFraction: Float = 0f,
    val shieldRemaining: Float = 0f,
    val shieldFraction: Float = 0f,
    val multiplierRemaining: Float = 0f,
    val multiplierFraction: Float = 0f,
    val comboCount: Int = 0,
    val comboMultiplier: Int = 1,
    val comboTimerFraction: Float = 0f,
    val activeTrickBanner: String = "",
    val activeTrickPoints: Int = 0,
    val maxCombo: Int = 0,
    val tricksLanded: Int = 0,
    val nearMissCount: Int = 0,
    val totalMultiplier: Int = 1,
    val isNewBest: Boolean = false,
    val trickPulseId: Int = 0
)
