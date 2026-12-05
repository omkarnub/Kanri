package com.omkarnub.kanri.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.omkarnub.kanri.ui.theme.KanriGlassTokens
import com.omkarnub.kanri.ui.theme.LocalKanriGlass
import com.omkarnub.kanri.ui.theme.ThemePreferences

/**
 * Curated ambient glass backdrop.
 * Renders the chosen hardware-accelerated background (native AGSL on API 33+ or
 * hardened WebView for illustrated scenes like Pixel Kitchen), layered with a
 * tone-balancing contrast scrim and subtle analogue micro-grain overlay.
 */
@Composable
fun GlassBackdrop(
    modifier: Modifier = Modifier,
    tokens: KanriGlassTokens? = LocalKanriGlass.current,
    onWebViewSnapshot: ((ImageBitmap) -> Unit)? = null
) {
    if (tokens == null) return

    val context = LocalContext.current
    val themePrefs = remember { ThemePreferences.getInstance(context) }
    val selectedBackground by themePrefs.glassBackgroundFlow.collectAsStateWithLifecycle()

    // Cached procedural micro-grain shader (64x64 ARGB_8888, ~16KB, tileable)
    val grainShader = remember(tokens.grainAlpha) {
        if (tokens.grainAlpha <= 0f) null
        else {
            val size = 64
            val pixels = IntArray(size * size)
            val random = java.util.Random(42)
            for (i in pixels.indices) {
                val v = random.nextInt(256)
                pixels[i] = android.graphics.Color.argb(
                    (v * tokens.grainAlpha * 2f).toInt().coerceIn(0, 255),
                    v, v, v
                )
            }
            val bmp = android.graphics.Bitmap.createBitmap(
                pixels,
                size,
                size,
                android.graphics.Bitmap.Config.ARGB_8888
            )
            val shader = ImageShader(
                image = bmp.asImageBitmap(),
                tileModeX = TileMode.Repeated,
                tileModeY = TileMode.Repeated
            )
            ShaderBrush(shader)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Animated native AGSL or illustrated HTML scene
        GlassShaderBackground(
            backgroundType = selectedBackground,
            onWebViewSnapshot = onWebViewSnapshot,
            modifier = Modifier.fillMaxSize()
        )

        // 2. Tone-balancing contrast scrim to keep text crisp over bright/dark scenes
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (tokens.isDark) Color.Black.copy(alpha = 0.20f)
                    else Color.White.copy(alpha = 0.30f)
                )
        )

        // 3. Subtle micro-grain overlay
        if (grainShader != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(brush = grainShader)
            }
        }
    }
}
