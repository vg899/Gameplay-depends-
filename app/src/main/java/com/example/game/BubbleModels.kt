package com.example.game

import androidx.compose.ui.graphics.Color

enum class BubbleType {
    RED,
    GREEN,
    BLUE,
    YELLOW,
    PURPLE,
    // Power-ups
    BOMB,
    FIREBALL,
    RAINBOW;

    fun getColor(): Color {
        return when (this) {
            RED -> Color(0xFFFF2A6D) // Neon Red/Pink
            GREEN -> Color(0xFF05D9E8) // Neon Cyan/Teal
            BLUE -> Color(0xFF01012B) // Deep blue filler (though standard blue is neon blue)
            YELLOW -> Color(0xFFF3E300) // Neon Yellow
            PURPLE -> Color(0xFF9B51E0) // Neon Purple
            BOMB -> Color(0xFFFF5722) // Bright Orange-Red Bomb
            FIREBALL -> Color(0xFFFFC107) // Gold Fireball
            RAINBOW -> Color(0xFFE040FB) // Magenta-Cyan Shift
        }
    }

    fun getDisplayName(): String {
        return when (this) {
            RED -> "Neon Rose"
            GREEN -> "Cyber Teal"
            BLUE -> "Volt Cyan" // mapped to CYAN
            YELLOW -> "Laser Gold"
            PURPLE -> "Plasma Violet"
            BOMB -> "Nova Bomb"
            FIREBALL -> "Hyper Beam"
            RAINBOW -> "Chrono Prism"
        }
    }

    val isPowerUp: Boolean
        get() = this == BOMB || this == FIREBALL || this == RAINBOW

    companion object {
        fun getRandomStandard(): BubbleType {
            // Pick a random standard bubble color
            val standards = listOf(RED, GREEN, YELLOW, PURPLE)
            return standards.random()
        }
    }
}

// Map 0 -> RED, 1 -> GREEN, etc. as simple color mappings for rendering
val BubbleColors = listOf(
    Color(0xFFFF2A6D), // Neon Red (Pinkish)
    Color(0xFF05D9E8), // Neon Teal (Cyan)
    Color(0xFF00F5D4), // Bright Mint
    Color(0xFFFEE440), // Bright Yellow
    Color(0xFF9B51E0), // Neon Violet
    Color(0xFFFF9F1C)  // Neon Orange
)

enum class StandardBubbleColor(val composeColor: Color, val displayName: String) {
    PINK(Color(0xFFFF2A6D), "Pink Glow"),
    CYAN(Color(0xFF05D9E8), "Cyan Core"),
    MINT(Color(0xFF00F5D4), "Mint Laser"),
    YELLOW(Color(0xFFFEE440), "Volt Yellow"),
    VIOLET(Color(0xFF9B51E0), "Neon Violet"),
    ORANGE(Color(0xFFFF9F1C), "Orange Flux");

    companion object {
        fun getByOrdinal(ordinal: Int): StandardBubbleColor {
            val values = values()
            return values[ordinal % values.size]
        }
        fun getRandom(): StandardBubbleColor {
            return values().random()
        }
    }
}

data class BubbleCell(
    val row: Int,
    val col: Int,
    val color: StandardBubbleColor?,
    val powerUpType: BubbleType? = null // if it is a power-up
) {
    val isEmpty: Boolean
        get() = color == null && powerUpType == null
}

data class ProjectileBubble(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val color: StandardBubbleColor?,
    val powerUpType: BubbleType? = null,
    val active: Boolean = false
)

data class AnimatedFallingBubble(
    val x: Float,
    var y: Float,
    val color: StandardBubbleColor?,
    val powerUpType: BubbleType? = null,
    var vy: Float = 2f,
    var vx: Float = 0f,
    var alpha: Float = 1f
)

data class FloatingText(
    val x: Float,
    val y: Float,
    val text: String,
    val color: Color = Color.White,
    var py: Float = y,
    var alpha: Float = 1f,
    var scale: Float = 1f
)

data class VisualParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val color: Color,
    var alpha: Float = 1f,
    var size: Float = 4f,
    val maxLife: Float = 40f,
    var life: Float = 0f
)

data class GamePowerUpInventory(
    val bombCount: Int = 3,
    val fireballCount: Int = 3,
    val rainbowCount: Int = 3
)
