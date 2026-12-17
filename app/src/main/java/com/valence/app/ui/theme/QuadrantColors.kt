package com.valence.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.valence.app.domain.model.Emotion
import com.valence.app.domain.model.Quadrant
import kotlin.math.abs

data class QuadrantPalette(
    val primary: Color,
    val deep: Color,
    val vibrant: Color,
    val onTile: Color,
    val container: Color
)

object QuadrantColors {
    val highUnpleasant = QuadrantPalette(
        primary = Color(0xFFE53935),
        deep = Color(0xFF9E1F1F),
        vibrant = Color(0xFFFF5252),
        onTile = Color(0xFFFFFFFF),
        container = Color(0xFF2B1111)
    )

    val highPleasant = QuadrantPalette(
        primary = Color(0xFFFBC02D),
        deep = Color(0xFFC9920B),
        vibrant = Color(0xFFFFD54F),
        onTile = Color(0xFF111111),
        container = Color(0xFF2A2108)
    )

    val lowUnpleasant = QuadrantPalette(
        primary = Color(0xFF1E88E5),
        deep = Color(0xFF134E8E),
        vibrant = Color(0xFF42A5F5),
        onTile = Color(0xFFFFFFFF),
        container = Color(0xFF0E1E32)
    )

    val lowPleasant = QuadrantPalette(
        primary = Color(0xFF2E7D32),
        deep = Color(0xFF1B5724),
        vibrant = Color(0xFF43A047),
        onTile = Color(0xFFFFFFFF),
        container = Color(0xFF0E2412)
    )

    fun palette(quadrant: Quadrant): QuadrantPalette = when (quadrant) {
        Quadrant.HIGH_UNPLEASANT -> highUnpleasant
        Quadrant.HIGH_PLEASANT -> highPleasant
        Quadrant.LOW_UNPLEASANT -> lowUnpleasant
        Quadrant.LOW_PLEASANT -> lowPleasant
    }

    /**
     * Shades each tile subtly based on its distance from the grid center (3.5, 3.5)
     * so extreme corners feel richer while maintaining crisp legibility.
     */
    fun tileBackground(emotion: Emotion): Color {
        val palette = palette(emotion.quadrant)
        val dx = abs(emotion.pleasantness - 3.5f) / 2.5f
        val dy = abs(emotion.energy - 3.5f) / 2.5f
        val intensity = ((dx + dy) * 0.5f).coerceIn(0f, 1f)
        return lerp(palette.deep, palette.primary, 0.35f + intensity * 0.65f)
    }

    fun tileTextColor(emotion: Emotion): Color = palette(emotion.quadrant).onTile
}
