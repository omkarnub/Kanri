package com.omkarnub.kanri.ui.theme

import androidx.compose.ui.graphics.Color
import com.omkarnub.kanri.ui.common.GlassBackgroundType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/**
 * JVM unit test validating WCAG contrast compliance, unified token invariants,
 * and default background settings for Kanri's Glass Mode.
 */
class GlassThemeContrastTest {

    private fun channelLuminance(c: Float): Double {
        val cd = c.toDouble().coerceIn(0.0, 1.0)
        return if (cd <= 0.04045) {
            cd / 12.92
        } else {
            ((cd + 0.055) / 1.055).pow(2.4)
        }
    }

    private fun relativeLuminance(color: Color): Double {
        val r = channelLuminance(color.red)
        val g = channelLuminance(color.green)
        val b = channelLuminance(color.blue)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun composite(foreground: Color, background: Color): Color {
        val a = foreground.alpha
        val r = (foreground.red * a + background.red * (1f - a)).coerceIn(0f, 1f)
        val g = (foreground.green * a + background.green * (1f - a)).coerceIn(0f, 1f)
        val b = (foreground.blue * a + background.blue * (1f - a)).coerceIn(0f, 1f)
        return Color(red = r, green = g, blue = b, alpha = 1f)
    }

    private fun contrastRatio(fg: Color, bg: Color): Double {
        val effectiveFg = if (fg.alpha < 1f) composite(fg, bg) else fg
        val lum1 = relativeLuminance(effectiveFg)
        val lum2 = relativeLuminance(bg)
        val lighter = maxOf(lum1, lum2)
        val darker = minOf(lum1, lum2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    @Test
    fun testGlassContrastCompliance() {
        val tokens = GlassTokens

        val backdropSamples = mutableListOf<Color>()
        backdropSamples.addAll(tokens.backdropGradient)
        for (blob in tokens.blobs) {
            for (bgStop in tokens.backdropGradient) {
                backdropSamples.add(composite(blob.color, bgStop))
            }
        }

        val surfaceTints = listOf(
            "tintBlur" to tokens.tintBlur,
            "tintFlat" to tokens.tintFlat,
            "tintStrong" to tokens.tintStrong
        )

        val elementsToTest = listOf(
            "textPrimary" to tokens.textPrimary,
            "textSecondary" to tokens.textSecondary,
            "credit" to tokens.credit,
            "debit" to tokens.debit,
            "accent" to tokens.accent
        )

        for ((tintName, tint) in surfaceTints) {
            for (sampleBg in backdropSamples) {
                val effectiveSurface = composite(tint, sampleBg)

                for ((elemName, elemColor) in elementsToTest) {
                    val ratio = contrastRatio(elemColor, effectiveSurface)
                    assertTrue(
                        "Glass mode: $elemName on $tintName failed WCAG 4.5:1. Ratio was: ${String.format("%.2f", ratio)}:1",
                        ratio >= 4.5
                    )
                }

                val primaryRatio = contrastRatio(tokens.textPrimary, effectiveSurface)
                assertTrue(
                    "Glass mode: textPrimary on $tintName should achieve >= 7:1. Ratio was: ${String.format("%.2f", primaryRatio)}:1",
                    primaryRatio >= 7.0
                )
            }
        }
    }

    @Test
    fun testCustomGlassTokensInvariantsAcrossTintRange() {
        val lightnessSamples = listOf(-1.0f, -0.5f, 0.0f, 0.5f, 1.0f)
        for (lightness in lightnessSamples) {
            val tokens = createCustomGlassTokens(
                GlassPresets.DEFAULT.copy(tintLightness = lightness)
            )
            assertTrue("fallbackSurface alpha too low for lightness=$lightness", tokens.fallbackSurface.alpha >= 0.70f)
            assertTrue("cardSurface alpha too low for lightness=$lightness", tokens.cardSurface.alpha >= 0.10f)
            assertTrue("strongSurface alpha too low for lightness=$lightness", tokens.strongSurface.alpha >= 0.35f)
            assertTrue("dockTopSurface alpha too low for lightness=$lightness", tokens.dockTopSurface.alpha >= 0.20f)
            assertTrue("dockBottomSurface alpha too low for lightness=$lightness", tokens.dockBottomSurface.alpha >= 0.20f)
        }
    }

    @Test
    fun testDefaultLiveBackgroundIsPixelKitchen() {
        assertEquals(GlassBackgroundType.PIXEL_KITCHEN, ThemePreferences.DEFAULT_GLASS_BACKGROUND)
        assertEquals(GlassBackgroundType.PIXEL_KITCHEN, GlassBackgroundType.fromId(null))
        assertEquals(GlassBackgroundType.PIXEL_KITCHEN, GlassBackgroundType.fromId("unknown_id"))
        assertEquals(GlassBackgroundType.PIXEL_KITCHEN, GlassBackgroundType.entries.first())
    }
}
