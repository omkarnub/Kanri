package com.omkarnub.kanri.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class GlassBlob(
    val color: Color,
    val center: Offset, // Fraction of size, e.g. Offset(0.2f, 0.2f)
    val radius: Dp
)

/**
 * Single Source of Truth for all Glass Mode optical surfaces, tints, borders, and fallbacks.
 *
 * Calibrated for true translucent frosted glass (low base fill alpha + luminous white frost wash +
 * top-edge specular sheen) so the blurred wallpaper glows clearly through every card.
 */
@Immutable
data class KanriGlassTokens(
    val isDark: Boolean,
    // Backdrop
    val backdropGradient: List<Color>,        // vertical stops, top to bottom
    val blobs: List<GlassBlob>,               // radial ambient glows
    val grainAlpha: Float,                    // 0.03 - 0.05
    // Core Surfaces
    val blurRadius: Dp,
    val tintBlur: Color,                      // fill over blurred backdrop
    val tintFlat: Color,                      // fill when no blur (list rows, chips, inputs)
    val tintStrong: Color,                    // dialogs, sheets, popups
    val fallbackSurface: Color,               // no-blur fallback (reduce transparency, OEM blur off)
    val borderStart: Color,
    val borderEnd: Color,
    val edgeHairline: Color,                  // outer hairline separator
    val shadow: Color,
    // Content
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val onAccent: Color,
    val credit: Color,
    val debit: Color,                         // semantic money colors
    val track: Color,                         // gauge / chart tracks
    val borderWidth: Dp = 0.9.dp,
    val cornerRadius: Dp = 20.dp,
    val buttonOpacity: Float = 0.16f,
    val expenseColor: Color = Color(0xFFE54D2E),
    val incomeColor: Color = Color(0xFF30A46C),
    val expenseTintOpacity: Float = 0.18f,
    val incomeTintOpacity: Float = 0.18f,
    val tintLightness: Float = 0.0f,
    // Precomputed unified optical glass surface tokens
    val cardSurface: Color = Color(0xFF14141A).copy(alpha = 0.12f),
    val cardTint: Color = Color.White.copy(alpha = 0.10f),
    val flatSurface: Color = Color.White.copy(alpha = 0.10f),
    val strongSurface: Color = Color(0xFF14141A).copy(alpha = 0.44f),
    val strongTint: Color = Color.White.copy(alpha = 0.12f),
    val dockTopSurface: Color = Color(0xFF1B1B22).copy(alpha = 0.30f),
    val dockBottomSurface: Color = Color(0xFF101016).copy(alpha = 0.40f),
    val dockTint: Color = Color.White.copy(alpha = 0.12f),
    val entrySheetSurface: Color = Color(0xFF14141A).copy(alpha = 0.46f),
    val entrySheetTint: Color = Color.White.copy(alpha = 0.08f),
    val topSheenColor: Color = Color.Transparent
)

/**
 * Dynamic CompositionLocal (NOT staticCompositionLocalOf) so live Glass Customizer
 * slider updates recompose only readers instead of invalidating the entire app tree.
 */
val LocalKanriGlass = compositionLocalOf<KanriGlassTokens?> { null }
val LocalIsDarkTheme = staticCompositionLocalOf<Boolean> { true }

@Composable
fun isAppInDarkTheme(): Boolean = LocalIsDarkTheme.current

@Immutable
data class GlassCustomization(
    val blurRadiusDp: Float = 24f,
    val surfaceOpacity: Float = 0.08f,
    val tintLightness: Float = 0.0f,     // -1.0f (smoky obsidian) .. 0.0f (clear frost) .. +1.0f (luminous icy frost)
    val borderOpacity: Float = 0.30f,
    val borderWidthDp: Float = 1.0f,
    val cornerRadiusDp: Float = 20f,
    val buttonOpacity: Float = 0.16f,
    val shadowIntensity: Float = 0.25f,
    val expenseColorHex: Long = 0xFFE54D2EL,
    val incomeColorHex: Long = 0xFF30A46CL,
    val expenseTintOpacity: Float = 0.18f,
    val incomeTintOpacity: Float = 0.18f
) {
    val rawExpenseColor: Color get() = Color(expenseColorHex)
    val rawIncomeColor: Color get() = Color(incomeColorHex)
    val expenseColor: Color get() = computeAdaptedAccentColor(rawExpenseColor, tintLightness)
    val incomeColor: Color get() = computeAdaptedAccentColor(rawIncomeColor, tintLightness)
}

object GlassPresets {
    val DEFAULT = GlassCustomization(
        blurRadiusDp = 24f,
        surfaceOpacity = 0.08f,
        tintLightness = 0.0f,
        borderOpacity = 0.30f,
        borderWidthDp = 1.0f,
        cornerRadiusDp = 20f,
        buttonOpacity = 0.16f,
        shadowIntensity = 0.25f,
        expenseColorHex = 0xFFE54D2EL,
        incomeColorHex = 0xFF30A46CL,
        expenseTintOpacity = 0.18f,
        incomeTintOpacity = 0.18f
    )
}

fun lerpColor(start: Color, stop: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (stop.red - start.red) * f,
        green = start.green + (stop.green - start.green) * f,
        blue = start.blue + (stop.blue - start.blue) * f,
        alpha = start.alpha + (stop.alpha - start.alpha) * f
    )
}

fun computeAdaptedAccentColor(baseColor: Color, tintLightness: Float): Color {
    return if (tintLightness < 0f) {
        val darkFactor = (-tintLightness).coerceIn(0f, 1f)
        val deepDarkTarget = Color(
            red = baseColor.red * 0.45f,
            green = baseColor.green * 0.45f,
            blue = baseColor.blue * 0.45f,
            alpha = baseColor.alpha
        )
        lerpColor(baseColor, deepDarkTarget, darkFactor * 0.70f)
    } else {
        val lightFactor = tintLightness.coerceIn(0f, 1f)
        val brightTarget = Color(
            red = (baseColor.red * 1.18f).coerceAtMost(1f),
            green = (baseColor.green * 1.18f).coerceAtMost(1f),
            blue = (baseColor.blue * 1.18f).coerceAtMost(1f),
            alpha = baseColor.alpha
        )
        lerpColor(baseColor, brightTarget, lightFactor * 0.25f)
    }
}

fun createCustomGlassTokens(c: GlassCustomization): KanriGlassTokens {
    val lightness = c.tintLightness.coerceIn(-1.0f, 1.0f)
    val darkBase = Color(0xFF0A0A0D)
    val neutralBase = Color(0xFF14141A)
    val whiteBase = Color(0xFFFFFFFF)

    val tintBlur: Color
    val tintFlat: Color
    val tintStrong: Color
    val fallbackSurface: Color

    val cardSurface: Color
    val cardTint: Color
    val flatSurface: Color
    val strongSurface: Color
    val strongTint: Color
    val dockTopSurface: Color
    val dockBottomSurface: Color
    val dockTint: Color
    val entrySheetSurface: Color
    val entrySheetTint: Color
    val topSheenColor: Color

    when {
        lightness < -0.04f -> {
            // Smoked obsidian glass: visibly darkens while keeping the blurred backdrop alive underneath
            val d = (-lightness).coerceIn(0f, 1f)
            val base = lerpColor(neutralBase, Color(0xFF060608), d)
            tintBlur = lerpColor(Color.White, darkBase, 0.4f + d * 0.6f)
                .copy(alpha = (0.06f + d * 0.30f).coerceIn(0.04f, 0.52f))
            tintFlat = Color.Black.copy(alpha = (0.10f + d * 0.30f).coerceIn(0.06f, 0.46f))
            tintStrong = Color(0xFF0E0E12).copy(alpha = (0.28f + d * 0.44f).coerceIn(0.22f, 0.80f))
            fallbackSurface = Color(0xFF0D0D10).copy(alpha = (0.80f + d * 0.14f).coerceIn(0.74f, 0.94f))

            cardSurface = base.copy(alpha = (0.16f + d * 0.46f).coerceIn(0.14f, 0.64f))
            cardTint = Color.Black.copy(alpha = (0.06f + d * 0.16f).coerceIn(0.04f, 0.24f))
            flatSurface = Color.Black.copy(alpha = (0.16f + d * 0.26f).coerceIn(0.10f, 0.44f))
            strongSurface = Color(0xFF0A0A0D).copy(alpha = (0.48f + d * 0.30f).coerceIn(0.42f, 0.82f))
            strongTint = Color.Black.copy(alpha = 0.16f)
            dockTopSurface = Color(0xFF16161C).copy(alpha = (0.32f + d * 0.34f).coerceIn(0.26f, 0.72f))
            dockBottomSurface = Color(0xFF0B0B10).copy(alpha = (0.42f + d * 0.34f).coerceIn(0.32f, 0.78f))
            dockTint = Color.Black.copy(alpha = (0.10f + d * 0.20f).coerceIn(0.06f, 0.34f))
            entrySheetSurface = Color(0xFF101014).copy(alpha = (0.48f + d * 0.26f).coerceIn(0.42f, 0.78f))
            entrySheetTint = Color.Black.copy(alpha = 0.10f)
            topSheenColor = Color.Transparent
        }
        lightness > 0.04f -> {
            // Luminous white frosted glass: icy Apple-style milkiness that catches background colors
            val l = lightness.coerceIn(0f, 1f)
            tintBlur = Color.White.copy(alpha = (0.08f + l * 0.30f).coerceIn(0.06f, 0.46f))
            tintFlat = Color.White.copy(alpha = (0.10f + l * 0.24f).coerceIn(0.08f, 0.38f))
            tintStrong = Color.White.copy(alpha = (0.20f + l * 0.36f).coerceIn(0.16f, 0.64f))
            fallbackSurface = Color(0xFF1A1A20).copy(alpha = (0.76f + l * 0.14f).coerceIn(0.72f, 0.90f))

            cardSurface = whiteBase.copy(alpha = (0.12f + l * 0.28f).coerceIn(0.10f, 0.42f))
            cardTint = Color.White.copy(alpha = (0.06f + l * 0.14f).coerceIn(0.04f, 0.22f))
            flatSurface = Color.White.copy(alpha = (0.12f + l * 0.20f).coerceIn(0.08f, 0.34f))
            strongSurface = lerpColor(Color(0xFF22222A), whiteBase, l * 0.55f)
                .copy(alpha = (0.44f + l * 0.24f).coerceIn(0.38f, 0.72f))
            strongTint = Color.White.copy(alpha = 0.16f)
            dockTopSurface = lerpColor(Color(0xFF24242C), whiteBase, l * 0.48f)
                .copy(alpha = (0.30f + l * 0.26f).coerceIn(0.24f, 0.64f))
            dockBottomSurface = lerpColor(Color(0xFF181820), whiteBase, l * 0.38f)
                .copy(alpha = (0.36f + l * 0.24f).coerceIn(0.28f, 0.66f))
            dockTint = Color.White.copy(alpha = (0.12f + l * 0.20f).coerceIn(0.10f, 0.36f))
            entrySheetSurface = Color(0xFF1A1A22).copy(alpha = 0.44f)
            entrySheetTint = Color.White.copy(alpha = 0.12f)
            topSheenColor = Color.Transparent
        }
        else -> {
            // Neutral crystal frosted glass (default): low dark base + crisp white frost wash
            // so blurred background colors glow vividly through every card.
            tintBlur = Color.White.copy(alpha = 0.08f)
            tintFlat = Color.White.copy(alpha = 0.06f)
            tintStrong = Color.White.copy(alpha = 0.14f)
            fallbackSurface = Color(0xFF141418).copy(alpha = 0.84f)

            cardSurface = neutralBase.copy(alpha = 0.12f)
            cardTint = Color.White.copy(alpha = 0.10f)
            flatSurface = Color.White.copy(alpha = (c.buttonOpacity * 0.72f).coerceIn(0.05f, 0.26f))
            strongSurface = neutralBase.copy(alpha = 0.46f)
            strongTint = Color.White.copy(alpha = 0.12f)
            dockTopSurface = Color(0xFF1B1B22).copy(alpha = 0.30f)
            dockBottomSurface = Color(0xFF101016).copy(alpha = 0.40f)
            dockTint = Color.White.copy(alpha = 0.12f)
            entrySheetSurface = neutralBase.copy(alpha = 0.46f)
            entrySheetTint = Color.White.copy(alpha = 0.08f)
            topSheenColor = Color.Transparent
        }
    }

    val borderStart = Color.White.copy(alpha = c.borderOpacity.coerceIn(0.0f, 0.85f))
    val borderEnd = Color.White.copy(alpha = (c.borderOpacity * 0.22f).coerceIn(0.0f, 0.32f))
    val shadow = Color.Black.copy(alpha = 0.035f)

    return GlassTokens.copy(
        blurRadius = c.blurRadiusDp.coerceIn(0f, 50f).dp,
        tintBlur = tintBlur,
        tintFlat = tintFlat,
        tintStrong = tintStrong,
        fallbackSurface = fallbackSurface,
        borderStart = borderStart,
        borderEnd = borderEnd,
        shadow = shadow,
        borderWidth = (c.borderWidthDp * 0.85f).coerceIn(0.6f, 1.2f).dp,
        cornerRadius = c.cornerRadiusDp.coerceIn(8f, 40f).dp,
        buttonOpacity = c.buttonOpacity.coerceIn(0.04f, 0.50f),
        tintLightness = lightness,
        expenseColor = computeAdaptedAccentColor(Color(c.expenseColorHex), lightness),
        incomeColor = computeAdaptedAccentColor(Color(c.incomeColorHex), lightness),
        expenseTintOpacity = c.expenseTintOpacity.coerceIn(0.04f, 0.50f),
        incomeTintOpacity = c.incomeTintOpacity.coerceIn(0.04f, 0.50f),
        cardSurface = cardSurface,
        cardTint = cardTint,
        flatSurface = flatSurface,
        strongSurface = strongSurface,
        strongTint = strongTint,
        dockTopSurface = dockTopSurface,
        dockBottomSurface = dockBottomSurface,
        dockTint = dockTint,
        entrySheetSurface = entrySheetSurface,
        entrySheetTint = entrySheetTint,
        topSheenColor = topSheenColor
    )
}

val GlassTokens = KanriGlassTokens(
    isDark = true,
    backdropGradient = listOf(
        Color(0xFF0B0B0B),
        Color(0xFF121212),
        Color(0xFF080808)
    ),
    blobs = listOf(
        GlassBlob(
            color = Color.White.copy(alpha = 0.05f),
            center = Offset(0.12f, 0.16f),
            radius = 340.dp
        ),
        GlassBlob(
            color = Color.White.copy(alpha = 0.04f),
            center = Offset(0.88f, 0.82f),
            radius = 380.dp
        ),
        GlassBlob(
            color = Color.White.copy(alpha = 0.03f),
            center = Offset(0.92f, 0.44f),
            radius = 220.dp
        )
    ),
    grainAlpha = 0.035f,
    blurRadius = 24.dp,
    tintBlur = Color.White.copy(alpha = 0.08f),
    tintFlat = Color.White.copy(alpha = 0.05f),
    tintStrong = Color.White.copy(alpha = 0.12f),
    fallbackSurface = Color(0xFF141418).copy(alpha = 0.84f),
    borderStart = Color.White.copy(alpha = 0.30f),
    borderEnd = Color.White.copy(alpha = 0.07f),
    edgeHairline = Color.Transparent,
    shadow = Color.Black.copy(alpha = 0.035f),
    textPrimary = Color(0xFFF5F5F5),
    textSecondary = Color(0xFFF5F5F5).copy(alpha = 0.70f),
    textTertiary = Color(0xFFF5F5F5).copy(alpha = 0.44f),
    accent = Color(0xFFF5F5F5),
    onAccent = Color(0xFF121212),
    credit = Color(0xFFFFFFFF),
    debit = Color(0xFFCCCCCC),
    track = Color.White.copy(alpha = 0.10f),
    borderWidth = 0.9.dp,
    cornerRadius = 20.dp,
    buttonOpacity = 0.16f,
    expenseColor = Color(0xFFE54D2E),
    incomeColor = Color(0xFF30A46C),
    expenseTintOpacity = 0.18f,
    incomeTintOpacity = 0.18f
)

val GlassDarkTokens = GlassTokens
val GlassLightTokens = GlassTokens
